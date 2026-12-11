package com.example.social_network_application.Client.UI;

import com.example.social_network_application.Client.Model.UserSession;
import com.example.social_network_application.Client.Service.ImageCache;
import com.example.social_network_application.Util.Constants;
import de.jensd.fx.glyphs.fontawesome.FontAwesomeIcon;
import de.jensd.fx.glyphs.fontawesome.FontAwesomeIcons;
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
import javafx.scene.paint.Color;
import javafx.stage.FileChooser;
import javafx.stage.Window;

import java.io.File;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;

public class PostCardFactory {

    public record CommentItem(String id, String userId, String username, String avatarUrl, String content, String createdAt, boolean hidden) {
        public CommentItem(String id, String userId, String username, String avatarUrl, String content, String createdAt) {
            this(id, userId, username, avatarUrl, content, createdAt, false);
        }
    }

    public interface PostActions {
        void onSendComment(String postId, String content);
        void onEditPost(String postId, String newContent, String newImageUrl);
        void onDeletePost(String postId);

        default void onSendComment(String postId, String content, Runnable onSuccess, Consumer<String> onError) {
            onSendComment(postId, content);
            if (onSuccess != null) onSuccess.run();
        }

        default void onEditPost(String postId, String newContent, String newImageUrl, Runnable onSuccess, Consumer<String> onError) {
            onEditPost(postId, newContent, newImageUrl);
            if (onSuccess != null) onSuccess.run();
        }

        default void onDeletePost(String postId, Runnable onSuccess, Consumer<String> onError) {
            onDeletePost(postId);
            if (onSuccess != null) onSuccess.run();
        }

        default void onEditComment(String commentId, String newContent, Runnable onSuccess, Consumer<String> onError) {
            if (onSuccess != null) onSuccess.run();
        }

        default void onDeleteComment(String commentId, Runnable onSuccess, Consumer<String> onError) {
            if (onSuccess != null) onSuccess.run();
        }

        default void onToggleHideComment(String commentId, boolean hidden, Runnable onSuccess, Consumer<String> onError) {
            if (onSuccess != null) onSuccess.run();
        }
    }

    private static final class CommentEntry {
        CommentItem item;
        final HBox rowNode;
        final VBox bubbleNode;
        final HBox metaRow;
        final Label textLabel;
        final Label hiddenBadge;
        final Button moreBtn;

        CommentEntry(CommentItem item, HBox rowNode, VBox bubbleNode, HBox metaRow, Label textLabel, Label hiddenBadge, Button moreBtn) {
            this.item = item;
            this.rowNode = rowNode;
            this.bubbleNode = bubbleNode;
            this.metaRow = metaRow;
            this.textLabel = textLabel;
            this.hiddenBadge = hiddenBadge;
            this.moreBtn = moreBtn;
        }
    }

    public static class PostViewHandle {
        private final VBox postBox;
        private final String postAuthorId;
        private final String currentUserId;
        private final Label contentLabel;
        private final VBox imageHolder;
        private final double imageFitWidth;
        private final VBox commentListBox;
        private final Button toggleCommentsBtn;
        private final PostActions actions;
        private final Map<String, CommentEntry> commentEntries = new LinkedHashMap<>();
        private String currentContent;
        private String currentImageUrl;
        private int visibleCommentCount = 0;
        private boolean expanded = false;

        private PostViewHandle(
                VBox postBox,
                String postAuthorId,
                String currentUserId,
                Label contentLabel,
                VBox imageHolder,
                double imageFitWidth,
                String initialContent,
                String initialImageUrl,
                VBox commentListBox,
                Button toggleCommentsBtn,
                PostActions actions) {
            this.postBox = postBox;
            this.postAuthorId = postAuthorId != null ? postAuthorId : "";
            this.currentUserId = currentUserId != null ? currentUserId : "";
            this.contentLabel = contentLabel;
            this.imageHolder = imageHolder;
            this.imageFitWidth = imageFitWidth;
            this.currentContent = initialContent != null ? initialContent : "";
            this.currentImageUrl = initialImageUrl != null ? initialImageUrl : "";
            this.commentListBox = commentListBox;
            this.toggleCommentsBtn = toggleCommentsBtn;
            this.actions = actions;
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
            if (item == null) return;
            commentListBox.getChildren().removeIf(n -> "EMPTY_CMT".equals(n.getUserData()));

            HBox commentRow = new HBox(10);
            commentRow.setAlignment(Pos.TOP_LEFT);

            Node commenterAvatar = AvatarFactory.createCircleAvatar(item.username(), item.avatarUrl(), 28);

            VBox commentBubble = new VBox(4);
            HBox.setHgrow(commentBubble, Priority.ALWAYS);

            HBox metaRow = new HBox(8);
            metaRow.setAlignment(Pos.CENTER_LEFT);
            Label commenterName = new Label(item.username() != null && !item.username().isEmpty() ? item.username() : "Người dùng");
            commenterName.setStyle("-fx-font-weight: bold; -fx-text-fill: #0F172A; -fx-font-size: 13px;");
            Label commentTime = new Label(TimeFormatter.formatTimestamp(item.createdAt()));
            commentTime.getStyleClass().add("text-caption");

            Label hiddenBadge = new Label("Đã ẩn");
            hiddenBadge.getStyleClass().add("badge-hidden");

            Region metaSpacer = new Region();
            HBox.setHgrow(metaSpacer, Priority.ALWAYS);

            FontAwesomeIcon cmtMoreIcon = new FontAwesomeIcon();
            cmtMoreIcon.setGlyphName(FontAwesomeIcons.ELLIPSIS_V.name());
            cmtMoreIcon.setSize("0.95em");
            cmtMoreIcon.setFill(Color.web("#64748B"));
            Button cmtMoreBtn = new Button("", cmtMoreIcon);
            cmtMoreBtn.getStyleClass().add("btn-more");
            cmtMoreBtn.setStyle("-fx-padding: 1 7 1 7;");

            metaRow.getChildren().addAll(commenterName, commentTime, hiddenBadge, metaSpacer, cmtMoreBtn);

            Label commentTextLabel = new Label(item.content());
            commentTextLabel.setWrapText(true);
            commentTextLabel.getStyleClass().add("text-body");

            commentBubble.getChildren().addAll(metaRow, commentTextLabel);
            commentRow.getChildren().addAll(commenterAvatar, commentBubble);

            CommentEntry entry = new CommentEntry(item, commentRow, commentBubble, metaRow, commentTextLabel, hiddenBadge, cmtMoreBtn);
            if (item.id() != null && !item.id().isBlank()) {
                commentEntries.put(item.id(), entry);
            }
            applyCommentState(entry);

            commentListBox.getChildren().add(commentRow);
            recalculateVisibleCount();
            if (autoExpand && isVisibleToCurrentUser(item)) {
                setExpanded(true);
            } else {
                refreshEmptyState();
                updateToggleButtonText();
            }
        }

        public void editComment(String commentId, String newContent) {
            CommentEntry entry = commentEntries.get(commentId);
            if (entry == null) return;
            entry.item = new CommentItem(
                    entry.item.id(), entry.item.userId(), entry.item.username(),
                    entry.item.avatarUrl(), newContent, entry.item.createdAt(), entry.item.hidden()
            );
            applyCommentState(entry);
        }

        public void removeComment(String commentId) {
            CommentEntry entry = commentEntries.remove(commentId);
            if (entry == null) return;
            commentListBox.getChildren().remove(entry.rowNode);
            recalculateVisibleCount();
            refreshEmptyState();
            updateToggleButtonText();
        }

        public void setCommentHidden(String commentId, boolean hidden) {
            CommentEntry entry = commentEntries.get(commentId);
            if (entry == null) return;
            entry.item = new CommentItem(
                    entry.item.id(), entry.item.userId(), entry.item.username(),
                    entry.item.avatarUrl(), entry.item.content(), entry.item.createdAt(), hidden
            );
            applyCommentState(entry);
            recalculateVisibleCount();
            refreshEmptyState();
            updateToggleButtonText();
        }

        private boolean isPostOwner() {
            return !currentUserId.isEmpty() && currentUserId.equals(postAuthorId);
        }

        private boolean isCommentAuthor(CommentItem item) {
            return !currentUserId.isEmpty() && item.userId() != null && currentUserId.equals(item.userId());
        }

        private boolean isVisibleToCurrentUser(CommentItem item) {
            return !item.hidden() || isPostOwner() || isCommentAuthor(item);
        }

        private void applyCommentState(CommentEntry entry) {
            CommentItem item = entry.item;
            boolean postOwner = isPostOwner();
            boolean cmtAuthor = isCommentAuthor(item);
            boolean visible = isVisibleToCurrentUser(item);

            entry.rowNode.setVisible(visible);
            entry.rowNode.setManaged(visible);
            if (!visible) {
                return;
            }

            entry.bubbleNode.getStyleClass().removeAll("comment-bubble", "comment-hidden-bubble");
            entry.bubbleNode.getStyleClass().add(item.hidden() ? "comment-hidden-bubble" : "comment-bubble");

            entry.hiddenBadge.setVisible(item.hidden());
            entry.hiddenBadge.setManaged(item.hidden());

            if (item.hidden() && cmtAuthor && !postOwner) {
                entry.textLabel.setText("Bình luận của bạn đã bị chủ bài viết ẩn.");
                entry.textLabel.setStyle("-fx-text-fill: #64748B; -fx-font-style: italic;");
            } else {
                entry.textLabel.setText(item.content());
                entry.textLabel.setStyle(item.hidden() ? "-fx-text-fill: #64748B;" : "");
            }

            boolean hasId = item.id() != null && !item.id().isBlank();
            boolean canEdit = hasId && actions != null && cmtAuthor;
            boolean canToggleHide = hasId && actions != null && postOwner;
            boolean canDelete = hasId && actions != null && (cmtAuthor || postOwner);

            boolean showMenu = canEdit || canToggleHide || canDelete;
            entry.moreBtn.setVisible(showMenu);
            entry.moreBtn.setManaged(showMenu);
            if (showMenu) {
                entry.moreBtn.setOnAction(e -> {
                    ContextMenu menu = new ContextMenu();
                    if (canEdit) {
                        MenuItem editItem = new MenuItem("Chỉnh sửa bình luận");
                        editItem.setOnAction(ev -> showEditCommentDialog(postBox, item, actions));
                        menu.getItems().add(editItem);
                    }
                    if (canToggleHide) {
                        MenuItem hideItem = new MenuItem(item.hidden() ? "Hiện bình luận" : "Ẩn bình luận");
                        hideItem.setOnAction(ev -> {
                            entry.moreBtn.setDisable(true);
                            actions.onToggleHideComment(
                                    item.id(),
                                    !item.hidden(),
                                    () -> entry.moreBtn.setDisable(false),
                                    err -> {
                                        entry.moreBtn.setDisable(false);
                                        Window owner = postBox.getScene() != null ? postBox.getScene().getWindow() : null;
                                        DialogHelper.showAlert(Alert.AlertType.ERROR, owner, "Không thể cập nhật bình luận", err);
                                    }
                            );
                        });
                        menu.getItems().add(hideItem);
                    }
                    if (canDelete) {
                        MenuItem deleteItem = new MenuItem("Xóa bình luận");
                        deleteItem.setOnAction(ev -> {
                            Window owner = postBox.getScene() != null ? postBox.getScene().getWindow() : null;
                            boolean confirmed = DialogHelper.showConfirm(
                                    owner,
                                    "Xác nhận xóa bình luận",
                                    "Bạn có chắc chắn muốn xóa bình luận này?",
                                    "Xóa bình luận",
                                    true
                            );
                            if (confirmed) {
                                entry.moreBtn.setDisable(true);
                                actions.onDeleteComment(
                                        item.id(),
                                        () -> entry.moreBtn.setDisable(false),
                                        err -> {
                                            entry.moreBtn.setDisable(false);
                                            DialogHelper.showAlert(Alert.AlertType.ERROR, owner, "Không thể xóa bình luận", err);
                                        }
                                );
                            }
                        });
                        menu.getItems().add(deleteItem);
                    }
                    menu.show(entry.moreBtn, Side.BOTTOM, -110, 4);
                });
            }
        }

        private void recalculateVisibleCount() {
            int count = 0;
            for (Node n : commentListBox.getChildren()) {
                if (n != null && !"EMPTY_CMT".equals(n.getUserData()) && n.isVisible()) {
                    count++;
                }
            }
            this.visibleCommentCount = count;
        }

        private void refreshEmptyState() {
            if (visibleCommentCount == 0 && expanded) {
                boolean hasEmpty = commentListBox.getChildren().stream().anyMatch(n -> "EMPTY_CMT".equals(n.getUserData()));
                if (!hasEmpty) {
                    Label empty = new Label("Chưa có bình luận nào. Hãy là người đầu tiên bình luận!");
                    empty.setUserData("EMPTY_CMT");
                    empty.getStyleClass().add("text-secondary");
                    empty.setWrapText(true);
                    commentListBox.getChildren().add(empty);
                }
            } else {
                commentListBox.getChildren().removeIf(n -> "EMPTY_CMT".equals(n.getUserData()));
            }
        }

        private void updateToggleButtonText() {
            toggleCommentsBtn.setText((expanded ? "Thu gọn bình luận (" : "Xem bình luận (") + visibleCommentCount + ")");
        }
    }

    private static void showEditCommentDialog(VBox ownerNode, CommentItem item, PostActions actions) {
        Window owner = ownerNode.getScene() != null ? ownerNode.getScene().getWindow() : null;
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("Chỉnh sửa bình luận");
        dialog.setHeaderText(null);

        ButtonType saveBtnType = new ButtonType("Lưu", ButtonBar.ButtonData.OK_DONE);
        ButtonType cancelBtnType = new ButtonType("Hủy", ButtonBar.ButtonData.CANCEL_CLOSE);
        dialog.getDialogPane().getButtonTypes().addAll(cancelBtnType, saveBtnType);
        DialogHelper.applyTheme(dialog, owner);

        VBox box = new VBox(10);
        box.setPadding(new Insets(10));
        box.setPrefWidth(420);

        Label lbl = new Label("Nội dung bình luận");
        lbl.getStyleClass().add("field-label");

        TextArea area = new TextArea(item.content());
        area.getStyleClass().add("text-area-modern");
        area.setWrapText(true);
        area.setPrefRowCount(3);
        box.getChildren().addAll(lbl, area);
        dialog.getDialogPane().setContent(box);

        Node saveNode = dialog.getDialogPane().lookupButton(saveBtnType);
        if (saveNode instanceof Button b) {
            b.getStyleClass().add("btn-primary");
            b.setDisable(area.getText().trim().isEmpty());
        }
        Node cancelNode = dialog.getDialogPane().lookupButton(cancelBtnType);
        if (cancelNode instanceof Button b) {
            b.getStyleClass().add("btn-secondary");
        }
        area.textProperty().addListener((obs, o, n) -> saveNode.setDisable(n == null || n.trim().isEmpty()));

        Optional<ButtonType> res = dialog.showAndWait();
        if (res.isPresent() && res.get() == saveBtnType && actions != null) {
            String nextText = area.getText().trim();
            if (!nextText.isEmpty() && !nextText.equals(item.content().trim())) {
                actions.onEditComment(
                        item.id(),
                        nextText,
                        () -> {},
                        err -> DialogHelper.showAlert(Alert.AlertType.ERROR, owner, "Không thể sửa bình luận", err)
                );
            }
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

        Label loadingLbl = new Label("Đang tải ảnh...");
        loadingLbl.getStyleClass().add("text-secondary");
        loadingLbl.setPadding(new Insets(12));
        imageHolder.getChildren().setAll(loadingLbl);
        imageHolder.setVisible(true);
        imageHolder.setManaged(true);

        ImageCache.loadImageAsync(
                key,
                loaded -> {
                    if (key.equals(imageHolder.getUserData())) {
                        showImageInHolder(imageHolder, loaded, fitWidth);
                    }
                },
                () -> {
                    if (key.equals(imageHolder.getUserData())) {
                        Label errLbl = new Label("Không thể tải ảnh đính kèm (tệp không tồn tại hoặc máy chủ không phản hồi).");
                        errLbl.getStyleClass().add("text-caption");
                        errLbl.setWrapText(true);
                        errLbl.setPadding(new Insets(10));
                        imageHolder.getChildren().setAll(errLbl);
                        imageHolder.setVisible(true);
                        imageHolder.setManaged(true);
                    }
                }
        );
    }

    private static void showImageInHolder(VBox imageHolder, Image postImage, double fitWidth) {
        if (postImage.isError() || postImage.getWidth() <= 0 || postImage.getHeight() <= 0) {
            Label errLbl = new Label("Không thể hiển thị ảnh.");
            errLbl.getStyleClass().add("text-caption");
            imageHolder.getChildren().setAll(errLbl);
            return;
        }
        ImageView postImageView = new ImageView(postImage);
        double maxFitWidth = Math.min(fitWidth > 0 ? fitWidth : 640.0, Math.min(640.0, postImage.getWidth()));
        double projectedHeight = postImage.getHeight() * (maxFitWidth / postImage.getWidth());
        if (projectedHeight > 420.0) {
            postImageView.setFitHeight(420.0);
        } else {
            postImageView.setFitWidth(maxFitWidth);
        }
        postImageView.setPreserveRatio(true);
        postImageView.setSmooth(true);
        imageHolder.getChildren().setAll(postImageView);
        imageHolder.setAlignment(Pos.CENTER);
        imageHolder.setVisible(true);
        imageHolder.setManaged(true);
    }

    public static VBox createPostBox(String username, String avatarUrl, String contentText, String timeText, String postImageUrl) {
        return createPostView(null, "", "", username, avatarUrl, contentText, timeText, postImageUrl, 620.0, Collections.emptyList(), null).getPostBox();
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

        VBox postBox = new VBox(12);
        postBox.getStyleClass().add("post-card");
        postBox.setMaxWidth(Double.MAX_VALUE);

        HBox userInfoBox = new HBox(10);
        userInfoBox.setAlignment(Pos.CENTER_LEFT);
        Node avatar = AvatarFactory.createCircleAvatar(username, avatarUrl, 40);

        Label nameLabel = new Label(username != null && !username.isBlank() ? username : "Người dùng");
        nameLabel.setStyle("-fx-font-weight: bold; -fx-font-size: 14.5px; -fx-text-fill: #0F172A;");
        Label timeLabel = new Label(TimeFormatter.formatTimestamp(timeText));
        timeLabel.getStyleClass().add("text-caption");

        VBox nameTimeBox = new VBox(2, nameLabel, timeLabel);

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        userInfoBox.getChildren().addAll(avatar, nameTimeBox, spacer);

        Label contentLabel = new Label(contentText != null ? contentText : "");
        contentLabel.setWrapText(true);
        contentLabel.setStyle("-fx-text-fill: #0F172A; -fx-font-size: 14px;");

        VBox imageHolder = new VBox();
        imageHolder.getStyleClass().add("post-image-frame");
        renderImageInHolder(imageHolder, postImageUrl, imageFitWidth);

        HBox actionBox = new HBox(8);
        actionBox.setAlignment(Pos.CENTER_LEFT);

        FontAwesomeIcon commentIcon = new FontAwesomeIcon();
        commentIcon.setGlyphName(FontAwesomeIcons.COMMENT_ALT.name());
        commentIcon.setSize("1.05em");
        commentIcon.setFill(Color.web("#475569"));
        Button commentBtn = new Button("Bình luận", commentIcon);
        commentBtn.getStyleClass().add("btn-ghost");

        Button toggleCommentsBtn = new Button("Xem bình luận (0)");
        toggleCommentsBtn.getStyleClass().add("btn-ghost");
        actionBox.getChildren().addAll(commentBtn, toggleCommentsBtn);

        TextField commentField = new TextField();
        commentField.getStyleClass().add("input-field");
        commentField.setPromptText("Viết bình luận...");
        HBox.setHgrow(commentField, Priority.ALWAYS);

        Button sendCommentBtn = new Button("Gửi");
        sendCommentBtn.getStyleClass().add("btn-primary");

        HBox commentInputBox = new HBox(8, commentField, sendCommentBtn);
        commentInputBox.setAlignment(Pos.CENTER_LEFT);
        commentInputBox.setVisible(false);
        commentInputBox.setManaged(false);

        VBox commentListBox = new VBox(8);
        commentListBox.getStyleClass().add("comment-box");
        commentListBox.setVisible(false);
        commentListBox.setManaged(false);

        PostViewHandle handle = new PostViewHandle(
                postBox, authorId, currentUserId, contentLabel, imageHolder, imageFitWidth,
                contentText, postImageUrl, commentListBox, toggleCommentsBtn, actions
        );

        if (postId != null && !postId.isEmpty() && authorId != null && !authorId.isEmpty() && authorId.equals(currentUserId)) {
            FontAwesomeIcon moreIcon = new FontAwesomeIcon();
            moreIcon.setGlyphName(FontAwesomeIcons.ELLIPSIS_V.name());
            moreIcon.setSize("1.1em");
            moreIcon.setFill(Color.web("#64748B"));
            Button moreBtn = new Button("", moreIcon);
            moreBtn.getStyleClass().add("btn-more");

            ContextMenu menu = new ContextMenu();
            MenuItem editItem = new MenuItem("Chỉnh sửa bài viết");
            MenuItem deleteItem = new MenuItem("Xóa bài viết");

            editItem.setOnAction(e -> showEditPostDialog(postBox, postId, handle, actions));
            deleteItem.setOnAction(e -> {
                Window owner = postBox.getScene() != null ? postBox.getScene().getWindow() : null;
                boolean confirmed = DialogHelper.showConfirm(
                        owner,
                        "Xác nhận xóa bài viết",
                        "Bạn có chắc chắn muốn xóa bài viết này? Hành động này không thể hoàn tác.",
                        "Xóa bài viết",
                        true
                );
                if (confirmed && actions != null) {
                    moreBtn.setDisable(true);
                    actions.onDeletePost(
                            postId,
                            () -> moreBtn.setDisable(false),
                            err -> {
                                moreBtn.setDisable(false);
                                DialogHelper.showAlert(Alert.AlertType.ERROR, owner, "Không thể xóa bài viết", err);
                            }
                    );
                }
            });

            menu.getItems().addAll(editItem, deleteItem);
            moreBtn.setOnAction(e -> menu.show(moreBtn, Side.BOTTOM, -110, 4));
            userInfoBox.getChildren().add(moreBtn);
        }

        if (initialComments != null) {
            for (CommentItem c : initialComments) {
                handle.addComment(c, false);
            }
        }

        commentBtn.setOnAction(e -> {
            boolean show = !commentInputBox.isVisible();
            commentInputBox.setVisible(show);
            commentInputBox.setManaged(show);
            if (show) {
                commentField.requestFocus();
            }
        });

        toggleCommentsBtn.setOnAction(e -> handle.toggleExpanded());

        Runnable submitComment = () -> {
            if (sendCommentBtn.isDisabled()) {
                return;
            }
            String commentText = commentField.getText() != null ? commentField.getText().trim() : "";
            if (commentText.isEmpty()) {
                return;
            }

            if (actions != null && postId != null && !postId.isEmpty()) {
                sendCommentBtn.setDisable(true);
                commentField.setDisable(true);
                sendCommentBtn.setText("Đang gửi...");
                actions.onSendComment(
                        postId,
                        commentText,
                        () -> {
                            sendCommentBtn.setDisable(false);
                            commentField.setDisable(false);
                            sendCommentBtn.setText("Gửi");
                            commentField.clear();
                        },
                        err -> {
                            sendCommentBtn.setDisable(false);
                            commentField.setDisable(false);
                            sendCommentBtn.setText("Gửi");
                            Window owner = postBox.getScene() != null ? postBox.getScene().getWindow() : null;
                            DialogHelper.showAlert(Alert.AlertType.ERROR, owner, "Không thể gửi bình luận", err);
                        }
                );
            } else {
                UserSession session = UserSession.getInstance();
                String currentUserName = session.getName() != null && !session.getName().isEmpty() ? session.getName() : username;
                String currentAvatarUrl = session.getUrlAvatar() != null && !session.getUrlAvatar().isEmpty() ? session.getUrlAvatar() : avatarUrl;
                String currentTime = LocalDateTime.now().format(DateTimeFormatter.ofPattern("HH:mm dd/MM/yyyy"));
                handle.addComment(new CommentItem("", session.getUserId(), currentUserName, currentAvatarUrl, commentText, currentTime, false), true);
                commentField.clear();
            }
        };

        sendCommentBtn.setOnAction(e -> submitComment.run());
        commentField.setOnAction(e -> submitComment.run());

        postBox.getChildren().addAll(userInfoBox, contentLabel, imageHolder, actionBox, commentInputBox, commentListBox);
        return handle;
    }

    private static void showEditPostDialog(VBox ownerNode, String postId, PostViewHandle handle, PostActions actions) {
        Window owner = ownerNode.getScene() != null ? ownerNode.getScene().getWindow() : null;
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("Chỉnh sửa bài viết");
        dialog.setHeaderText(null);

        ButtonType saveBtnType = new ButtonType("Lưu thay đổi", ButtonBar.ButtonData.OK_DONE);
        ButtonType cancelBtnType = new ButtonType("Hủy", ButtonBar.ButtonData.CANCEL_CLOSE);
        dialog.getDialogPane().getButtonTypes().addAll(cancelBtnType, saveBtnType);
        DialogHelper.applyTheme(dialog, owner);

        VBox box = new VBox(12);
        box.setPadding(new Insets(12));
        box.setPrefWidth(480);

        Label titleLbl = new Label("Nội dung bài viết");
        titleLbl.getStyleClass().add("field-label");

        TextArea editContentArea = new TextArea(handle.getCurrentContent());
        editContentArea.getStyleClass().add("text-area-modern");
        editContentArea.setWrapText(true);
        editContentArea.setPrefRowCount(4);

        final String[] editedImagePath = {handle.getCurrentImageUrl()};
        ImageView previewView = new ImageView();
        previewView.setFitWidth(340);
        previewView.setFitHeight(220);
        previewView.setPreserveRatio(true);
        previewView.setSmooth(true);

        Label imageStatusLabel = new Label();
        imageStatusLabel.getStyleClass().add("text-secondary");
        Button changeImgBtn = new Button("Đổi ảnh");
        changeImgBtn.getStyleClass().add("btn-secondary");
        Button removeImgBtn = new Button("Xóa ảnh");
        removeImgBtn.getStyleClass().add("btn-danger-ghost");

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
                    String labelName = ImageCache.isServerMediaId(trimmed) ? "Ảnh đã tải lên" : new File(trimmed).getName();
                    imageStatusLabel.setText(labelName);
                    return;
                }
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
                                imageStatusLabel.setText(ImageCache.isServerMediaId(trimmed) ? "Ảnh hiện tại" : new File(trimmed).getName());
                            }
                        },
                        () -> {
                            if (trimmed.equals(previewView.getUserData())) {
                                imageStatusLabel.setText("Không thể tải xem trước ảnh");
                            }
                        }
                );
                return;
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
            fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("Tệp ảnh", "*.png", "*.jpg", "*.jpeg", "*.gif"));
            File f = fc.showOpenDialog(dialog.getDialogPane().getScene().getWindow());
            if (f != null) {
                if (f.length() > Constants.MAX_MEDIA_IMAGE_SIZE) {
                    DialogHelper.showAlert(Alert.AlertType.WARNING, dialog.getDialogPane().getScene().getWindow(),
                            "Ảnh quá lớn", "Vui lòng chọn ảnh nhỏ hơn 5MB.");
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
        if (saveBtnNode instanceof Button btn) {
            btn.getStyleClass().add("btn-primary");
            btn.setDisable(editContentArea.getText().trim().isEmpty());
        }
        Node cancelBtnNode = dialog.getDialogPane().lookupButton(cancelBtnType);
        if (cancelBtnNode instanceof Button btn) {
            btn.getStyleClass().add("btn-secondary");
        }
        editContentArea.textProperty().addListener((obs, o, n) -> saveBtnNode.setDisable(n == null || n.trim().isEmpty()));

        Optional<ButtonType> res = dialog.showAndWait();
        if (res.isPresent() && res.get() == saveBtnType && actions != null) {
            String newContent = editContentArea.getText().trim();
            if (!newContent.isEmpty()) {
                actions.onEditPost(
                        postId,
                        newContent,
                        editedImagePath[0] != null ? editedImagePath[0] : "",
                        () -> {},
                        err -> DialogHelper.showAlert(Alert.AlertType.ERROR, owner, "Không thể cập nhật bài viết", err)
                );
            }
        }
    }
}
