package com.example.social_network_application.Client.UI;

import com.example.social_network_application.Client.Model.UserSession;
import com.example.social_network_application.Client.Service.ImageCache;
import com.example.social_network_application.Util.Constants;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.geometry.Side;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.MenuItem;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;

import java.io.File;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

public class PostCardFactory {

    public record CommentItem(String id, String userId, String username, String avatarUrl, String content, String createdAt) {}

    public interface PostActions {
        void onSendComment(String postId, String content);
        void onEditPost(String postId, String newContent, String newImageUrl);
        void onDeletePost(String postId);
    }

    public static class PostViewHandle {
        private final VBox postBox;
        private final Label contentLabel;
        private final VBox imageHolder;
        private final double imageFitWidth;
        private final VBox commentListBox;
        private final Button toggleCommentsBtn;
        private String currentContent;
        private String currentImageUrl;
        private int commentCount = 0;
        private boolean expanded = false;

        private PostViewHandle(
                VBox postBox,
                Label contentLabel,
                VBox imageHolder,
                double imageFitWidth,
                String initialContent,
                String initialImageUrl,
                VBox commentListBox,
                Button toggleCommentsBtn) {
            this.postBox = postBox;
            this.contentLabel = contentLabel;
            this.imageHolder = imageHolder;
            this.imageFitWidth = imageFitWidth;
            this.currentContent = initialContent != null ? initialContent : "";
            this.currentImageUrl = initialImageUrl != null ? initialImageUrl : "";
            this.commentListBox = commentListBox;
            this.toggleCommentsBtn = toggleCommentsBtn;
            updateToggleButtonText();
        }

        public VBox getPostBox() {
            return postBox;
        }

        public String getCurrentContent() {
            return currentContent;
        }

        public String getCurrentImageUrl() {
            return currentImageUrl;
        }

        public void updateContentAndImage(String newContent, String newImageUrl) {
            this.currentContent = newContent != null ? newContent : "";
            this.currentImageUrl = newImageUrl != null ? newImageUrl : "";
            contentLabel.setText(this.currentContent);
            renderImageInHolder(imageHolder, this.currentImageUrl, imageFitWidth);
        }

        public void setExpanded(boolean expand) {
            this.expanded = expand;
            commentListBox.setVisible(expand);
            commentListBox.setManaged(expand);
            refreshEmptyState();
            updateToggleButtonText();
        }

        public void toggleExpanded() {
            setExpanded(!expanded);
        }

        public void addComment(CommentItem item, boolean autoExpand) {
            commentListBox.getChildren().removeIf(n -> "EMPTY_CMT".equals(n.getUserData()));

            HBox commentBox = new HBox(10);
            commentBox.setAlignment(Pos.TOP_LEFT);
            commentBox.setStyle("-fx-background-color: transparent;");

            Node commenterAvatar = AvatarFactory.createCircleAvatar(item.username(), item.avatarUrl(), 28);

            VBox commentContent = new VBox(3);
            commentContent.setStyle("-fx-background-color: #2A2A2A; -fx-padding: 8 12 8 12; -fx-spacing: 3; -fx-background-radius: 10;");
            HBox.setHgrow(commentContent, Priority.ALWAYS);

            HBox metaRow = new HBox(8);
            metaRow.setAlignment(Pos.CENTER_LEFT);
            metaRow.setStyle("-fx-background-color: transparent;");
            Label commenterName = new Label(item.username() != null && !item.username().isEmpty() ? item.username() : "Người dùng");
            commenterName.setStyle("-fx-font-weight: bold; -fx-text-fill: #FFFFFF; -fx-font-size: 13px;");
            Label commentTime = new Label(item.createdAt() != null ? item.createdAt() : "");
            commentTime.setStyle("-fx-font-size: 10px; -fx-text-fill: #AAAAAA;");
            metaRow.getChildren().addAll(commenterName, commentTime);

            Label commentTextLabel = new Label(item.content());
            commentTextLabel.setWrapText(true);
            commentTextLabel.setStyle("-fx-text-fill: #F0F0F0; -fx-font-size: 13px;");

            commentContent.getChildren().addAll(metaRow, commentTextLabel);
            commentBox.getChildren().addAll(commenterAvatar, commentContent);

            commentListBox.getChildren().add(commentBox);
            commentCount++;
            if (autoExpand) {
                setExpanded(true);
            } else {
                updateToggleButtonText();
            }
        }

        private void refreshEmptyState() {
            if (commentCount == 0 && expanded) {
                boolean hasEmpty = commentListBox.getChildren().stream().anyMatch(n -> "EMPTY_CMT".equals(n.getUserData()));
                if (!hasEmpty) {
                    Label empty = new Label("Chưa có bình luận nào.");
                    empty.setUserData("EMPTY_CMT");
                    empty.setStyle("-fx-text-fill: #888888; -fx-font-size: 12px;");
                    commentListBox.getChildren().add(empty);
                }
            } else {
                commentListBox.getChildren().removeIf(n -> "EMPTY_CMT".equals(n.getUserData()));
            }
        }

        private void updateToggleButtonText() {
            toggleCommentsBtn.setText((expanded ? "Thu gọn bình luận (" : "Xem bình luận (") + commentCount + ")");
        }
    }

    private static void renderImageInHolder(VBox imageHolder, String imageUrl, double fitWidth) {
        imageHolder.getChildren().clear();
        String key = imageUrl != null ? imageUrl.trim() : "";
        imageHolder.setUserData(key);
        if (key.isEmpty()) {
            imageHolder.setVisible(false);
            imageHolder.setManaged(false);
            return;
        }

        Image ready = ImageCache.getIfReady(key);
        if (ready != null) {
            showImageInHolder(imageHolder, ready, fitWidth);
            return;
        }

        imageHolder.setVisible(false);
        imageHolder.setManaged(false);
        if (ImageCache.isServerMediaId(key)) {
            ImageCache.loadImageAsync(
                    key,
                    loaded -> {
                        if (key.equals(imageHolder.getUserData())) {
                            showImageInHolder(imageHolder, loaded, fitWidth);
                        }
                    },
                    () -> {
                        if (key.equals(imageHolder.getUserData())) {
                            showImageErrorPlaceholder(imageHolder);
                        }
                    }
            );
        } else {
            showImageErrorPlaceholder(imageHolder);
        }
    }

    private static void showImageErrorPlaceholder(VBox imageHolder) {
        Label placeholder = new Label("Không thể tải ảnh");
        placeholder.setStyle("-fx-text-fill: #999999; -fx-font-size: 12px; -fx-background-color: #2A2A2A; "
                + "-fx-border-color: #444444; -fx-border-radius: 6; -fx-background-radius: 6; -fx-padding: 10 14 10 14;");
        imageHolder.getChildren().setAll(placeholder);
        imageHolder.setVisible(true);
        imageHolder.setManaged(true);
    }

    private static void showImageInHolder(VBox imageHolder, Image postImage, double fitWidth) {
        ImageView postImageView = new ImageView(postImage);
        postImageView.setFitWidth(fitWidth);
        postImageView.setPreserveRatio(true);
        postImageView.setSmooth(true);
        imageHolder.getChildren().setAll(postImageView);
        imageHolder.setVisible(true);
        imageHolder.setManaged(true);
    }

    public static VBox createPostBox(String username, String avatarUrl, String contentText, String timeText, String postImageUrl) {
        return createPostView(null, "", "", username, avatarUrl, contentText, timeText, postImageUrl, 320.0, Collections.emptyList(), null).getPostBox();
    }

    public static PostViewHandle createPostView(
            String postId,
            String authorId,
            String currentUserId,
            String username,
            String avatarUrl,
            String contentText,
            String timeText,
            String postImageUrl,
            double imageFitWidth,
            List<CommentItem> initialComments,
            PostActions actions) {

        VBox postBox = new VBox(10);
        postBox.setPadding(new Insets(14));
        postBox.setStyle("-fx-border-color: #333333; -fx-border-radius: 10; -fx-background-radius: 10; -fx-background-color: #1F1F1F; -fx-spacing: 10;");

        // --- User Info ---
        HBox userInfoBox = new HBox(10);
        userInfoBox.getStyleClass().add("HBox");
        userInfoBox.setPadding(new Insets(8));
        userInfoBox.setAlignment(Pos.CENTER_LEFT);
        Node avatar = AvatarFactory.createCircleAvatar(username, avatarUrl, 40);

        Label nameLabel = new Label(username);
        nameLabel.setStyle("-fx-font-weight: bold; -fx-font-size: 14; -fx-text-fill: #FFFFFF;");
        Label timeLabel = new Label(timeText);
        timeLabel.setStyle("-fx-text-fill: #999999; -fx-font-size: 11;");

        VBox nameTimeBox = new VBox(2);
        nameTimeBox.setStyle("-fx-background-color: transparent; -fx-padding: 0; -fx-spacing: 2;");
        nameTimeBox.getChildren().addAll(nameLabel, timeLabel);

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        userInfoBox.getChildren().addAll(avatar, nameTimeBox, spacer);

        // --- Nội dung & ảnh bài post ---
        Label contentLabel = new Label(contentText);
        contentLabel.setWrapText(true);
        contentLabel.setStyle("-fx-text-fill: #FFFFFF; -fx-font-size: 14px;");

        VBox imageHolder = new VBox();
        imageHolder.setStyle("-fx-background-color: transparent; -fx-padding: 4 0 4 0; -fx-spacing: 0;");
        renderImageInHolder(imageHolder, postImageUrl, imageFitWidth);

        // --- Các nút tương tác ---
        HBox actionBox = new HBox(10);
        actionBox.setAlignment(Pos.CENTER_LEFT);
        Button commentBtn = new Button("Viết bình luận");
        commentBtn.setId("btn-khac");
        Button toggleCommentsBtn = new Button("Xem bình luận (0)");
        toggleCommentsBtn.setId("btn-khac");
        actionBox.getChildren().addAll(commentBtn, toggleCommentsBtn);

        // --- Phần nhập và gửi bình luận ---
        TextField commentField = new TextField();
        commentField.setId("txt");
        commentField.setPromptText("Viết bình luận...");
        HBox.setHgrow(commentField, Priority.ALWAYS);

        Button sendCommentBtn = new Button("Gửi");
        sendCommentBtn.setId("btn-hh");

        HBox commentInputBox = new HBox(8, commentField, sendCommentBtn);
        commentInputBox.setAlignment(Pos.CENTER_LEFT);
        commentInputBox.setVisible(false);
        commentInputBox.setManaged(false);

        // --- Danh sách comment (mặc định thu gọn) ---
        VBox commentListBox = new VBox(8);
        commentListBox.setStyle("-fx-background-color: #181818; -fx-padding: 8; -fx-spacing: 8; -fx-background-radius: 8;");
        commentListBox.setVisible(false);
        commentListBox.setManaged(false);

        PostViewHandle handle = new PostViewHandle(
                postBox, contentLabel, imageHolder, imageFitWidth, contentText, postImageUrl, commentListBox, toggleCommentsBtn
        );

        // --- Nút 3 chấm sửa/xóa cho chủ bài viết ---
        if (postId != null && !postId.isEmpty() && authorId != null && !authorId.isEmpty() && authorId.equals(currentUserId)) {
            Button moreBtn = new Button("⋮");
            String normalMoreStyle = "-fx-background-color: transparent; -fx-text-fill: #CCCCCC; -fx-font-size: 18px; -fx-font-weight: bold; -fx-padding: 2 10 2 10; -fx-border-color: transparent; -fx-cursor: hand; -fx-background-radius: 6;";
            String hoverMoreStyle = "-fx-background-color: #333333; -fx-text-fill: #FFFFFF; -fx-font-size: 18px; -fx-font-weight: bold; -fx-padding: 2 10 2 10; -fx-border-color: transparent; -fx-cursor: hand; -fx-background-radius: 6;";
            moreBtn.setStyle(normalMoreStyle);
            moreBtn.setOnMouseEntered(e -> moreBtn.setStyle(hoverMoreStyle));
            moreBtn.setOnMouseExited(e -> moreBtn.setStyle(normalMoreStyle));

            ContextMenu menu = new ContextMenu();
            MenuItem editItem = new MenuItem("Chỉnh sửa bài viết");
            MenuItem deleteItem = new MenuItem("Xóa bài viết");

            editItem.setOnAction(e -> showEditPostDialog(postId, handle, actions));
            deleteItem.setOnAction(e -> {
                Alert confirm = new Alert(Alert.AlertType.CONFIRMATION, "Bạn có chắc chắn muốn xóa bài viết này?");
                confirm.setTitle("Xác nhận xóa");
                confirm.setHeaderText(null);
                Optional<ButtonType> result = confirm.showAndWait();
                if (result.isPresent() && result.get() == ButtonType.OK && actions != null) {
                    actions.onDeletePost(postId);
                }
            });

            menu.getItems().addAll(editItem, deleteItem);
            moreBtn.setOnAction(e -> menu.show(moreBtn, Side.BOTTOM, -100, 4));
            userInfoBox.getChildren().add(moreBtn);
        }

        if (initialComments != null) {
            for (CommentItem c : initialComments) {
                handle.addComment(c, false);
            }
        }

        // Mở/đóng ô nhập bình luận
        commentBtn.setOnAction(e -> {
            boolean show = !commentInputBox.isVisible();
            commentInputBox.setVisible(show);
            commentInputBox.setManaged(show);
            if (show) {
                commentField.requestFocus();
            }
        });

        // Mở/thu gọn danh sách bình luận
        toggleCommentsBtn.setOnAction(e -> handle.toggleExpanded());

        Runnable submitComment = () -> {
            String commentText = commentField.getText() != null ? commentField.getText().trim() : "";
            if (commentText.isEmpty()) return;

            if (actions != null && postId != null && !postId.isEmpty()) {
                actions.onSendComment(postId, commentText);
                commentField.clear();
            } else {
                UserSession session = UserSession.getInstance();
                String currentUserName = session.getName() != null && !session.getName().isEmpty() ? session.getName() : username;
                String currentAvatarUrl = session.getUrlAvatar() != null && !session.getUrlAvatar().isEmpty() ? session.getUrlAvatar() : avatarUrl;
                String currentTime = LocalDateTime.now().format(DateTimeFormatter.ofPattern("HH:mm dd/MM/yyyy"));
                handle.addComment(new CommentItem("", session.getUserId(), currentUserName, currentAvatarUrl, commentText, currentTime), true);
                commentField.clear();
            }
        };

        sendCommentBtn.setOnAction(e -> submitComment.run());
        commentField.setOnAction(e -> submitComment.run());

        // --- Thêm vào postBox ---
        postBox.getChildren().addAll(userInfoBox, contentLabel, imageHolder, actionBox, commentInputBox, commentListBox);

        return handle;
    }

    private static void showEditPostDialog(String postId, PostViewHandle handle, PostActions actions) {
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("Chỉnh sửa bài viết");
        dialog.setHeaderText(null);

        ButtonType saveBtnType = new ButtonType("Lưu", ButtonBar.ButtonData.OK_DONE);
        ButtonType cancelBtnType = new ButtonType("Hủy", ButtonBar.ButtonData.CANCEL_CLOSE);
        dialog.getDialogPane().getButtonTypes().addAll(saveBtnType, cancelBtnType);

        VBox box = new VBox(10);
        box.setPadding(new Insets(10));
        box.setPrefWidth(460);

        Label titleLbl = new Label("Nội dung / Tiêu đề bài viết:");
        TextArea editContentArea = new TextArea(handle.getCurrentContent());
        editContentArea.setWrapText(true);
        editContentArea.setPrefRowCount(4);

        final String[] editedImagePath = {handle.getCurrentImageUrl()};
        ImageView previewView = new ImageView();
        previewView.setFitWidth(320);
        previewView.setFitHeight(220);
        previewView.setPreserveRatio(true);
        previewView.setSmooth(true);

        Label imageStatusLabel = new Label();
        Button changeImgBtn = new Button("Đổi ảnh");
        Button removeImgBtn = new Button("Xóa ảnh");

        Runnable refreshPreview = () -> {
            String path = editedImagePath[0];
            String trimmed = path != null ? path.trim() : "";
            previewView.setUserData(trimmed);
            if (!trimmed.isEmpty()) {
                Image ready = ImageCache.getIfReady(trimmed);
                if (ready != null) {
                    previewView.setImage(ready);
                    previewView.setVisible(true);
                    previewView.setManaged(true);
                    removeImgBtn.setVisible(true);
                    removeImgBtn.setManaged(true);
                    String labelName = ImageCache.isServerMediaId(trimmed) ? trimmed : new File(trimmed).getName();
                    imageStatusLabel.setText("Ảnh hiện tại: " + labelName);
                    return;
                }
                if (ImageCache.isServerMediaId(trimmed)) {
                    previewView.setImage(null);
                    previewView.setVisible(false);
                    previewView.setManaged(false);
                    removeImgBtn.setVisible(true);
                    removeImgBtn.setManaged(true);
                    imageStatusLabel.setText("Đang tải xem trước ảnh...");
                    ImageCache.loadImageAsync(
                            trimmed,
                            loaded -> {
                                if (trimmed.equals(previewView.getUserData())) {
                                    previewView.setImage(loaded);
                                    previewView.setVisible(true);
                                    previewView.setManaged(true);
                                    imageStatusLabel.setText("Ảnh hiện tại: " + trimmed);
                                }
                            },
                            () -> {
                                if (trimmed.equals(previewView.getUserData())) {
                                    imageStatusLabel.setText("Không thể tải ảnh: " + trimmed);
                                }
                            }
                    );
                    return;
                }
            }
            previewView.setImage(null);
            previewView.setVisible(false);
            previewView.setManaged(false);
            removeImgBtn.setVisible(false);
            removeImgBtn.setManaged(false);
            imageStatusLabel.setText("Không có ảnh");
        };
        refreshPreview.run();

        changeImgBtn.setOnAction(ev -> {
            FileChooser fc = new FileChooser();
            fc.setTitle("Chọn ảnh mới cho bài viết");
            fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("Image Files", "*.png", "*.jpg", "*.jpeg", "*.gif"));
            File f = fc.showOpenDialog(dialog.getDialogPane().getScene().getWindow());
            if (f != null) {
                if (f.length() > Constants.MAX_MEDIA_IMAGE_SIZE) {
                    Alert warn = new Alert(Alert.AlertType.WARNING, "Ảnh quá lớn! Vui lòng chọn ảnh nhỏ hơn 5MB.");
                    warn.setHeaderText(null);
                    warn.showAndWait();
                    return;
                }
                editedImagePath[0] = f.getAbsolutePath();
                refreshPreview.run();
            }
        });

        removeImgBtn.setOnAction(ev -> {
            editedImagePath[0] = "";
            refreshPreview.run();
        });

        HBox imgButtons = new HBox(10, changeImgBtn, removeImgBtn, imageStatusLabel);
        imgButtons.setAlignment(Pos.CENTER_LEFT);

        box.getChildren().addAll(titleLbl, editContentArea, imgButtons, previewView);
        dialog.getDialogPane().setContent(box);

        Node saveBtnNode = dialog.getDialogPane().lookupButton(saveBtnType);
        saveBtnNode.setDisable(editContentArea.getText().trim().isEmpty());
        editContentArea.textProperty().addListener((obs, o, n) -> saveBtnNode.setDisable(n == null || n.trim().isEmpty()));

        Optional<ButtonType> res = dialog.showAndWait();
        if (res.isPresent() && res.get() == saveBtnType && actions != null) {
            String newContent = editContentArea.getText().trim();
            if (!newContent.isEmpty()) {
                actions.onEditPost(postId, newContent, editedImagePath[0] != null ? editedImagePath[0] : "");
            }
        }
    }
}
