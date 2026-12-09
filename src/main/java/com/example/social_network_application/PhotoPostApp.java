package com.example.social_network_application;

import javafx.application.Application;
import javafx.stage.Stage;
import javafx.scene.Scene;
import javafx.scene.layout.VBox;
import javafx.scene.layout.HBox;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.control.ScrollPane;
import javafx.stage.FileChooser;
import java.io.File;
import javafx.collections.ObservableList;
import javafx.collections.FXCollections;

public class PhotoPostApp extends Application {

    private VBox photoList; // Danh sách ảnh
    private ObservableList<HBox> photoItems; // Lưu các HBox chứa ảnh và tên

    @Override
    public void start(Stage primaryStage) {
        // Container chính (VBox) để sắp xếp theo chiều dọc
        VBox root = new VBox(10);
        root.setStyle("-fx-padding: 10;");

        // Phần đầu: Avatar và tên
        HBox header = new HBox(10);
        Image avatarImage = new Image("https://via.placeholder.com/50"); // Thay bằng link ảnh avatar
        ImageView avatarView = new ImageView(avatarImage);
        avatarView.setFitWidth(50);
        avatarView.setFitHeight(50);
        avatarView.setClip(new javafx.scene.shape.Circle(25, 25, 25)); // Tạo hình tròn cho avatar
        Label nameLabel = new Label("Tên Người Dùng");
        nameLabel.setStyle("-fx-font-size: 16; -fx-font-weight: bold;");
        header.getChildren().addAll(avatarView, nameLabel);

        // Nút đăng ảnh
        Button uploadButton = new Button("Đăng Ảnh");
        uploadButton.setStyle("-fx-background-color: #4CAF50; -fx-text-fill: white;");

        // Danh sách ảnh (dùng VBox để hiển thị ảnh theo thứ tự)
        photoList = new VBox(10);
        photoItems = FXCollections.observableArrayList();
        ScrollPane scrollPane = new ScrollPane(photoList);
        scrollPane.setFitToWidth(true);
        scrollPane.setPrefHeight(400); // Chiều cao cố định cho danh sách ảnh

        // Sự kiện khi nhấn nút đăng ảnh
        uploadButton.setOnAction(event -> {
            FileChooser fileChooser = new FileChooser();
            fileChooser.getExtensionFilters().add(
                    new FileChooser.ExtensionFilter("Image Files", "*.png", "*.jpg", "*.jpeg")
            );
            File file = fileChooser.showOpenDialog(primaryStage);
            if (file != null) {
                addPhoto(file);
            }
        });

        // Thêm các thành phần vào root
        root.getChildren().addAll(header, uploadButton, scrollPane);

        // Tạo Scene và hiển thị
        Scene scene = new Scene(root, 600, 600);
        primaryStage.setTitle("Ứng dụng đăng ảnh");
        primaryStage.setScene(scene);
        primaryStage.show();
    }

    // Hàm thêm ảnh mới vào danh sách
    private void addPhoto(File file) {
        try {
            // Tạo Image từ file
            Image image = new Image(file.toURI().toString());
            ImageView imageView = new ImageView(image);
            imageView.setFitWidth(100); // Kích thước ảnh nhỏ
            imageView.setFitHeight(100);
            imageView.setPreserveRatio(true);

            // Tạo Label cho tên/mô tả (tạm dùng tên file)
            Label photoName = new Label(file.getName());
            photoName.setStyle("-fx-font-size: 14;");

            // Tạo HBox chứa ảnh và tên
            HBox photoBox = new HBox(10);
            photoBox.getChildren().addAll(imageView, photoName);

            // Thêm vào danh sách
            photoItems.add(photoBox);
            photoList.getChildren().add(0, photoBox); // Thêm ảnh mới lên đầu
        } catch (Exception e) {
            System.out.println("Lỗi khi thêm ảnh: " + e.getMessage());
        }
    }

    public static void main(String[] args) {
        launch(args);
    }
}