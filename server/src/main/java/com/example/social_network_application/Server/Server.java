package com.example.social_network_application.Server;

import com.example.social_network_application.Database.DatabaseSchemaChecker;
import com.example.social_network_application.Server.Rmi.RmiServer;

import java.io.IOException;

public class Server {

    public static void main(String[] args) throws IOException {
        DatabaseSchemaChecker.verifyOnStartup();
        RmiServer rmiServer = RmiServer.createDefault();
        Runtime.getRuntime().addShutdownHook(new Thread(rmiServer::stop, "rmi-server-shutdown"));
        rmiServer.start();
    }
}
