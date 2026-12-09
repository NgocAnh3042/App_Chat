package com.example.social_network_application.Client.Main;

import com.example.social_network_application.Client.Controller.Chat_App_Controller;
import com.example.social_network_application.Client.Model.UserSession;
import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.stage.Stage;

public class ClientApp extends Application {
    @Override
    public void start(Stage stage) throws Exception {
        // Thiết lập UserSession trước khi tải FXML
        UserSession session = UserSession.getInstance();
        session.setUserId("30022006"); // ID duy nhất
        session.setName("Nguyễn Ngọc Trường Nguyên");    // Tên người dùng

        // Tải file FXML
        FXMLLoader loader = new FXMLLoader(getClass().getResource("/com/example/social_network_application/hello-view.fxml"));

        // Tạo Scene với kích thước cụ thể
        Scene scene = new Scene(loader.load(), 1200, 776); // Kích thước: 800x600
        scene.getStylesheets().add(getClass().getResource("/com/example/social_network_application/style.css").toExternalForm());
        stage.setScene(scene);
        stage.setTitle("Chat Application");
        stage.setResizable(true); // Cho phép thay đổi kích thước cửa sổ
        stage.show();

        // Lấy controller và xử lý sự kiện đóng cửa sổ
        Chat_App_Controller controller = loader.getController();
        stage.setOnCloseRequest(event -> controller.stop());
    }

    public static void main(String[] args) {
        launch(args);
    }
}