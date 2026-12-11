package com.example.social_network_application.Server.Rmi;

import com.example.social_network_application.Rmi.Api.AuthService;
import com.example.social_network_application.Rmi.Api.ChatService;
import com.example.social_network_application.Rmi.Api.MediaService;
import com.example.social_network_application.Rmi.Security.RmiNetworkUtil;
import com.example.social_network_application.Rmi.Security.RmiNetworkUtil.HostResolution;
import com.example.social_network_application.Rmi.Security.RmiSerialFilter;
import com.example.social_network_application.Rmi.Security.TimeoutRMIClientSocketFactory;
import com.example.social_network_application.Server.Repository.AuthRepository;
import com.example.social_network_application.Server.Service.AuthRateLimiter;
import com.example.social_network_application.Server.Service.MailService;
import com.example.social_network_application.Server.Service.MediaStorageService;
import com.example.social_network_application.Server.Service.OtpService;
import com.example.social_network_application.Util.Constants;

import java.io.ObjectInputFilter;
import java.nio.file.Path;
import java.rmi.Remote;
import java.rmi.RemoteException;
import java.rmi.registry.LocateRegistry;
import java.rmi.registry.Registry;
import java.rmi.server.RMIServerSocketFactory;
import java.rmi.server.UnicastRemoteObject;
import java.util.ArrayList;
import java.util.List;

/**
 * Khởi tạo RMI Registry và export các service WaveTalk (AuthService, MediaService, ChatService).
 */
public class RmiServer {
    private final int configuredRegistryPort;
    private final int configuredExportPort;
    private final String explicitHostname;
    private final SessionRegistry sessionRegistry;

    private AuthService authServiceImpl;
    private MediaService mediaServiceImpl;
    private ChatService chatServiceImpl;
    private Runnable onShutdownHook;

    private Registry registry;
    private int actualRegistryPort = -1;
    private int actualExportPort = -1;
    private final List<Remote> exportedServices = new ArrayList<>();

    public RmiServer() {
        this(RmiServerConfig.getRegistryPort(), RmiServerConfig.getExportPort(), null, new SessionRegistry());
    }

    public static RmiServer createDefault() {
        SessionRegistry registry = new SessionRegistry();
        AuthRepository authRepo = new AuthRepository();
        MediaStorageService storage = new MediaStorageService();
        RmiServer server = new RmiServer(
                RmiServerConfig.getRegistryPort(),
                RmiServerConfig.getExportPort(),
                null,
                registry
        );
        server.setAuthService(new AuthServiceImpl(
                authRepo,
                new OtpService(),
                MailService.defaultSmtp(),
                new AuthRateLimiter(),
                storage,
                registry
        ));
        server.setMediaService(new MediaServiceImpl(storage, registry));
        ChatServiceImpl chatService = new ChatServiceImpl(registry);
        server.setChatService(chatService, chatService::shutdown);
        return server;
    }

    public RmiServer(int registryPort, int exportPort, String explicitHostname, SessionRegistry sessionRegistry) {
        this.configuredRegistryPort = registryPort;
        this.configuredExportPort = exportPort;
        this.explicitHostname = explicitHostname;
        this.sessionRegistry = sessionRegistry != null ? sessionRegistry : new SessionRegistry();
    }

    public void setAuthService(AuthService authService) {
        this.authServiceImpl = authService;
    }

    public void setMediaService(MediaService mediaService) {
        this.mediaServiceImpl = mediaService;
    }

    public void setChatService(ChatService chatService, Runnable onShutdownHook) {
        this.chatServiceImpl = chatService;
        this.onShutdownHook = onShutdownHook;
    }

    public SessionRegistry getSessionRegistry() {
        return sessionRegistry;
    }

    public int getRegistryPort() {
        return actualRegistryPort;
    }

    public int getExportPort() {
        return actualExportPort;
    }

    public void start() throws RemoteException {
        Path cwd = RmiServerConfig.getCurrentWorkingDirectory();
        Path configFile = RmiServerConfig.resolveServerConfigFile();
        System.out.println("[RMI SERVER] CWD = " + cwd);
        if (configFile != null) {
            System.out.println("[RMI SERVER] server.properties = " + configFile);
            Path configDir = configFile.getParent();
            if (configDir != null && !cwd.equals(configDir)) {
                System.out.println("[RMI SERVER] Cảnh báo: CWD khác thư mục chứa server.properties (đang dùng cấu hình tại "
                        + configDir + ")");
            }
        } else {
            System.out.println("[RMI SERVER] server.properties = không tìm thấy, dùng mặc định");
        }

        if (explicitHostname != null && !explicitHostname.isBlank()) {
            System.setProperty("java.rmi.server.hostname", explicitHostname.trim());
            System.out.println("[RMI SERVER] java.rmi.server.hostname = " + explicitHostname.trim() + " (explicit)");
        } else {
            HostResolution resolved = RmiNetworkUtil.resolveServerHostname(RmiServerConfig.getConfiguredHostname());
            System.setProperty("java.rmi.server.hostname", resolved.host());
            System.out.println("[RMI SERVER] java.rmi.server.hostname = " + resolved.host() + " (" + resolved.source() + ")");
        }

        TrackingRMIServerSocketFactory registrySsf = new TrackingRMIServerSocketFactory();
        TimeoutRMIClientSocketFactory registryCsf = new TimeoutRMIClientSocketFactory(
                Constants.RMI_CONNECT_TIMEOUT_MS, Constants.RMI_READ_TIMEOUT_MS
        );
        registry = LocateRegistry.createRegistry(configuredRegistryPort, registryCsf, registrySsf);
        actualRegistryPort = registrySsf.getBoundPort() > 0 ? registrySsf.getBoundPort() : configuredRegistryPort;

        TrackingRMIServerSocketFactory serviceSsf = configuredExportPort == 0
                ? new TrackingRMIServerSocketFactory()
                : null;
        TimeoutRMIClientSocketFactory serviceCsf = new TimeoutRMIClientSocketFactory(
                Constants.RMI_CONNECT_TIMEOUT_MS, Constants.RMI_AUTH_MAIL_TIMEOUT_MS
        );

        if (authServiceImpl != null) {
            Remote stub = exportWithFilter(
                    authServiceImpl,
                    configuredExportPort,
                    serviceCsf,
                    serviceSsf,
                    RmiSerialFilter.authFilter()
            );
            registry.rebind(Constants.RMI_AUTH_SERVICE, stub);
        }
        if (mediaServiceImpl != null) {
            Remote stub = exportWithFilter(
                    mediaServiceImpl,
                    configuredExportPort,
                    serviceCsf,
                    serviceSsf,
                    RmiSerialFilter.mediaFilter()
            );
            registry.rebind(Constants.RMI_MEDIA_SERVICE, stub);
            if (mediaServiceImpl instanceof MediaServiceImpl impl) {
                Path selectedUploadDir = impl.getUploadDir();
                System.out.println("[RMI MEDIA] uploads dir = " + selectedUploadDir);
                for (MediaStorageService.StrayUploadWarning stray
                        : MediaStorageService.findStrayUploadDirs(selectedUploadDir, cwd)) {
                    System.out.println("[RMI MEDIA] Cảnh báo: phát hiện " + stray.mediaFileCount()
                            + " ảnh cũ nằm ngoài uploads dir hiện tại ở: " + stray.directory());
                }
            }
        }
        if (chatServiceImpl != null) {
            Remote stub = exportWithFilter(
                    chatServiceImpl,
                    configuredExportPort,
                    serviceCsf,
                    serviceSsf,
                    RmiSerialFilter.chatFilter()
            );
            registry.rebind(Constants.RMI_CHAT_SERVICE, stub);
        }

        actualExportPort = serviceSsf != null && serviceSsf.getBoundPort() > 0
                ? serviceSsf.getBoundPort()
                : configuredExportPort;
        System.out.println("[RMI SERVER] Registry port = " + actualRegistryPort + ", Export port = " + actualExportPort);
    }

    private Remote exportWithFilter(
            Remote impl,
            int port,
            TimeoutRMIClientSocketFactory csf,
            RMIServerSocketFactory ssf,
            ObjectInputFilter filter) throws RemoteException {
        Remote stub = UnicastRemoteObject.exportObject(impl, port, csf, ssf, filter);
        exportedServices.add(impl);
        return stub;
    }

    public void stop() {
        if (onShutdownHook != null) {
            try {
                onShutdownHook.run();
            } catch (Exception ignored) {
            }
        }
        for (Remote service : exportedServices) {
            try {
                UnicastRemoteObject.unexportObject(service, true);
            } catch (Exception ignored) {
            }
        }
        exportedServices.clear();
        sessionRegistry.shutdownAll();
        if (registry != null) {
            try {
                UnicastRemoteObject.unexportObject(registry, true);
            } catch (Exception ignored) {
            }
            registry = null;
        }
    }
}
