package com.example.social_network_application.Client.UI;

import com.example.social_network_application.Client.Service.ImageCache;
import javafx.geometry.Rectangle2D;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;

/**
 * Tạo node hiển thị avatar bo tròn theo tỷ lệ vuông cắt giữa, fallback sang nền màu sáng hài hòa kèm chữ cái đầu.
 */
public final class AvatarFactory {

    private static final String[] FALLBACK_COLORS = {
            "#2563EB", "#0284C7", "#0D9488", "#16A34A", "#D97706", "#7C3AED", "#DB2777"
    };

    private AvatarFactory() {}

    public static Node createCircleAvatar(String username, String avatarUrl, double size) {
        String cleanName = username != null ? username.trim() : "";
        String initial = !cleanName.isEmpty() ? cleanName.substring(0, 1).toUpperCase() : "?";
        String fillHex = pickAvatarColor(cleanName);

        Circle bg = new Circle(size / 2.0, Color.web(fillHex));
        Label letter = new Label(initial);
        letter.setTextFill(Color.WHITE);
        letter.setStyle("-fx-font-weight: bold; -fx-font-size: " + Math.max(11, Math.round(size * 0.42)) + "px;");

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
            } else {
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

    private static String pickAvatarColor(String name) {
        if (name == null || name.isEmpty()) {
            return FALLBACK_COLORS[0];
        }
        int idx = Math.floorMod(name.hashCode(), FALLBACK_COLORS.length);
        return FALLBACK_COLORS[idx];
    }

    public static ImageView buildCircularImageView(Image img, double size) {
        ImageView iv = new ImageView(img);
        double w = img.getWidth();
        double h = img.getHeight();
        if (w > 0 && h > 0) {
            double side = Math.min(w, h);
            double vx = (w - side) / 2.0;
            double vy = (h - side) / 2.0;
            iv.setViewport(new Rectangle2D(vx, vy, side, side));
        }
        iv.setFitWidth(size);
        iv.setFitHeight(size);
        iv.setPreserveRatio(false);
        iv.setSmooth(true);
        iv.setClip(new Circle(size / 2.0, size / 2.0, size / 2.0));
        return iv;
    }
}
