package com.example.social_network_application.Client.Controller;

import com.example.social_network_application.Client.Util.AudioRecorder;
import com.example.social_network_application.Client.Util.FileUtils;
import com.example.social_network_application.Client.View.NetworkManager;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.text.Text;
import javafx.scene.text.TextFlow;
import javax.swing.JOptionPane;
import java.io.ByteArrayInputStream;
import java.util.function.Consumer;

public class MessageHandler {
    private final Consumer<String> textCallback;
    private final Consumer<String> imageCallback;
    private final Consumer<String> fileCallback;
    private final Consumer<String> voiceCallback;
    private final Consumer<String> clientListCallback;

    public MessageHandler(Consumer<String> textCallback, Consumer<String> imageCallback,
                          Consumer<String> fileCallback, Consumer<String> voiceCallback,
                          Consumer<String> clientListCallback) {
        this.textCallback = textCallback;
        this.imageCallback = imageCallback;
        this.fileCallback = fileCallback;
        this.voiceCallback = voiceCallback;
        this.clientListCallback = clientListCallback;
    }

    public void displayTextMessage(String message, boolean isSender, boolean isPublic, VBox chatList, VBox chatListAll) {
        Text text = new Text(message);
        text.setFill(isSender ? Color.WHITE : Color.BLACK);
        TextFlow textFlow = new TextFlow(text);
        textFlow.setPadding(new Insets(10));
        textFlow.setMaxWidth(300);
        textFlow.setStyle("-fx-background-color: " + (isSender ? "#0084FF" : "#E4E6EB") +
                "; -fx-background-radius: 15;");

        HBox messageBox = new HBox(textFlow);
        messageBox.setPadding(new Insets(5));
        messageBox.setAlignment(isSender ? Pos.CENTER_RIGHT : Pos.CENTER_LEFT);

        Platform.runLater(() -> (isPublic ? chatListAll : chatList).getChildren().add(messageBox));
    }

    public void displayImageMessage(String fileName, byte[] data, boolean isSender, boolean isPublic,
                                    VBox chatList, VBox chatListAll) {
        try {
            Image image = new Image(new ByteArrayInputStream(data));
            ImageView imageView = new ImageView(image);
            imageView.setFitWidth(200);
            imageView.setPreserveRatio(true);

            VBox imageContainer = new VBox(imageView);
            imageContainer.setPadding(new Insets(10));
            imageContainer.setStyle("-fx-background-color: " + (isSender ? "#0084FF" : "#E4E6EB") +
                    "; -fx-background-radius: 15;");

            HBox messageBox = new HBox(imageContainer);
            messageBox.setPadding(new Insets(5));
            messageBox.setAlignment(isSender ? Pos.CENTER_RIGHT : Pos.CENTER_LEFT);

            Platform.runLater(() -> (isPublic ? chatListAll : chatList).getChildren().add(messageBox));
        } catch (Exception e) {
            showError("Lỗi hiển thị ảnh!");
        }
    }

    public void displayFileMessage(String fileName, byte[] data, boolean isSender, boolean isPublic,
                                   VBox chatList, VBox chatListAll) {
        Label fileLabel = new Label("File: " + fileName);
        fileLabel.setTextFill(isSender ? Color.WHITE : Color.BLACK);
        fileLabel.setPadding(new Insets(10));
        fileLabel.setStyle("-fx-background-color: " + (isSender ? "#0084FF" : "#E4E6EB") +
                "; -fx-background-radius: 15; -fx-cursor: hand;");
        fileLabel.setMaxWidth(300);

        HBox messageBox = new HBox(fileLabel);
        messageBox.setPadding(new Insets(5));
        messageBox.setAlignment(isSender ? Pos.CENTER_RIGHT : Pos.CENTER_LEFT);

        fileLabel.setOnMouseClicked(event -> new FileUtils().saveFile(fileName, data));

        Platform.runLater(() -> (isPublic ? chatListAll : chatList).getChildren().add(messageBox));
    }

    public void displayVoiceMessage(String fileName, byte[] data, boolean isSender, boolean isPublic,
                                    VBox chatList, VBox chatListAll) {
        Button playButton = new Button("Phát ghi âm");
        playButton.setStyle("-fx-background-color: #4CAF50; -fx-text-fill: white; -fx-background-radius: 10;");

        playButton.setOnAction(event -> new AudioRecorder().playAudio(data, isPublic, this::showError));

        VBox voiceContainer = new VBox(playButton);
        voiceContainer.setPadding(new Insets(10));
        voiceContainer.setStyle("-fx-background-color: " + (isSender ? "#0084FF" : "#E4E6EB") +
                "; -fx-background-radius: 15;");

        HBox messageBox = new HBox(voiceContainer);
        messageBox.setPadding(new Insets(5));
        messageBox.setAlignment(isSender ? Pos.CENTER_RIGHT : Pos.CENTER_LEFT);

        Platform.runLater(() -> (isPublic ? chatListAll : chatList).getChildren().add(messageBox));
    }

    public void displayClientList(String clientList, VBox clientListVBox, ScrollPane scrollAll,
                                  ScrollPane scrollOne, Label labelName, NetworkManager networkManager,
                                  Consumer<String> selectIdCallback) {
        // Tương tự logic hiển thị danh sách client trong code gốc
    }

    public void showError(String message) {
        Platform.runLater(() -> JOptionPane.showMessageDialog(null, message));
    }
}