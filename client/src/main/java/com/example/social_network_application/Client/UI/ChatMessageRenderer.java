package com.example.social_network_application.Client.UI;

import com.example.social_network_application.Client.Service.VoiceRecorderService;
import de.jensd.fx.glyphs.fontawesome.FontAwesomeIcon;
import de.jensd.fx.glyphs.fontawesome.FontAwesomeIcons;
import javafx.application.Platform;
import javafx.beans.binding.Bindings;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.text.Text;
import javafx.scene.text.TextFlow;
import javafx.stage.FileChooser;
import javafx.stage.Window;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;

/**
 * Hiển thị bong bóng tin nhắn (văn bản, ảnh, tệp, ghi âm, thông báo hệ thống) theo giao diện sáng WaveTalk.
 */
public class ChatMessageRenderer {

    private static final Color COLOR_SENT_TEXT = Color.WHITE;
    private static final Color COLOR_RECEIVED_TEXT = Color.web("#0F172A");

    private final VBox chatList;
    private final VBox chatListAll;
    private final VoiceRecorderService voiceRecorderService;

    public ChatMessageRenderer(VBox chatList, VBox chatListAll, VoiceRecorderService voiceRecorderService) {
        this.chatList = chatList;
        this.chatListAll = chatListAll;
        this.voiceRecorderService = voiceRecorderService;
    }

    public void displaySystemNotice(String notice, boolean isPublic) {
        Label pill = new Label(notice);
        pill.setWrapText(true);
        pill.setMaxWidth(420);
        pill.getStyleClass().add("chat-system-pill");

        HBox row = new HBox(pill);
        row.setPadding(new Insets(4, 8, 4, 8));
        row.setAlignment(Pos.CENTER);
        targetContainer(isPublic).getChildren().add(row);
    }

    public void displayEmptyChatPlaceholder() {
        Label emptyLabel = new Label("Chưa có tin nhắn nào.");
        emptyLabel.getStyleClass().add("empty-state-subtitle");
        HBox box = new HBox(emptyLabel);
        box.setPadding(new Insets(16));
        box.setAlignment(Pos.CENTER);
        box.setUserData("EMPTY_PLACEHOLDER");
        chatList.getChildren().add(box);
    }

    public void clearEmptyChatPlaceholder() {
        chatList.getChildren().removeIf(node -> "EMPTY_PLACEHOLDER".equals(node.getUserData()));
    }

    public void displayText(String messageText, boolean isSender, boolean isPublic) {
        String raw = messageText != null ? messageText : "";
        if (isPublic && !isSender && raw.contains("[Máy chủ]")) {
            int idx = raw.indexOf("[Máy chủ]");
            String cleanNotice = raw.substring(idx + "[Máy chủ]".length()).trim();
            displaySystemNotice(cleanNotice, true);
            return;
        }

        String senderCaption = null;
        String bodyText = raw;
        if (isPublic && !isSender) {
            int colonIdx = raw.indexOf(": ");
            if (colonIdx > 0 && colonIdx < 60) {
                senderCaption = raw.substring(0, colonIdx).trim();
                bodyText = raw.substring(colonIdx + 2);
            }
        }

        displayTextWithOptionalSender(senderCaption, bodyText, isSender, isPublic);
    }

    public void displayTextWithOptionalSender(String senderName, String bodyText, boolean isSender, boolean isPublic) {
        VBox target = targetContainer(isPublic);

        Text text = new Text(bodyText != null ? bodyText : "");
        text.setFill(isSender ? COLOR_SENT_TEXT : COLOR_RECEIVED_TEXT);
        text.setStyle("-fx-font-size: 13.5px;");

        TextFlow textFlow = new TextFlow(text);
        textFlow.getStyleClass().add(isSender ? "chat-bubble-sent" : "chat-bubble-received");
        textFlow.maxWidthProperty().bind(Bindings.max(220.0, Bindings.min(500.0, target.widthProperty().multiply(0.68))));

        addMessageRow(target, isSender, senderName, textFlow);
    }

    public void displayImage(String imageName, byte[] imageData, boolean isSender, boolean isPublic) {
        displayImage(null, imageName, imageData, isSender, isPublic);
    }

    public void displayImage(String senderName, String imageName, byte[] imageData, boolean isSender, boolean isPublic) {
        VBox target = targetContainer(isPublic);
        try {
            if (imageData == null || imageData.length == 0) {
                displayTextWithOptionalSender(senderName, "Không thể đọc ảnh: " + imageName, false, isPublic);
                return;
            }
            Image image = new Image(new ByteArrayInputStream(imageData));
            if (image.isError() || image.getWidth() <= 0 || image.getHeight() <= 0) {
                displayTextWithOptionalSender(senderName, "Không thể đọc ảnh: " + imageName, false, isPublic);
                return;
            }
            ImageView imageView = new ImageView(image);
            double fitW = Math.min(280.0, image.getWidth());
            imageView.setFitWidth(fitW);
            imageView.setPreserveRatio(true);
            imageView.setSmooth(true);
            if (image.getHeight() * (fitW / image.getWidth()) > 300.0) {
                imageView.setFitHeight(300.0);
                imageView.setFitWidth(0);
            }

            Label hintLabel = new Label("Nhấn để lưu ảnh");
            hintLabel.setStyle("-fx-font-size: 11px; -fx-text-fill: " + (isSender ? "#DBEAFE" : "#64748B") + ";");

            VBox imageContainer = new VBox(6, imageView, hintLabel);
            imageContainer.getStyleClass().add(isSender ? "chat-media-bubble-sent" : "chat-media-bubble-received");
            imageContainer.setOnMouseClicked(event -> saveImage(imageContainer.getScene() != null ? imageContainer.getScene().getWindow() : null, imageName, imageData));

            addMessageRow(target, isSender, senderName, imageContainer);
        } catch (Exception e) {
            displayTextWithOptionalSender(senderName, "Lỗi hiển thị ảnh: " + imageName, false, isPublic);
        }
    }

    public void displayFileMessage(String fileName, byte[] fileData, boolean isSender, boolean isPublic) {
        displayFileMessage(null, fileName, fileData, isSender, isPublic);
    }

    public void displayFileMessage(String senderName, String fileName, byte[] fileData, boolean isSender, boolean isPublic) {
        VBox target = targetContainer(isPublic);
        int size = fileData != null ? fileData.length : 0;

        FontAwesomeIcon icon = new FontAwesomeIcon();
        icon.setGlyphName(FontAwesomeIcons.PAPERCLIP.name());
        icon.setSize("1.15em");
        icon.setFill(isSender ? Color.WHITE : Color.web("#2563EB"));

        Label nameLbl = new Label(fileName != null && !fileName.isBlank() ? fileName : "Tệp đính kèm");
        nameLbl.setWrapText(true);
        nameLbl.setStyle("-fx-font-weight: bold; -fx-font-size: 13px; -fx-text-fill: " + (isSender ? "#FFFFFF" : "#0F172A") + ";");

        Label metaLbl = new Label(formatFileSize(size) + " • Nhấn để tải về");
        metaLbl.setStyle("-fx-font-size: 11.5px; -fx-text-fill: " + (isSender ? "#DBEAFE" : "#64748B") + ";");

        VBox info = new VBox(2, nameLbl, metaLbl);
        HBox fileBubble = new HBox(10, icon, info);
        fileBubble.setAlignment(Pos.CENTER_LEFT);
        fileBubble.maxWidthProperty().bind(Bindings.max(220.0, Bindings.min(420.0, target.widthProperty().multiply(0.65))));
        fileBubble.getStyleClass().add(isSender ? "chat-media-bubble-sent" : "chat-media-bubble-received");
        fileBubble.setPadding(new Insets(10, 14, 10, 14));
        fileBubble.setOnMouseClicked(event -> saveFile(fileBubble.getScene() != null ? fileBubble.getScene().getWindow() : null, fileName, fileData));

        addMessageRow(target, isSender, senderName, fileBubble);
    }

    public void displayVoice(String voiceName, byte[] voiceData, boolean isSender, boolean isPublic) {
        displayVoice(null, voiceName, voiceData, isSender, isPublic);
    }

    public void displayVoice(String senderName, String voiceName, byte[] voiceData, boolean isSender, boolean isPublic) {
        VBox target = targetContainer(isPublic);
        try {
            FontAwesomeIcon playIcon = new FontAwesomeIcon();
            playIcon.setGlyphName(FontAwesomeIcons.PLAY_CIRCLE.name());
            playIcon.setSize("1.2em");
            playIcon.setFill(isSender ? Color.WHITE : Color.web("#2563EB"));

            Button playButton = new Button("Phát ghi âm", playIcon);
            playButton.getStyleClass().add(isSender ? "chat-voice-btn-sent" : "chat-voice-btn-received");
            playButton.setOnAction(event -> {
                playButton.setDisable(true);
                playButton.setText("Đang phát...");
                voiceRecorderService.playAudio(
                        voiceData,
                        () -> Platform.runLater(() -> {
                            playButton.setDisable(false);
                            playButton.setText("Phát ghi âm");
                        }),
                        e -> Platform.runLater(() -> {
                            playButton.setDisable(false);
                            playButton.setText("Phát ghi âm");
                            Window owner = playButton.getScene() != null ? playButton.getScene().getWindow() : null;
                            DialogHelper.showAlert(Alert.AlertType.ERROR, owner, "Lỗi phát âm thanh",
                                    "Không thể phát đoạn ghi âm này: " + e.getMessage());
                        })
                );
            });

            HBox voiceContainer = new HBox(playButton);
            voiceContainer.getStyleClass().add(isSender ? "chat-media-bubble-sent" : "chat-media-bubble-received");
            voiceContainer.setPadding(new Insets(6));

            addMessageRow(target, isSender, senderName, voiceContainer);
        } catch (Exception e) {
            displayTextWithOptionalSender(senderName, "Không thể hiển thị ghi âm: " + e.getMessage(), false, isPublic);
        }
    }

    private void addMessageRow(VBox target, boolean isSender, String senderName, Node bubble) {
        Node content = bubble;
        if (!isSender && senderName != null && !senderName.isBlank()) {
            Label senderLbl = new Label(senderName);
            senderLbl.setStyle("-fx-font-size: 11.5px; -fx-font-weight: bold; -fx-text-fill: #64748B;");
            VBox wrapped = new VBox(4, senderLbl, bubble);
            wrapped.setAlignment(Pos.CENTER_LEFT);
            content = wrapped;
        }
        HBox messageRow = new HBox(content);
        messageRow.setPadding(new Insets(2, 4, 2, 4));
        messageRow.setAlignment(isSender ? Pos.CENTER_RIGHT : Pos.CENTER_LEFT);
        target.getChildren().add(messageRow);
    }

    private VBox targetContainer(boolean isPublic) {
        return isPublic ? chatListAll : chatList;
    }

    public static void showFxAlert(Alert.AlertType type, String message) {
        DialogHelper.showAlert(type, null, null, message);
    }

    private void saveImage(Window owner, String fileName, byte[] fileData) {
        FileChooser fileChooser = new FileChooser();
        fileChooser.setInitialFileName(fileName != null && !fileName.isBlank() ? fileName : "image.png");
        fileChooser.setTitle("Lưu ảnh");
        fileChooser.getExtensionFilters().add(
                new FileChooser.ExtensionFilter("Tệp ảnh", "*.png", "*.jpg", "*.jpeg", "*.gif")
        );
        File file = fileChooser.showSaveDialog(owner);
        if (file != null) {
            writeBytesAsync(owner, file, fileData, "Đã lưu ảnh thành công.", "Không thể lưu ảnh: ");
        }
    }

    private void saveFile(Window owner, String fileName, byte[] fileData) {
        FileChooser fileChooser = new FileChooser();
        fileChooser.setInitialFileName(fileName != null && !fileName.isBlank() ? fileName : "tep_dinh_kem");
        fileChooser.setTitle("Lưu tệp đính kèm");
        File file = fileChooser.showSaveDialog(owner);
        if (file != null) {
            writeBytesAsync(owner, file, fileData, "Đã lưu tệp về máy thành công.", "Không thể lưu tệp: ");
        }
    }

    private void writeBytesAsync(Window owner, File targetFile, byte[] data, String successMsg, String errorPrefix) {
        Thread writer = new Thread(() -> {
            try {
                Files.write(targetFile.toPath(), data != null ? data : new byte[0]);
                Platform.runLater(() -> DialogHelper.showAlert(Alert.AlertType.INFORMATION, owner, "Thành công", successMsg));
            } catch (IOException e) {
                Platform.runLater(() -> DialogHelper.showAlert(Alert.AlertType.ERROR, owner, "Lỗi lưu tệp", errorPrefix + e.getMessage()));
            }
        }, "wavetalk-file-save");
        writer.setDaemon(true);
        writer.start();
    }

    private String formatFileSize(long bytes) {
        if (bytes < 1024) return bytes + " B";
        if (bytes < 1024 * 1024) return String.format("%.1f KB", bytes / 1024.0);
        return String.format("%.2f MB", bytes / (1024.0 * 1024.0));
    }
}
