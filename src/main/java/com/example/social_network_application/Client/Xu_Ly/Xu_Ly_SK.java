package com.example.social_network_application.Client.Xu_Ly;

import com.example.social_network_application.Client.Controller.Chat_App_Controller;
import com.example.social_network_application.Client.Model.UserSession;
import com.example.social_network_application.Server.View.NetworkView;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.geometry.Side;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.stage.FileChooser;

import java.io.DataOutputStream;
import java.io.File;
import java.io.IOException;
import java.net.Socket;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

public class Xu_Ly_SK {

    private DataOutputStream out;
    NetworkView networkView;

    public Xu_Ly_SK(Socket socket) throws IOException {
        this.out = new DataOutputStream(socket.getOutputStream());
    }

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

            Node commenterAvatar = createCircleAvatar(item.username(), item.avatarUrl(), 28);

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
        if (imageUrl != null && !imageUrl.trim().isEmpty()) {
            try {
                File imgFile = new File(imageUrl);
                if (imgFile.exists() && imgFile.isFile()) {
                    Image postImage = new Image(imgFile.toURI().toString());
                    if (!postImage.isError()) {
                        ImageView postImageView = new ImageView(postImage);
                        postImageView.setFitWidth(fitWidth);
                        postImageView.setPreserveRatio(true);
                        postImageView.setSmooth(true);
                        imageHolder.getChildren().add(postImageView);
                        imageHolder.setVisible(true);
                        imageHolder.setManaged(true);
                        return;
                    }
                }
            } catch (Exception e) {
                System.out.println("Không thể load ảnh bài viết từ: " + imageUrl);
            }
        }
        imageHolder.setVisible(false);
        imageHolder.setManaged(false);
    }

    private static Node createCircleAvatar(String username, String avatarUrl, double size) {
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
        Node avatar = createCircleAvatar(username, avatarUrl, 40);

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
            if (path != null && !path.trim().isEmpty()) {
                File f = new File(path);
                if (f.exists() && f.isFile()) {
                    Image img = new Image(f.toURI().toString());
                    if (!img.isError()) {
                        previewView.setImage(img);
                        previewView.setVisible(true);
                        previewView.setManaged(true);
                        removeImgBtn.setVisible(true);
                        removeImgBtn.setManaged(true);
                        imageStatusLabel.setText("Ảnh hiện tại: " + f.getName());
                        return;
                    }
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

    public static VBox createProfilePage(String username, String avatarPath, String email, List<VBox> posts) {
        return createProfilePage(username, avatarPath, email, posts, null);
    }

    public static VBox createProfilePage(String username, String avatarPath, String email, List<VBox> posts, Runnable onLogout) {
        VBox profilePage = new VBox(20);
        profilePage.getStyleClass().add("Vbox");
        profilePage.setPadding(new Insets(20));
        profilePage.setStyle("-fx-background-color: #1F1F1F;");

        // --- Phần ảnh đại diện và tên ---
        HBox header = new HBox(15);
        header.getStyleClass().add("HBox");
        ImageView avatar = new ImageView();
        if (avatarPath != null && !avatarPath.trim().isEmpty()) {
            try {
                avatar.setImage(new Image(new File(avatarPath).toURI().toString()));
            } catch (Exception e) {
                System.out.println("Không thể load avatar.");
            }
        }
        avatar.setFitWidth(100);
        avatar.setFitHeight(100);

        VBox nameEmailBox = new VBox(5);
        nameEmailBox.getStyleClass().add("Vbox");
        Label nameLabel = new Label(username);
        nameLabel.setStyle("-fx-font-size: 20; -fx-font-weight: bold;");
        Label emailLabel = new Label(email != null ? email : "");
        emailLabel.setStyle("-fx-text-fill: gray;");

        nameEmailBox.getChildren().addAll(nameLabel, emailLabel);
        header.getChildren().addAll(avatar, nameEmailBox);

        // --- Nút chỉnh sửa và đăng xuất ---
        HBox buttonBox = new HBox(10);
        Button editProfileBtn = new Button("Chỉnh sửa thông tin");
        Button logoutBtn = new Button("Đăng xuất");
        logoutBtn.setOnAction(e -> {
            if (onLogout != null) {
                onLogout.run();
            }
        });

        buttonBox.getChildren().addAll(editProfileBtn, logoutBtn);

        // --- Danh sách bài viết ---
        VBox postsContainer = new VBox(15);
        postsContainer.getStyleClass().add("Vbox");
        Label postHeader = new Label("Bài viết của bạn");
        postHeader.setStyle("-fx-font-size: 16; -fx-font-weight: bold;");
        postsContainer.getChildren().add(postHeader);

        if (posts != null && !posts.isEmpty()) {
            postsContainer.getChildren().addAll(posts);
        } else {
            postsContainer.getChildren().add(new Label("Chưa có bài viết nào."));
        }

        // --- Thêm tất cả vào trang cá nhân ---
        profilePage.getChildren().addAll(header, buttonBox, postsContainer);
        return profilePage;
    }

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
        final String[] imagePath = {null};

        ImageView previewImageView = new ImageView();
        previewImageView.setFitWidth(280);
        previewImageView.setFitHeight(200);
        previewImageView.setPreserveRatio(true);
        previewImageView.setSmooth(true);
        previewImageView.setVisible(false);
        previewImageView.setManaged(false);

        Runnable clearImageSelection = () -> {
            imagePath[0] = null;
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
                try {
                    Image img = new Image(file.toURI().toString());
                    if (!img.isError()) {
                        imagePath[0] = file.getAbsolutePath();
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

            String time = LocalDateTime.now().format(DateTimeFormatter.ofPattern("HH:mm dd/MM/yyyy"));
            try {
                controller.sendPost(content, imagePath[0] != null ? imagePath[0] : "", time);
            } catch (IOException ex) {
                ex.printStackTrace();
                Alert alert = new Alert(Alert.AlertType.ERROR, "Không thể gửi bài đăng đến server.");
                alert.showAndWait();
            }

            contentArea.clear();
            clearImageSelection.run();
        });

        HBox imageAndButtonBox = new HBox(10, chooseImageBtn, removeImageBtn, selectedImageLabel, postBtn);
        imageAndButtonBox.getStyleClass().add("HBox");
        imageAndButtonBox.setAlignment(Pos.CENTER_LEFT);

        addPostBox.getChildren().addAll(contentArea, previewImageView, imageAndButtonBox);
        return addPostBox;
    }
}
