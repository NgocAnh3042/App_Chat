package com.example.social_network_application.Client.Main;

import com.example.social_network_application.Client.Model.UserSession;
import com.example.social_network_application.Login.Application.Main_Application;
import javafx.application.Application;
import javafx.stage.Stage;

/**
 * Điểm khởi chạy thay thế: luôn đi qua luồng đăng nhập chính thức, không dùng phiên thử nghiệm cố định.
 */
public class ClientApp extends Application {
    @Override
    public void start(Stage stage) throws Exception {
        UserSession.getInstance().clear();
        Main_Application.launchLoginStage(stage);
    }

    public static void main(String[] args) {
        launch(args);
    }
}
