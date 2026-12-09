package com.example.social_network_application.Client.Sql;

import java.sql.Connection;

import static com.example.social_network_application.Database.DataBaseConnection.getConnection;

public class sqlClient {
    private static final Connection connection = getConnection();
}
