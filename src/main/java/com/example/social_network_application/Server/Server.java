package com.example.social_network_application.Server;

import com.example.social_network_application.Server.Controller.AuthController;
import com.example.social_network_application.Server.Controller.ClientController;
import com.example.social_network_application.Server.Controller.MessageController;
import com.example.social_network_application.Server.Controller.PostController;
import com.example.social_network_application.Server.Handler.ClientSessionHandler;
import com.example.social_network_application.Server.Model.Client;
import com.example.social_network_application.Server.Repository.AuthRepository;
import com.example.social_network_application.Server.Service.AuthRateLimiter;
import com.example.social_network_application.Server.Service.MailService;
import com.example.social_network_application.Server.Service.OtpService;
import com.example.social_network_application.Util.Constants;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class Server {
    private final int port;
    private ServerSocket serverSocket;
    private volatile boolean running = true;
    private final List<Client> clients = Collections.synchronizedList(new ArrayList<>());
    private final MessageController messageController = new MessageController(clients);
    private final ClientController clientController = new ClientController(clients);
    private final PostController postController = new PostController(messageController);
    private final ClientSessionHandler sessionHandler;

    public Server() {
        this(Constants.PORT);
    }

    public Server(int port) {
        this(port, MailService.defaultSmtp());
    }

    public Server(int port, MailService mailService) {
        this(port, new AuthController(
                new AuthRepository(),
                new OtpService(),
                mailService != null ? mailService : MailService.defaultSmtp(),
                new AuthRateLimiter()
        ));
    }

    public Server(int port, AuthController authController) {
        this.port = port;
        this.sessionHandler = new ClientSessionHandler(
                clientController, messageController, postController, authController
        );
    }

    public int getLocalPort() {
        return serverSocket != null ? serverSocket.getLocalPort() : port;
    }

    public void stop() {
        running = false;
        try {
            if (serverSocket != null && !serverSocket.isClosed()) {
                serverSocket.close();
            }
        } catch (IOException e) {
            System.err.println("[MÁY CHỦ] Lỗi khi đóng ServerSocket: " + e.getMessage());
        }
        List<Client> snapshot;
        synchronized (clients) {
            snapshot = new ArrayList<>(clients);
        }
        for (Client c : snapshot) {
            try {
                if (c.getSocket() != null && !c.getSocket().isClosed()) {
                    c.getSocket().close();
                }
            } catch (IOException ignored) {
            }
        }
    }

    public void start() throws IOException {
        serverSocket = new ServerSocket(port);
        System.out.println("[MÁY CHỦ] Đang chạy trên cổng " + serverSocket.getLocalPort());

        while (running) {
            try {
                Socket socket = serverSocket.accept();
                System.out.println("[MÁY CHỦ] Kết nối mới từ " + socket.getInetAddress());
                Thread t = new Thread(() -> sessionHandler.handleClient(socket));
                t.setDaemon(true);
                t.start();
            } catch (SocketException e) {
                if (!running) {
                    break;
                }
                throw e;
            }
        }
    }

    public static void main(String[] args) throws IOException {
        new Server().start();
    }
}
