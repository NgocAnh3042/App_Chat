package com.example.social_network_application.Database;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
public class DataBaseConnection{

    public DataBaseConnection(){}
    public static Connection getConnection() {
        try {
            Class.forName("com.mysql.cj.jdbc.Driver");
            return DriverManager.getConnection("jdbc:mysql://localhost:3306/wavetalk", "root", "");
        } catch (SQLException | ClassNotFoundException e) {
            ((Exception)e).printStackTrace();
            return null;
        }
    }
}

