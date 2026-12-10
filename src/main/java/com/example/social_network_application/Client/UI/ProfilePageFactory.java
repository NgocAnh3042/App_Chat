package com.example.social_network_application.Client.UI;

import com.example.social_network_application.Client.Service.ImageCache;
import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import java.util.List;

public class ProfilePageFactory {

    public static VBox createProfilePage(String username, String avatarPath, String email, List<VBox> posts) {
        return createProfilePage(username, avatarPath, email, posts, null);
    }

    public static VBox createProfilePage(String username, String avatarPath, String email, List<VBox> posts, Runnable onLogout) {
        VBox profilePage = new VBox(20);
        profilePage.getStyleClass().add("Vbox");
        profilePage.setPadding(new Insets(20));
        profilePage.setStyle("-fx-background-color: #1F1F1F;");

        // --- Phần ảnh đại diện và tên ---
        HBox header = new HBox(15);
        header.getStyleClass().add("HBox");
        ImageView avatar = new ImageView();
        avatar.setFitWidth(100);
        avatar.setFitHeight(100);
        if (avatarPath != null && !avatarPath.trim().isEmpty()) {
            String key = avatarPath.trim();
            avatar.setUserData(key);
            Image ready = ImageCache.getIfReady(key);
            if (ready != null) {
                avatar.setImage(ready);
            } else if (ImageCache.isServerMediaId(key)) {
                ImageCache.loadImageAsync(
                        key,
                        loaded -> {
                            if (key.equals(avatar.getUserData())) {
                                avatar.setImage(loaded);
                            }
                        },
                        null
                );
            }
        }

        VBox nameEmailBox = new VBox(5);
        nameEmailBox.getStyleClass().add("Vbox");
        Label nameLabel = new Label(username);
        nameLabel.setStyle("-fx-font-size: 20; -fx-font-weight: bold;");
        Label emailLabel = new Label(email != null ? email : "");
        emailLabel.setStyle("-fx-text-fill: gray;");

        nameEmailBox.getChildren().addAll(nameLabel, emailLabel);
        header.getChildren().addAll(avatar, nameEmailBox);

        // --- Nút chỉnh sửa và đăng xuất ---
        HBox buttonBox = new HBox(10);
        Button editProfileBtn = new Button("Chỉnh sửa thông tin");
        Button logoutBtn = new Button("Đăng xuất");
        logoutBtn.setOnAction(e -> {
            if (onLogout != null) {
                onLogout.run();
            }
        });

        buttonBox.getChildren().addAll(editProfileBtn, logoutBtn);

        // --- Danh sách bài viết ---
        VBox postsContainer = new VBox(15);
        postsContainer.getStyleClass().add("Vbox");
        Label postHeader = new Label("Bài viết của bạn");
        postHeader.setStyle("-fx-font-size: 16; -fx-font-weight: bold;");
        postsContainer.getChildren().add(postHeader);

        if (posts != null && !posts.isEmpty()) {
            postsContainer.getChildren().addAll(posts);
        } else {
            postsContainer.getChildren().add(new Label("Chưa có bài viết nào."));
        }

        // --- Thêm tất cả vào trang cá nhân ---
        profilePage.getChildren().addAll(header, buttonBox, postsContainer);
        return profilePage;
    }
}
