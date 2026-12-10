package com.example.social_network_application.Rmi.Security;

import java.io.IOException;
import java.io.Serial;
import java.io.Serializable;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.rmi.server.RMIClientSocketFactory;
import java.util.Objects;

/**
 * RMIClientSocketFactory đặt connect timeout và socket read timeout rõ ràng
 * để cuộc gọi RMI / callback không treo vô hạn khi mất mạng trong LAN.
 */
public final class TimeoutRMIClientSocketFactory implements RMIClientSocketFactory, Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    private final int connectTimeoutMs;
    private final int readTimeoutMs;

    public TimeoutRMIClientSocketFactory(int connectTimeoutMs, int readTimeoutMs) {
        this.connectTimeoutMs = connectTimeoutMs;
        this.readTimeoutMs = readTimeoutMs;
    }

    @Override
    public Socket createSocket(String host, int port) throws IOException {
        Socket socket = new Socket();
        socket.connect(new InetSocketAddress(host, port), connectTimeoutMs);
        socket.setSoTimeout(readTimeoutMs);
        return socket;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof TimeoutRMIClientSocketFactory that)) return false;
        return connectTimeoutMs == that.connectTimeoutMs && readTimeoutMs == that.readTimeoutMs;
    }

    @Override
    public int hashCode() {
        return Objects.hash(connectTimeoutMs, readTimeoutMs);
    }
}
