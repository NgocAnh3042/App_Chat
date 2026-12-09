package com.example.social_network_application.Client.UI;

import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;

import java.io.File;

/**
 * Tạo node hiển thị avatar bo tròn, fallback sang hình tròn chứa chữ cái đầu khi không có ảnh.
 */
public final class AvatarFactory {
    private AvatarFactory() {}

    public static Node createCircleAvatar(String username, String avatarUrl, double size) {
        if (avatarUrl != null && !avatarUrl.trim().isEmpty()) {
            File file = new File(avatarUrl);
            if (file.exists() && file.isFile()) {
                try {
                    Image img = new Image(file.toURI().toString());
                    if (!img.isError()) {
                        ImageView iv = new ImageView(img);
                        iv.setFitWidth(size);
                        iv.setFitHeight(size);
                        iv.setPreserveRatio(false);
                        iv.setSmooth(true);
                        iv.setClip(new Circle(size / 2.0, size / 2.0, size / 2.0));
                        return iv;
                    }
                } catch (Exception ignored) {
                }
            }
        }
        String initial = (username != null && !username.trim().isEmpty())
                ? username.trim().substring(0, 1).toUpperCase()
                : "?";
        Circle bg = new Circle(size / 2.0, Color.web("#3A3B3C"));
        Label letter = new Label(initial);
        letter.setTextFill(Color.WHITE);
        letter.setStyle("-fx-font-weight: bold; -fx-font-size: " + Math.max(10, Math.round(size * 0.42)) + "px;");
        StackPane fallback = new StackPane(bg, letter);
        fallback.setPrefSize(size, size);
        fallback.setMinSize(size, size);
        fallback.setMaxSize(size, size);
        return fallback;
    }
}
