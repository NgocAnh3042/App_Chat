package com.example.social_network_application.Client.UI;

import com.example.social_network_application.Client.Service.VoiceRecorderService;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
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

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;

public class ChatMessageRenderer {

    private final VBox chatList;
    private final VBox chatListAll;
    private final VoiceRecorderService voiceRecorderService;

    public ChatMessageRenderer(VBox chatList, VBox chatListAll, VoiceRecorderService voiceRecorderService) {
        this.chatList = chatList;
        this.chatListAll = chatListAll;
        this.voiceRecorderService = voiceRecorderService;
    }

    public void displayEmptyChatPlaceholder() {
        Label emptyLabel = new Label("Không có tin nhắn.");
        emptyLabel.setStyle("-fx-text-fill: #999999;");
        HBox box = new HBox(emptyLabel);
        box.setPadding(new Insets(10));
        box.setAlignment(Pos.CENTER);
        box.setUserData("EMPTY_PLACEHOLDER");
        chatList.getChildren().add(box);
    }

    public void clearEmptyChatPlaceholder() {
        chatList.getChildren().removeIf(node -> "EMPTY_PLACEHOLDER".equals(node.getUserData()));
    }

    public void displayText(String messageText, boolean isSender, boolean isPublic) {
        Text text = new Text(messageText);
        text.setFill(isSender ? Color.WHITE : Color.BLACK);
        TextFlow textFlow = new TextFlow(text);
        textFlow.setPadding(new Insets(10));
        textFlow.setMaxWidth(300);
        textFlow.setStyle("-fx-background-color: " + (isSender ? "#0084FF" : "#E4E6EB") +
                "; -fx-background-radius: 15;");
        HBox messageBox = new HBox(textFlow);
        messageBox.setPadding(new Insets(5));
        messageBox.setAlignment(isSender ? Pos.CENTER_RIGHT : Pos.CENTER_LEFT);
        if (isPublic) {
            chatListAll.getChildren().add(messageBox);
        } else {
            chatList.getChildren().add(messageBox);
        }
    }

    public void displayImage(String imageName, byte[] imageData, boolean isSender, boolean isPublic) {
        try {
            Image image = new Image(new ByteArrayInputStream(imageData));
            if (image.isError()) {
                displayText("Không thể đọc ảnh: " + imageName, false, isPublic);
                return;
            }
            ImageView imageView = new ImageView(image);
            imageView.setFitWidth(200);
            imageView.setPreserveRatio(true);
            imageView.setOnMouseClicked(event -> saveImage(imageName, imageData));
            VBox imageContainer = new VBox(imageView);
            imageContainer.setPadding(new Insets(10));
            imageContainer.setStyle("-fx-background-color: " + (isSender ? "#0084FF" : "#E4E6EB") +
                    "; -fx-background-radius: 15; -fx-cursor: hand;");
            HBox messageBox = new HBox(imageContainer);
            messageBox.setPadding(new Insets(5));
            messageBox.setAlignment(isSender ? Pos.CENTER_RIGHT : Pos.CENTER_LEFT);
            if (isPublic) {
                chatListAll.getChildren().add(messageBox);
            } else {
                chatList.getChildren().add(messageBox);
            }
        } catch (Exception e) {
            displayText("Lỗi hiển thị ảnh!", false, isPublic);
            e.printStackTrace();
        }
    }

    public void displayFileMessage(String fileName, byte[] fileData, boolean isSender, boolean isPublic) {
        Label fileLabel = new Label("File: " + fileName + " (" + formatFileSize(fileData.length) + ")");
        fileLabel.setTextFill(isSender ? Color.WHITE : Color.BLACK);
        fileLabel.setPadding(new Insets(10));
        fileLabel.setStyle("-fx-background-color: " + (isSender ? "#0084FF" : "#E4E6EB") +
                "; -fx-background-radius: 15; -fx-cursor: hand;");
        fileLabel.setMaxWidth(300);
        fileLabel.setWrapText(true);
        HBox messageBox = new HBox(fileLabel);
        messageBox.setPadding(new Insets(5));
        messageBox.setAlignment(isSender ? Pos.CENTER_RIGHT : Pos.CENTER_LEFT);
        fileLabel.setOnMouseClicked(event -> saveFile(fileName, fileData));
        if (isPublic) {
            chatListAll.getChildren().add(messageBox);
        } else {
            chatList.getChildren().add(messageBox);
        }
    }

    public void displayVoice(String voiceName, byte[] voiceData, boolean isSender, boolean isPublic) {
        try {
            Button playButton = new Button("Phát ghi âm");
            playButton.setStyle("-fx-background-color: #4CAF50; -fx-text-fill: white; -fx-background-radius: 10;");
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
                            displayText("Lỗi phát ghi âm: " + e.getMessage(), false, isPublic);
                        })
                );
            });
            VBox voiceContainer = new VBox(playButton);
            voiceContainer.setPadding(new Insets(10));
            voiceContainer.setStyle("-fx-background-color: " + (isSender ? "#0084FF" : "#E4E6EB") +
                    "; -fx-background-radius: 15;");
            HBox messageBox = new HBox(voiceContainer);
            messageBox.setPadding(new Insets(5));
            messageBox.setAlignment(isSender ? Pos.CENTER_RIGHT : Pos.CENTER_LEFT);
            if (isPublic) {
                chatListAll.getChildren().add(messageBox);
            } else {
                chatList.getChildren().add(messageBox);
            }
        } catch (Exception e) {
            displayText("Lỗi hiển thị ghi âm: " + e.getMessage(), false, isPublic);
            e.printStackTrace();
        }
    }

    public static void showFxAlert(Alert.AlertType type, String message) {
        Alert alert = new Alert(type, message);
        alert.setHeaderText(null);
        alert.showAndWait();
    }

    private void saveImage(String fileName, byte[] fileData) {
        try {
            FileChooser fileChooser = new FileChooser();
            fileChooser.setInitialFileName(fileName);
            fileChooser.setTitle("Lưu ảnh");
            fileChooser.getExtensionFilters().addAll(
                    new FileChooser.ExtensionFilter("Image Files", "*.png", "*.jpg", "*.jpeg", "*.gif")
            );
            File file = fileChooser.showSaveDialog(null);
            if (file != null) {
                try (FileOutputStream fos = new FileOutputStream(file)) {
                    fos.write(fileData);
                }
                showFxAlert(Alert.AlertType.INFORMATION, "Đã lưu ảnh thành công!");
            }
        } catch (IOException e) {
            showFxAlert(Alert.AlertType.ERROR, "Lỗi lưu ảnh thất bại!");
            e.printStackTrace();
        }
    }

    private void saveFile(String fileName, byte[] fileData) {
        try {
            FileChooser fileChooser = new FileChooser();
            fileChooser.setInitialFileName(fileName);
            fileChooser.setTitle("Lưu file");
            File file = fileChooser.showSaveDialog(null);
            if (file != null) {
                try (FileOutputStream fos = new FileOutputStream(file)) {
                    fos.write(fileData);
                }
                showFxAlert(Alert.AlertType.INFORMATION, "Đã lưu file về máy thành công");
            }
        } catch (IOException e) {
            showFxAlert(Alert.AlertType.ERROR, "Lỗi lưu file thất bại");
            e.printStackTrace();
        }
    }

    private String formatFileSize(long bytes) {
        if (bytes < 1024) return bytes + " B";
        if (bytes < 1024 * 1024) return String.format("%.1f KB", bytes / 1024.0);
        return String.format("%.2f MB", bytes / (1024.0 * 1024.0));
    }
}
