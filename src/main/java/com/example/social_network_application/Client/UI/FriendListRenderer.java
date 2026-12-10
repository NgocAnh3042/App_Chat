package com.example.social_network_application.Client.UI;

import com.example.social_network_application.Client.Service.ImageCache;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;

import java.io.IOException;
import java.util.Map;
import java.util.function.Consumer;

public class FriendListRenderer {

    @FunctionalInterface
    public interface FriendCommand {
        void execute(String friendId) throws IOException;
    }

    private final VBox clientList;
    private final VBox friendList;
    private final Button btnTinNhan;

    public FriendListRenderer(VBox clientList, VBox friendList, Button btnTinNhan) {
        this.clientList = clientList;
        this.friendList = friendList;
        this.btnTinNhan = btnTinNhan;
    }

    public HBox createChatFriendRow(
            String friendId,
            String friendName,
            String avatarUrl,
            boolean isOnline,
            int unreadCount,
            Runnable onOpenChat) {
        HBox chatFriendBox = new HBox(10);
        chatFriendBox.setPadding(new Insets(5));
        chatFriendBox.setAlignment(Pos.CENTER_LEFT);
        chatFriendBox.setStyle("-fx-border-color: lightgray; -fx-border-width: 0 0 1 0;");
        Node chatAvatar = AvatarFactory.createCircleAvatar(friendName, avatarUrl, 32);
        Label chatNameLabel = new Label(friendName);
        Circle chatStatusCircle = new Circle(5, isOnline ? Color.GREEN : Color.RED);
        Label unreadBadge = createUnreadBadgeLabel(unreadCount);
        chatFriendBox.getChildren().addAll(chatAvatar, chatNameLabel, chatStatusCircle, unreadBadge);
        chatFriendBox.setUserData(friendId);
        chatFriendBox.setOnMouseClicked(event -> onOpenChat.run());
        return chatFriendBox;
    }

    public HBox createFriendDirectoryRow(
            String friendId,
            String friendName,
            String avatarUrl,
            boolean isOnline,
            Runnable onMessage,
            Runnable onRemove) {
        HBox friendBox = new HBox(10);
        friendBox.setPadding(new Insets(5));
        friendBox.setAlignment(Pos.CENTER_LEFT);
        Node friendAvatar = AvatarFactory.createCircleAvatar(friendName, avatarUrl, 36);
        Label nameLabel = new Label(friendName);
        Circle statusCircle = new Circle(5, isOnline ? Color.GREEN : Color.RED);
        Button messageBtn = new Button("Nhắn tin");
        Button removeFriendBtn = new Button("Hủy kết bạn");
        messageBtn.setOnAction(e -> onMessage.run());
        removeFriendBtn.setOnAction(e -> onRemove.run());
        friendBox.setUserData(friendId);
        friendBox.getChildren().addAll(friendAvatar, nameLabel, statusCircle, messageBtn, removeFriendBtn);
        return friendBox;
    }

    public HBox createAddFriendRow(
            String targetId,
            String targetName,
            String avatarUrl,
            FriendCommand onAddFriend,
            Consumer<String> onError) {
        HBox userBox = new HBox(10);
        userBox.setPadding(new Insets(5));
        userBox.setAlignment(Pos.CENTER_LEFT);
        Node avatarNode = AvatarFactory.createCircleAvatar(targetName, avatarUrl, 34);
        Label nameLabel = new Label(targetName);
        Button addFriendBtn = new Button("Kết bạn");
        addFriendBtn.setOnAction(e -> {
            try {
                onAddFriend.execute(targetId);
                addFriendBtn.setDisable(true);
                addFriendBtn.setText("Đã gửi");
            } catch (IOException ex) {
                onError.accept("Lỗi gửi lời mời kết bạn!");
            }
        });
        userBox.getChildren().addAll(avatarNode, nameLabel, addFriendBtn);
        return userBox;
    }

    public HBox createFriendRequestRow(
            String requesterId,
            String requesterName,
            String avatarUrl,
            VBox acceptContainer,
            FriendCommand onAccept,
            FriendCommand onReject,
            Consumer<String> onError) {
        HBox requestBox = new HBox(10);
        requestBox.setPadding(new Insets(5));
        requestBox.setAlignment(Pos.CENTER_LEFT);
        Node avatarNode = AvatarFactory.createCircleAvatar(requesterName, avatarUrl, 34);
        Label nameLabel = new Label(requesterName);
        Button acceptBtn = new Button("Chấp nhận");
        Button rejectBtn = new Button("Từ chối");
        acceptBtn.setOnAction(e -> {
            try {
                onAccept.execute(requesterId);
                acceptContainer.getChildren().remove(requestBox);
            } catch (IOException ex) {
                onError.accept("Lỗi chấp nhận lời mời!");
            }
        });
        rejectBtn.setOnAction(e -> {
            try {
                onReject.execute(requesterId);
                acceptContainer.getChildren().remove(requestBox);
            } catch (IOException ex) {
                onError.accept("Lỗi từ chối lời mời!");
            }
        });
        requestBox.getChildren().addAll(avatarNode, nameLabel, acceptBtn, rejectBtn);
        return requestBox;
    }

    public Label createUnreadBadgeLabel(int unreadCount) {
        Label badge = new Label(unreadCount > 99 ? "99+" : String.valueOf(unreadCount));
        badge.setUserData("UNREAD_BADGE");
        badge.setStyle("-fx-background-color: #FF3B30; -fx-text-fill: white; -fx-font-size: 11px; " +
                "-fx-font-weight: bold; -fx-padding: 2 6 2 6; -fx-background-radius: 10;");
        badge.setVisible(unreadCount > 0);
        badge.setManaged(unreadCount > 0);
        return badge;
    }

    public void updateFriendUnreadBadge(String friendId, int count, boolean moveToTop) {
        HBox targetBox = null;
        for (Node node : clientList.getChildren()) {
            if (node instanceof HBox box && friendId.equals(box.getUserData())) {
                targetBox = box;
                for (Node child : box.getChildren()) {
                    if (child instanceof Label lbl && "UNREAD_BADGE".equals(lbl.getUserData())) {
                        lbl.setText(count > 99 ? "99+" : String.valueOf(count));
                        lbl.setVisible(count > 0);
                        lbl.setManaged(count > 0);
                    }
                }
                break;
            }
        }
        if (moveToTop && targetBox != null) {
            clientList.getChildren().remove(targetBox);
            clientList.getChildren().add(0, targetBox);
        }
    }

    public void updateTinNhanButtonBadge(Map<String, Integer> unreadCounts) {
        if (btnTinNhan == null) return;
        int totalUnread = 0;
        for (int c : unreadCounts.values()) {
            totalUnread += c;
        }
        btnTinNhan.setText(totalUnread > 0 ? "Tin Nhắn (" + totalUnread + ")" : "Tin Nhắn           ");
    }

    public void updateFriendStatus(String friendId, boolean isOnline) {
        for (Node node : clientList.getChildren()) {
            if (node instanceof HBox box && friendId.equals(box.getUserData())) {
                for (Node child : box.getChildren()) {
                    if (child instanceof Circle statusCircle) {
                        statusCircle.setFill(isOnline ? Color.GREEN : Color.RED);
                    }
                }
            }
        }
        for (Node node : friendList.getChildren()) {
            if (node instanceof HBox box && friendId.equals(box.getUserData())) {
                for (Node child : box.getChildren()) {
                    if (child instanceof Circle statusCircle) {
                        statusCircle.setFill(isOnline ? Color.GREEN : Color.RED);
                    }
                }
            }
        }
    }

    public void filterChatFriendList(String keyword) {
        String filter = keyword == null ? "" : keyword.trim().toLowerCase();
        for (Node node : clientList.getChildren()) {
            if (node instanceof HBox box) {
                Label nameLabel = null;
                for (Node child : box.getChildren()) {
                    if (child instanceof Label lbl) {
                        nameLabel = lbl;
                        break;
                    }
                }
                if (nameLabel != null) {
                    boolean match = filter.isEmpty() || nameLabel.getText().toLowerCase().contains(filter);
                    box.setVisible(match);
                    box.setManaged(match);
                }
            }
        }
    }

    public void applyFriendHeaderAvatar(ImageView imageFriend, String avatarUrl) {
        String key = avatarUrl != null ? avatarUrl.trim() : "";
        imageFriend.setUserData(key);
        if (key.isEmpty()) {
            imageFriend.setImage(null);
            imageFriend.setClip(null);
            return;
        }
        Image ready = ImageCache.getIfReady(key);
        if (ready != null) {
            imageFriend.setImage(ready);
            imageFriend.setPreserveRatio(false);
            imageFriend.setClip(new Circle(26.5, 26.5, 26.5));
            return;
        }
        imageFriend.setImage(null);
        imageFriend.setClip(null);
        if (ImageCache.isServerMediaId(key)) {
            ImageCache.loadImageAsync(
                    key,
                    loaded -> {
                        if (key.equals(imageFriend.getUserData())) {
                            imageFriend.setImage(loaded);
                            imageFriend.setPreserveRatio(false);
                            imageFriend.setClip(new Circle(26.5, 26.5, 26.5));
                        }
                    },
                    () -> {
                        if (key.equals(imageFriend.getUserData())) {
                            imageFriend.setImage(null);
                            imageFriend.setClip(null);
                        }
                    }
            );
        }
    }
}
