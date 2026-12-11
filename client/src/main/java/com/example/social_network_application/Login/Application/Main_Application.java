package com.example.social_network_application.Login.Application;

import com.example.social_network_application.Login.Controller.Controller;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.scene.text.Font;
import javafx.stage.Stage;

import java.io.InputStream;

public class Main_Application extends javafx.application.Application {

    public static void launchLoginStage(Stage stage) throws Exception {
        try (InputStream fontStream = Main_Application.class.getResourceAsStream(
                "/com/example/social_network_application/fonts/Baloo2-ExtraBold.ttf")) {
            if (fontStream != null) {
                Font.loadFont(fontStream, 22);
            }
        }
        FXMLLoader fxmlLoader = new FXMLLoader(Main_Application.class.getResource("/com/example/social_network_application/Login.fxml"));
        Scene scene = new Scene(fxmlLoader.load(), 960, 640);
        scene.getStylesheets().addAll(
                Main_Application.class.getResource("/com/example/social_network_application/theme.css").toExternalForm(),
                Main_Application.class.getResource("/com/example/social_network_application/login.css").toExternalForm()
        );
        Controller controller = fxmlLoader.getController();
        stage.setScene(scene);
        stage.setTitle("WaveTalk - Đăng nhập");
        stage.setResizable(true);
        stage.setMinWidth(740);
        stage.setMinHeight(540);
        stage.setOnCloseRequest(event -> {
            if (controller != null) {
                controller.shutdown();
            }
        });
        stage.centerOnScreen();
        stage.show();
    }

    @Override
    public void start(Stage stage) throws Exception {
        launchLoginStage(stage);
    }

    public static void main(String[] args) {
        launch(args);
    }
}
