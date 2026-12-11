package com.example.social_network_application.Client.UI;

import com.example.social_network_application.Client.Controller.Chat_App_Controller;
import com.example.social_network_application.Client.Model.UserSession;
import com.example.social_network_application.Rmi.Client.RmiMediaClient;
import com.example.social_network_application.Rmi.Client.RmiMediaClient.UploadResult;
import com.example.social_network_application.Util.Constants;
import de.jensd.fx.glyphs.fontawesome.FontAwesomeIcon;
import de.jensd.fx.glyphs.fontawesome.FontAwesomeIcons;
import javafx.application.Platform;
import javafx.geometry.Pos;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.TextArea;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.stage.FileChooser;
import javafx.stage.Window;

import java.io.File;
import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Khung soạn bài viết mới dùng chung cho Bảng tin và Trang cá nhân theo giao diện sáng WaveTalk.
 */
public class PostComposerFactory {

    public static VBox createAddPostBox(List<VBox> postList, VBox postContainer, String username, String id, String avatarPath, Chat_App_Controller controller) {
        VBox addPostBox = new VBox(12);
        addPostBox.getStyleClass().add("surface-card");
        addPostBox.setPadding(new javafx.geometry.Insets(16));

        Label composerTitle = new Label("Tạo bài viết mới");
        composerTitle.getStyleClass().add("text-title-md");

        Label errorBanner = new Label();
        errorBanner.getStyleClass().add("field-error-text");
        errorBanner.setWrapText(true);
        errorBanner.setVisible(false);
        errorBanner.setManaged(false);

        TextArea contentArea = new TextArea();
        contentArea.getStyleClass().add("text-area-modern");
        contentArea.setPromptText("Bạn đang nghĩ gì hôm nay?");
        contentArea.setWrapText(true);
        contentArea.setPrefRowCount(3);
        contentArea.textProperty().addListener((obs, o, n) -> {
            if (errorBanner.isVisible()) {
                errorBanner.setVisible(false);
                errorBanner.setManaged(false);
            }
        });

        FontAwesomeIcon imgIcon = new FontAwesomeIcon();
        imgIcon.setGlyphName(FontAwesomeIcons.IMAGE.name());
        imgIcon.setSize("1.05em");
        imgIcon.setFill(Color.web("#475569"));
        Button chooseImageBtn = new Button("Chọn ảnh", imgIcon);
        chooseImageBtn.getStyleClass().add("btn-secondary");

        Button removeImageBtn = new Button("Bỏ ảnh");
        removeImageBtn.getStyleClass().add("btn-ghost");
        removeImageBtn.setVisible(false);
        removeImageBtn.setManaged(false);

        Label selectedImageLabel = new Label();
        selectedImageLabel.getStyleClass().add("text-secondary");
        selectedImageLabel.setVisible(false);
        selectedImageLabel.setManaged(false);

        final File[] selectedImageFile = {null};
        final AtomicBoolean posting = new AtomicBoolean(false);

        ImageView previewImageView = new ImageView();
        previewImageView.setFitWidth(320);
        previewImageView.setFitHeight(220);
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
            selectedImageLabel.setText("");
            selectedImageLabel.setVisible(false);
            selectedImageLabel.setManaged(false);
        };

        chooseImageBtn.setOnAction(e -> {
            Window owner = addPostBox.getScene() != null ? addPostBox.getScene().getWindow() : null;
            FileChooser fileChooser = new FileChooser();
            fileChooser.setTitle("Chọn ảnh cho bài viết");
            fileChooser.getExtensionFilters().add(
                    new FileChooser.ExtensionFilter("Tệp ảnh", "*.png", "*.jpg", "*.jpeg", "*.gif")
            );
            File file = fileChooser.showOpenDialog(owner);
            if (file != null) {
                if (file.length() > Constants.MAX_MEDIA_IMAGE_SIZE) {
                    DialogHelper.showAlert(Alert.AlertType.WARNING, owner, "Ảnh quá lớn",
                            "Vui lòng chọn ảnh nhỏ hơn 5MB.");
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
                        selectedImageLabel.setText(file.getName());
                        selectedImageLabel.setVisible(true);
                        selectedImageLabel.setManaged(true);
                    } else {
                        DialogHelper.showAlert(Alert.AlertType.WARNING, owner, "Lỗi ảnh",
                                "Không thể đọc tệp ảnh đã chọn.");
                    }
                } catch (Exception ex) {
                    DialogHelper.showAlert(Alert.AlertType.ERROR, owner, "Lỗi ảnh",
                            "Đã xảy ra lỗi khi đọc ảnh: " + ex.getMessage());
                }
            }
        });

        removeImageBtn.setOnAction(e -> clearImageSelection.run());

        Button postBtn = new Button("Đăng bài");
        postBtn.getStyleClass().add("btn-primary");
        postBtn.setOnAction(e -> {
            if (!posting.compareAndSet(false, true)) {
                return;
            }
            String content = contentArea.getText() != null ? contentArea.getText().trim() : "";
            if (content.isEmpty()) {
                posting.set(false);
                errorBanner.setText("Vui lòng nhập nội dung bài viết trước khi đăng.");
                errorBanner.setVisible(true);
                errorBanner.setManaged(true);
                contentArea.requestFocus();
                return;
            }

            File fileToUpload = selectedImageFile[0];
            String time = LocalDateTime.now().format(DateTimeFormatter.ofPattern("HH:mm dd/MM/yyyy"));

            postBtn.setDisable(true);
            chooseImageBtn.setDisable(true);
            removeImageBtn.setDisable(true);
            ProgressIndicator spinner = new ProgressIndicator();
            spinner.setPrefSize(15, 15);
            spinner.setMaxSize(15, 15);
            postBtn.setGraphic(spinner);
            postBtn.setText("Đang đăng...");

            Thread postThread = new Thread(() -> {
                String errorMsg = null;
                try {
                    String mediaRef = "";
                    if (fileToUpload != null) {
                        UploadResult up = new RmiMediaClient().uploadImage(
                                UserSession.getInstance().getSessionToken(), fileToUpload);
                        if (!up.ok()) {
                            errorMsg = up.message() != null && !up.message().isBlank()
                                    ? up.message()
                                    : "Không thể tải ảnh lên máy chủ.";
                        } else {
                            mediaRef = up.mediaId();
                        }
                    }

                    if (errorMsg == null) {
                        controller.sendPost(content, mediaRef, time);
                    }
                } catch (IOException ex) {
                    errorMsg = ex.getMessage() != null && !ex.getMessage().isBlank()
                            ? ex.getMessage()
                            : "Không thể gửi bài viết đến máy chủ.";
                } catch (Exception ex) {
                    errorMsg = "Đã xảy ra lỗi khi đăng bài: " + ex.getMessage();
                }

                String finalError = errorMsg;
                Platform.runLater(() -> {
                    try {
                        if (finalError == null) {
                            contentArea.clear();
                            clearImageSelection.run();
                            errorBanner.setVisible(false);
                            errorBanner.setManaged(false);
                        } else {
                            errorBanner.setText(finalError);
                            errorBanner.setVisible(true);
                            errorBanner.setManaged(true);
                        }
                    } finally {
                        postBtn.setDisable(false);
                        postBtn.setGraphic(null);
                        postBtn.setText("Đăng bài");
                        chooseImageBtn.setDisable(false);
                        removeImageBtn.setDisable(false);
                        posting.set(false);
                    }
                });
            }, "wavetalk-post-submit");
            postThread.setDaemon(true);
            postThread.start();
        });

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        HBox toolbar = new HBox(10, chooseImageBtn, removeImageBtn, selectedImageLabel, spacer, postBtn);
        toolbar.setAlignment(Pos.CENTER_LEFT);

        addPostBox.getChildren().addAll(composerTitle, errorBanner, contentArea, previewImageView, toolbar);
        return addPostBox;
    }
}
