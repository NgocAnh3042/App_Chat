package com.example.social_network_application.Login.Application;

import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.stage.Stage;

public class Main_Application2 extends javafx.application.Application {
    @Override
    public void start(Stage stage) throws Exception {
        FXMLLoader  fxmlLoader = new FXMLLoader(Main_Application2.class.getResource("/com/example/social_network_application/Login.fxml"));
        Scene scene = new Scene(fxmlLoader.load(),900,600);
        scene.getStylesheets().add(getClass().getResource("/com/example/social_network_application/login.css").toExternalForm());
        stage.setScene(scene);
        stage.setTitle("LOGIN your acount");
        stage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}