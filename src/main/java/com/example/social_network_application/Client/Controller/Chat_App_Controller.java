package com.example.social_network_application.Client.Controller;

import com.example.social_network_application.Client.Model.UserSession;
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
import java.io.*;
import java.net.Socket;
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
    private Socket socket;
    private DataInputStream input;
    private DataOutputStream out;
    private volatile boolean running = true;
    private final Object outLock = new Object();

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

        try {
            socket = new Socket(Constants.DEFAULT_HOST, Constants.PORT);
            input = new DataInputStream(socket.getInputStream());
            out = new DataOutputStream(socket.getOutputStream());
        } catch (Exception e) {
            System.err.println("[CLIENT] Không thể kết nối tới server localhost:1234. Hãy chạy Server trước!");
            e.printStackTrace();
            return;
        }
        try {
            synchronized (outLock) {
                out.writeUTF(idUser != null ? idUser : "");
                out.writeUTF(nameUser != null ? nameUser : "");
                out.writeUTF(Protocol.GET_FRIENDS);
                out.writeUTF(Protocol.GET_SUGGESTED_FRIENDS);
                out.flush();
            }
        } catch (IOException e) {
            throw new RuntimeException(e);
        }

        Thread receiverThread = new Thread(this::receiveLoop);
        receiverThread.setDaemon(true);
        receiverThread.start();
    }

    private void sendCommand(String... parts) throws IOException {
        synchronized (outLock) {
            for (String part : parts) {
                out.writeUTF(part != null ? part : "");
            }
            out.flush();
        }
    }

    private void receiveLoop() {
        try {
            while (running && socket != null && !socket.isClosed() && socket.isConnected()) {
                String type = input.readUTF();
                switch (type) {
                    case Protocol.POST: {
                        int count = input.readInt();
                        List<VBox> newPosts = new ArrayList<>();
                        Map<String, Xu_Ly_SK.PostViewHandle> newHandles = new HashMap<>();
                        Xu_Ly_SK.PostActions actions = createPostActions();
                        System.out.println("[CLIENT] Nhận POST, count: " + count);
                        for (int i = 0; i < count; i++) {
                            String postId = input.readUTF();
                            String postAuthorId = input.readUTF();
                            String name = input.readUTF();
                            String avatar = input.readUTF();
                            String content = input.readUTF();
                            String picture = input.readUTF();
                            String thoiGian = input.readUTF();
                            int commentCount = input.readInt();
                            List<Xu_Ly_SK.CommentItem> comments = new ArrayList<>();
                            for (int j = 0; j < commentCount; j++) {
                                String cId = input.readUTF();
                                String cName = input.readUTF();
                                String cAvatar = input.readUTF();
                                String cContent = input.readUTF();
                                String cTime = input.readUTF();
                                comments.add(new Xu_Ly_SK.CommentItem(cId, "", cName, cAvatar, cContent, cTime));
                            }
                            Xu_Ly_SK.PostViewHandle handle = Xu_Ly_SK.createPostView(
                                    postId, postAuthorId, idUser, name, avatar, content, thoiGian, picture,
                                    Constants.HOME_POST_IMAGE_WIDTH, comments, actions
                            );
                            newHandles.put(postId, handle);
                            newPosts.add(handle.getPostBox());
                        }
                        Platform.runLater(() -> {
                            postList.clear();
                            postList.addAll(newPosts);
                            feedPostHandles.clear();
                            feedPostHandles.putAll(newHandles);
                            chat_List_Add.getChildren().setAll(postList);
                            if (postList.isEmpty()) {
                                chat_List_Add.getChildren().add(new Label("Chưa có bài viết nào."));
                            }
                        });
                        break;
                    }
                    case Protocol.POST_TCN: {
                        int count = input.readInt();
                        List<VBox> newPosts = new ArrayList<>();
                        Map<String, Xu_Ly_SK.PostViewHandle> newHandles = new HashMap<>();
                        Xu_Ly_SK.PostActions actions = createPostActions();
                        System.out.println("[CLIENT] Nhận POST_TCN, count: " + count);
                        for (int i = 0; i < count; i++) {
                            String postId = input.readUTF();
                            String postAuthorId = input.readUTF();
                            String name = input.readUTF();
                            String avatar = input.readUTF();
                            String content = input.readUTF();
                            String picture = input.readUTF();
                            String thoiGian = input.readUTF();
                            int commentCount = input.readInt();
                            List<Xu_Ly_SK.CommentItem> comments = new ArrayList<>();
                            for (int j = 0; j < commentCount; j++) {
                                String cId = input.readUTF();
                                String cName = input.readUTF();
                                String cAvatar = input.readUTF();
                                String cContent = input.readUTF();
                                String cTime = input.readUTF();
                                comments.add(new Xu_Ly_SK.CommentItem(cId, "", cName, cAvatar, cContent, cTime));
                            }
                            Xu_Ly_SK.PostViewHandle handle = Xu_Ly_SK.createPostView(
                                    postId, postAuthorId, idUser, name, avatar, content, thoiGian, picture,
                                    Constants.PROFILE_POST_IMAGE_WIDTH, comments, actions
                            );
                            newHandles.put(postId, handle);
                            newPosts.add(handle.getPostBox());
                        }
                        Platform.runLater(() -> {
                            postListTcn.clear();
                            postListTcn.addAll(newPosts);
                            profilePostHandles.clear();
                            profilePostHandles.putAll(newHandles);
                            updatePersonalPage();
                        });
                        break;
                    }
                    case Protocol.POST_EDITED: {
                        String postId = input.readUTF();
                        String newContent = input.readUTF();
                        String newImageUrl = input.readUTF();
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
                        break;
                    }
                    case Protocol.POST_DELETED: {
                        String postId = input.readUTF();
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
                        break;
                    }
                    case Protocol.NEW_COMMENT: {
                        String postId = input.readUTF();
                        String commentId = input.readUTF();
                        String commentUserId = input.readUTF();
                        String commentUsername = input.readUTF();
                        String commentAvatar = input.readUTF();
                        String commentContent = input.readUTF();
                        String commentTime = input.readUTF();
                        Xu_Ly_SK.CommentItem item = new Xu_Ly_SK.CommentItem(
                                commentId, commentUserId, commentUsername, commentAvatar, commentContent, commentTime
                        );
                        boolean expand = commentUserId.equals(idUser);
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
                        break;
                    }
                    case Protocol.FRIEND_LIST: {
                        int count = input.readInt();
                        System.out.println("[CLIENT] Nhận FRIEND_LIST, count: " + count);
                        Map<String, String> newClientMap = new HashMap<>();
                        Map<String, String> newAvatarMap = new HashMap<>();
                        Map<String, Boolean> newStatusMap = new HashMap<>();
                        List<String> friendIds = new ArrayList<>();
                        List<String> friendNames = new ArrayList<>();
                        List<String> friendAvatars = new ArrayList<>();
                        List<Boolean> statuses = new ArrayList<>();

                        for (int i = 0; i < count; i++) {
                            String friendId = input.readUTF();
                            String friendName = input.readUTF();
                            String avatarUrl = input.readUTF();
                            boolean isOnline = input.readBoolean();
                            newClientMap.put(friendId, friendName);
                            newAvatarMap.put(friendId, avatarUrl);
                            newStatusMap.put(friendId, isOnline);
                            friendIds.add(friendId);
                            friendNames.add(friendName);
                            friendAvatars.add(avatarUrl);
                            statuses.add(isOnline);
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

                            for (int i = 0; i < friendIds.size(); i++) {
                                String friendId = friendIds.get(i);
                                String friendName = friendNames.get(i);
                                String avatarUrl = friendAvatars.get(i);
                                boolean isOnline = statuses.get(i);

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
                        break;
                    }
                    case Protocol.FRIEND_STATUS: {
                        String friendId = input.readUTF();
                        boolean isOnline = input.readBoolean();
                        Platform.runLater(() -> {
                            friendStatusMap.put(friendId, isOnline);
                            friendListRenderer.updateFriendStatus(friendId, isOnline);
                        });
                        break;
                    }
                    case Protocol.FRIEND_ACCEPTED: {
                        input.readUTF(); // friendId
                        input.readUTF(); // friendName
                        try {
                            sendCommand(Protocol.GET_FRIENDS);
                            sendCommand(Protocol.GET_SUGGESTED_FRIENDS);
                        } catch (IOException ex) {
                            System.err.println("[CLIENT] Lỗi tải lại bạn bè sau khi chấp nhận: " + ex.getMessage());
                        }
                        break;
                    }
                    case Protocol.FRIEND_REMOVED: {
                        String friendId = input.readUTF();
                        input.readUTF(); // friendName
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
                        break;
                    }
                    case Protocol.SEARCH_RESULTS: {
                        int count = input.readInt();
                        System.out.println("[CLIENT] Nhận SEARCH_RESULTS, count: " + count);
                        List<String> ids = new ArrayList<>();
                        List<String> names = new ArrayList<>();
                        List<String> avatars = new ArrayList<>();
                        for (int i = 0; i < count; i++) {
                            ids.add(input.readUTF());
                            names.add(input.readUTF());
                            avatars.add(input.readUTF());
                        }
                        Platform.runLater(() -> {
                            vBox_Search_Friend.getChildren().clear();
                            if (ids.isEmpty()) {
                                vBox_Search_Friend.getChildren().add(new Label("Không tìm thấy người dùng phù hợp."));
                                return;
                            }
                            for (int i = 0; i < ids.size(); i++) {
                                vBox_Search_Friend.getChildren().add(createAddFriendRow(ids.get(i), names.get(i), avatars.get(i)));
                            }
                        });
                        break;
                    }
                    case Protocol.SUGGESTED_FRIENDS: {
                        int count = input.readInt();
                        System.out.println("[CLIENT] Nhận SUGGESTED_FRIENDS, count: " + count);
                        List<String> ids = new ArrayList<>();
                        List<String> names = new ArrayList<>();
                        List<String> avatars = new ArrayList<>();
                        for (int i = 0; i < count; i++) {
                            ids.add(input.readUTF());
                            names.add(input.readUTF());
                            avatars.add(input.readUTF());
                        }
                        Platform.runLater(() -> {
                            if (vBox_Suggest_Friend == null) return;
                            vBox_Suggest_Friend.getChildren().clear();
                            if (ids.isEmpty()) {
                                vBox_Suggest_Friend.getChildren().add(new Label("Không có đề xuất kết bạn mới."));
                                return;
                            }
                            for (int i = 0; i < ids.size(); i++) {
                                vBox_Suggest_Friend.getChildren().add(createAddFriendRow(ids.get(i), names.get(i), avatars.get(i)));
                            }
                        });
                        break;
                    }
                    case Protocol.NEW_FRIEND_REQUEST: {
                        String requesterId = input.readUTF();
                        String requesterName = input.readUTF();
                        String requesterAvatar = input.readUTF();
                        Platform.runLater(() -> vBox_Accept_Friend.getChildren().add(createFriendRequestRow(requesterId, requesterName, requesterAvatar)));
                        break;
                    }
                    case Protocol.FRIEND_REQUESTS: {
                        int count = input.readInt();
                        System.out.println("[CLIENT] Nhận FRIEND_REQUESTS, count: " + count);
                        List<String> ids = new ArrayList<>();
                        List<String> names = new ArrayList<>();
                        List<String> avatars = new ArrayList<>();
                        for (int i = 0; i < count; i++) {
                            ids.add(input.readUTF());
                            names.add(input.readUTF());
                            avatars.add(input.readUTF());
                        }
                        Platform.runLater(() -> {
                            vBox_Accept_Friend.getChildren().clear();
                            for (int i = 0; i < ids.size(); i++) {
                                vBox_Accept_Friend.getChildren().add(createFriendRequestRow(ids.get(i), names.get(i), avatars.get(i)));
                            }
                        });
                        break;
                    }
                    case Protocol.TEXT: {
                        String senderId = input.readUTF();
                        String senderName = input.readUTF();
                        String msg = input.readUTF();
                        System.out.println("[CLIENT] Nhận TEXT từ " + senderName + " (" + senderId + "): " + msg);
                        boolean isSender = senderId.equals(idUser);
                        Platform.runLater(() -> handleIncomingPrivateMessage(
                                senderId,
                                () -> displayMessage_user_other(msg, isSender, false)
                        ));
                        break;
                    }
                    case Protocol.MESSAGES: {
                        String partnerId = input.readUTF();
                        int count = input.readInt();
                        System.out.println("[CLIENT] Nhận MESSAGES cho partner=" + partnerId + ", count: " + count);
                        List<String> senderIds = new ArrayList<>();
                        List<String> types = new ArrayList<>();
                        List<byte[]> contents = new ArrayList<>();
                        List<String> fileNames = new ArrayList<>();
                        boolean error = false;
                        for (int i = 0; i < count; i++) {
                            try {
                                String senderId = input.readUTF();
                                String msgType = input.readUTF();
                                byte[] content;
                                if (msgType.equals(Protocol.MESSAGE)) {
                                    content = input.readUTF().getBytes(StandardCharsets.UTF_8);
                                } else {
                                    long size = input.readLong();
                                    content = new byte[(int) size];
                                    input.readFully(content);
                                }
                                String fileName = input.readUTF();
                                senderIds.add(senderId);
                                types.add(msgType);
                                contents.add(content);
                                fileNames.add(fileName);
                            } catch (IOException e) {
                                System.out.println("[CLIENT] Lỗi đọc tin nhắn thứ " + i + ": " + e.getMessage());
                                error = true;
                                break;
                            }
                        }
                        if (!error) {
                            Platform.runLater(() -> {
                                if (Boolean.TRUE.equals(tongRiengTu) || !partnerId.equals(SelectId)) {
                                    return;
                                }
                                chat_List.getChildren().clear();
                                for (int i = 0; i < senderIds.size(); i++) {
                                    boolean isSender = senderIds.get(i).equals(idUser);
                                    String msgType = types.get(i);
                                    byte[] content = contents.get(i);
                                    String fileName = fileNames.get(i);
                                    switch (msgType) {
                                        case Protocol.MESSAGE -> messageRenderer.displayText(new String(content, StandardCharsets.UTF_8), isSender, false);
                                        case Protocol.IMAGE -> messageRenderer.displayImage(fileName, content, isSender, false);
                                        case Protocol.FILE -> messageRenderer.displayFileMessage(fileName, content, isSender, false);
                                        case Protocol.VOICE -> messageRenderer.displayVoice(fileName, content, isSender, false);
                                    }
                                }
                                if (senderIds.isEmpty()) {
                                    messageRenderer.displayEmptyChatPlaceholder();
                                }
                            });
                        } else {
                            Platform.runLater(() -> displayMessage_user_other("Lỗi tải lịch sử tin nhắn!", false, false));
                        }
                        break;
                    }
                    case Protocol.IMAGE: {
                        String senderId = input.readUTF();
                        String senderName = input.readUTF();
                        String imageName = input.readUTF();
                        long size = input.readLong();
                        byte[] imageData = new byte[(int) size];
                        input.readFully(imageData);
                        boolean isSender = senderId.equals(idUser);
                        Platform.runLater(() -> handleIncomingPrivateMessage(
                                senderId,
                                () -> messageRenderer.displayImage(imageName, imageData, isSender, false)
                        ));
                        break;
                    }
                    case Protocol.TONG_IMAGE: {
                        String senderName = input.readUTF();
                        String imageName = input.readUTF();
                        long size = input.readLong();
                        byte[] imageData = new byte[(int) size];
                        input.readFully(imageData);
                        Platform.runLater(() -> messageRenderer.displayImage(imageName, imageData, senderName.equals(nameUser), true));
                        break;
                    }
                    case Protocol.FILE: {
                        String senderId = input.readUTF();
                        String senderName = input.readUTF();
                        String fileName = input.readUTF();
                        long size = input.readLong();
                        byte[] fileData = new byte[(int) size];
                        input.readFully(fileData);
                        boolean isSender = senderId.equals(idUser);
                        Platform.runLater(() -> handleIncomingPrivateMessage(
                                senderId,
                                () -> messageRenderer.displayFileMessage(fileName, fileData, isSender, false)
                        ));
                        break;
                    }
                    case Protocol.TONG_FILE: {
                        String senderName = input.readUTF();
                        String fileName = input.readUTF();
                        long size = input.readLong();
                        byte[] fileData = new byte[(int) size];
                        input.readFully(fileData);
                        Platform.runLater(() -> messageRenderer.displayFileMessage(fileName, fileData, senderName.equals(nameUser), true));
                        break;
                    }
                    case Protocol.VOICE: {
                        String senderId = input.readUTF();
                        String senderName = input.readUTF();
                        String voiceName = input.readUTF();
                        long size = input.readLong();
                        byte[] voiceData = new byte[(int) size];
                        input.readFully(voiceData);
                        boolean isSender = senderId.equals(idUser);
                        Platform.runLater(() -> handleIncomingPrivateMessage(
                                senderId,
                                () -> messageRenderer.displayVoice(voiceName, voiceData, isSender, false)
                        ));
                        break;
                    }
                    case Protocol.TONG_VOICE: {
                        String senderName = input.readUTF();
                        String voiceName = input.readUTF();
                        long size = input.readLong();
                        byte[] voiceData = new byte[(int) size];
                        input.readFully(voiceData);
                        Platform.runLater(() -> messageRenderer.displayVoice(voiceName, voiceData, senderName.equals(nameUser), true));
                        break;
                    }
                    case Protocol.TONG: {
                        String senderId = input.readUTF();
                        String content = input.readUTF();
                        Platform.runLater(() -> displayMessage_user_other(content, senderId.equals(idUser), true));
                        break;
                    }
                    case Protocol.TONG_EMOJI: {
                        String senderName = input.readUTF();
                        String emoji = input.readUTF();
                        Platform.runLater(() -> displayMessage_user_other(senderName + ": " + emoji, senderName.equals(nameUser), true));
                        break;
                    }
                    case Protocol.ERROR: {
                        String errMsg = input.readUTF();
                        System.err.println("[SERVER ERROR] " + errMsg);
                        Platform.runLater(() -> displayMessage_user_other("Lỗi server: " + errMsg, false, tongRiengTu));
                        break;
                    }
                    case Protocol.CLIENT_LIST: {
                        // Đọc xả khỏi stream để giữ đồng bộ gói tin, không ghi đè FRIEND_LIST trên client_List
                        input.readUTF();
                        break;
                    }
                    default:
                        System.err.println("[CLIENT] Nhận loại gói tin không xác định: " + type);
                        break;
                }
            }
        } catch (IOException e) {
            if (running) {
                System.err.println("Lỗi khi nhận dữ liệu từ server: " + e.getMessage());
            }
            stop();
        }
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
                    synchronized (outLock) {
                        if (sendPublic) {
                            out.writeUTF(Protocol.TONG_IMAGE);
                            out.writeUTF(file.getName());
                        } else {
                            out.writeUTF(Protocol.IMAGE);
                            out.writeUTF(targetId);
                            out.writeUTF(file.getName());
                        }
                        out.writeLong(imageData.length);
                        out.write(imageData);
                        out.flush();
                    }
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
                    synchronized (outLock) {
                        if (sendPublic) {
                            out.writeUTF(Protocol.TONG_FILE);
                            out.writeUTF(file.getName());
                        } else {
                            out.writeUTF(Protocol.FILE);
                            out.writeUTF(targetId);
                            out.writeUTF(file.getName());
                        }
                        out.writeLong(fileData.length);
                        out.write(fileData);
                        out.flush();
                    }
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
                        synchronized (outLock) {
                            if (sendPublic) {
                                out.writeUTF(Protocol.TONG_VOICE);
                                out.writeUTF(fileName);
                            } else {
                                out.writeUTF(Protocol.VOICE);
                                out.writeUTF(targetId);
                                out.writeUTF(fileName);
                            }
                            out.writeLong(wavData.length);
                            out.write(wavData);
                            out.flush();
                        }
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
        running = false;
        voiceRecorderService.cancelRecording();
        try {
            if (out != null && socket != null && !socket.isClosed()) {
                synchronized (outLock) {
                    out.writeUTF(Protocol.DISCONNECT);
                    out.flush();
                }
            }
            if (socket != null && !socket.isClosed()) {
                socket.close();
            }
        } catch (IOException e) {
            System.err.println("[CLIENT] Lỗi khi ngắt kết nối: " + e.getMessage());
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
        return socket != null && !socket.isClosed() && socket.isConnected();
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
                sendCommand(Protocol.EDIT_POST, postId, newContent.trim(), newImageUrl != null ? newImageUrl : "");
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
        synchronized (outLock) {
            out.writeUTF(Protocol.PHAT_POST);
            out.writeUTF(idUser);
            out.writeUTF(nameUser);
            out.writeUTF(urlAvatar != null ? urlAvatar : "");
            out.writeUTF(content);
            out.writeUTF(picture != null ? picture : "");
            out.writeUTF(time);
            out.writeUTF(Protocol.POST_TCN);
            out.flush();
        }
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
