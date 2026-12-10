package com.example.social_network_application.Client.Controller;

import com.example.social_network_application.Client.Config.ServerConfig;
import com.example.social_network_application.Client.Model.UserSession;
import com.example.social_network_application.Rmi.Client.ChatRmiClient;
import com.example.social_network_application.Rmi.Client.RmiMediaClient;
import com.example.social_network_application.Client.Service.ImageCache;
import com.example.social_network_application.Client.Service.VoiceRecorderService;
import com.example.social_network_application.Client.UI.ChatMessageRenderer;
import com.example.social_network_application.Client.UI.FriendListRenderer;
import com.example.social_network_application.Client.UI.ScrollPaneHelper;
import com.example.social_network_application.Client.Xu_Ly.Xu_Ly_SK;
import com.example.social_network_application.Util.Constants;
import com.example.social_network_application.Util.Protocol;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.stage.Stage;

import javax.sound.sampled.LineUnavailableException;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class Chat_App_Controller {
    @FXML
    private Label name_Client;
    @FXML
    private Label label_Name;
    @FXML
    private VBox client_List;
    @FXML
    private VBox chat_List;
    @FXML
    private VBox chat_List_All;
    @FXML
    private VBox chat_List_Add;
    @FXML
    private VBox chat_List_Trang_Ca_Nhan;
    @FXML
    private VBox vBox_Search_Friend;
    @FXML
    private VBox vBox_Suggest_Friend;
    @FXML
    private VBox vBox_Accept_Friend;
    @FXML
    private VBox vbox_List_Friend;
    @FXML
    private TextField txt_Content;
    @FXML
    private TextField txt_Search_Chat;
    @FXML
    private TextField searchFriendField;
    @FXML
    private ScrollPane scroll_All;
    @FXML
    private ScrollPane scroll_one;
    @FXML
    private ScrollPane scroll_Clients;
    @FXML
    private ScrollPane scroll_Posts;
    @FXML
    private ScrollPane scroll_Profile;
    @FXML
    private ScrollPane Scr;
    @FXML
    private ScrollPane scroll_Suggest;
    @FXML
    private ScrollPane scroll_Accept;
    @FXML
    private ScrollPane scroll_Friends;
    @FXML
    private Pane pane_Tin_Nhan;
    @FXML
    private Pane pane_Bai_Viet;
    @FXML
    private Pane pane_Trang_Ca_Nhan;
    @FXML
    private Pane pane_Friend;
    @FXML
    private ImageView image_Friend;
    @FXML
    private Button btn_Tin_Nhan;

    private Boolean tongRiengTu = true;
    private final VoiceRecorderService voiceRecorderService = new VoiceRecorderService();
    private ChatMessageRenderer messageRenderer;
    private FriendListRenderer friendListRenderer;
    private String SelectId;

    private String nameUser;
    private String idUser;
    private String urlAvatar;
    private ChatRmiClient socketClient;

    private final Map<String, String> clientMap = new HashMap<>();
    private final Map<String, String> friendAvatarMap = new HashMap<>();
    private final List<VBox> postList = new ArrayList<>();
    private final List<VBox> postListTcn = new ArrayList<>();
    private final Map<String, Xu_Ly_SK.PostViewHandle> feedPostHandles = new HashMap<>();
    private final Map<String, Xu_Ly_SK.PostViewHandle> profilePostHandles = new HashMap<>();
    private VBox addPostBox = null;

    private final Map<String, Boolean> friendStatusMap = new HashMap<>();
    private final Map<String, Integer> unreadCounts = new HashMap<>();

    public void initialize() {
        messageRenderer = new ChatMessageRenderer(chat_List, chat_List_All, voiceRecorderService);
        friendListRenderer = new FriendListRenderer(client_List, vbox_List_Friend, btn_Tin_Nhan);

        idUser = UserSession.getInstance().getUserId();
        nameUser = UserSession.getInstance().getName();
        urlAvatar = UserSession.getInstance().getUrlAvatar();

        name_Client.setText(nameUser);
        label_Name.setText("Chat Tổng");
        tongRiengTu = true;
        scroll_All.setVisible(true);
        scroll_one.setVisible(false);

        ScrollPaneHelper.configureMouseWheelScroll(scroll_one);
        ScrollPaneHelper.configureMouseWheelScroll(scroll_All);
        ScrollPaneHelper.configureMouseWheelScroll(scroll_Clients);
        ScrollPaneHelper.configureMouseWheelScroll(scroll_Posts);
        ScrollPaneHelper.configureMouseWheelScroll(scroll_Profile);
        ScrollPaneHelper.configureMouseWheelScroll(Scr);
        ScrollPaneHelper.configureMouseWheelScroll(scroll_Suggest);
        ScrollPaneHelper.configureMouseWheelScroll(scroll_Accept);
        ScrollPaneHelper.configureMouseWheelScroll(scroll_Friends);

        chat_List.heightProperty().addListener((obs, oldVal, newVal) -> {
            if (newVal.doubleValue() > oldVal.doubleValue()) {
                scroll_one.setVvalue(1.0);
            }
        });
        chat_List_All.heightProperty().addListener((obs, oldVal, newVal) -> {
            if (newVal.doubleValue() > oldVal.doubleValue()) {
                scroll_All.setVvalue(1.0);
            }
        });

        if (txt_Search_Chat != null) {
            txt_Search_Chat.textProperty().addListener((obs, oldVal, newVal) -> friendListRenderer.filterChatFriendList(newVal));
        }

        socketClient = new ChatRmiClient(createPacketListener());
        if (!socketClient.connect(
                ServerConfig.getHost(),
                ServerConfig.getRmiPort(),
                UserSession.getInstance().getSessionToken())) {
            displayMessage_user_other("Không thể kết nối tới RMI server!", false, true);
            return;
        }
        socketClient.sendInitialHandshake();
    }

    private void sendCommand(String... parts) throws IOException {
        socketClient.sendCommand(parts);
    }

    private ChatRmiClient.PacketListener createPacketListener() {
        return new ChatRmiClient.PacketListener() {
            @Override
            public void onFeedPosts(List<ChatRmiClient.PostPayload> posts) {
                List<ChatRmiClient.PostPayload> snapshot = posts != null ? new ArrayList<>(posts) : List.of();
                Platform.runLater(() -> {
                    List<VBox> newPosts = new ArrayList<>();
                    Map<String, Xu_Ly_SK.PostViewHandle> newHandles = new HashMap<>();
                    Xu_Ly_SK.PostActions actions = createPostActions();
                    for (ChatRmiClient.PostPayload post : snapshot) {
                        List<Xu_Ly_SK.CommentItem> comments = mapComments(post.comments());
                        Xu_Ly_SK.PostViewHandle handle = Xu_Ly_SK.createPostView(
                                post.postId(), post.authorId(), idUser, post.username(), post.avatarUrl(),
                                post.content(), post.createdAt(), post.picture(),
                                Constants.HOME_POST_IMAGE_WIDTH, comments, actions
                        );
                        newHandles.put(post.postId(), handle);
                        newPosts.add(handle.getPostBox());
                    }
                    postList.clear();
                    postList.addAll(newPosts);
                    feedPostHandles.clear();
                    feedPostHandles.putAll(newHandles);
                    chat_List_Add.getChildren().setAll(postList);
                    if (postList.isEmpty()) {
                        chat_List_Add.getChildren().add(new Label("Chưa có bài viết nào."));
                    }
                });
            }

            @Override
            public void onProfilePosts(List<ChatRmiClient.PostPayload> posts) {
                List<ChatRmiClient.PostPayload> snapshot = posts != null ? new ArrayList<>(posts) : List.of();
                Platform.runLater(() -> {
                    List<VBox> newPosts = new ArrayList<>();
                    Map<String, Xu_Ly_SK.PostViewHandle> newHandles = new HashMap<>();
                    Xu_Ly_SK.PostActions actions = createPostActions();
                    for (ChatRmiClient.PostPayload post : snapshot) {
                        List<Xu_Ly_SK.CommentItem> comments = mapComments(post.comments());
                        Xu_Ly_SK.PostViewHandle handle = Xu_Ly_SK.createPostView(
                                post.postId(), post.authorId(), idUser, post.username(), post.avatarUrl(),
                                post.content(), post.createdAt(), post.picture(),
                                Constants.PROFILE_POST_IMAGE_WIDTH, comments, actions
                        );
                        newHandles.put(post.postId(), handle);
                        newPosts.add(handle.getPostBox());
                    }
                    postListTcn.clear();
                    postListTcn.addAll(newPosts);
                    profilePostHandles.clear();
                    profilePostHandles.putAll(newHandles);
                    updatePersonalPage();
                });
            }

            @Override
            public void onPostEdited(String postId, String newContent, String newImageUrl) {
                Platform.runLater(() -> {
                    Xu_Ly_SK.PostViewHandle feedHandle = feedPostHandles.get(postId);
                    if (feedHandle != null) {
                        feedHandle.updateContentAndImage(newContent, newImageUrl);
                    }
                    Xu_Ly_SK.PostViewHandle profileHandle = profilePostHandles.get(postId);
                    if (profileHandle != null) {
                        profileHandle.updateContentAndImage(newContent, newImageUrl);
                    }
                });
            }

            @Override
            public void onPostDeleted(String postId) {
                Platform.runLater(() -> {
                    Xu_Ly_SK.PostViewHandle feedHandle = feedPostHandles.remove(postId);
                    if (feedHandle != null) {
                        postList.remove(feedHandle.getPostBox());
                        chat_List_Add.getChildren().remove(feedHandle.getPostBox());
                        if (postList.isEmpty()) {
                            chat_List_Add.getChildren().add(new Label("Chưa có bài viết nào."));
                        }
                    }
                    Xu_Ly_SK.PostViewHandle profileHandle = profilePostHandles.remove(postId);
                    if (profileHandle != null) {
                        postListTcn.remove(profileHandle.getPostBox());
                        updatePersonalPage();
                    }
                });
            }

            @Override
            public void onNewComment(String postId, String commentId, String userId, String username, String avatarUrl, String content, String createdAt) {
                Xu_Ly_SK.CommentItem item = new Xu_Ly_SK.CommentItem(
                        commentId, userId, username, avatarUrl, content, createdAt
                );
                boolean expand = userId.equals(idUser);
                Platform.runLater(() -> {
                    Xu_Ly_SK.PostViewHandle feedHandle = feedPostHandles.get(postId);
                    if (feedHandle != null) {
                        feedHandle.addComment(item, expand);
                    }
                    Xu_Ly_SK.PostViewHandle profileHandle = profilePostHandles.get(postId);
                    if (profileHandle != null) {
                        profileHandle.addComment(item, expand);
                    }
                });
            }

            @Override
            public void onFriendList(List<ChatRmiClient.FriendEntry> friends) {
                Map<String, String> newClientMap = new HashMap<>();
                Map<String, String> newAvatarMap = new HashMap<>();
                Map<String, Boolean> newStatusMap = new HashMap<>();
                for (ChatRmiClient.FriendEntry f : friends) {
                    newClientMap.put(f.id(), f.name());
                    newAvatarMap.put(f.id(), f.avatarUrl());
                    newStatusMap.put(f.id(), f.online());
                }
                Platform.runLater(() -> {
                    clientMap.clear();
                    clientMap.putAll(newClientMap);
                    friendAvatarMap.clear();
                    friendAvatarMap.putAll(newAvatarMap);
                    friendStatusMap.clear();
                    friendStatusMap.putAll(newStatusMap);
                    client_List.getChildren().clear();
                    vbox_List_Friend.getChildren().clear();

                    for (ChatRmiClient.FriendEntry f : friends) {
                        String friendId = f.id();
                        String friendName = f.name();
                        String avatarUrl = f.avatarUrl();
                        boolean isOnline = f.online();

                        int unread = unreadCounts.getOrDefault(friendId, 0);
                        HBox chatFriendBox = friendListRenderer.createChatFriendRow(
                                friendId, friendName, avatarUrl, isOnline, unread,
                                () -> openPrivateChat(friendId, friendName)
                        );
                        client_List.getChildren().add(chatFriendBox);

                        HBox friendBox = friendListRenderer.createFriendDirectoryRow(
                                friendId, friendName, avatarUrl, isOnline,
                                () -> {
                                    pane_Friend.setVisible(false);
                                    pane_Tin_Nhan.setVisible(true);
                                    openPrivateChat(friendId, friendName);
                                },
                                () -> {
                                    try {
                                        sendCommand(Protocol.REMOVE_FRIEND, friendId);
                                    } catch (IOException ex) {
                                        displayMessage_user_other("Lỗi hủy kết bạn!", false, false);
                                    }
                                }
                        );
                        vbox_List_Friend.getChildren().add(friendBox);
                    }

                    if (txt_Search_Chat != null && !txt_Search_Chat.getText().isEmpty()) {
                        friendListRenderer.filterChatFriendList(txt_Search_Chat.getText());
                    }
                    friendListRenderer.updateTinNhanButtonBadge(unreadCounts);
                });
            }

            @Override
            public void onFriendStatus(String friendId, boolean isOnline) {
                Platform.runLater(() -> {
                    friendStatusMap.put(friendId, isOnline);
                    friendListRenderer.updateFriendStatus(friendId, isOnline);
                });
            }

            @Override
            public void onFriendAccepted(String friendId, String friendName) {
                try {
                    sendCommand(Protocol.GET_FRIENDS);
                    sendCommand(Protocol.GET_SUGGESTED_FRIENDS);
                } catch (IOException ex) {
                    System.err.println("[CLIENT] Lỗi tải lại bạn bè sau khi chấp nhận: " + ex.getMessage());
                }
            }

            @Override
            public void onFriendRemoved(String friendId, String friendName) {
                Platform.runLater(() -> {
                    clientMap.remove(friendId);
                    friendAvatarMap.remove(friendId);
                    friendStatusMap.remove(friendId);
                    client_List.getChildren().removeIf(node -> friendId.equals(node.getUserData()));
                    vbox_List_Friend.getChildren().removeIf(node -> friendId.equals(node.getUserData()));
                    if (friendId.equals(SelectId)) {
                        SelectId = null;
                        chat_List.getChildren().clear();
                        All();
                    }
                });
            }

            @Override
            public void onSearchResults(List<ChatRmiClient.UserSummary> users) {
                Platform.runLater(() -> {
                    vBox_Search_Friend.getChildren().clear();
                    if (users.isEmpty()) {
                        vBox_Search_Friend.getChildren().add(new Label("Không tìm thấy người dùng phù hợp."));
                        return;
                    }
                    for (ChatRmiClient.UserSummary u : users) {
                        vBox_Search_Friend.getChildren().add(createAddFriendRow(u.id(), u.name(), u.avatarUrl()));
                    }
                });
            }

            @Override
            public void onSuggestedFriends(List<ChatRmiClient.UserSummary> users) {
                Platform.runLater(() -> {
                    if (vBox_Suggest_Friend == null) return;
                    vBox_Suggest_Friend.getChildren().clear();
                    if (users.isEmpty()) {
                        vBox_Suggest_Friend.getChildren().add(new Label("Không có đề xuất kết bạn mới."));
                        return;
                    }
                    for (ChatRmiClient.UserSummary u : users) {
                        vBox_Suggest_Friend.getChildren().add(createAddFriendRow(u.id(), u.name(), u.avatarUrl()));
                    }
                });
            }

            @Override
            public void onNewFriendRequest(String requesterId, String requesterName, String requesterAvatar) {
                Platform.runLater(() -> vBox_Accept_Friend.getChildren().add(createFriendRequestRow(requesterId, requesterName, requesterAvatar)));
            }

            @Override
            public void onFriendRequests(List<ChatRmiClient.UserSummary> requests) {
                Platform.runLater(() -> {
                    vBox_Accept_Friend.getChildren().clear();
                    for (ChatRmiClient.UserSummary r : requests) {
                        vBox_Accept_Friend.getChildren().add(createFriendRequestRow(r.id(), r.name(), r.avatarUrl()));
                    }
                });
            }

            @Override
            public void onPrivateText(String senderId, String senderName, String msg) {
                boolean isSender = senderId.equals(idUser);
                Platform.runLater(() -> handleIncomingPrivateMessage(
                        senderId,
                        () -> displayMessage_user_other(msg, isSender, false)
                ));
            }

            @Override
            public void onMessageHistory(String partnerId, List<ChatRmiClient.HistoryMessage> messages, boolean error) {
                if (!error) {
                    Platform.runLater(() -> {
                        if (Boolean.TRUE.equals(tongRiengTu) || !partnerId.equals(SelectId)) {
                            return;
                        }
                        chat_List.getChildren().clear();
                        for (ChatRmiClient.HistoryMessage m : messages) {
                            boolean isSender = m.senderId().equals(idUser);
                            switch (m.msgType()) {
                                case Protocol.MESSAGE -> messageRenderer.displayText(new String(m.content(), StandardCharsets.UTF_8), isSender, false);
                                case Protocol.IMAGE -> messageRenderer.displayImage(m.fileName(), m.content(), isSender, false);
                                case Protocol.FILE -> messageRenderer.displayFileMessage(m.fileName(), m.content(), isSender, false);
                                case Protocol.VOICE -> messageRenderer.displayVoice(m.fileName(), m.content(), isSender, false);
                            }
                        }
                        if (messages.isEmpty()) {
                            messageRenderer.displayEmptyChatPlaceholder();
                        }
                    });
                } else {
                    Platform.runLater(() -> displayMessage_user_other("Lỗi tải lịch sử tin nhắn!", false, false));
                }
            }

            @Override
            public void onPrivateImage(String senderId, String senderName, String imageName, byte[] imageData) {
                boolean isSender = senderId.equals(idUser);
                Platform.runLater(() -> handleIncomingPrivateMessage(
                        senderId,
                        () -> messageRenderer.displayImage(imageName, imageData, isSender, false)
                ));
            }

            @Override
            public void onPublicImage(String senderName, String imageName, byte[] imageData) {
                Platform.runLater(() -> messageRenderer.displayImage(imageName, imageData, senderName.equals(nameUser), true));
            }

            @Override
            public void onPrivateFile(String senderId, String senderName, String fileName, byte[] fileData) {
                boolean isSender = senderId.equals(idUser);
                Platform.runLater(() -> handleIncomingPrivateMessage(
                        senderId,
                        () -> messageRenderer.displayFileMessage(fileName, fileData, isSender, false)
                ));
            }

            @Override
            public void onPublicFile(String senderName, String fileName, byte[] fileData) {
                Platform.runLater(() -> messageRenderer.displayFileMessage(fileName, fileData, senderName.equals(nameUser), true));
            }

            @Override
            public void onPrivateVoice(String senderId, String senderName, String voiceName, byte[] voiceData) {
                boolean isSender = senderId.equals(idUser);
                Platform.runLater(() -> handleIncomingPrivateMessage(
                        senderId,
                        () -> messageRenderer.displayVoice(voiceName, voiceData, isSender, false)
                ));
            }

            @Override
            public void onPublicVoice(String senderName, String voiceName, byte[] voiceData) {
                Platform.runLater(() -> messageRenderer.displayVoice(voiceName, voiceData, senderName.equals(nameUser), true));
            }

            @Override
            public void onPublicText(String senderId, String content) {
                Platform.runLater(() -> displayMessage_user_other(content, senderId.equals(idUser), true));
            }

            @Override
            public void onPublicEmoji(String senderName, String emoji) {
                Platform.runLater(() -> displayMessage_user_other(senderName + ": " + emoji, senderName.equals(nameUser), true));
            }

            @Override
            public void onServerError(String errMsg) {
                Platform.runLater(() -> displayMessage_user_other("Lỗi server: " + errMsg, false, tongRiengTu));
            }

            @Override
            public void onConnectionLost() {
                stop();
            }
        };
    }

    private List<Xu_Ly_SK.CommentItem> mapComments(List<ChatRmiClient.CommentPayload> payloads) {
        List<Xu_Ly_SK.CommentItem> comments = new ArrayList<>();
        for (ChatRmiClient.CommentPayload c : payloads) {
            comments.add(new Xu_Ly_SK.CommentItem(c.id(), "", c.username(), c.avatarUrl(), c.content(), c.createdAt()));
        }
        return comments;
    }

    private HBox createAddFriendRow(String targetId, String targetName, String avatarUrl) {
        return friendListRenderer.createAddFriendRow(
                targetId, targetName, avatarUrl,
                id -> sendCommand(Protocol.ADD_FRIEND, id),
                msg -> displayMessage_user_other(msg, false, false)
        );
    }

    private HBox createFriendRequestRow(String requesterId, String requesterName, String avatarUrl) {
        return friendListRenderer.createFriendRequestRow(
                requesterId, requesterName, avatarUrl, vBox_Accept_Friend,
                id -> sendCommand(Protocol.ACCEPT_FRIEND, id),
                id -> sendCommand(Protocol.REJECT_FRIEND, id),
                msg -> displayMessage_user_other(msg, false, false)
        );
    }

    private void handleIncomingPrivateMessage(String senderId, Runnable renderAction) {
        if (!Boolean.TRUE.equals(tongRiengTu) && SelectId != null && senderId.equals(SelectId)) {
            messageRenderer.clearEmptyChatPlaceholder();
            renderAction.run();
        } else if (!senderId.equals(idUser)) {
            int newCount = unreadCounts.merge(senderId, 1, Integer::sum);
            friendListRenderer.updateFriendUnreadBadge(senderId, newCount, true);
            friendListRenderer.updateTinNhanButtonBadge(unreadCounts);
        }
    }

    private void openPrivateChat(String friendId, String friendName) {
        scroll_All.setVisible(false);
        scroll_one.setVisible(true);
        tongRiengTu = false;
        SelectId = friendId;
        label_Name.setText(friendName);

        unreadCounts.remove(friendId);
        friendListRenderer.updateFriendUnreadBadge(friendId, 0, false);
        friendListRenderer.updateTinNhanButtonBadge(unreadCounts);
        chat_List.getChildren().clear();

        friendListRenderer.applyFriendHeaderAvatar(image_Friend, friendAvatarMap.get(friendId));

        try {
            sendCommand(Protocol.GET_MESSAGES, SelectId);
            System.out.println("[CLIENT] Gửi GET_MESSAGES cho " + SelectId);
        } catch (IOException e) {
            displayMessage_user_other("Lỗi gửi yêu cầu tin nhắn!", false, false);
        }
    }

    @FXML
    private void sentContent() {
        if (!isSocketValid()) {
            displayMessage_user_other("Mất kết nối với server!", false, tongRiengTu);
            return;
        }
        String content = txt_Content.getText();
        if (content == null || content.trim().isEmpty()) {
            return;
        }
        if (!tongRiengTu && SelectId == null) {
            displayMessage_user_other("Vui lòng chọn người nhận!", false, false);
            return;
        }
        try {
            if (!tongRiengTu) {
                sendCommand(Protocol.MESSAGE, SelectId, content);
                messageRenderer.clearEmptyChatPlaceholder();
                displayMessage_user_other(content, true, false);
            } else {
                sendCommand(Protocol.TONG, content);
                displayMessage_user_other(content, true, true);
            }
            txt_Content.clear();
        } catch (IOException e) {
            displayMessage_user_other("Lỗi gửi tin nhắn: " + e.getMessage(), false, tongRiengTu);
        }
    }

    @FXML
    private void All() {
        scroll_one.setVisible(false);
        scroll_All.setVisible(true);
        tongRiengTu = true;
        SelectId = null;
        label_Name.setText("Chat Tổng");
        image_Friend.setImage(null);
        image_Friend.setClip(null);
    }

    private void displayMessage_user_other(String messageText, boolean isSender, boolean isPublic) {
        messageRenderer.displayText(messageText, isSender, isPublic);
    }

    @FXML
    public void clickIconPicture() {
        boolean sendPublic = Boolean.TRUE.equals(tongRiengTu);
        String targetId = SelectId;
        if (!sendPublic && targetId == null) {
            displayMessage_user_other("Vui lòng chọn người nhận!", false, false);
            return;
        }
        if (!isSocketValid()) {
            displayMessage_user_other("Mất kết nối với server!", false, sendPublic);
            return;
        }
        FileChooser fileChooser = new FileChooser();
        fileChooser.getExtensionFilters().addAll(
                new FileChooser.ExtensionFilter("Image Files", "*.png", "*.jpg", "*.jpeg", "*.gif")
        );
        File file = fileChooser.showOpenDialog(null);
        if (file != null) {
            if (file.length() > Constants.MAX_FILE_SIZE) {
                displayMessage_user_other("Ảnh quá lớn! Vui lòng chọn ảnh nhỏ hơn 10MB.", false, sendPublic);
                return;
            }
            new Thread(() -> {
                try {
                    byte[] imageData;
                    try (FileInputStream fis = new FileInputStream(file)) {
                        imageData = fis.readAllBytes();
                    }
                    socketClient.sendMedia(sendPublic, Protocol.TONG_IMAGE, Protocol.IMAGE, targetId, file.getName(), imageData);
                    Platform.runLater(() -> {
                        if (!sendPublic && targetId.equals(SelectId) && !Boolean.TRUE.equals(tongRiengTu)) {
                            messageRenderer.clearEmptyChatPlaceholder();
                            messageRenderer.displayImage(file.getName(), imageData, true, false);
                        } else if (sendPublic && Boolean.TRUE.equals(tongRiengTu)) {
                            messageRenderer.displayImage(file.getName(), imageData, true, true);
                        }
                    });
                } catch (IOException e) {
                    Platform.runLater(() -> displayMessage_user_other("Lỗi gửi ảnh!", false, sendPublic));
                    e.printStackTrace();
                }
            }).start();
        }
    }

    @FXML
    public void clickIconFile() {
        boolean sendPublic = Boolean.TRUE.equals(tongRiengTu);
        String targetId = SelectId;
        if (!sendPublic && targetId == null) {
            displayMessage_user_other("Vui lòng chọn người nhận!", false, false);
            return;
        }
        if (!isSocketValid()) {
            displayMessage_user_other("Mất kết nối với server!", false, sendPublic);
            return;
        }
        FileChooser fileChooser = new FileChooser();
        fileChooser.setTitle("Chọn file để gửi");
        File file = fileChooser.showOpenDialog(null);
        if (file != null) {
            if (file.length() > Constants.MAX_FILE_SIZE) {
                displayMessage_user_other("File quá lớn! Vui lòng chọn file nhỏ hơn 10MB.", false, sendPublic);
                return;
            }
            new Thread(() -> {
                try {
                    byte[] fileData;
                    try (FileInputStream fis = new FileInputStream(file)) {
                        fileData = fis.readAllBytes();
                    }
                    socketClient.sendMedia(sendPublic, Protocol.TONG_FILE, Protocol.FILE, targetId, file.getName(), fileData);
                    Platform.runLater(() -> {
                        if (!sendPublic && targetId.equals(SelectId) && !Boolean.TRUE.equals(tongRiengTu)) {
                            messageRenderer.clearEmptyChatPlaceholder();
                            messageRenderer.displayFileMessage(file.getName(), fileData, true, false);
                        } else if (sendPublic && Boolean.TRUE.equals(tongRiengTu)) {
                            messageRenderer.displayFileMessage(file.getName(), fileData, true, true);
                        }
                    });
                } catch (IOException e) {
                    Platform.runLater(() -> displayMessage_user_other("Lỗi gửi file!", false, sendPublic));
                    e.printStackTrace();
                }
            }).start();
        }
    }

    @FXML
    public void clickIconVoice() {
        boolean sendPublic = Boolean.TRUE.equals(tongRiengTu);
        String targetId = SelectId;
        if (!sendPublic && targetId == null) {
            displayMessage_user_other("Vui lòng chọn người nhận!", false, false);
            return;
        }
        if (!isSocketValid()) {
            displayMessage_user_other("Mất kết nối với server!", false, sendPublic);
            return;
        }
        if (!voiceRecorderService.isRecording()) {
            try {
                voiceRecorderService.startRecording();
                Platform.runLater(() -> displayMessage_user_other("Đang ghi âm... (Nhấn micro lần nữa để gửi)", false, sendPublic));
            } catch (LineUnavailableException e) {
                Platform.runLater(() -> displayMessage_user_other("Không thể truy cập microphone!", false, sendPublic));
                e.printStackTrace();
            }
        } else {
            byte[] wavData = voiceRecorderService.stopRecordingToWavBytes();
            if (wavData.length > 0) {
                new Thread(() -> {
                    try {
                        if (wavData.length > Constants.MAX_FILE_SIZE) {
                            Platform.runLater(() -> displayMessage_user_other("Ghi âm quá lớn! Vui lòng ghi âm ngắn hơn.", false, sendPublic));
                            return;
                        }
                        String fileName = "voice_" + LocalDateTime.now().toString().replace(":", "-") + ".wav";
                        socketClient.sendMedia(sendPublic, Protocol.TONG_VOICE, Protocol.VOICE, targetId, fileName, wavData);
                        Platform.runLater(() -> {
                            if (!sendPublic && targetId.equals(SelectId) && !Boolean.TRUE.equals(tongRiengTu)) {
                                messageRenderer.clearEmptyChatPlaceholder();
                                messageRenderer.displayVoice(fileName, wavData, true, false);
                            } else if (sendPublic && Boolean.TRUE.equals(tongRiengTu)) {
                                messageRenderer.displayVoice(fileName, wavData, true, true);
                            }
                        });
                    } catch (IOException e) {
                        Platform.runLater(() -> displayMessage_user_other("Lỗi gửi ghi âm!", false, sendPublic));
                        e.printStackTrace();
                    }
                }).start();
            } else {
                Platform.runLater(() -> displayMessage_user_other("Ghi âm không thành công!", false, sendPublic));
            }
        }
    }

    public void stop() {
        voiceRecorderService.cancelRecording();
        if (socketClient != null) {
            socketClient.disconnect();
        }
    }

    @FXML
    private void dang_Xuat() {
        stop();
        UserSession.getInstance().clear();
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/com/example/social_network_application/Login.fxml"));
            Parent root = loader.load();
            Scene scene = new Scene(root, 900, 600);
            scene.getStylesheets().add(getClass().getResource("/com/example/social_network_application/login.css").toExternalForm());
            Stage stage = (Stage) name_Client.getScene().getWindow();
            stage.setScene(scene);
            stage.setTitle("LOGIN your acount");
            stage.setOnCloseRequest(null);
            stage.centerOnScreen();
            stage.show();
        } catch (IOException e) {
            e.printStackTrace();
            ChatMessageRenderer.showFxAlert(Alert.AlertType.ERROR, "Lỗi khi đăng xuất: " + e.getMessage());
        }
    }

    @FXML
    private void ban_Be() {
        pane_Bai_Viet.setVisible(false);
        pane_Trang_Ca_Nhan.setVisible(false);
        pane_Tin_Nhan.setVisible(false);
        pane_Friend.setVisible(true);
        try {
            sendCommand(Protocol.GET_FRIENDS);
            loadFriendRequests();
            loadSuggestedFriends();
        } catch (IOException e) {
            displayMessage_user_other("Lỗi lấy danh sách bạn bè!", false, false);
        }
    }

    @FXML
    private void loadSuggestedFriends() {
        if (!isSocketValid()) return;
        try {
            sendCommand(Protocol.GET_SUGGESTED_FRIENDS);
        } catch (IOException e) {
            displayMessage_user_other("Lỗi lấy danh sách đề xuất bạn bè!", false, false);
        }
    }

    @FXML
    private void tin_Nhan() {
        pane_Bai_Viet.setVisible(false);
        pane_Trang_Ca_Nhan.setVisible(false);
        pane_Friend.setVisible(false);
        pane_Tin_Nhan.setVisible(true);
    }

    @FXML
    private void bai_Viet() {
        pane_Tin_Nhan.setVisible(false);
        pane_Friend.setVisible(false);
        pane_Trang_Ca_Nhan.setVisible(false);
        pane_Bai_Viet.setVisible(true);
        if (!isSocketValid()) {
            Platform.runLater(() -> displayMessage_user_other("Mất kết nối với server! Đang thử kết nối lại...", false, false));
            return;
        }
        new Thread(() -> {
            try {
                sendCommand(Protocol.GET_POST);
            } catch (IOException e) {
                Platform.runLater(() -> displayMessage_user_other("Lỗi gửi yêu cầu bài viết: " + e.getMessage(), false, false));
                e.printStackTrace();
            }
        }).start();
    }

    private boolean isSocketValid() {
        return socketClient != null && socketClient.isConnected();
    }

    VBox profilepage;

    @FXML
    private void trang_Ca_Nhan() {
        if (!isSocketValid()) {
            Platform.runLater(() -> displayMessage_user_other("Mất kết nối với server! Đang thử kết nối lại...", false, false));
            return;
        }
        new Thread(() -> {
            try {
                sendCommand(Protocol.POST_TCN);
            } catch (IOException e) {
                Platform.runLater(() -> displayMessage_user_other("Lỗi gửi yêu cầu bài viết: " + e.getMessage(), false, false));
                e.printStackTrace();
            }
        }).start();
        pane_Bai_Viet.setVisible(false);
        pane_Friend.setVisible(false);
        pane_Tin_Nhan.setVisible(false);
        pane_Trang_Ca_Nhan.setVisible(true);
        updatePersonalPage();
    }

    private void updatePersonalPage() {
        String email = UserSession.getInstance().getEmail();
        profilepage = Xu_Ly_SK.createProfilePage(
                nameUser,
                urlAvatar,
                email != null ? email : "",
                postListTcn,
                this::dang_Xuat
        );
        Platform.runLater(() -> {
            chat_List_Trang_Ca_Nhan.getChildren().clear();
            chat_List_Trang_Ca_Nhan.getChildren().add(profilepage);
            if (addPostBox != null) {
                chat_List_Trang_Ca_Nhan.getChildren().add(0, addPostBox);
            }
            if (postListTcn.isEmpty()) {
                chat_List_Trang_Ca_Nhan.getChildren().add(new Label("Chưa có bài viết nào."));
            }
        });
    }

    @FXML
    private void them_Bai_Viet() {
        if (addPostBox == null) {
            addPostBox = Xu_Ly_SK.createAddPostBox(postList, chat_List_Trang_Ca_Nhan, nameUser, idUser, urlAvatar != null ? urlAvatar : "", this);
            addPostBox.setStyle("-fx-background-color: #1F1F1F; -fx-border-color: #ccc; -fx-border-radius: 5;");
            chat_List_Trang_Ca_Nhan.getChildren().add(0, addPostBox);
        } else {
            addPostBox.setVisible(!addPostBox.isVisible());
            addPostBox.setManaged(addPostBox.isVisible());
        }
        System.out.println("[CLIENT] addPostBox visible: " + addPostBox.isVisible());
    }

    private Xu_Ly_SK.PostActions createPostActions() {
        return new Xu_Ly_SK.PostActions() {
            @Override
            public void onSendComment(String postId, String content) {
                sendComment(postId, content);
            }

            @Override
            public void onEditPost(String postId, String newContent, String newImageUrl) {
                sendEditPost(postId, newContent, newImageUrl);
            }

            @Override
            public void onDeletePost(String postId) {
                sendDeletePost(postId);
            }
        };
    }

    public void sendComment(String postId, String content) {
        if (!isSocketValid() || postId == null || postId.isEmpty() || content == null || content.trim().isEmpty()) {
            return;
        }
        new Thread(() -> {
            try {
                sendCommand(Protocol.ADD_COMMENT, postId, content.trim());
            } catch (IOException e) {
                Platform.runLater(() -> ChatMessageRenderer.showFxAlert(Alert.AlertType.ERROR, "Không thể gửi bình luận: " + e.getMessage()));
                e.printStackTrace();
            }
        }).start();
    }

    public void sendEditPost(String postId, String newContent, String newImageUrl) {
        if (!isSocketValid() || postId == null || postId.isEmpty() || newContent == null || newContent.trim().isEmpty()) {
            return;
        }
        new Thread(() -> {
            try {
                String finalImageRef = newImageUrl != null ? newImageUrl.trim() : "";
                if (!finalImageRef.isEmpty() && !ImageCache.isServerMediaId(finalImageRef)) {
                    File localImg = new File(finalImageRef);
                    if (localImg.exists() && localImg.isFile()) {
                        RmiMediaClient.UploadResult up = new RmiMediaClient().uploadImage(
                                UserSession.getInstance().getSessionToken(), localImg);
                        if (!up.ok()) {
                            Platform.runLater(() -> ChatMessageRenderer.showFxAlert(Alert.AlertType.ERROR, up.message()));
                            return;
                        }
                        finalImageRef = up.mediaId();
                    }
                }
                sendCommand(Protocol.EDIT_POST, postId, newContent.trim(), finalImageRef);
            } catch (IOException e) {
                Platform.runLater(() -> ChatMessageRenderer.showFxAlert(Alert.AlertType.ERROR, "Không thể cập nhật bài viết: " + e.getMessage()));
                e.printStackTrace();
            }
        }).start();
    }

    public void sendDeletePost(String postId) {
        if (!isSocketValid() || postId == null || postId.isEmpty()) {
            return;
        }
        new Thread(() -> {
            try {
                sendCommand(Protocol.DELETE_POST, postId);
            } catch (IOException e) {
                Platform.runLater(() -> ChatMessageRenderer.showFxAlert(Alert.AlertType.ERROR, "Không thể xóa bài viết: " + e.getMessage()));
                e.printStackTrace();
            }
        }).start();
    }

    public void sendPost(String content, String picture, String time) throws IOException {
        socketClient.sendPost(idUser, nameUser, urlAvatar, content, picture, time);
    }

    @FXML
    private void searchFriends() {
        String query = searchFriendField.getText().trim();
        if (query.isEmpty()) return;
        try {
            sendCommand(Protocol.SEARCH_USERS, query);
        } catch (IOException e) {
            displayMessage_user_other("Lỗi tìm kiếm người dùng!", false, false);
        }
    }

    private void loadFriendRequests() {
        try {
            sendCommand(Protocol.GET_FRIEND_REQUESTS);
        } catch (IOException e) {
            displayMessage_user_other("Lỗi lấy danh sách lời mời kết bạn!", false, false);
        }
    }
}
