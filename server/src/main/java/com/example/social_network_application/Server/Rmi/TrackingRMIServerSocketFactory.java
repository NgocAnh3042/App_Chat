package com.example.social_network_application.Server.Rmi;

import java.io.IOException;
import java.net.ServerSocket;
import java.rmi.server.RMIServerSocketFactory;

/**
 * RMIServerSocketFactory ghi nhận cổng thực tế được hệ điều hành cấp (hỗ trợ port = 0 trong test).
 */
public final class TrackingRMIServerSocketFactory implements RMIServerSocketFactory {
    private volatile int boundPort = -1;

    @Override
    public ServerSocket createServerSocket(int port) throws IOException {
        ServerSocket socket = new ServerSocket(port);
        this.boundPort = socket.getLocalPort();
        return socket;
    }

    public int getBoundPort() {
        return boundPort;
    }
}
