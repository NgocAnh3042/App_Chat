package com.example.social_network_application.Client.Controller;

import com.example.social_network_application.Client.Model.UserSession;
import com.example.social_network_application.Client.Xu_Ly.Xu_Ly_SK;
import com.example.social_network_application.Util.Constants;
import com.example.social_network_application.Util.Protocol;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.ScrollEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.scene.text.Text;
import javafx.scene.text.TextFlow;
import javafx.stage.FileChooser;
import javafx.stage.Stage;

import javax.sound.sampled.*;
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
    private volatile boolean isRecording = false;
    private TargetDataLine microphone;
    private Thread recordingThread;
    private AudioFormat activeRecordingFormat;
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
    private ByteArrayOutputStream audioOutputStream;

    public void initialize() {
        idUser = UserSession.getInstance().getUserId();
        nameUser = UserSession.getInstance().getName();
        urlAvatar = UserSession.getInstance().getUrlAvatar();

        name_Client.setText(nameUser);
        label_Name.setText("Chat Tổng");
        tongRiengTu = true;
        scroll_All.setVisible(true);
        scroll_one.setVisible(false);

        configureMouseWheelScroll(scroll_one);
        configureMouseWheelScroll(scroll_All);
        configureMouseWheelScroll(scroll_Clients);
        configureMouseWheelScroll(scroll_Posts);
        configureMouseWheelScroll(scroll_Profile);
        configureMouseWheelScroll(Scr);
        configureMouseWheelScroll(scroll_Suggest);
        configureMouseWheelScroll(scroll_Accept);
        configureMouseWheelScroll(scroll_Friends);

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
            txt_Search_Chat.textProperty().addListener((obs, oldVal, newVal) -> filterChatFriendList(newVal));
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

    private void configureMouseWheelScroll(ScrollPane sp) {
        if (sp == null) return;
        sp.setFitToWidth(true);
        sp.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        sp.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        sp.addEventFilter(ScrollEvent.SCROLL, event -> {
            if (sp.getContent() == null || event.getDeltaY() == 0) return;
            double contentHeight = sp.getContent().getBoundsInLocal().getHeight();
            double viewportHeight = sp.getViewportBounds().getHeight();
            if (contentHeight > viewportHeight && viewportHeight > 0) {
                double scrollable = contentHeight - viewportHeight;
                double delta = -event.getDeltaY() * 2.5 / scrollable;
                double next = Math.max(0.0, Math.min(1.0, sp.getVvalue() + delta));
                sp.setVvalue(next);
                event.consume();
            }
        });
    }

    private void filterChatFriendList(String keyword) {
        String filter = keyword == null ? "" : keyword.trim().toLowerCase();
        for (Node node : client_List.getChildren()) {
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

    private Node createAvatarNode(String username, String avatarUrl, double size) {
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
        letter.setStyle("-fx-font-weight: bold; -fx-font-size: " + Math.max(11, Math.round(size * 0.42)) + "px;");
        StackPane fallback = new StackPane(bg, letter);
        fallback.setPrefSize(size, size);
        fallback.setMinSize(size, size);
        fallback.setMaxSize(size, size);
        return fallback;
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

                                HBox chatFriendBox = new HBox(10);
                                chatFriendBox.setPadding(new Insets(5));
                                chatFriendBox.setAlignment(Pos.CENTER_LEFT);
                                chatFriendBox.setStyle("-fx-border-color: lightgray; -fx-border-width: 0 0 1 0;");
                                Node chatAvatar = createAvatarNode(friendName, avatarUrl, 32);
                                Label chatNameLabel = new Label(friendName);
                                Circle chatStatusCircle = new Circle(5, isOnline ? Color.GREEN : Color.RED);
                                int unread = unreadCounts.getOrDefault(friendId, 0);
                                Label unreadBadge = createUnreadBadgeLabel(unread);
                                chatFriendBox.getChildren().addAll(chatAvatar, chatNameLabel, chatStatusCircle, unreadBadge);
                                chatFriendBox.setUserData(friendId);
                                chatFriendBox.setOnMouseClicked(event -> openPrivateChat(friendId, friendName));
                                client_List.getChildren().add(chatFriendBox);

                                HBox friendBox = new HBox(10);
                                friendBox.setPadding(new Insets(5));
                                friendBox.setAlignment(Pos.CENTER_LEFT);
                                Node friendAvatar = createAvatarNode(friendName, avatarUrl, 36);
                                Label nameLabel = new Label(friendName);
                                Circle statusCircle = new Circle(5, isOnline ? Color.GREEN : Color.RED);
                                Button messageBtn = new Button("Nhắn tin");
                                Button removeFriendBtn = new Button("Hủy kết bạn");
                                messageBtn.setOnAction(e -> {
                                    pane_Friend.setVisible(false);
                                    pane_Tin_Nhan.setVisible(true);
                                    openPrivateChat(friendId, friendName);
                                });
                                removeFriendBtn.setOnAction(e -> {
                                    try {
                                        sendCommand(Protocol.REMOVE_FRIEND, friendId);
                                    } catch (IOException ex) {
                                        displayMessage_user_other("Lỗi hủy kết bạn!", false, false);
                                    }
                                });
                                friendBox.setUserData(friendId);
                                friendBox.getChildren().addAll(friendAvatar, nameLabel, statusCircle, messageBtn, removeFriendBtn);
                                vbox_List_Friend.getChildren().add(friendBox);
                            }

                            if (txt_Search_Chat != null && !txt_Search_Chat.getText().isEmpty()) {
                                filterChatFriendList(txt_Search_Chat.getText());
                            }
                            updateTinNhanButtonBadge();
                        });
                        break;
                    }
                    case Protocol.FRIEND_STATUS: {
                        String friendId = input.readUTF();
                        boolean isOnline = input.readBoolean();
                        Platform.runLater(() -> {
                            friendStatusMap.put(friendId, isOnline);
                            for (Node node : client_List.getChildren()) {
                                if (node instanceof HBox box && friendId.equals(box.getUserData())) {
                                    for (Node child : box.getChildren()) {
                                        if (child instanceof Circle statusCircle) {
                                            statusCircle.setFill(isOnline ? Color.GREEN : Color.RED);
                                        }
                                    }
                                }
                            }
                            for (Node node : vbox_List_Friend.getChildren()) {
                                if (node instanceof HBox box && friendId.equals(box.getUserData())) {
                                    for (Node child : box.getChildren()) {
                                        if (child instanceof Circle statusCircle) {
                                            statusCircle.setFill(isOnline ? Color.GREEN : Color.RED);
                                        }
                                    }
                                }
                            }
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
                                        case Protocol.MESSAGE -> displayMessage_user_other(new String(content, StandardCharsets.UTF_8), isSender, false);
                                        case Protocol.IMAGE -> displayImage(fileName, content, isSender, false);
                                        case Protocol.FILE -> displayFileMessage(fileName, content, isSender, false);
                                        case Protocol.VOICE -> displayVoice(fileName, content, isSender, false);
                                    }
                                }
                                if (senderIds.isEmpty()) {
                                    displayEmptyChatPlaceholder();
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
                                () -> displayImage(imageName, imageData, isSender, false)
                        ));
                        break;
                    }
                    case Protocol.TONG_IMAGE: {
                        String senderName = input.readUTF();
                        String imageName = input.readUTF();
                        long size = input.readLong();
                        byte[] imageData = new byte[(int) size];
                        input.readFully(imageData);
                        Platform.runLater(() -> displayImage(imageName, imageData, senderName.equals(nameUser), true));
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
                                () -> displayFileMessage(fileName, fileData, isSender, false)
                        ));
                        break;
                    }
                    case Protocol.TONG_FILE: {
                        String senderName = input.readUTF();
                        String fileName = input.readUTF();
                        long size = input.readLong();
                        byte[] fileData = new byte[(int) size];
                        input.readFully(fileData);
                        Platform.runLater(() -> displayFileMessage(fileName, fileData, senderName.equals(nameUser), true));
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
                                () -> displayVoice(voiceName, voiceData, isSender, false)
                        ));
                        break;
                    }
                    case Protocol.TONG_VOICE: {
                        String senderName = input.readUTF();
                        String voiceName = input.readUTF();
                        long size = input.readLong();
                        byte[] voiceData = new byte[(int) size];
                        input.readFully(voiceData);
                        Platform.runLater(() -> displayVoice(voiceName, voiceData, senderName.equals(nameUser), true));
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
        HBox userBox = new HBox(10);
        userBox.setPadding(new Insets(5));
        userBox.setAlignment(Pos.CENTER_LEFT);
        Node avatarNode = createAvatarNode(targetName, avatarUrl, 34);
        Label nameLabel = new Label(targetName);
        Button addFriendBtn = new Button("Kết bạn");
        addFriendBtn.setOnAction(e -> {
            try {
                sendCommand(Protocol.ADD_FRIEND, targetId);
                addFriendBtn.setDisable(true);
                addFriendBtn.setText("Đã gửi");
            } catch (IOException ex) {
                displayMessage_user_other("Lỗi gửi lời mời kết bạn!", false, false);
            }
        });
        userBox.getChildren().addAll(avatarNode, nameLabel, addFriendBtn);
        return userBox;
    }

    private HBox createFriendRequestRow(String requesterId, String requesterName, String avatarUrl) {
        HBox requestBox = new HBox(10);
        requestBox.setPadding(new Insets(5));
        requestBox.setAlignment(Pos.CENTER_LEFT);
        Node avatarNode = createAvatarNode(requesterName, avatarUrl, 34);
        Label nameLabel = new Label(requesterName);
        Button acceptBtn = new Button("Chấp nhận");
        Button rejectBtn = new Button("Từ chối");
        acceptBtn.setOnAction(e -> {
            try {
                sendCommand(Protocol.ACCEPT_FRIEND, requesterId);
                vBox_Accept_Friend.getChildren().remove(requestBox);
            } catch (IOException ex) {
                displayMessage_user_other("Lỗi chấp nhận lời mời!", false, false);
            }
        });
        rejectBtn.setOnAction(e -> {
            try {
                sendCommand(Protocol.REJECT_FRIEND, requesterId);
                vBox_Accept_Friend.getChildren().remove(requestBox);
            } catch (IOException ex) {
                displayMessage_user_other("Lỗi từ chối lời mời!", false, false);
            }
        });
        requestBox.getChildren().addAll(avatarNode, nameLabel, acceptBtn, rejectBtn);
        return requestBox;
    }

    private Label createUnreadBadgeLabel(int unreadCount) {
        Label badge = new Label(unreadCount > 99 ? "99+" : String.valueOf(unreadCount));
        badge.setUserData("UNREAD_BADGE");
        badge.setStyle("-fx-background-color: #FF3B30; -fx-text-fill: white; -fx-font-size: 11px; " +
                "-fx-font-weight: bold; -fx-padding: 2 6 2 6; -fx-background-radius: 10;");
        badge.setVisible(unreadCount > 0);
        badge.setManaged(unreadCount > 0);
        return badge;
    }

    private void updateFriendUnreadBadge(String friendId, int count, boolean moveToTop) {
        HBox targetBox = null;
        for (Node node : client_List.getChildren()) {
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
            client_List.getChildren().remove(targetBox);
            client_List.getChildren().add(0, targetBox);
        }
    }

    private void updateTinNhanButtonBadge() {
        if (btn_Tin_Nhan == null) return;
        int totalUnread = 0;
        for (int c : unreadCounts.values()) {
            totalUnread += c;
        }
        btn_Tin_Nhan.setText(totalUnread > 0 ? "Tin Nhắn (" + totalUnread + ")" : "Tin Nhắn           ");
    }

    private void displayEmptyChatPlaceholder() {
        Label emptyLabel = new Label("Không có tin nhắn.");
        emptyLabel.setStyle("-fx-text-fill: #999999;");
        HBox box = new HBox(emptyLabel);
        box.setPadding(new Insets(10));
        box.setAlignment(Pos.CENTER);
        box.setUserData("EMPTY_PLACEHOLDER");
        chat_List.getChildren().add(box);
    }

    private void clearEmptyChatPlaceholder() {
        chat_List.getChildren().removeIf(node -> "EMPTY_PLACEHOLDER".equals(node.getUserData()));
    }

    private void handleIncomingPrivateMessage(String senderId, Runnable renderAction) {
        if (!Boolean.TRUE.equals(tongRiengTu) && SelectId != null && senderId.equals(SelectId)) {
            clearEmptyChatPlaceholder();
            renderAction.run();
        } else if (!senderId.equals(idUser)) {
            int newCount = unreadCounts.merge(senderId, 1, Integer::sum);
            updateFriendUnreadBadge(senderId, newCount, true);
            updateTinNhanButtonBadge();
        }
    }

    private void openPrivateChat(String friendId, String friendName) {
        scroll_All.setVisible(false);
        scroll_one.setVisible(true);
        tongRiengTu = false;
        SelectId = friendId;
        label_Name.setText(friendName);

        unreadCounts.remove(friendId);
        updateFriendUnreadBadge(friendId, 0, false);
        updateTinNhanButtonBadge();
        chat_List.getChildren().clear();

        String avatarUrl = friendAvatarMap.get(friendId);
        if (avatarUrl != null && !avatarUrl.trim().isEmpty()) {
            File file = new File(avatarUrl);
            if (file.exists() && file.isFile()) {
                Image img = new Image(file.toURI().toString());
                if (!img.isError()) {
                    image_Friend.setImage(img);
                    image_Friend.setPreserveRatio(false);
                    image_Friend.setClip(new Circle(26.5, 26.5, 26.5));
                } else {
                    image_Friend.setImage(null);
                    image_Friend.setClip(null);
                }
            } else {
                image_Friend.setImage(null);
                image_Friend.setClip(null);
            }
        } else {
            image_Friend.setImage(null);
            image_Friend.setClip(null);
        }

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
                clearEmptyChatPlaceholder();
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
        Text text = new Text(messageText);
        text.setFill(isSender ? Color.WHITE : Color.BLACK);
        TextFlow textFlow = new TextFlow(text);
        textFlow.setPadding(new Insets(10));
        textFlow.setMaxWidth(300);
        textFlow.setStyle("-fx-background-color: " + (isSender ? "#0084FF" : "#E4E6EB") +
                "; -fx-background-radius: 15;");
        HBox messageBox = new HBox(textFlow);
        messageBox.setPadding(new Insets(5));
        messageBox.setAlignment(isSender ? Pos.CENTER_RIGHT : Pos.CENTER_LEFT);
        if (isPublic) {
            chat_List_All.getChildren().add(messageBox);
        } else {
            chat_List.getChildren().add(messageBox);
        }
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
                            clearEmptyChatPlaceholder();
                            displayImage(file.getName(), imageData, true, false);
                        } else if (sendPublic && Boolean.TRUE.equals(tongRiengTu)) {
                            displayImage(file.getName(), imageData, true, true);
                        }
                    });
                } catch (IOException e) {
                    Platform.runLater(() -> displayMessage_user_other("Lỗi gửi ảnh!", false, sendPublic));
                    e.printStackTrace();
                }
            }).start();
        }
    }

    private void displayImage(String imageName, byte[] imageData, boolean isSender, boolean isPublic) {
        try {
            Image image = new Image(new ByteArrayInputStream(imageData));
            if (image.isError()) {
                displayMessage_user_other("Không thể đọc ảnh: " + imageName, false, isPublic);
                return;
            }
            ImageView imageView = new ImageView(image);
            imageView.setFitWidth(200);
            imageView.setPreserveRatio(true);
            imageView.setOnMouseClicked(event -> saveanh(imageName, imageData));
            VBox imageContainer = new VBox(imageView);
            imageContainer.setPadding(new Insets(10));
            imageContainer.setStyle("-fx-background-color: " + (isSender ? "#0084FF" : "#E4E6EB") +
                    "; -fx-background-radius: 15; -fx-cursor: hand;");
            HBox messageBox = new HBox(imageContainer);
            messageBox.setPadding(new Insets(5));
            messageBox.setAlignment(isSender ? Pos.CENTER_RIGHT : Pos.CENTER_LEFT);
            if (isPublic) {
                chat_List_All.getChildren().add(messageBox);
            } else {
                chat_List.getChildren().add(messageBox);
            }
        } catch (Exception e) {
            displayMessage_user_other("Lỗi hiển thị ảnh!", false, isPublic);
            e.printStackTrace();
        }
    }

    private void showFxAlert(Alert.AlertType type, String message) {
        Alert alert = new Alert(type, message);
        alert.setHeaderText(null);
        alert.showAndWait();
    }

    private void saveanh(String fileName, byte[] fileData) {
        try {
            FileChooser fileChooser = new FileChooser();
            fileChooser.setInitialFileName(fileName);
            fileChooser.setTitle("Lưu ảnh");
            fileChooser.getExtensionFilters().addAll(
                    new FileChooser.ExtensionFilter("Image Files", "*.png", "*.jpg", "*.jpeg", "*.gif")
            );
            File file = fileChooser.showSaveDialog(null);
            if (file != null) {
                try (FileOutputStream fos = new FileOutputStream(file)) {
                    fos.write(fileData);
                }
                showFxAlert(Alert.AlertType.INFORMATION, "Đã lưu ảnh thành công!");
            }
        } catch (IOException e) {
            showFxAlert(Alert.AlertType.ERROR, "Lỗi lưu ảnh thất bại!");
            e.printStackTrace();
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
                            clearEmptyChatPlaceholder();
                            displayFileMessage(file.getName(), fileData, true, false);
                        } else if (sendPublic && Boolean.TRUE.equals(tongRiengTu)) {
                            displayFileMessage(file.getName(), fileData, true, true);
                        }
                    });
                } catch (IOException e) {
                    Platform.runLater(() -> displayMessage_user_other("Lỗi gửi file!", false, sendPublic));
                    e.printStackTrace();
                }
            }).start();
        }
    }

    private String formatFileSize(long bytes) {
        if (bytes < 1024) return bytes + " B";
        if (bytes < 1024 * 1024) return String.format("%.1f KB", bytes / 1024.0);
        return String.format("%.2f MB", bytes / (1024.0 * 1024.0));
    }

    private void displayFileMessage(String fileName, byte[] fileData, boolean isSender, boolean isPublic) {
        Label fileLabel = new Label("File: " + fileName + " (" + formatFileSize(fileData.length) + ")");
        fileLabel.setTextFill(isSender ? Color.WHITE : Color.BLACK);
        fileLabel.setPadding(new Insets(10));
        fileLabel.setStyle("-fx-background-color: " + (isSender ? "#0084FF" : "#E4E6EB") +
                "; -fx-background-radius: 15; -fx-cursor: hand;");
        fileLabel.setMaxWidth(300);
        fileLabel.setWrapText(true);
        HBox messageBox = new HBox(fileLabel);
        messageBox.setPadding(new Insets(5));
        messageBox.setAlignment(isSender ? Pos.CENTER_RIGHT : Pos.CENTER_LEFT);
        fileLabel.setOnMouseClicked(event -> saveFile(fileName, fileData));
        if (isPublic) {
            chat_List_All.getChildren().add(messageBox);
        } else {
            chat_List.getChildren().add(messageBox);
        }
    }

    private void saveFile(String fileName, byte[] fileData) {
        try {
            FileChooser fileChooser = new FileChooser();
            fileChooser.setInitialFileName(fileName);
            fileChooser.setTitle("Lưu file");
            File file = fileChooser.showSaveDialog(null);
            if (file != null) {
                try (FileOutputStream fos = new FileOutputStream(file)) {
                    fos.write(fileData);
                }
                showFxAlert(Alert.AlertType.INFORMATION, "Đã lưu file về máy thành công");
            }
        } catch (IOException e) {
            showFxAlert(Alert.AlertType.ERROR, "Lỗi lưu file thất bại");
            e.printStackTrace();
        }
    }

    private AudioFormat openSupportedMicrophone() throws LineUnavailableException {
        AudioFormat[] candidates = {
                new AudioFormat(Constants.DEFAULT_AUDIO_SAMPLE_RATE, Constants.DEFAULT_AUDIO_SAMPLE_BITS, Constants.DEFAULT_AUDIO_CHANNELS, true, false),
                new AudioFormat(16000, Constants.DEFAULT_AUDIO_SAMPLE_BITS, Constants.DEFAULT_AUDIO_CHANNELS, true, false),
                new AudioFormat(Constants.DEFAULT_AUDIO_SAMPLE_RATE, Constants.DEFAULT_AUDIO_SAMPLE_BITS, 2, true, false)
        };
        LineUnavailableException lastError = null;
        for (AudioFormat fmt : candidates) {
            DataLine.Info info = new DataLine.Info(TargetDataLine.class, fmt);
            if (AudioSystem.isLineSupported(info)) {
                try {
                    microphone = (TargetDataLine) AudioSystem.getLine(info);
                    microphone.open(fmt);
                    return fmt;
                } catch (LineUnavailableException e) {
                    lastError = e;
                }
            }
        }
        if (lastError != null) throw lastError;
        throw new LineUnavailableException("Không tìm thấy micro hỗ trợ ghi âm.");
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
        if (!isRecording) {
            try {
                activeRecordingFormat = openSupportedMicrophone();
                microphone.start();
                audioOutputStream = new ByteArrayOutputStream();
                isRecording = true;
                recordingThread = new Thread(() -> {
                    byte[] buffer = new byte[4096];
                    while (isRecording) {
                        int bytesRead = microphone.read(buffer, 0, buffer.length);
                        if (bytesRead > 0) {
                            audioOutputStream.write(buffer, 0, bytesRead);
                        }
                    }
                });
                recordingThread.setDaemon(true);
                recordingThread.start();
                Platform.runLater(() -> displayMessage_user_other("Đang ghi âm... (Nhấn micro lần nữa để gửi)", false, sendPublic));
            } catch (LineUnavailableException e) {
                Platform.runLater(() -> displayMessage_user_other("Không thể truy cập microphone!", false, sendPublic));
                e.printStackTrace();
            }
        } else {
            isRecording = false;
            if (microphone != null) {
                microphone.stop();
                microphone.close();
            }
            if (recordingThread != null) {
                try {
                    recordingThread.join(1000);
                } catch (InterruptedException ignored) {
                    Thread.currentThread().interrupt();
                }
            }
            byte[] pcmData = audioOutputStream != null ? audioOutputStream.toByteArray() : new byte[0];
            try {
                if (audioOutputStream != null) audioOutputStream.close();
            } catch (IOException e) {
                e.printStackTrace();
            }
            if (pcmData.length > 0) {
                AudioFormat formatUsed = activeRecordingFormat != null
                        ? activeRecordingFormat
                        : new AudioFormat(Constants.DEFAULT_AUDIO_SAMPLE_RATE, Constants.DEFAULT_AUDIO_SAMPLE_BITS, Constants.DEFAULT_AUDIO_CHANNELS, true, false);
                new Thread(() -> {
                    try {
                        ByteArrayOutputStream wavOut = new ByteArrayOutputStream();
                        writeWavHeader(wavOut, pcmData.length, formatUsed);
                        wavOut.write(pcmData);
                        byte[] wavData = wavOut.toByteArray();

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
                                clearEmptyChatPlaceholder();
                                displayVoice(fileName, wavData, true, false);
                            } else if (sendPublic && Boolean.TRUE.equals(tongRiengTu)) {
                                displayVoice(fileName, wavData, true, true);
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

    private boolean hasRiffHeader(byte[] data) {
        return data != null && data.length >= 12
                && data[0] == 'R' && data[1] == 'I' && data[2] == 'F' && data[3] == 'F';
    }

    private void displayVoice(String voiceName, byte[] voiceData, boolean isSender, boolean isPublic) {
        try {
            Button playButton = new Button("Phát ghi âm");
            playButton.setStyle("-fx-background-color: #4CAF50; -fx-text-fill: white; -fx-background-radius: 10;");
            playButton.setOnAction(event -> {
                playButton.setDisable(true);
                playButton.setText("Đang phát...");
                new Thread(() -> {
                    try {
                        byte[] wavData;
                        if (hasRiffHeader(voiceData)) {
                            wavData = voiceData;
                        } else {
                            AudioFormat format = new AudioFormat(Constants.DEFAULT_AUDIO_SAMPLE_RATE, Constants.DEFAULT_AUDIO_SAMPLE_BITS, Constants.DEFAULT_AUDIO_CHANNELS, true, false);
                            ByteArrayOutputStream wavOutput = new ByteArrayOutputStream();
                            writeWavHeader(wavOutput, voiceData.length, format);
                            wavOutput.write(voiceData);
                            wavData = wavOutput.toByteArray();
                        }
                        AudioInputStream audioStream = AudioSystem.getAudioInputStream(new ByteArrayInputStream(wavData));
                        DataLine.Info info = new DataLine.Info(Clip.class, audioStream.getFormat());
                        Clip clip = (Clip) AudioSystem.getLine(info);
                        clip.open(audioStream);
                        clip.addLineListener(lineEvent -> {
                            if (lineEvent.getType() == LineEvent.Type.STOP) {
                                clip.close();
                                Platform.runLater(() -> {
                                    playButton.setDisable(false);
                                    playButton.setText("Phát ghi âm");
                                });
                            }
                        });
                        clip.start();
                        audioStream.close();
                    } catch (Exception e) {
                        Platform.runLater(() -> {
                            playButton.setDisable(false);
                            playButton.setText("Phát ghi âm");
                            displayMessage_user_other("Lỗi phát ghi âm: " + e.getMessage(), false, isPublic);
                        });
                        e.printStackTrace();
                    }
                }).start();
            });
            VBox voiceContainer = new VBox(playButton);
            voiceContainer.setPadding(new Insets(10));
            voiceContainer.setStyle("-fx-background-color: " + (isSender ? "#0084FF" : "#E4E6EB") +
                    "; -fx-background-radius: 15;");
            HBox messageBox = new HBox(voiceContainer);
            messageBox.setPadding(new Insets(5));
            messageBox.setAlignment(isSender ? Pos.CENTER_RIGHT : Pos.CENTER_LEFT);
            if (isPublic) {
                chat_List_All.getChildren().add(messageBox);
            } else {
                chat_List.getChildren().add(messageBox);
            }
        } catch (Exception e) {
            displayMessage_user_other("Lỗi hiển thị ghi âm: " + e.getMessage(), false, isPublic);
            e.printStackTrace();
        }
    }

    private void writeWavHeader(ByteArrayOutputStream out, int dataLength, AudioFormat format) throws IOException {
        int sampleRate = (int) format.getSampleRate();
        int channels = format.getChannels();
        int bitsPerSample = format.getSampleSizeInBits();
        int byteRate = sampleRate * channels * bitsPerSample / 8;
        int blockAlign = channels * bitsPerSample / 8;
        out.write(new byte[]{'R', 'I', 'F', 'F'});
        out.write(intToByteArray(36 + dataLength), 0, 4);
        out.write(new byte[]{'W', 'A', 'V', 'E'});
        out.write(new byte[]{'f', 'm', 't', ' '});
        out.write(intToByteArray(16), 0, 4);
        out.write(shortToByteArray((short) 1), 0, 2);
        out.write(shortToByteArray((short) channels), 0, 2);
        out.write(intToByteArray(sampleRate), 0, 4);
        out.write(intToByteArray(byteRate), 0, 4);
        out.write(shortToByteArray((short) blockAlign), 0, 2);
        out.write(shortToByteArray((short) bitsPerSample), 0, 2);
        out.write(new byte[]{'d', 'a', 't', 'a'});
        out.write(intToByteArray(dataLength), 0, 4);
    }

    private byte[] intToByteArray(int value) {
        return new byte[]{
                (byte) (value & 0xFF),
                (byte) ((value >> 8) & 0xFF),
                (byte) ((value >> 16) & 0xFF),
                (byte) ((value >> 24) & 0xFF)
        };
    }

    private byte[] shortToByteArray(short value) {
        return new byte[]{
                (byte) (value & 0xFF),
                (byte) ((value >> 8) & 0xFF)
        };
    }

    public void stop() {
        running = false;
        isRecording = false;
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
            showFxAlert(Alert.AlertType.ERROR, "Lỗi khi đăng xuất: " + e.getMessage());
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
                Platform.runLater(() -> showFxAlert(Alert.AlertType.ERROR, "Không thể gửi bình luận: " + e.getMessage()));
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
                Platform.runLater(() -> showFxAlert(Alert.AlertType.ERROR, "Không thể cập nhật bài viết: " + e.getMessage()));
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
                Platform.runLater(() -> showFxAlert(Alert.AlertType.ERROR, "Không thể xóa bài viết: " + e.getMessage()));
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
