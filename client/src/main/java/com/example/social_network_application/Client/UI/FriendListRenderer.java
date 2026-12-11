package com.example.social_network_application.Client.UI;

import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;

import java.util.Map;
import java.util.function.Consumer;

/**
 * Tạo và cập nhật giao diện danh sách hội thoại, bạn bè, lời mời nhận được, lời mời đã gửi và kết quả tìm kiếm.
 */
public class FriendListRenderer {

    @FunctionalInterface
    public interface AsyncFriendAction {
        void execute(String targetId, Runnable onSuccess, Consumer<String> onError);
    }

    private static final Color COLOR_ONLINE = Color.web("#16A34A");
    private static final Color COLOR_OFFLINE = Color.web("#94A3B8");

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
            boolean isActive,
            Runnable onOpenChat) {
        HBox row = new HBox(10);
        row.setAlignment(Pos.CENTER_LEFT);
        row.getStyleClass().add(isActive ? "chat-row-active" : "chat-row");
        row.setUserData(friendId);

        Node avatar = AvatarFactory.createCircleAvatar(friendName, avatarUrl, 36);

        Label nameLabel = new Label(friendName);
        nameLabel.setUserData("FRIEND_NAME");
        nameLabel.setStyle("-fx-font-weight: bold; -fx-font-size: 13.5px; -fx-text-fill: #0F172A;");

        Circle statusDot = new Circle(4.5, isOnline ? COLOR_ONLINE : COLOR_OFFLINE);
        statusDot.setUserData("STATUS_DOT");
        Label statusText = new Label(isOnline ? "Đang hoạt động" : "Ngoại tuyến");
        statusText.setUserData("STATUS_TEXT");
        statusText.setStyle("-fx-font-size: 11.5px; -fx-text-fill: " + (isOnline ? "#16A34A" : "#64748B") + ";");

        HBox statusRow = new HBox(5, statusDot, statusText);
        statusRow.setAlignment(Pos.CENTER_LEFT);

        VBox textCol = new VBox(2, nameLabel, statusRow);
        HBox.setHgrow(textCol, Priority.ALWAYS);

        Label unreadBadge = createUnreadBadgeLabel(unreadCount);

        row.getChildren().addAll(avatar, textCol, unreadBadge);
        row.setOnMouseClicked(event -> onOpenChat.run());
        return row;
    }

    public void setActiveChatRow(String selectedFriendId) {
        for (Node node : clientList.getChildren()) {
            if (node instanceof HBox row) {
                boolean active = selectedFriendId != null && selectedFriendId.equals(row.getUserData());
                row.getStyleClass().removeAll("chat-row", "chat-row-active");
                row.getStyleClass().add(active ? "chat-row-active" : "chat-row");
            }
        }
    }

    public HBox createFriendDirectoryRow(
            String friendId,
            String friendName,
            String avatarUrl,
            boolean isOnline,
            Runnable onMessage,
            AsyncFriendAction onRemove) {
        HBox row = new HBox(12);
        row.setAlignment(Pos.CENTER_LEFT);
        row.getStyleClass().add("friend-row-card");
        row.setUserData(friendId);

        Node avatar = AvatarFactory.createCircleAvatar(friendName, avatarUrl, 40);

        Label nameLabel = new Label(friendName);
        nameLabel.setStyle("-fx-font-weight: bold; -fx-font-size: 14px; -fx-text-fill: #0F172A;");

        Circle statusDot = new Circle(4.5, isOnline ? COLOR_ONLINE : COLOR_OFFLINE);
        statusDot.setUserData("STATUS_DOT");
        Label statusText = new Label(isOnline ? "Trực tuyến" : "Ngoại tuyến");
        statusText.setUserData("STATUS_TEXT");
        statusText.setStyle("-fx-font-size: 12px; -fx-text-fill: " + (isOnline ? "#16A34A" : "#64748B") + ";");

        HBox statusRow = new HBox(6, statusDot, statusText);
        statusRow.setAlignment(Pos.CENTER_LEFT);

        VBox info = new VBox(2, nameLabel, statusRow);
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        Button messageBtn = new Button("Nhắn tin");
        messageBtn.getStyleClass().add("btn-secondary");

        Button removeBtn = new Button("Hủy kết bạn");
        removeBtn.getStyleClass().add("btn-danger-ghost");

        messageBtn.setOnAction(e -> onMessage.run());
        removeBtn.setOnAction(e -> {
            removeBtn.setDisable(true);
            messageBtn.setDisable(true);
            onRemove.execute(
                    friendId,
                    () -> {
                        removeBtn.setDisable(false);
                        messageBtn.setDisable(false);
                    },
                    err -> {
                        removeBtn.setDisable(false);
                        messageBtn.setDisable(false);
                    }
            );
        });

        row.getChildren().addAll(avatar, info, spacer, messageBtn, removeBtn);
        return row;
    }

    public HBox createAddFriendRow(
            String targetId,
            String targetName,
            String avatarUrl,
            AsyncFriendAction onAddFriend,
            Consumer<String> onError) {
        HBox row = new HBox(12);
        row.setAlignment(Pos.CENTER_LEFT);
        row.getStyleClass().add("friend-row-card");
        row.setUserData(targetId);

        Node avatar = AvatarFactory.createCircleAvatar(targetName, avatarUrl, 38);
        Label nameLabel = new Label(targetName);
        nameLabel.setStyle("-fx-font-weight: bold; -fx-font-size: 14px; -fx-text-fill: #0F172A;");
        Label subLabel = new Label("Gợi ý kết bạn trên WaveTalk");
        subLabel.getStyleClass().add("text-caption");

        VBox info = new VBox(2, nameLabel, subLabel);
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        Button addBtn = new Button("Kết bạn");
        addBtn.getStyleClass().add("btn-primary");
        addBtn.setOnAction(e -> {
            addBtn.setDisable(true);
            addBtn.setText("Đang gửi...");
            onAddFriend.execute(
                    targetId,
                    () -> {
                        addBtn.getStyleClass().removeAll("btn-primary");
                        addBtn.getStyleClass().add("btn-secondary");
                        addBtn.setText("Đã gửi lời mời");
                        addBtn.setDisable(true);
                    },
                    err -> {
                        addBtn.setDisable(false);
                        addBtn.setText("Kết bạn");
                        if (onError != null) onError.accept(err);
                    }
            );
        });

        row.getChildren().addAll(avatar, info, spacer, addBtn);
        return row;
    }

    public HBox createFriendRequestRow(
            String requesterId,
            String requesterName,
            String avatarUrl,
            AsyncFriendAction onAccept,
            AsyncFriendAction onReject,
            Consumer<String> onError) {
        HBox row = new HBox(12);
        row.setAlignment(Pos.CENTER_LEFT);
        row.getStyleClass().add("friend-row-card");
        row.setUserData(requesterId);

        Node avatar = AvatarFactory.createCircleAvatar(requesterName, avatarUrl, 38);
        Label nameLabel = new Label(requesterName);
        nameLabel.setStyle("-fx-font-weight: bold; -fx-font-size: 14px; -fx-text-fill: #0F172A;");
        Label subLabel = new Label("Đã gửi cho bạn lời mời kết bạn");
        subLabel.getStyleClass().add("text-caption");

        VBox info = new VBox(2, nameLabel, subLabel);
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        Button acceptBtn = new Button("Chấp nhận");
        acceptBtn.getStyleClass().add("btn-primary");
        Button rejectBtn = new Button("Từ chối");
        rejectBtn.getStyleClass().add("btn-secondary");

        acceptBtn.setOnAction(e -> {
            acceptBtn.setDisable(true);
            rejectBtn.setDisable(true);
            acceptBtn.setText("Đang xử lý...");
            onAccept.execute(
                    requesterId,
                    () -> {},
                    err -> {
                        acceptBtn.setDisable(false);
                        rejectBtn.setDisable(false);
                        acceptBtn.setText("Chấp nhận");
                        if (onError != null) onError.accept(err);
                    }
            );
        });

        rejectBtn.setOnAction(e -> {
            acceptBtn.setDisable(true);
            rejectBtn.setDisable(true);
            rejectBtn.setText("Đang xử lý...");
            onReject.execute(
                    requesterId,
                    () -> {},
                    err -> {
                        acceptBtn.setDisable(false);
                        rejectBtn.setDisable(false);
                        rejectBtn.setText("Từ chối");
                        if (onError != null) onError.accept(err);
                    }
            );
        });

        row.getChildren().addAll(avatar, info, spacer, rejectBtn, acceptBtn);
        return row;
    }

    public HBox createSentRequestRow(
            String targetId,
            String targetName,
            String avatarUrl,
            AsyncFriendAction onCancel,
            Consumer<String> onError) {
        HBox row = new HBox(12);
        row.setAlignment(Pos.CENTER_LEFT);
        row.getStyleClass().add("friend-row-card");
        row.setUserData(targetId);

        Node avatar = AvatarFactory.createCircleAvatar(targetName, avatarUrl, 38);
        Label nameLabel = new Label(targetName);
        nameLabel.setStyle("-fx-font-weight: bold; -fx-font-size: 14px; -fx-text-fill: #0F172A;");
        Label subLabel = new Label("Đang chờ phản hồi");
        subLabel.getStyleClass().add("text-caption");

        VBox info = new VBox(2, nameLabel, subLabel);
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        Button cancelBtn = new Button("Thu hồi");
        cancelBtn.getStyleClass().add("btn-danger-ghost");
        cancelBtn.setOnAction(e -> {
            cancelBtn.setDisable(true);
            cancelBtn.setText("Đang thu hồi...");
            onCancel.execute(
                    targetId,
                    () -> {},
                    err -> {
                        cancelBtn.setDisable(false);
                        cancelBtn.setText("Thu hồi");
                        if (onError != null) onError.accept(err);
                    }
            );
        });

        row.getChildren().addAll(avatar, info, spacer, cancelBtn);
        return row;
    }

    public Label createUnreadBadgeLabel(int unreadCount) {
        Label badge = new Label(unreadCount > 99 ? "99+" : String.valueOf(unreadCount));
        badge.setUserData("UNREAD_BADGE");
        badge.getStyleClass().add("badge-unread");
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
        btnTinNhan.setText(totalUnread > 0 ? "Tin nhắn (" + totalUnread + ")" : "Tin nhắn");
    }

    public void updateFriendStatus(String friendId, boolean isOnline) {
        updateStatusInList(clientList, friendId, isOnline, true);
        updateStatusInList(friendList, friendId, isOnline, false);
    }

    private void updateStatusInList(VBox list, String friendId, boolean isOnline, boolean shortText) {
        for (Node node : list.getChildren()) {
            if (node instanceof HBox box && friendId.equals(box.getUserData())) {
                applyStatusRecursive(box, isOnline, shortText);
            }
        }
    }

    private void applyStatusRecursive(javafx.scene.Parent parent, boolean isOnline, boolean shortText) {
        for (Node child : parent.getChildrenUnmodifiable()) {
            if (child instanceof Circle circle && "STATUS_DOT".equals(circle.getUserData())) {
                circle.setFill(isOnline ? COLOR_ONLINE : COLOR_OFFLINE);
            } else if (child instanceof Label lbl && "STATUS_TEXT".equals(lbl.getUserData())) {
                lbl.setText(isOnline ? (shortText ? "Đang hoạt động" : "Trực tuyến") : "Ngoại tuyến");
                lbl.setStyle("-fx-font-size: " + (shortText ? "11.5px" : "12px")
                        + "; -fx-text-fill: " + (isOnline ? "#16A34A" : "#64748B") + ";");
            } else if (child instanceof javafx.scene.Parent nested) {
                applyStatusRecursive(nested, isOnline, shortText);
            }
        }
    }

    public void filterChatFriendList(String keyword) {
        String filter = keyword == null ? "" : keyword.trim().toLowerCase();
        for (Node node : clientList.getChildren()) {
            if (node instanceof HBox box) {
                Label nameLabel = findFriendNameLabel(box);
                if (nameLabel != null) {
                    boolean match = filter.isEmpty() || nameLabel.getText().toLowerCase().contains(filter);
                    box.setVisible(match);
                    box.setManaged(match);
                }
            }
        }
    }

    private Label findFriendNameLabel(javafx.scene.Parent parent) {
        for (Node child : parent.getChildrenUnmodifiable()) {
            if (child instanceof Label lbl && "FRIEND_NAME".equals(lbl.getUserData())) {
                return lbl;
            }
            if (child instanceof javafx.scene.Parent nested) {
                Label found = findFriendNameLabel(nested);
                if (found != null) return found;
            }
        }
        return null;
    }
}
