package com.example.social_network_application.Client.UI;

import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.DialogPane;
import javafx.scene.control.Label;
import javafx.scene.layout.Region;
import javafx.stage.Window;

import java.net.URL;
import java.util.Optional;

/**
 * Chuẩn hóa giao diện sáng, nút tiếng Việt và owner window cho toàn bộ hộp thoại JavaFX.
 */
public final class DialogHelper {

    private static final String THEME_CSS = "/com/example/social_network_application/theme.css";

    private DialogHelper() {
    }

    public static void applyTheme(Dialog<?> dialog, Window owner) {
        if (dialog == null) {
            return;
        }
        if (owner != null) {
            dialog.initOwner(owner);
        }
        DialogPane pane = dialog.getDialogPane();
        URL cssUrl = DialogHelper.class.getResource(THEME_CSS);
        if (cssUrl != null) {
            String external = cssUrl.toExternalForm();
            if (!pane.getStylesheets().contains(external)) {
                pane.getStylesheets().add(external);
            }
        }
        pane.setMinHeight(Region.USE_PREF_SIZE);
    }

    public static void showAlert(Alert.AlertType type, Window owner, String title, String message) {
        Alert alert = new Alert(type);
        alert.setTitle(title != null && !title.isBlank() ? title : defaultTitleFor(type));
        alert.setHeaderText(null);

        Label content = new Label(message != null ? message : "");
        content.setWrapText(true);
        content.setMaxWidth(380);
        content.getStyleClass().add("text-body");
        alert.getDialogPane().setContent(content);

        ButtonType closeBtn = new ButtonType("Đóng", ButtonBar.ButtonData.OK_DONE);
        alert.getButtonTypes().setAll(closeBtn);
        applyTheme(alert, owner);

        Node btnNode = alert.getDialogPane().lookupButton(closeBtn);
        if (btnNode instanceof Button btn) {
            btn.getStyleClass().add(type == Alert.AlertType.ERROR ? "btn-danger" : "btn-primary");
        }
        alert.showAndWait();
    }

    public static boolean showConfirm(Window owner, String title, String message, String confirmText, boolean danger) {
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.setTitle(title != null && !title.isBlank() ? title : "Xác nhận");
        alert.setHeaderText(null);

        Label content = new Label(message != null ? message : "");
        content.setWrapText(true);
        content.setMaxWidth(380);
        content.getStyleClass().add("text-body");
        alert.getDialogPane().setContent(content);

        ButtonType okType = new ButtonType(confirmText != null && !confirmText.isBlank() ? confirmText : "Đồng ý",
                ButtonBar.ButtonData.OK_DONE);
        ButtonType cancelType = new ButtonType("Hủy", ButtonBar.ButtonData.CANCEL_CLOSE);
        alert.getButtonTypes().setAll(cancelType, okType);
        applyTheme(alert, owner);

        Node okNode = alert.getDialogPane().lookupButton(okType);
        if (okNode instanceof Button btn) {
            btn.getStyleClass().add(danger ? "btn-danger" : "btn-primary");
        }
        Node cancelNode = alert.getDialogPane().lookupButton(cancelType);
        if (cancelNode instanceof Button btn) {
            btn.getStyleClass().add("btn-secondary");
        }

        Optional<ButtonType> result = alert.showAndWait();
        return result.isPresent() && result.get() == okType;
    }

    private static String defaultTitleFor(Alert.AlertType type) {
        return switch (type) {
            case ERROR -> "Lỗi";
            case WARNING -> "Cảnh báo";
            case CONFIRMATION -> "Xác nhận";
            default -> "Thông báo";
        };
    }
}
