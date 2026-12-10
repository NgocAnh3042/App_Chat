package com.example.social_network_application.Login.Application;

import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.scene.text.Font;
import javafx.stage.Stage;

import java.io.InputStream;

public class Main_Application extends javafx.application.Application {
    @Override
    public void start(Stage stage) throws Exception {
        try (InputStream fontStream = Main_Application.class.getResourceAsStream(
                "/com/example/social_network_application/fonts/Baloo2-ExtraBold.ttf")) {
            if (fontStream != null) {
                Font.loadFont(fontStream, 22);
            }
        }
        FXMLLoader fxmlLoader = new FXMLLoader(Main_Application.class.getResource("/com/example/social_network_application/Login.fxml"));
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