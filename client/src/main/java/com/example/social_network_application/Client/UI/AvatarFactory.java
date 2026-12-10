package com.example.social_network_application.Client.UI;

import com.example.social_network_application.Client.Service.ImageCache;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;

/**
 * Tạo node hiển thị avatar bo tròn, fallback sang hình tròn chứa chữ cái đầu khi không có ảnh.
 * Tải ảnh từ Server qua ImageCache trên luồng nền và giữ nguyên kích thước cố định.
 */
public final class AvatarFactory {
    private AvatarFactory() {}

    public static Node createCircleAvatar(String username, String avatarUrl, double size) {
        String initial = (username != null && !username.trim().isEmpty())
                ? username.trim().substring(0, 1).toUpperCase()
                : "?";
        Circle bg = new Circle(size / 2.0, Color.web("#3A3B3C"));
        Label letter = new Label(initial);
        letter.setTextFill(Color.WHITE);
        letter.setStyle("-fx-font-weight: bold; -fx-font-size: " + Math.max(10, Math.round(size * 0.42)) + "px;");

        StackPane container = new StackPane(bg, letter);
        container.setPrefSize(size, size);
        container.setMinSize(size, size);
        container.setMaxSize(size, size);

        if (avatarUrl != null && !avatarUrl.trim().isEmpty()) {
            String key = avatarUrl.trim();
            container.setUserData(key);
            Image ready = ImageCache.getIfReady(key);
            if (ready != null) {
                container.getChildren().setAll(buildCircularImageView(ready, size));
            } else if (ImageCache.isServerMediaId(key)) {
                ImageCache.loadImageAsync(
                        key,
                        loaded -> {
                            if (key.equals(container.getUserData())) {
                                container.getChildren().setAll(buildCircularImageView(loaded, size));
                            }
                        },
                        null
                );
            }
        }
        return container;
    }

    private static ImageView buildCircularImageView(Image img, double size) {
        ImageView iv = new ImageView(img);
        iv.setFitWidth(size);
        iv.setFitHeight(size);
        iv.setPreserveRatio(false);
        iv.setSmooth(true);
        iv.setClip(new Circle(size / 2.0, size / 2.0, size / 2.0));
        return iv;
    }
}
