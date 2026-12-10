package com.example.social_network_application.Client.UI;

import com.example.social_network_application.Client.Controller.Chat_App_Controller;
import com.example.social_network_application.Client.Model.UserSession;
import com.example.social_network_application.Rmi.Client.RmiMediaClient;
import com.example.social_network_application.Rmi.Client.RmiMediaClient.UploadResult;
import com.example.social_network_application.Util.Constants;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;

import java.io.File;
import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

public class PostComposerFactory {

    public static VBox createAddPostBox(List<VBox> postList, VBox postContainer, String username, String id, String avatarPath, Chat_App_Controller controller) {
        VBox addPostBox = new VBox(10);
        addPostBox.getStyleClass().add("Vbox");
        addPostBox.setPadding(new Insets(12));
        addPostBox.setStyle("-fx-background-color: #1F1F1F; -fx-border-color: #3C3C3C; -fx-border-radius: 8; -fx-spacing: 10;");

        TextArea contentArea = new TextArea();
        contentArea.setPromptText("Bạn đang nghĩ gì?");
        contentArea.setWrapText(true);
        contentArea.setPrefRowCount(3);

        Button chooseImageBtn = new Button("Chọn ảnh");
        Button removeImageBtn = new Button("Bỏ ảnh");
        removeImageBtn.setVisible(false);
        removeImageBtn.setManaged(false);
        Label selectedImageLabel = new Label("Chưa chọn ảnh");
        final File[] selectedImageFile = {null};

        ImageView previewImageView = new ImageView();
        previewImageView.setFitWidth(280);
        previewImageView.setFitHeight(200);
        previewImageView.setPreserveRatio(true);
        previewImageView.setSmooth(true);
        previewImageView.setVisible(false);
        previewImageView.setManaged(false);

        Runnable clearImageSelection = () -> {
            selectedImageFile[0] = null;
            previewImageView.setImage(null);
            previewImageView.setVisible(false);
            previewImageView.setManaged(false);
            removeImageBtn.setVisible(false);
            removeImageBtn.setManaged(false);
            selectedImageLabel.setText("Chưa chọn ảnh");
        };

        chooseImageBtn.setOnAction(e -> {
            FileChooser fileChooser = new FileChooser();
            fileChooser.setTitle("Chọn ảnh bài viết");
            fileChooser.getExtensionFilters().add(
                    new FileChooser.ExtensionFilter("Image Files", "*.png", "*.jpg", "*.jpeg", "*.gif")
            );
            File file = fileChooser.showOpenDialog(null);
            if (file != null) {
                if (file.length() > Constants.MAX_MEDIA_IMAGE_SIZE) {
                    Alert alert = new Alert(Alert.AlertType.WARNING, "Ảnh quá lớn! Vui lòng chọn ảnh nhỏ hơn 5MB.");
                    alert.showAndWait();
                    return;
                }
                try {
                    Image img = new Image(file.toURI().toString());
                    if (!img.isError()) {
                        selectedImageFile[0] = file;
                        previewImageView.setImage(img);
                        previewImageView.setVisible(true);
                        previewImageView.setManaged(true);
                        removeImageBtn.setVisible(true);
                        removeImageBtn.setManaged(true);
                        selectedImageLabel.setText("Đã chọn: " + file.getName());
                    } else {
                        Alert alert = new Alert(Alert.AlertType.WARNING, "Không thể đọc tệp ảnh đã chọn.");
                        alert.showAndWait();
                    }
                } catch (Exception ex) {
                    ex.printStackTrace();
                }
            }
        });

        removeImageBtn.setOnAction(e -> clearImageSelection.run());

        Button postBtn = new Button("Đăng bài");
        postBtn.setOnAction(e -> {
            String content = contentArea.getText().trim();
            if (content.isEmpty()) {
                Alert alert = new Alert(Alert.AlertType.WARNING, "Vui lòng nhập nội dung bài viết.");
                alert.showAndWait();
                return;
            }

            File fileToUpload = selectedImageFile[0];
            String time = LocalDateTime.now().format(DateTimeFormatter.ofPattern("HH:mm dd/MM/yyyy"));
            postBtn.setDisable(true);

            Thread postThread = new Thread(() -> {
                String mediaRef = "";
                if (fileToUpload != null) {
                    UploadResult up = new RmiMediaClient().uploadImage(
                            UserSession.getInstance().getSessionToken(), fileToUpload);
                    if (!up.ok()) {
                        Platform.runLater(() -> {
                            postBtn.setDisable(false);
                            Alert alert = new Alert(Alert.AlertType.ERROR, up.message());
                            alert.showAndWait();
                        });
                        return;
                    }
                    mediaRef = up.mediaId();
                }

                try {
                    controller.sendPost(content, mediaRef, time);
                    Platform.runLater(() -> {
                        postBtn.setDisable(false);
                        contentArea.clear();
                        clearImageSelection.run();
                    });
                } catch (IOException ex) {
                    ex.printStackTrace();
                    Platform.runLater(() -> {
                        postBtn.setDisable(false);
                        Alert alert = new Alert(Alert.AlertType.ERROR, "Không thể gửi bài đăng đến server.");
                        alert.showAndWait();
                    });
                }
            });
            postThread.setDaemon(true);
            postThread.start();
        });

        HBox imageAndButtonBox = new HBox(10, chooseImageBtn, removeImageBtn, selectedImageLabel, postBtn);
        imageAndButtonBox.getStyleClass().add("HBox");
        imageAndButtonBox.setAlignment(Pos.CENTER_LEFT);

        addPostBox.getChildren().addAll(contentArea, previewImageView, imageAndButtonBox);
        return addPostBox;
    }
}
