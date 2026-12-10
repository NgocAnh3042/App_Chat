package com.example.social_network_application.Rmi.Security;

import com.example.social_network_application.Client.Config.ServerConfig;

import java.net.DatagramSocket;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.SocketException;
import java.util.Collections;
import java.util.Enumeration;
import java.util.List;
import java.util.Locale;

/**
 * Tiện ích tự dò IPv4 LAN vật lý cho java.rmi.server.hostname (bỏ qua adapter ảo).
 */
public final class RmiNetworkUtil {
    private static final List<String> VIRTUAL_ADAPTER_KEYWORDS = List.of(
            "vmware", "vmnet", "virtualbox", "vbox", "wsl", "hyper-v", "vethernet",
            "docker", "vpn", "wireguard", "tailscale", "zerotier", "tap", "tun",
            "hamachi", "radmin", "teredo", "bluetooth", "loopback"
    );

    public record HostResolution(String host, String source) {}

    private RmiNetworkUtil() {
    }

    public static HostResolution resolveServerHostname(String configuredFromProps) {
        String rmiProp = System.getProperty("java.rmi.server.hostname");
        if (hasText(rmiProp)) {
            return new HostResolution(rmiProp.trim(), "-Djava.rmi.server.hostname");
        }
        String wtProp = System.getProperty("wavetalk.server.hostname");
        if (hasText(wtProp)) {
            return new HostResolution(wtProp.trim(), "-Dwavetalk.server.hostname");
        }
        if (hasText(configuredFromProps)) {
            return new HostResolution(configuredFromProps.trim(), "server.properties (rmi.hostname)");
        }
        String lanIp = findPreferredLanIPv4();
        if (lanIp != null) {
            return new HostResolution(lanIp, "auto-detected LAN IPv4");
        }
        return new HostResolution("127.0.0.1", "fallback loopback");
    }

    public static void configureClientHostname(String serverHost, int serverPort) {
        String existing = System.getProperty("java.rmi.server.hostname");
        if (hasText(existing)) {
            return;
        }
        String configured = ServerConfig.getClientHostname();
        if (hasText(configured)) {
            System.setProperty("java.rmi.server.hostname", configured.trim());
            return;
        }
        if ("localhost".equalsIgnoreCase(serverHost) || "127.0.0.1".equals(serverHost)) {
            System.setProperty("java.rmi.server.hostname", "127.0.0.1");
            return;
        }
        String outbound = resolveOutboundIPv4(serverHost, serverPort);
        if (outbound != null) {
            System.setProperty("java.rmi.server.hostname", outbound);
            return;
        }
        String lanIp = findPreferredLanIPv4();
        System.setProperty("java.rmi.server.hostname", lanIp != null ? lanIp : "127.0.0.1");
    }

    public static String findPreferredLanIPv4() {
        try {
            Enumeration<NetworkInterface> ifaces = NetworkInterface.getNetworkInterfaces();
            if (ifaces == null) {
                return null;
            }
            String fallback172 = null;
            String fallback10 = null;
            for (NetworkInterface nif : Collections.list(ifaces)) {
                if (!isUsablePhysicalInterface(nif)) {
                    continue;
                }
                for (InetAddress addr : Collections.list(nif.getInetAddresses())) {
                    if (!(addr instanceof Inet4Address) || addr.isLoopbackAddress() || addr.isLinkLocalAddress()) {
                        continue;
                    }
                    String ip = addr.getHostAddress();
                    if (ip.startsWith("192.168.")) {
                        return ip;
                    }
                    if (isPrivate172(addr) && fallback172 == null) {
                        fallback172 = ip;
                    } else if (ip.startsWith("10.") && fallback10 == null) {
                        fallback10 = ip;
                    }
                }
            }
            return fallback172 != null ? fallback172 : fallback10;
        } catch (SocketException e) {
            return null;
        }
    }

    private static String resolveOutboundIPv4(String targetHost, int targetPort) {
        try (DatagramSocket socket = new DatagramSocket()) {
            socket.connect(InetAddress.getByName(targetHost), Math.max(1, targetPort));
            InetAddress local = socket.getLocalAddress();
            if (local instanceof Inet4Address && !local.isAnyLocalAddress() && !local.isLoopbackAddress()) {
                return local.getHostAddress();
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    private static boolean isUsablePhysicalInterface(NetworkInterface nif) throws SocketException {
        if (!nif.isUp() || nif.isLoopback() || nif.isVirtual() || nif.isPointToPoint()) {
            return false;
        }
        String combined = ((nif.getName() != null ? nif.getName() : "") + " "
                + (nif.getDisplayName() != null ? nif.getDisplayName() : "")).toLowerCase(Locale.ROOT);
        for (String keyword : VIRTUAL_ADAPTER_KEYWORDS) {
            if (combined.contains(keyword)) {
                return false;
            }
        }
        return true;
    }

    private static boolean isPrivate172(InetAddress addr) {
        byte[] raw = addr.getAddress();
        if (raw.length != 4) {
            return false;
        }
        int first = raw[0] & 0xFF;
        int second = raw[1] & 0xFF;
        return first == 172 && second >= 16 && second <= 31;
    }

    private static boolean hasText(String s) {
        return s != null && !s.trim().isEmpty();
    }
}
