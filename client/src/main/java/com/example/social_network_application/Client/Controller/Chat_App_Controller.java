package com.example.social_network_application.Client.Controller;

import com.example.social_network_application.Client.Config.ServerConfig;
import com.example.social_network_application.Client.Model.UserSession;
import com.example.social_network_application.Client.Service.VoiceRecorderService;
import com.example.social_network_application.Client.UI.AvatarFactory;
import com.example.social_network_application.Client.UI.ChatMessageRenderer;
import com.example.social_network_application.Client.UI.DialogHelper;
import com.example.social_network_application.Client.UI.FriendListRenderer;
import com.example.social_network_application.Client.UI.PostComposerFactory;
import com.example.social_network_application.Client.UI.ProfilePageFactory;
import com.example.social_network_application.Client.UI.ScrollPaneHelper;
import com.example.social_network_application.Client.Xu_Ly.Xu_Ly_SK;
import com.example.social_network_application.Login.Application.Main_Application;
import com.example.social_network_application.Rmi.Client.ChatRmiClient;
import com.example.social_network_application.Rmi.Client.ChatRmiClient.FriendEntry;
import com.example.social_network_application.Rmi.Client.ChatRmiClient.HistoryMessage;
import com.example.social_network_application.Rmi.Client.ChatRmiClient.NotificationItem;
import com.example.social_network_application.Rmi.Client.ChatRmiClient.PacketListener;
import com.example.social_network_application.Rmi.Client.ChatRmiClient.PostPayload;
import com.example.social_network_application.Rmi.Client.ChatRmiClient.UserSummary;
import com.example.social_network_application.Rmi.Client.RmiMediaClient;
import com.example.social_network_application.Rmi.Dto.UserProfileDto;
import com.example.social_network_application.Util.Constants;
import com.example.social_network_application.Util.Protocol;
import com.example.social_network_application.Client.Service.ImageCache;
import de.jensd.fx.glyphs.fontawesome.FontAwesomeIcon;
import de.jensd.fx.glyphs.fontawesome.FontAwesomeIcons;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.stage.FileChooser;
import javafx.stage.Stage;
import javafx.stage.Window;

import javax.sound.sampled.LineUnavailableException;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;

public class Chat_App_Controller {

    private enum NavSection {
        FEED, MESSAGES, NOTIFICATIONS, FRIENDS, PROFILE
    }

    private enum FriendTab {
        FRIENDS, RECEIVED, SENT, SUGGESTED
    }

    // Sidebar & Header
    @FXML private Label name_Client;
    @FXML private Label sidebarEmailLabel;
    @FXML private StackPane sidebarAvatarHost;
    @FXML private Button btn_Bai_Viet;
    @FXML private Button btn_Tin_Nhan;
    @FXML private Button btn_Thong_Bao;
    @FXML private Button btn_Ban_Be;
    @FXML private Button btn_Trang_Ca_Nhan;
    @FXML private FontAwesomeIcon iconBaiViet;
    @FXML private FontAwesomeIcon iconTinNhan;
    @FXML private FontAwesomeIcon iconThongBao;
    @FXML private FontAwesomeIcon iconBanBe;
    @FXML private FontAwesomeIcon iconTrangCaNhan;

    @FXML private Label headerTitleLabel;
    @FXML private Label headerSubtitleLabel;
    @FXML private Label connectionStatusPill;
    @FXML private Button reconnectBtn;
    @FXML private Button headerActionBtn;
    @FXML private HBox globalBannerBox;
    @FXML private Label globalBannerLabel;
    @FXML private Button globalBannerActionBtn;

    // Main panes
    @FXML private Pane pane_Bai_Viet;
    @FXML private Pane pane_Tin_Nhan;
    @FXML private Pane pane_Thong_Bao;
    @FXML private Pane pane_Friend;
    @FXML private Pane pane_Trang_Ca_Nhan;

    // Chat views
    @FXML private VBox client_List;
    @FXML private VBox chat_List;
    @FXML private VBox chat_List_All;
    @FXML private ScrollPane scroll_All;
    @FXML private ScrollPane scroll_one;
    @FXML private ScrollPane scroll_Clients;
    @FXML private TextField txt_Content;
    @FXML private TextField txt_Search_Chat;
    @FXML private HBox publicChatRow;
    @FXML private StackPane chatHeaderAvatarHost;
    @FXML private Label label_Name;
    @FXML private Label chatTargetStatusLabel;
    @FXML private VBox chatStateOverlay;
    @FXML private ProgressIndicator chatStateSpinner;
    @FXML private Label chatStateTitle;
    @FXML private Label chatStateSubtitle;
    @FXML private Button chatStateRetryBtn;
    @FXML private HBox recordingBar;
    @FXML private Label recordingStatusLabel;
    @FXML private Label chatSendStatusLabel;
    @FXML private Button btnChatImage;
    @FXML private Button btnChatFile;
    @FXML private Button btnChatVoice;
    @FXML private FontAwesomeIcon voiceMicIcon;
    @FXML private Button btnSendText;

    // Feed & Profile views
    @FXML private ScrollPane scroll_Posts;
    @FXML private VBox feedComposerHost;
    @FXML private VBox chat_List_Add;
    @FXML private ScrollPane scroll_Profile;
    @FXML private VBox chat_List_Trang_Ca_Nhan;

    // Friend views
    @FXML private TextField searchFriendField;
    @FXML private Button searchFriendBtn;
    @FXML private VBox searchResultsSection;
    @FXML private Label searchResultsTitle;
    @FXML private VBox vBox_Search_Friend;
    @FXML private Button tabFriendsBtn;
    @FXML private Button tabRequestsBtn;
    @FXML private Button tabSentBtn;
    @FXML private Button tabSuggestBtn;
    @FXML private Button refreshFriendsBtn;
    @FXML private ScrollPane scroll_Friends;
    @FXML private VBox vbox_List_Friend;
    @FXML private VBox vBox_Accept_Friend;
    @FXML private VBox vBox_Sent_Friend;
    @FXML private VBox vBox_Suggest_Friend;

    @FXML private Button notifFilterAllBtn;
    @FXML private Button notifFilterUnreadBtn;
    @FXML private Button markAllNotifReadBtn;
    @FXML private ScrollPane scroll_Notifications;
    @FXML private VBox notifListBox;

    private final VoiceRecorderService voiceRecorderService = new VoiceRecorderService();
    private ChatMessageRenderer messageRenderer;
    private FriendListRenderer friendListRenderer;

    private volatile boolean isPublicChat = true;
    private volatile String selectedFriendId;
    private String selectedFriendName;

    private String nameUser;
    private String idUser;
    private String urlAvatar;
    private volatile ChatRmiClient rmiClient;

    private NavSection activeNav = NavSection.FEED;
    private FriendTab activeFriendTab = FriendTab.FRIENDS;

    private final Map<String, String> clientMap = new HashMap<>();
    private final Map<String, String> friendAvatarMap = new HashMap<>();
    private final Map<String, Boolean> friendStatusMap = new HashMap<>();
    private final Map<String, Integer> unreadCounts = new HashMap<>();

    private final List<VBox> postList = new ArrayList<>();
    private final List<VBox> postListTcn = new ArrayList<>();
    private final Map<String, Xu_Ly_SK.PostViewHandle> feedPostHandles = new HashMap<>();
    private final Map<String, Xu_Ly_SK.PostViewHandle> profilePostHandles = new HashMap<>();
    private final List<ChatRmiClient.NotificationItem> notifications = new ArrayList<>();
    private com.example.social_network_application.Rmi.Dto.UserProfileDto currentProfile;
    private boolean unreadOnlyNotifications = false;
    private VBox feedComposerBox;
    private VBox profileComposerBox;

    private int receivedRequestCount = 0;
    private int sentRequestCount = 0;
    private int friendCount = 0;

    private final AtomicBoolean sendingMessage = new AtomicBoolean(false);
    private final AtomicBoolean connecting = new AtomicBoolean(false);
    private final AtomicBoolean stopped = new AtomicBoolean(false);
    private final AtomicLong chatLoadSeq = new AtomicLong(0);

    private final ExecutorService bgExecutor = Executors.newFixedThreadPool(4, r -> {
        Thread t = new Thread(r, "wavetalk-client-bg");
        t.setDaemon(true);
        return t;
    });

    public void initialize() {
        messageRenderer = new ChatMessageRenderer(chat_List, chat_List_All, voiceRecorderService);
        friendListRenderer = new FriendListRenderer(client_List, vbox_List_Friend, btn_Tin_Nhan);

        UserSession session = UserSession.getInstance();
        idUser = session.getUserId() != null ? session.getUserId() : "";
        nameUser = session.getName() != null ? session.getName() : "Người dùng";
        urlAvatar = session.getUrlAvatar() != null ? session.getUrlAvatar() : "";
        String email = session.getEmail() != null ? session.getEmail() : "";

        name_Client.setText(nameUser);
        sidebarEmailLabel.setText(email);
        sidebarAvatarHost.getChildren().setAll(AvatarFactory.createCircleAvatar(nameUser, urlAvatar, 36));

        feedComposerBox = PostComposerFactory.createAddPostBox(postList, chat_List_Add, nameUser, idUser, urlAvatar, this);
        feedComposerHost.getChildren().setAll(feedComposerBox);

        ScrollPaneHelper.configureMouseWheelScroll(scroll_one);
        ScrollPaneHelper.configureMouseWheelScroll(scroll_All);
        ScrollPaneHelper.configureMouseWheelScroll(scroll_Clients);
        ScrollPaneHelper.configureMouseWheelScroll(scroll_Posts);
        ScrollPaneHelper.configureMouseWheelScroll(scroll_Profile);
        ScrollPaneHelper.configureMouseWheelScroll(scroll_Friends);
        if (scroll_Notifications != null) {
            ScrollPaneHelper.configureMouseWheelScroll(scroll_Notifications);
        }

        if (txt_Search_Chat != null) {
            txt_Search_Chat.textProperty().addListener((obs, oldVal, newVal) -> friendListRenderer.filterChatFriendList(newVal));
        }

        showSection(NavSection.FEED);
        showFriendTab(FriendTab.FRIENDS);
        All();
        updateFriendTabLabels();
        updateNotificationBadges();
        renderEmptyStatesIfNeeded();

        connectToServerAsync();
    }

    private Window getOwnerWindow() {
        return name_Client != null && name_Client.getScene() != null ? name_Client.getScene().getWindow() : null;
    }

    private void connectToServerAsync() {
        if (stopped.get() || !connecting.compareAndSet(false, true)) {
            return;
        }
        String token = UserSession.getInstance().getSessionToken();
        if (token == null || token.isBlank()) {
            connecting.set(false);
            updateConnectionStatus(false, false);
            showGlobalBanner("Phiên đăng nhập không hợp lệ. Vui lòng đăng nhập lại.", "error", "Đăng nhập lại", this::dang_Xuat);
            return;
        }

        updateConnectionStatus(false, true);
        setChatInputEnabled(false);

        bgExecutor.submit(() -> {
            ChatRmiClient previous = rmiClient;
            if (previous != null) {
                previous.disconnect();
            }
            ChatRmiClient nextClient = new ChatRmiClient(createPacketListener());
            boolean ok = nextClient.connect(ServerConfig.getHost(), ServerConfig.getRmiPort(), token);
            Platform.runLater(() -> {
                connecting.set(false);
                if (stopped.get()) {
                    bgExecutor.submit(nextClient::disconnect);
                    return;
                }
                if (ok) {
                    rmiClient = nextClient;
                    updateConnectionStatus(true, false);
                    setChatInputEnabled(true);
                    dismissGlobalBanner();
                    nextClient.sendInitialHandshake();
                    refreshActiveViewData();
                } else {
                    rmiClient = null;
                    updateConnectionStatus(false, false);
                    setChatInputEnabled(false);
                    showGlobalBanner(
                            "Không thể kết nối tới máy chủ WaveTalk. Vui lòng kiểm tra server và thử kết nối lại.",
                            "error",
                            "Kết nối lại",
                            this::reconnectToServer
                    );
                }
            });
        });
    }

    @FXML
    private void reconnectToServer() {
        connectToServerAsync();
    }

    private void updateConnectionStatus(boolean online, boolean isConnecting) {
        connectionStatusPill.getStyleClass().removeAll("status-pill-online", "status-pill-offline", "status-pill-connecting");
        if (isConnecting) {
            connectionStatusPill.getStyleClass().add("status-pill-connecting");
            connectionStatusPill.setText("Đang kết nối...");
            reconnectBtn.setVisible(false);
            reconnectBtn.setManaged(false);
        } else if (online) {
            connectionStatusPill.getStyleClass().add("status-pill-online");
            connectionStatusPill.setText("Đã kết nối");
            reconnectBtn.setVisible(false);
            reconnectBtn.setManaged(false);
        } else {
            connectionStatusPill.getStyleClass().add("status-pill-offline");
            connectionStatusPill.setText("Mất kết nối");
            reconnectBtn.setVisible(true);
            reconnectBtn.setManaged(true);
        }
    }

    private void setChatInputEnabled(boolean enabled) {
        txt_Content.setDisable(!enabled);
        btnSendText.setDisable(!enabled);
        btnChatImage.setDisable(!enabled);
        btnChatFile.setDisable(!enabled);
        btnChatVoice.setDisable(!enabled);
    }

    private void showGlobalBanner(String message, String level, String actionText, Runnable action) {
        globalBannerBox.getStyleClass().removeAll("status-banner-info", "status-banner-success", "status-banner-warning", "status-banner-error");
        String style = switch (level) {
            case "error" -> "status-banner-error";
            case "warning" -> "status-banner-warning";
            case "success" -> "status-banner-success";
            default -> "status-banner-info";
        };
        globalBannerBox.getStyleClass().add(style);
        globalBannerLabel.setText(message != null ? message : "");
        if (actionText != null && action != null) {
            globalBannerActionBtn.setText(actionText);
            globalBannerActionBtn.setOnAction(e -> action.run());
            globalBannerActionBtn.setVisible(true);
            globalBannerActionBtn.setManaged(true);
        } else {
            globalBannerActionBtn.setVisible(false);
            globalBannerActionBtn.setManaged(false);
        }
        globalBannerBox.setVisible(true);
        globalBannerBox.setManaged(true);
    }

    @FXML
    private void dismissGlobalBanner() {
        globalBannerBox.setVisible(false);
        globalBannerBox.setManaged(false);
    }

    private void sendCommand(String... parts) throws IOException {
        ChatRmiClient client = rmiClient;
        if (client == null || !client.isConnected()) {
            throw new IOException("Mất kết nối tới máy chủ.");
        }
        client.sendCommand(parts);
    }

    private boolean isSocketValid() {
        ChatRmiClient client = rmiClient;
        return client != null && client.isConnected();
    }

    private void showSection(NavSection section) {
        activeNav = section;
        setPaneActive(pane_Bai_Viet, section == NavSection.FEED);
        setPaneActive(pane_Tin_Nhan, section == NavSection.MESSAGES);
        setPaneActive(pane_Thong_Bao, section == NavSection.NOTIFICATIONS);
        setPaneActive(pane_Friend, section == NavSection.FRIENDS);
        setPaneActive(pane_Trang_Ca_Nhan, section == NavSection.PROFILE);

        setNavButtonActive(btn_Bai_Viet, iconBaiViet, section == NavSection.FEED);
        setNavButtonActive(btn_Tin_Nhan, iconTinNhan, section == NavSection.MESSAGES);
        setNavButtonActive(btn_Thong_Bao, iconThongBao, section == NavSection.NOTIFICATIONS);
        setNavButtonActive(btn_Ban_Be, iconBanBe, section == NavSection.FRIENDS);
        setNavButtonActive(btn_Trang_Ca_Nhan, iconTrangCaNhan, section == NavSection.PROFILE);

        switch (section) {
            case FEED -> {
                headerTitleLabel.setText("Bảng tin");
                headerSubtitleLabel.setText("Cập nhật bài viết và bình luận từ mọi người");
                headerActionBtn.setText("Làm mới");
                headerActionBtn.setVisible(true);
                headerActionBtn.setManaged(true);
            }
            case MESSAGES -> {
                headerTitleLabel.setText("Tin nhắn");
                headerSubtitleLabel.setText("Trò chuyện thời gian thực cùng bạn bè và phòng chung");
                headerActionBtn.setVisible(false);
                headerActionBtn.setManaged(false);
            }
            case NOTIFICATIONS -> {
                headerTitleLabel.setText("Thông báo");
                headerSubtitleLabel.setText("Cập nhật bình luận, lời mời kết bạn và tương tác mới nhất");
                headerActionBtn.setText("Làm mới");
                headerActionBtn.setVisible(true);
                headerActionBtn.setManaged(true);
            }
            case FRIENDS -> {
                headerTitleLabel.setText("Bạn bè");
                headerSubtitleLabel.setText("Tìm kiếm, quản lý lời mời kết bạn và danh sách bạn bè");
                headerActionBtn.setText("Làm mới");
                headerActionBtn.setVisible(true);
                headerActionBtn.setManaged(true);
            }
            case PROFILE -> {
                headerTitleLabel.setText("Trang cá nhân");
                headerSubtitleLabel.setText("Thông tin tài khoản và các bài viết bạn đã đăng");
                headerActionBtn.setText("Làm mới");
                headerActionBtn.setVisible(true);
                headerActionBtn.setManaged(true);
            }
        }
    }

    private static void setPaneActive(Pane pane, boolean active) {
        pane.setVisible(active);
        pane.setManaged(active);
    }

    private static void setNavButtonActive(Button btn, FontAwesomeIcon icon, boolean active) {
        btn.getStyleClass().removeAll("nav-btn", "nav-btn-active");
        btn.getStyleClass().add(active ? "nav-btn-active" : "nav-btn");
        if (icon != null) {
            icon.getStyleClass().removeAll("nav-icon", "nav-icon-active");
            icon.getStyleClass().add(active ? "nav-icon-active" : "nav-icon");
        }
    }

    @FXML
    private void onHeaderAction() {
        refreshActiveViewData();
    }

    private void refreshActiveViewData() {
        if (!isSocketValid()) {
            return;
        }
        switch (activeNav) {
            case FEED -> loadFeedPosts();
            case NOTIFICATIONS -> loadNotifications();
            case FRIENDS -> refreshFriendsData();
            case PROFILE -> {
                loadProfilePosts();
                bgExecutor.submit(() -> {
                    try {
                        sendCommand(Protocol.GET_PROFILE);
                    } catch (IOException ignored) {
                    }
                });
            }
            case MESSAGES -> {
                if (!isPublicChat && selectedFriendId != null) {
                    loadPrivateHistory(selectedFriendId);
                }
            }
        }
    }

    // --- Smart Auto-Scroll ---
    private boolean isNearBottom(ScrollPane sp) {
        if (sp == null || sp.getContent() == null) {
            return true;
        }
        double viewportH = sp.getViewportBounds().getHeight();
        double contentH = sp.getContent().getBoundsInLocal().getHeight();
        if (viewportH <= 0 || contentH <= viewportH) {
            return true;
        }
        return sp.getVvalue() >= 0.90;
    }

    private void appendChatWithSmartScroll(boolean isPublic, boolean forceScroll, Runnable addUiAction) {
        ScrollPane sp = isPublic ? scroll_All : scroll_one;
        boolean shouldScroll = forceScroll || isNearBottom(sp);
        addUiAction.run();
        if (shouldScroll) {
            Platform.runLater(() -> {
                if (sp.getContent() != null) {
                    sp.layout();
                    sp.setVvalue(1.0);
                }
            });
        }
    }

    // --- Chat State Overlay ---
    private void showChatOverlay(boolean spinner, String title, String subtitle, boolean showRetry) {
        chatStateSpinner.setVisible(spinner);
        chatStateSpinner.setManaged(spinner);
        chatStateTitle.setText(title != null ? title : "");
        chatStateSubtitle.setText(subtitle != null ? subtitle : "");
        chatStateSubtitle.setVisible(subtitle != null && !subtitle.isBlank());
        chatStateSubtitle.setManaged(subtitle != null && !subtitle.isBlank());
        chatStateRetryBtn.setVisible(showRetry);
        chatStateRetryBtn.setManaged(showRetry);
        chatStateOverlay.setVisible(true);
        chatStateOverlay.setManaged(true);
    }

    private void hideChatOverlay() {
        chatStateOverlay.setVisible(false);
        chatStateOverlay.setManaged(false);
    }

    private void updateChatHeaderAvatar(boolean isPublic, String name, String avatarUrl) {
        if (isPublic) {
            StackPane globeBadge = new StackPane();
            globeBadge.setPrefSize(40, 40);
            globeBadge.setMinSize(40, 40);
            globeBadge.setMaxSize(40, 40);
            globeBadge.setStyle("-fx-background-color: #DBEAFE; -fx-background-radius: 999;");
            FontAwesomeIcon globe = new FontAwesomeIcon();
            globe.setGlyphName(FontAwesomeIcons.GLOBE.name());
            globe.setSize("1.35em");
            globe.setFill(Color.web("#2563EB"));
            globeBadge.getChildren().add(globe);
            chatHeaderAvatarHost.getChildren().setAll(globeBadge);
        } else {
            chatHeaderAvatarHost.getChildren().setAll(AvatarFactory.createCircleAvatar(name, avatarUrl, 40));
        }
    }

    private void updatePublicRowActive(boolean active) {
        publicChatRow.getStyleClass().removeAll("chat-row", "chat-row-active");
        publicChatRow.getStyleClass().add(active ? "chat-row-active" : "chat-row");
    }

    // --- RMI Packet Listener ---
    private PacketListener createPacketListener() {
        return new PacketListener() {
            @Override
            public void onFeedPosts(List<PostPayload> posts) {
                List<PostPayload> snapshot = posts != null ? new ArrayList<>(posts) : List.of();
                Platform.runLater(() -> renderFeedPosts(snapshot));
            }

            @Override
            public void onProfilePosts(List<PostPayload> posts) {
                List<PostPayload> snapshot = posts != null ? new ArrayList<>(posts) : List.of();
                Platform.runLater(() -> renderProfilePosts(snapshot));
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
                            chat_List_Add.getChildren().setAll(createEmptyBox("Chưa có bài viết nào",
                                    "Hãy đăng bài viết đầu tiên để chia sẻ cùng mọi người."));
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
            public void onCommentEdited(String postId, String commentId, String newContent) {
                Platform.runLater(() -> {
                    Xu_Ly_SK.PostViewHandle feedHandle = feedPostHandles.get(postId);
                    if (feedHandle != null) {
                        feedHandle.editComment(commentId, newContent);
                    }
                    Xu_Ly_SK.PostViewHandle profileHandle = profilePostHandles.get(postId);
                    if (profileHandle != null) {
                        profileHandle.editComment(commentId, newContent);
                    }
                });
            }

            @Override
            public void onCommentDeleted(String postId, String commentId) {
                Platform.runLater(() -> {
                    Xu_Ly_SK.PostViewHandle feedHandle = feedPostHandles.get(postId);
                    if (feedHandle != null) {
                        feedHandle.removeComment(commentId);
                    }
                    Xu_Ly_SK.PostViewHandle profileHandle = profilePostHandles.get(postId);
                    if (profileHandle != null) {
                        profileHandle.removeComment(commentId);
                    }
                });
            }

            @Override
            public void onCommentHiddenChanged(String postId, String commentId, boolean hidden) {
                Platform.runLater(() -> {
                    Xu_Ly_SK.PostViewHandle feedHandle = feedPostHandles.get(postId);
                    if (feedHandle != null) {
                        feedHandle.setCommentHidden(commentId, hidden);
                    }
                    Xu_Ly_SK.PostViewHandle profileHandle = profilePostHandles.get(postId);
                    if (profileHandle != null) {
                        profileHandle.setCommentHidden(commentId, hidden);
                    }
                });
            }

            @Override
            public void onNotifications(List<NotificationItem> items) {
                Platform.runLater(() -> {
                    notifications.clear();
                    if (items != null) {
                        notifications.addAll(items);
                    }
                    renderNotifications();
                });
            }

            @Override
            public void onNewNotification(NotificationItem item) {
                Platform.runLater(() -> {
                    if (item != null) {
                        notifications.removeIf(existing -> existing.id().equals(item.id()));
                        notifications.add(0, item);
                        renderNotifications();
                        if (activeNav != NavSection.NOTIFICATIONS) {
                            showToastBanner(item.message(), "info");
                        }
                    }
                });
            }

            @Override
            public void onProfileLoaded(UserProfileDto profile) {
                Platform.runLater(() -> applyLoadedProfile(profile));
            }

            @Override
            public void onFriendList(List<FriendEntry> friends) {
                Map<String, String> newClientMap = new HashMap<>();
                Map<String, String> newAvatarMap = new HashMap<>();
                Map<String, Boolean> newStatusMap = new HashMap<>();
                for (FriendEntry f : friends) {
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
                    friendCount = friends.size();
                    updateFriendTabLabels();

                    client_List.getChildren().clear();
                    vbox_List_Friend.getChildren().clear();

                    if (friends.isEmpty()) {
                        Label emptySidebar = new Label("Chưa có bạn bè. Hãy kết bạn trong mục Bạn bè.");
                        emptySidebar.getStyleClass().add("text-caption");
                        emptySidebar.setWrapText(true);
                        emptySidebar.setPadding(new javafx.geometry.Insets(10));
                        client_List.getChildren().add(emptySidebar);

                        vbox_List_Friend.getChildren().add(createEmptyBox("Chưa có bạn bè nào",
                                "Tìm kiếm bạn bè ở ô phía trên hoặc xem mục Đề xuất kết bạn."));
                    } else {
                        for (FriendEntry f : friends) {
                            String friendId = f.id();
                            String friendName = f.name();
                            String avatarUrl = f.avatarUrl();
                            boolean isOnline = f.online();
                            int unread = unreadCounts.getOrDefault(friendId, 0);
                            boolean activeChat = !isPublicChat && friendId.equals(selectedFriendId);

                            HBox chatRow = friendListRenderer.createChatFriendRow(
                                    friendId, friendName, avatarUrl, isOnline, unread, activeChat,
                                    () -> openPrivateChat(friendId, friendName)
                            );
                            client_List.getChildren().add(chatRow);

                            HBox dirRow = friendListRenderer.createFriendDirectoryRow(
                                    friendId, friendName, avatarUrl, isOnline,
                                    () -> {
                                        showSection(NavSection.MESSAGES);
                                        openPrivateChat(friendId, friendName);
                                    },
                                    (targetId, onSuccess, onError) -> confirmAndRemoveFriend(targetId, friendName, onSuccess, onError)
                            );
                            vbox_List_Friend.getChildren().add(dirRow);
                        }
                    }

                    if (!isPublicChat && selectedFriendId != null) {
                        Boolean online = friendStatusMap.get(selectedFriendId);
                        if (online != null) {
                            chatTargetStatusLabel.setText(online ? "Đang hoạt động" : "Ngoại tuyến");
                        }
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
                    if (!isPublicChat && friendId.equals(selectedFriendId)) {
                        chatTargetStatusLabel.setText(isOnline ? "Đang hoạt động" : "Ngoại tuyến");
                    }
                });
            }

            @Override
            public void onFriendAccepted(String friendId, String friendName) {
                showToastBanner("Bạn và " + friendName + " đã trở thành bạn bè.", "success");
                bgExecutor.submit(() -> {
                    try {
                        sendCommand(Protocol.GET_FRIEND_REQUESTS);
                        sendCommand(Protocol.GET_SENT_FRIEND_REQUESTS);
                    } catch (IOException ignored) {
                    }
                });
            }

            @Override
            public void onFriendRemoved(String friendId, String friendName) {
                Platform.runLater(() -> {
                    unreadCounts.remove(friendId);
                    friendListRenderer.updateTinNhanButtonBadge(unreadCounts);
                    if (friendId.equals(selectedFriendId)) {
                        selectedFriendId = null;
                        selectedFriendName = null;
                        chat_List.getChildren().clear();
                        All();
                    }
                });
            }

            @Override
            public void onSearchResults(List<UserSummary> users) {
                Platform.runLater(() -> {
                    searchFriendBtn.setDisable(false);
                    searchFriendBtn.setText("Tìm kiếm");
                    vBox_Search_Friend.getChildren().clear();
                    searchResultsSection.setVisible(true);
                    searchResultsSection.setManaged(true);
                    if (users.isEmpty()) {
                        searchResultsTitle.setText("Kết quả tìm kiếm (0)");
                        vBox_Search_Friend.getChildren().add(createEmptyBox("Không tìm thấy người dùng phù hợp",
                                "Thử tìm với tên đăng nhập khác hoặc kiểm tra trong danh sách bạn bè."));
                        return;
                    }
                    searchResultsTitle.setText("Kết quả tìm kiếm (" + users.size() + ")");
                    for (UserSummary u : users) {
                        vBox_Search_Friend.getChildren().add(createAddFriendRow(u.id(), u.name(), u.avatarUrl()));
                    }
                });
            }

            @Override
            public void onSuggestedFriends(List<UserSummary> users) {
                Platform.runLater(() -> {
                    if (vBox_Suggest_Friend == null) return;
                    vBox_Suggest_Friend.getChildren().clear();
                    if (users.isEmpty()) {
                        vBox_Suggest_Friend.getChildren().add(createEmptyBox("Không có đề xuất kết bạn mới",
                                "Tất cả người dùng phù hợp đã là bạn bè hoặc đang chờ xử lý."));
                        return;
                    }
                    for (UserSummary u : users) {
                        vBox_Suggest_Friend.getChildren().add(createAddFriendRow(u.id(), u.name(), u.avatarUrl()));
                    }
                });
            }

            @Override
            public void onNewFriendRequest(String requesterId, String requesterName, String requesterAvatar) {
                Platform.runLater(() -> {
                    boolean alreadyExists = vBox_Accept_Friend.getChildren().stream()
                            .anyMatch(node -> requesterId.equals(node.getUserData()));
                    if (!alreadyExists) {
                        vBox_Accept_Friend.getChildren().removeIf(n -> "EMPTY_BOX".equals(n.getUserData()));
                        vBox_Accept_Friend.getChildren().add(0, createFriendRequestRow(requesterId, requesterName, requesterAvatar));
                        receivedRequestCount++;
                        updateFriendTabLabels();
                    }
                    showToastBanner(requesterName + " đã gửi cho bạn lời mời kết bạn.", "info");
                });
            }

            @Override
            public void onFriendRequests(List<UserSummary> requests) {
                Platform.runLater(() -> {
                    receivedRequestCount = requests.size();
                    updateFriendTabLabels();
                    vBox_Accept_Friend.getChildren().clear();
                    if (requests.isEmpty()) {
                        vBox_Accept_Friend.getChildren().add(createEmptyBox("Chưa có lời mời kết bạn nào",
                                "Khi có người gửi lời mời kết bạn, thông tin sẽ hiển thị tại đây."));
                        return;
                    }
                    for (UserSummary r : requests) {
                        vBox_Accept_Friend.getChildren().add(createFriendRequestRow(r.id(), r.name(), r.avatarUrl()));
                    }
                });
            }

            @Override
            public void onSentFriendRequests(List<UserSummary> requests) {
                Platform.runLater(() -> {
                    sentRequestCount = requests.size();
                    updateFriendTabLabels();
                    vBox_Sent_Friend.getChildren().clear();
                    if (requests.isEmpty()) {
                        vBox_Sent_Friend.getChildren().add(createEmptyBox("Chưa có lời mời đã gửi",
                                "Các lời mời kết bạn bạn đã gửi và đang chờ phản hồi sẽ xuất hiện tại đây."));
                        return;
                    }
                    for (UserSummary r : requests) {
                        vBox_Sent_Friend.getChildren().add(createSentRequestRow(r.id(), r.name(), r.avatarUrl()));
                    }
                });
            }

            @Override
            public void onPrivateText(String senderId, String senderName, String msg) {
                boolean isSender = senderId.equals(idUser);
                Platform.runLater(() -> handleIncomingPrivateMessage(
                        senderId,
                        isSender,
                        () -> messageRenderer.displayText(msg, isSender, false)
                ));
            }

            @Override
            public void onMessageHistory(String partnerId, List<HistoryMessage> messages, boolean error) {
                Platform.runLater(() -> {
                    if (isPublicChat || !partnerId.equals(selectedFriendId)) {
                        return;
                    }
                    chat_List.getChildren().clear();
                    if (error) {
                        showChatOverlay(false, "Không thể tải lịch sử trò chuyện",
                                "Đã xảy ra lỗi khi tải tin nhắn từ máy chủ.", true);
                        return;
                    }
                    if (messages.isEmpty()) {
                        showChatOverlay(false, "Chưa có tin nhắn nào",
                                "Hãy gửi lời chào đầu tiên để bắt đầu cuộc trò chuyện!", false);
                        return;
                    }
                    hideChatOverlay();
                    appendChatWithSmartScroll(false, true, () -> {
                        for (HistoryMessage m : messages) {
                            boolean isSender = m.senderId().equals(idUser);
                            switch (m.msgType()) {
                                case Protocol.MESSAGE -> messageRenderer.displayText(new String(m.content(), StandardCharsets.UTF_8), isSender, false);
                                case Protocol.IMAGE -> messageRenderer.displayImage(m.fileName(), m.content(), isSender, false);
                                case Protocol.FILE -> messageRenderer.displayFileMessage(m.fileName(), m.content(), isSender, false);
                                case Protocol.VOICE -> messageRenderer.displayVoice(m.fileName(), m.content(), isSender, false);
                            }
                        }
                    });
                });
            }

            @Override
            public void onPrivateImage(String senderId, String senderName, String imageName, byte[] imageData) {
                boolean isSender = senderId.equals(idUser);
                Platform.runLater(() -> handleIncomingPrivateMessage(
                        senderId,
                        isSender,
                        () -> messageRenderer.displayImage(imageName, imageData, isSender, false)
                ));
            }

            @Override
            public void onPublicImage(String senderName, String imageName, byte[] imageData) {
                boolean isSender = senderName.equals(nameUser);
                Platform.runLater(() -> {
                    if (isPublicChat) hideChatOverlay();
                    appendChatWithSmartScroll(true, isSender,
                            () -> messageRenderer.displayImage(isSender ? null : senderName, imageName, imageData, isSender, true));
                });
            }

            @Override
            public void onPrivateFile(String senderId, String senderName, String fileName, byte[] fileData) {
                boolean isSender = senderId.equals(idUser);
                Platform.runLater(() -> handleIncomingPrivateMessage(
                        senderId,
                        isSender,
                        () -> messageRenderer.displayFileMessage(fileName, fileData, isSender, false)
                ));
            }

            @Override
            public void onPublicFile(String senderName, String fileName, byte[] fileData) {
                boolean isSender = senderName.equals(nameUser);
                Platform.runLater(() -> {
                    if (isPublicChat) hideChatOverlay();
                    appendChatWithSmartScroll(true, isSender,
                            () -> messageRenderer.displayFileMessage(isSender ? null : senderName, fileName, fileData, isSender, true));
                });
            }

            @Override
            public void onPrivateVoice(String senderId, String senderName, String voiceName, byte[] voiceData) {
                boolean isSender = senderId.equals(idUser);
                Platform.runLater(() -> handleIncomingPrivateMessage(
                        senderId,
                        isSender,
                        () -> messageRenderer.displayVoice(voiceName, voiceData, isSender, false)
                ));
            }

            @Override
            public void onPublicVoice(String senderName, String voiceName, byte[] voiceData) {
                boolean isSender = senderName.equals(nameUser);
                Platform.runLater(() -> {
                    if (isPublicChat) hideChatOverlay();
                    appendChatWithSmartScroll(true, isSender,
                            () -> messageRenderer.displayVoice(isSender ? null : senderName, voiceName, voiceData, isSender, true));
                });
            }

            @Override
            public void onPublicText(String senderId, String content) {
                boolean isSender = senderId.equals(idUser);
                Platform.runLater(() -> {
                    if (isPublicChat) hideChatOverlay();
                    appendChatWithSmartScroll(true, isSender, () -> messageRenderer.displayText(content, isSender, true));
                });
            }

            @Override
            public void onPublicEmoji(String senderName, String emoji) {
                boolean isSender = senderName.equals(nameUser);
                Platform.runLater(() -> {
                    if (isPublicChat) hideChatOverlay();
                    appendChatWithSmartScroll(true, isSender, () -> messageRenderer.displayText(senderName + ": " + emoji, isSender, true));
                });
            }

            @Override
            public void onServerError(String errMsg) {
                Platform.runLater(() -> showGlobalBanner(errMsg, "error", null, null));
            }

            @Override
            public void onQueryError(String command, String errorMessage) {
                Platform.runLater(() -> {
                    switch (command) {
                        case Protocol.GET_POST -> showFeedErrorState(errorMessage);
                        case Protocol.POST_TCN -> showProfileErrorState(errorMessage);
                        case Protocol.SEARCH_USERS -> {
                            searchFriendBtn.setDisable(false);
                            searchFriendBtn.setText("Tìm kiếm");
                            showGlobalBanner("Lỗi tìm kiếm người dùng: " + errorMessage, "error", null, null);
                        }
                        default -> showGlobalBanner(errorMessage, "error", null, null);
                    }
                });
            }

            @Override
            public void onConnectionLost() {
                Platform.runLater(() -> {
                    updateConnectionStatus(false, false);
                    setChatInputEnabled(false);
                    if (voiceRecorderService.isRecording()) {
                        cancelVoiceRecording();
                    }
                    showGlobalBanner(
                            "Kết nối tới máy chủ bị gián đoạn. Nhấn \"Kết nối lại\" để khôi phục.",
                            "error",
                            "Kết nối lại",
                            Chat_App_Controller.this::reconnectToServer
                    );
                });
            }
        };
    }

    private void showToastBanner(String message, String level) {
        Platform.runLater(() -> showGlobalBanner(message, level, null, null));
    }

    private void renderFeedPosts(List<PostPayload> posts) {
        List<VBox> newPosts = new ArrayList<>();
        Map<String, Xu_Ly_SK.PostViewHandle> newHandles = new HashMap<>();
        Xu_Ly_SK.PostActions actions = createPostActions();
        for (PostPayload post : posts) {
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

        if (postList.isEmpty()) {
            chat_List_Add.getChildren().setAll(createEmptyBox("Chưa có bài viết nào",
                    "Hãy chia sẻ trạng thái hoặc hình ảnh đầu tiên lên bảng tin."));
        } else {
            chat_List_Add.getChildren().setAll(postList);
        }
    }

    private void renderProfilePosts(List<PostPayload> posts) {
        List<VBox> newPosts = new ArrayList<>();
        Map<String, Xu_Ly_SK.PostViewHandle> newHandles = new HashMap<>();
        Xu_Ly_SK.PostActions actions = createPostActions();
        for (PostPayload post : posts) {
            List<Xu_Ly_SK.CommentItem> comments = mapComments(post.comments());
            Xu_Ly_SK.PostViewHandle handle = Xu_Ly_SK.createPostView(
                    post.postId(), post.authorId(), idUser, post.username(), post.avatarUrl(),
                    post.content(), post.createdAt(), post.picture(),
                    Constants.HOME_POST_IMAGE_WIDTH, comments, actions
            );
            newHandles.put(post.postId(), handle);
            newPosts.add(handle.getPostBox());
        }
        postListTcn.clear();
        postListTcn.addAll(newPosts);
        profilePostHandles.clear();
        profilePostHandles.putAll(newHandles);
        updatePersonalPage();
    }

    private void showFeedErrorState(String message) {
        VBox box = createErrorStateBox("Không thể tải bảng tin", message, this::loadFeedPosts);
        chat_List_Add.getChildren().setAll(box);
    }

    private void showProfileErrorState(String message) {
        VBox box = createErrorStateBox("Không thể tải bài viết cá nhân", message, this::loadProfilePosts);
        chat_List_Trang_Ca_Nhan.getChildren().setAll(box);
    }

    private VBox createEmptyBox(String title, String subtitle) {
        VBox box = new VBox(6);
        box.getStyleClass().add("empty-state-box");
        box.setUserData("EMPTY_BOX");
        Label t = new Label(title);
        t.getStyleClass().add("empty-state-title");
        t.setWrapText(true);
        Label s = new Label(subtitle);
        s.getStyleClass().add("empty-state-subtitle");
        s.setWrapText(true);
        box.getChildren().addAll(t, s);
        return box;
    }

    private VBox createErrorStateBox(String title, String subtitle, Runnable onRetry) {
        VBox box = createEmptyBox(title, subtitle);
        Button retry = new Button("Thử lại");
        retry.getStyleClass().add("btn-secondary");
        retry.setOnAction(e -> onRetry.run());
        box.getChildren().add(retry);
        return box;
    }

    private void renderEmptyStatesIfNeeded() {
        if (vbox_List_Friend.getChildren().isEmpty()) {
            vbox_List_Friend.getChildren().add(createEmptyBox("Đang tải danh sách bạn bè...", "Vui lòng đợi trong giây lát."));
        }
        if (vBox_Accept_Friend.getChildren().isEmpty()) {
            vBox_Accept_Friend.getChildren().add(createEmptyBox("Chưa có lời mời kết bạn nào",
                    "Khi có người gửi lời mời kết bạn, thông tin sẽ hiển thị tại đây."));
        }
        if (vBox_Sent_Friend.getChildren().isEmpty()) {
            vBox_Sent_Friend.getChildren().add(createEmptyBox("Chưa có lời mời đã gửi",
                    "Các lời mời bạn đã gửi và đang chờ phản hồi sẽ xuất hiện tại đây."));
        }
        if (vBox_Suggest_Friend.getChildren().isEmpty()) {
            vBox_Suggest_Friend.getChildren().add(createEmptyBox("Chưa có đề xuất kết bạn",
                    "Nhấn \"Làm mới\" để kiểm tra các tài khoản mới."));
        }
    }

    private List<Xu_Ly_SK.CommentItem> mapComments(List<ChatRmiClient.CommentPayload> payloads) {
        List<Xu_Ly_SK.CommentItem> comments = new ArrayList<>();
        for (ChatRmiClient.CommentPayload c : payloads) {
            comments.add(new Xu_Ly_SK.CommentItem(
                    c.id(),
                    c.userId(),
                    c.username(),
                    c.avatarUrl(),
                    c.content(),
                    c.createdAt(),
                    c.hidden()
            ));
        }
        return comments;
    }

    // --- Friend Actions ---
    private HBox createAddFriendRow(String targetId, String targetName, String avatarUrl) {
        return friendListRenderer.createAddFriendRow(
                targetId,
                targetName,
                avatarUrl,
                (id, onSuccess, onError) -> runFriendCommand(Protocol.ADD_FRIEND, id, () -> {
                    onSuccess.run();
                    refreshSentRequestsAsync();
                    showToastBanner("Đã gửi lời mời kết bạn tới " + targetName + ".", "success");
                }, onError),
                err -> showGlobalBanner(err, "error", null, null)
        );
    }

    private HBox createFriendRequestRow(String requesterId, String requesterName, String avatarUrl) {
        return friendListRenderer.createFriendRequestRow(
                requesterId,
                requesterName,
                avatarUrl,
                (id, onSuccess, onError) -> runFriendCommand(Protocol.ACCEPT_FRIEND, id, () -> {
                    vBox_Accept_Friend.getChildren().removeIf(n -> id.equals(n.getUserData()));
                    receivedRequestCount = Math.max(0, receivedRequestCount - 1);
                    updateFriendTabLabels();
                    if (vBox_Accept_Friend.getChildren().isEmpty()) {
                        vBox_Accept_Friend.getChildren().add(createEmptyBox("Chưa có lời mời kết bạn nào",
                                "Khi có người gửi lời mời kết bạn, thông tin sẽ hiển thị tại đây."));
                    }
                    onSuccess.run();
                }, onError),
                (id, onSuccess, onError) -> runFriendCommand(Protocol.REJECT_FRIEND, id, () -> {
                    vBox_Accept_Friend.getChildren().removeIf(n -> id.equals(n.getUserData()));
                    receivedRequestCount = Math.max(0, receivedRequestCount - 1);
                    updateFriendTabLabels();
                    if (vBox_Accept_Friend.getChildren().isEmpty()) {
                        vBox_Accept_Friend.getChildren().add(createEmptyBox("Chưa có lời mời kết bạn nào",
                                "Khi có người gửi lời mời kết bạn, thông tin sẽ hiển thị tại đây."));
                    }
                    showToastBanner("Đã từ chối lời mời kết bạn từ " + requesterName + ".", "info");
                    onSuccess.run();
                }, onError),
                err -> showGlobalBanner(err, "error", null, null)
        );
    }

    private HBox createSentRequestRow(String targetId, String targetName, String avatarUrl) {
        return friendListRenderer.createSentRequestRow(
                targetId,
                targetName,
                avatarUrl,
                (id, onSuccess, onError) -> runFriendCommand(Protocol.CANCEL_FRIEND_REQUEST, id, () -> {
                    vBox_Sent_Friend.getChildren().removeIf(n -> id.equals(n.getUserData()));
                    sentRequestCount = Math.max(0, sentRequestCount - 1);
                    updateFriendTabLabels();
                    if (vBox_Sent_Friend.getChildren().isEmpty()) {
                        vBox_Sent_Friend.getChildren().add(createEmptyBox("Chưa có lời mời đã gửi",
                                "Các lời mời bạn đã gửi và đang chờ phản hồi sẽ xuất hiện tại đây."));
                    }
                    showToastBanner("Đã thu hồi lời mời kết bạn tới " + targetName + ".", "info");
                    onSuccess.run();
                }, onError),
                err -> showGlobalBanner(err, "error", null, null)
        );
    }

    private void confirmAndRemoveFriend(String friendId, String friendName, Runnable onSuccess, Consumer<String> onError) {
        boolean confirmed = DialogHelper.showConfirm(
                getOwnerWindow(),
                "Xác nhận hủy kết bạn",
                "Bạn có chắc chắn muốn hủy kết bạn với " + friendName + "?",
                "Hủy kết bạn",
                true
        );
        if (!confirmed) {
            onSuccess.run();
            return;
        }
        runFriendCommand(Protocol.REMOVE_FRIEND, friendId, () -> {
            showToastBanner("Đã hủy kết bạn với " + friendName + ".", "info");
            onSuccess.run();
        }, err -> {
            showGlobalBanner(err, "error", null, null);
            onError.accept(err);
        });
    }

    private void runFriendCommand(String command, String targetId, Runnable onSuccess, Consumer<String> onError) {
        if (!isSocketValid()) {
            String msg = "Mất kết nối với máy chủ. Không thể thực hiện thao tác.";
            showGlobalBanner(msg, "error", "Kết nối lại", this::reconnectToServer);
            if (onError != null) onError.accept(msg);
            return;
        }
        bgExecutor.submit(() -> {
            try {
                sendCommand(command, targetId);
                Platform.runLater(() -> {
                    if (onSuccess != null) onSuccess.run();
                });
            } catch (IOException ex) {
                String msg = ex.getMessage() != null && !ex.getMessage().isBlank()
                        ? ex.getMessage()
                        : "Thao tác không thành công.";
                Platform.runLater(() -> {
                    if (onError != null) onError.accept(msg);
                });
            }
        });
    }

    private void refreshSentRequestsAsync() {
        bgExecutor.submit(() -> {
            try {
                sendCommand(Protocol.GET_SENT_FRIEND_REQUESTS);
            } catch (IOException ignored) {
            }
        });
    }

    private void updateFriendTabLabels() {
        tabFriendsBtn.setText("Bạn bè (" + friendCount + ")");
        tabRequestsBtn.setText("Lời mời nhận được (" + receivedRequestCount + ")");
        tabSentBtn.setText("Lời mời đã gửi (" + sentRequestCount + ")");
        btn_Ban_Be.setText(receivedRequestCount > 0 ? "Bạn bè (" + receivedRequestCount + ")" : "Bạn bè");
    }

    @FXML private void showFriendsTab() { showFriendTab(FriendTab.FRIENDS); }
    @FXML private void showRequestsTab() { showFriendTab(FriendTab.RECEIVED); }
    @FXML private void showSentTab() { showFriendTab(FriendTab.SENT); }
    @FXML private void showSuggestTab() { showFriendTab(FriendTab.SUGGESTED); }

    private void showFriendTab(FriendTab tab) {
        activeFriendTab = tab;
        setPaneActive(vbox_List_Friend, tab == FriendTab.FRIENDS);
        setPaneActive(vBox_Accept_Friend, tab == FriendTab.RECEIVED);
        setPaneActive(vBox_Sent_Friend, tab == FriendTab.SENT);
        setPaneActive(vBox_Suggest_Friend, tab == FriendTab.SUGGESTED);

        setSubTabActive(tabFriendsBtn, tab == FriendTab.FRIENDS);
        setSubTabActive(tabRequestsBtn, tab == FriendTab.RECEIVED);
        setSubTabActive(tabSentBtn, tab == FriendTab.SENT);
        setSubTabActive(tabSuggestBtn, tab == FriendTab.SUGGESTED);
    }

    private static void setSubTabActive(Button btn, boolean active) {
        btn.getStyleClass().removeAll("subtab-btn", "subtab-btn-active");
        btn.getStyleClass().add(active ? "subtab-btn-active" : "subtab-btn");
    }

    // --- Messaging ---
    private void handleIncomingPrivateMessage(String senderId, boolean isSender, Runnable renderAction) {
        if (!isPublicChat && selectedFriendId != null && senderId.equals(selectedFriendId)) {
            hideChatOverlay();
            messageRenderer.clearEmptyChatPlaceholder();
            appendChatWithSmartScroll(false, isSender, renderAction);
        } else if (!isSender) {
            int newCount = unreadCounts.merge(senderId, 1, Integer::sum);
            friendListRenderer.updateFriendUnreadBadge(senderId, newCount, true);
            friendListRenderer.updateTinNhanButtonBadge(unreadCounts);
        }
    }

    private void openPrivateChat(String friendId, String friendName) {
        isPublicChat = false;
        selectedFriendId = friendId;
        selectedFriendName = friendName;
        scroll_All.setVisible(false);
        scroll_All.setManaged(false);
        scroll_one.setVisible(true);
        scroll_one.setManaged(true);

        updatePublicRowActive(false);
        friendListRenderer.setActiveChatRow(friendId);

        label_Name.setText(friendName);
        Boolean online = friendStatusMap.get(friendId);
        chatTargetStatusLabel.setText(Boolean.TRUE.equals(online) ? "Đang hoạt động" : "Ngoại tuyến");
        updateChatHeaderAvatar(false, friendName, friendAvatarMap.get(friendId));

        unreadCounts.remove(friendId);
        friendListRenderer.updateFriendUnreadBadge(friendId, 0, false);
        friendListRenderer.updateTinNhanButtonBadge(unreadCounts);

        loadPrivateHistory(friendId);
    }

    private void loadPrivateHistory(String friendId) {
        chat_List.getChildren().clear();
        if (!isSocketValid()) {
            showChatOverlay(false, "Mất kết nối máy chủ", "Không thể tải lịch sử trò chuyện khi chưa kết nối.", true);
            return;
        }
        long seq = chatLoadSeq.incrementAndGet();
        showChatOverlay(true, "Đang tải lịch sử trò chuyện...", "", false);
        bgExecutor.submit(() -> {
            try {
                sendCommand(Protocol.GET_MESSAGES, friendId);
            } catch (IOException e) {
                Platform.runLater(() -> {
                    if (!isPublicChat && friendId.equals(selectedFriendId) && seq == chatLoadSeq.get()) {
                        showChatOverlay(false, "Không thể tải lịch sử trò chuyện", e.getMessage(), true);
                    }
                });
            }
        });
    }

    @FXML
    private void retryCurrentChatHistory() {
        if (!isPublicChat && selectedFriendId != null) {
            loadPrivateHistory(selectedFriendId);
        }
    }

    @FXML
    private void All() {
        isPublicChat = true;
        selectedFriendId = null;
        selectedFriendName = null;
        scroll_one.setVisible(false);
        scroll_one.setManaged(false);
        scroll_All.setVisible(true);
        scroll_All.setManaged(true);

        updatePublicRowActive(true);
        friendListRenderer.setActiveChatRow(null);
        hideChatOverlay();

        label_Name.setText("Chat Tổng");
        chatTargetStatusLabel.setText("Phòng trò chuyện chung của mọi thành viên");
        updateChatHeaderAvatar(true, "Chat Tổng", null);
    }

    @FXML
    private void sentContent() {
        if (!isSocketValid()) {
            showGlobalBanner("Mất kết nối tới máy chủ. Vui lòng kết nối lại trước khi gửi.", "error", "Kết nối lại", this::reconnectToServer);
            return;
        }
        String content = txt_Content.getText();
        if (content == null || content.trim().isEmpty()) {
            return;
        }
        final boolean sendPublic = isPublicChat;
        final String targetId = selectedFriendId;
        if (!sendPublic && (targetId == null || targetId.isBlank())) {
            showGlobalBanner("Vui lòng chọn người nhận hoặc chuyển sang Chat Tổng.", "warning", null, null);
            return;
        }
        if (!sendingMessage.compareAndSet(false, true)) {
            return;
        }

        btnSendText.setDisable(true);
        setChatSendStatus("Đang gửi tin nhắn...");

        bgExecutor.submit(() -> {
            try {
                if (!sendPublic) {
                    sendCommand(Protocol.MESSAGE, targetId, content);
                } else {
                    sendCommand(Protocol.TONG, content);
                }
                Platform.runLater(() -> {
                    try {
                        txt_Content.clear();
                        if (!sendPublic && targetId.equals(selectedFriendId) && !isPublicChat) {
                            hideChatOverlay();
                            messageRenderer.clearEmptyChatPlaceholder();
                            appendChatWithSmartScroll(false, true, () -> messageRenderer.displayText(content, true, false));
                        } else if (sendPublic && isPublicChat) {
                            hideChatOverlay();
                            appendChatWithSmartScroll(true, true, () -> messageRenderer.displayText(content, true, true));
                        }
                    } finally {
                        clearChatSendStatus();
                        btnSendText.setDisable(!isSocketValid());
                        sendingMessage.set(false);
                    }
                });
            } catch (IOException e) {
                Platform.runLater(() -> {
                    clearChatSendStatus();
                    btnSendText.setDisable(!isSocketValid());
                    sendingMessage.set(false);
                    showGlobalBanner("Không thể gửi tin nhắn: " + e.getMessage(), "error", null, null);
                });
            }
        });
    }

    private void setChatSendStatus(String status) {
        chatSendStatusLabel.setText(status);
        chatSendStatusLabel.setVisible(true);
        chatSendStatusLabel.setManaged(true);
    }

    private void clearChatSendStatus() {
        chatSendStatusLabel.setText("");
        chatSendStatusLabel.setVisible(false);
        chatSendStatusLabel.setManaged(false);
    }

    @FXML
    public void clickIconPicture() {
        boolean sendPublic = isPublicChat;
        String targetId = selectedFriendId;
        if (!sendPublic && targetId == null) {
            showGlobalBanner("Vui lòng chọn người nhận trước khi gửi ảnh.", "warning", null, null);
            return;
        }
        if (!isSocketValid()) {
            showGlobalBanner("Mất kết nối tới máy chủ.", "error", "Kết nối lại", this::reconnectToServer);
            return;
        }
        FileChooser fileChooser = new FileChooser();
        fileChooser.setTitle("Chọn ảnh để gửi");
        fileChooser.getExtensionFilters().add(
                new FileChooser.ExtensionFilter("Tệp ảnh", "*.png", "*.jpg", "*.jpeg", "*.gif")
        );
        File file = fileChooser.showOpenDialog(getOwnerWindow());
        if (file == null) {
            return;
        }
        if (file.length() > Constants.MAX_FILE_SIZE) {
            DialogHelper.showAlert(Alert.AlertType.WARNING, getOwnerWindow(), "Ảnh quá lớn",
                    "Vui lòng chọn ảnh nhỏ hơn 10MB.");
            return;
        }

        btnChatImage.setDisable(true);
        setChatSendStatus("Đang gửi ảnh: " + file.getName() + "...");

        bgExecutor.submit(() -> {
            try {
                byte[] imageData = Files.readAllBytes(file.toPath());
                ChatRmiClient client = rmiClient;
                if (client == null || !client.isConnected()) {
                    throw new IOException("Mất kết nối tới máy chủ.");
                }
                client.sendMedia(sendPublic, Protocol.TONG_IMAGE, Protocol.IMAGE, targetId, file.getName(), imageData);
                Platform.runLater(() -> {
                    try {
                        if (!sendPublic && targetId.equals(selectedFriendId) && !isPublicChat) {
                            hideChatOverlay();
                            messageRenderer.clearEmptyChatPlaceholder();
                            appendChatWithSmartScroll(false, true, () -> messageRenderer.displayImage(file.getName(), imageData, true, false));
                        } else if (sendPublic && isPublicChat) {
                            hideChatOverlay();
                            appendChatWithSmartScroll(true, true, () -> messageRenderer.displayImage(file.getName(), imageData, true, true));
                        }
                    } finally {
                        clearChatSendStatus();
                        btnChatImage.setDisable(!isSocketValid());
                    }
                });
            } catch (IOException e) {
                Platform.runLater(() -> {
                    clearChatSendStatus();
                    btnChatImage.setDisable(!isSocketValid());
                    showGlobalBanner("Lỗi gửi ảnh: " + e.getMessage(), "error", null, null);
                });
            }
        });
    }

    @FXML
    public void clickIconFile() {
        boolean sendPublic = isPublicChat;
        String targetId = selectedFriendId;
        if (!sendPublic && targetId == null) {
            showGlobalBanner("Vui lòng chọn người nhận trước khi gửi tệp.", "warning", null, null);
            return;
        }
        if (!isSocketValid()) {
            showGlobalBanner("Mất kết nối tới máy chủ.", "error", "Kết nối lại", this::reconnectToServer);
            return;
        }
        FileChooser fileChooser = new FileChooser();
        fileChooser.setTitle("Chọn tệp để gửi");
        File file = fileChooser.showOpenDialog(getOwnerWindow());
        if (file == null) {
            return;
        }
        if (file.length() > Constants.MAX_FILE_SIZE) {
            DialogHelper.showAlert(Alert.AlertType.WARNING, getOwnerWindow(), "Tệp quá lớn",
                    "Vui lòng chọn tệp nhỏ hơn 10MB.");
            return;
        }

        btnChatFile.setDisable(true);
        setChatSendStatus("Đang gửi tệp: " + file.getName() + "...");

        bgExecutor.submit(() -> {
            try {
                byte[] fileData = Files.readAllBytes(file.toPath());
                ChatRmiClient client = rmiClient;
                if (client == null || !client.isConnected()) {
                    throw new IOException("Mất kết nối tới máy chủ.");
                }
                client.sendMedia(sendPublic, Protocol.TONG_FILE, Protocol.FILE, targetId, file.getName(), fileData);
                Platform.runLater(() -> {
                    try {
                        if (!sendPublic && targetId.equals(selectedFriendId) && !isPublicChat) {
                            hideChatOverlay();
                            messageRenderer.clearEmptyChatPlaceholder();
                            appendChatWithSmartScroll(false, true, () -> messageRenderer.displayFileMessage(file.getName(), fileData, true, false));
                        } else if (sendPublic && isPublicChat) {
                            hideChatOverlay();
                            appendChatWithSmartScroll(true, true, () -> messageRenderer.displayFileMessage(file.getName(), fileData, true, true));
                        }
                    } finally {
                        clearChatSendStatus();
                        btnChatFile.setDisable(!isSocketValid());
                    }
                });
            } catch (IOException e) {
                Platform.runLater(() -> {
                    clearChatSendStatus();
                    btnChatFile.setDisable(!isSocketValid());
                    showGlobalBanner("Lỗi gửi tệp: " + e.getMessage(), "error", null, null);
                });
            }
        });
    }

    @FXML
    public void clickIconVoice() {
        boolean sendPublic = isPublicChat;
        String targetId = selectedFriendId;
        if (!sendPublic && targetId == null) {
            showGlobalBanner("Vui lòng chọn người nhận trước khi gửi ghi âm.", "warning", null, null);
            return;
        }
        if (!isSocketValid()) {
            showGlobalBanner("Mất kết nối tới máy chủ.", "error", "Kết nối lại", this::reconnectToServer);
            return;
        }
        if (!voiceRecorderService.isRecording()) {
            try {
                voiceRecorderService.startRecording();
                recordingBar.setVisible(true);
                recordingBar.setManaged(true);
                recordingStatusLabel.setText("Đang ghi âm... Nhấn \"Gửi ghi âm\" để gửi hoặc \"Hủy\" để bỏ.");
                btnChatVoice.getStyleClass().removeAll("btn-icon");
                btnChatVoice.getStyleClass().add("btn-icon-active");
                voiceMicIcon.setFill(Color.web("#DC2626"));
            } catch (LineUnavailableException e) {
                DialogHelper.showAlert(Alert.AlertType.ERROR, getOwnerWindow(), "Không thể ghi âm",
                        "Không thể truy cập micro trên thiết bị: " + e.getMessage());
            }
        } else {
            hideRecordingBar();
            btnChatVoice.setDisable(true);
            setChatSendStatus("Đang xử lý và gửi ghi âm...");

            bgExecutor.submit(() -> {
                try {
                    byte[] wavData = voiceRecorderService.stopRecordingToWavBytes();
                    if (wavData.length == 0) {
                        Platform.runLater(() -> {
                            clearChatSendStatus();
                            btnChatVoice.setDisable(!isSocketValid());
                            showGlobalBanner("Không thu được dữ liệu âm thanh.", "warning", null, null);
                        });
                        return;
                    }
                    if (wavData.length > Constants.MAX_FILE_SIZE) {
                        Platform.runLater(() -> {
                            clearChatSendStatus();
                            btnChatVoice.setDisable(!isSocketValid());
                            showGlobalBanner("Ghi âm vượt quá giới hạn 10MB.", "warning", null, null);
                        });
                        return;
                    }
                    String fileName = "voice_" + LocalDateTime.now().toString().replace(":", "-") + ".wav";
                    ChatRmiClient client = rmiClient;
                    if (client == null || !client.isConnected()) {
                        throw new IOException("Mất kết nối tới máy chủ.");
                    }
                    client.sendMedia(sendPublic, Protocol.TONG_VOICE, Protocol.VOICE, targetId, fileName, wavData);
                    Platform.runLater(() -> {
                        try {
                            if (!sendPublic && targetId.equals(selectedFriendId) && !isPublicChat) {
                                hideChatOverlay();
                                messageRenderer.clearEmptyChatPlaceholder();
                                appendChatWithSmartScroll(false, true, () -> messageRenderer.displayVoice(fileName, wavData, true, false));
                            } else if (sendPublic && isPublicChat) {
                                hideChatOverlay();
                                appendChatWithSmartScroll(true, true, () -> messageRenderer.displayVoice(fileName, wavData, true, true));
                            }
                        } finally {
                            clearChatSendStatus();
                            btnChatVoice.setDisable(!isSocketValid());
                        }
                    });
                } catch (IOException e) {
                    Platform.runLater(() -> {
                        clearChatSendStatus();
                        btnChatVoice.setDisable(!isSocketValid());
                        showGlobalBanner("Lỗi gửi ghi âm: " + e.getMessage(), "error", null, null);
                    });
                }
            });
        }
    }

    @FXML
    private void cancelVoiceRecording() {
        voiceRecorderService.cancelRecording();
        hideRecordingBar();
    }

    private void hideRecordingBar() {
        recordingBar.setVisible(false);
        recordingBar.setManaged(false);
        btnChatVoice.getStyleClass().removeAll("btn-icon-active");
        if (!btnChatVoice.getStyleClass().contains("btn-icon")) {
            btnChatVoice.getStyleClass().add("btn-icon");
        }
        voiceMicIcon.setFill(Color.web("#475569"));
    }

    // --- Navigation & Section Loading ---
    @FXML
    private void tin_Nhan() {
        showSection(NavSection.MESSAGES);
    }

    @FXML
    private void bai_Viet() {
        showSection(NavSection.FEED);
        loadFeedPosts();
    }

    private void loadFeedPosts() {
        if (!isSocketValid()) {
            showFeedErrorState("Chưa kết nối tới máy chủ. Nhấn \"Kết nối lại\" để tải bảng tin.");
            return;
        }
        if (postList.isEmpty()) {
            chat_List_Add.getChildren().setAll(createEmptyBox("Đang tải bảng tin...", "Vui lòng đợi trong giây lát."));
        }
        bgExecutor.submit(() -> {
            try {
                sendCommand(Protocol.GET_POST);
            } catch (IOException e) {
                Platform.runLater(() -> showFeedErrorState(e.getMessage()));
            }
        });
    }

    @FXML
    private void ban_Be() {
        showSection(NavSection.FRIENDS);
        refreshFriendsData();
    }

    @FXML
    private void refreshFriendsData() {
        if (!isSocketValid()) {
            showGlobalBanner("Mất kết nối tới máy chủ. Không thể làm mới danh sách bạn bè.", "error", "Kết nối lại", this::reconnectToServer);
            return;
        }
        bgExecutor.submit(() -> {
            try {
                sendCommand(Protocol.GET_FRIENDS);
                sendCommand(Protocol.GET_FRIEND_REQUESTS);
                sendCommand(Protocol.GET_SENT_FRIEND_REQUESTS);
                sendCommand(Protocol.GET_SUGGESTED_FRIENDS);
            } catch (IOException e) {
                Platform.runLater(() -> showGlobalBanner("Lỗi tải dữ liệu bạn bè: " + e.getMessage(), "error", null, null));
            }
        });
    }

    @FXML
    private void loadSuggestedFriends() {
        if (!isSocketValid()) return;
        bgExecutor.submit(() -> {
            try {
                sendCommand(Protocol.GET_SUGGESTED_FRIENDS);
            } catch (IOException e) {
                Platform.runLater(() -> showGlobalBanner("Lỗi tải đề xuất kết bạn: " + e.getMessage(), "error", null, null));
            }
        });
    }

    @FXML
    private void searchFriends() {
        String query = searchFriendField.getText() != null ? searchFriendField.getText().trim() : "";
        if (query.isEmpty()) {
            clearFriendSearch();
            return;
        }
        if (!isSocketValid()) {
            showGlobalBanner("Mất kết nối tới máy chủ. Không thể tìm kiếm.", "error", "Kết nối lại", this::reconnectToServer);
            return;
        }
        searchFriendBtn.setDisable(true);
        searchFriendBtn.setText("Đang tìm...");
        bgExecutor.submit(() -> {
            try {
                sendCommand(Protocol.SEARCH_USERS, query);
            } catch (IOException e) {
                Platform.runLater(() -> {
                    searchFriendBtn.setDisable(false);
                    searchFriendBtn.setText("Tìm kiếm");
                    showGlobalBanner("Lỗi tìm kiếm người dùng: " + e.getMessage(), "error", null, null);
                });
            }
        });
    }

    @FXML
    private void clearFriendSearch() {
        searchFriendField.clear();
        vBox_Search_Friend.getChildren().clear();
        searchResultsSection.setVisible(false);
        searchResultsSection.setManaged(false);
    }

    @FXML
    private void thong_Bao() {
        showSection(NavSection.NOTIFICATIONS);
        renderNotifications();
        loadNotifications();
    }

    @FXML
    private void showAllNotifications() {
        unreadOnlyNotifications = false;
        setSubTabActive(notifFilterAllBtn, true);
        setSubTabActive(notifFilterUnreadBtn, false);
        renderNotifications();
    }

    @FXML
    private void showUnreadNotifications() {
        unreadOnlyNotifications = true;
        setSubTabActive(notifFilterAllBtn, false);
        setSubTabActive(notifFilterUnreadBtn, true);
        renderNotifications();
    }

    @FXML
    private void markAllNotificationsRead() {
        if (!isSocketValid()) {
            showGlobalBanner("Mất kết nối tới máy chủ. Không thể cập nhật thông báo.", "error", "Kết nối lại", this::reconnectToServer);
            return;
        }
        if (markAllNotifReadBtn != null) {
            markAllNotifReadBtn.setDisable(true);
        }
        bgExecutor.submit(() -> {
            try {
                sendCommand(Protocol.MARK_ALL_NOTIFICATIONS_READ);
                Platform.runLater(() -> {
                    for (int i = 0; i < notifications.size(); i++) {
                        NotificationItem n = notifications.get(i);
                        if (!n.read()) {
                            notifications.set(i, new NotificationItem(
                                    n.id(), n.actorId(), n.actorName(), n.actorAvatarUrl(),
                                    n.type(), n.referenceId(), n.message(), true, n.createdAt()
                            ));
                        }
                    }
                    updateNotificationBadges();
                    renderNotifications();
                    if (markAllNotifReadBtn != null) {
                        markAllNotifReadBtn.setDisable(false);
                    }
                });
            } catch (IOException e) {
                Platform.runLater(() -> {
                    if (markAllNotifReadBtn != null) {
                        markAllNotifReadBtn.setDisable(false);
                    }
                    showGlobalBanner("Lỗi đánh dấu đã đọc: " + e.getMessage(), "error", null, null);
                });
            }
        });
    }

    private void loadNotifications() {
        if (!isSocketValid()) {
            if (notifListBox != null && notifications.isEmpty()) {
                notifListBox.getChildren().setAll(createErrorStateBox(
                        "Mất kết nối tới máy chủ",
                        "Nhấn \"Kết nối lại\" để tải thông báo.",
                        this::reconnectToServer
                ));
            }
            return;
        }
        if (notifListBox != null && notifications.isEmpty()) {
            notifListBox.getChildren().setAll(createEmptyBox("Đang tải thông báo...", "Vui lòng đợi trong giây lát."));
        }
        bgExecutor.submit(() -> {
            try {
                sendCommand(Protocol.GET_NOTIFICATIONS);
            } catch (IOException e) {
                Platform.runLater(() -> {
                    if (notifListBox != null) {
                        notifListBox.getChildren().setAll(createErrorStateBox(
                                "Không thể tải thông báo", e.getMessage(), this::loadNotifications));
                    }
                });
            }
        });
    }

    private void updateNotificationBadges() {
        int unread = 0;
        for (NotificationItem item : notifications) {
            if (!item.read()) {
                unread++;
            }
        }
        if (btn_Thong_Bao != null) {
            btn_Thong_Bao.setText(unread > 0 ? "Thông báo (" + unread + ")" : "Thông báo");
        }
        if (notifFilterUnreadBtn != null) {
            notifFilterUnreadBtn.setText("Chưa đọc (" + unread + ")");
        }
        if (markAllNotifReadBtn != null) {
            markAllNotifReadBtn.setDisable(unread == 0);
        }
    }

    private void renderNotifications() {
        if (notifListBox == null) {
            return;
        }
        updateNotificationBadges();
        notifListBox.getChildren().clear();

        List<NotificationItem> visible = new ArrayList<>();
        for (NotificationItem item : notifications) {
            if (!unreadOnlyNotifications || !item.read()) {
                visible.add(item);
            }
        }

        if (visible.isEmpty()) {
            notifListBox.getChildren().add(createEmptyBox(
                    unreadOnlyNotifications ? "Không có thông báo chưa đọc" : "Chưa có thông báo nào",
                    unreadOnlyNotifications
                            ? "Bạn đã xem hết tất cả thông báo mới."
                            : "Khi có người bình luận bài viết hoặc gửi lời mời kết bạn, thông báo sẽ hiển thị tại đây."
            ));
            return;
        }

        for (NotificationItem item : visible) {
            notifListBox.getChildren().add(createNotificationCard(item));
        }
    }

    private HBox createNotificationCard(NotificationItem item) {
        HBox card = new HBox(12);
        card.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
        card.getStyleClass().add(item.read() ? "notification-card" : "notification-card-unread");

        String actorDisplay = item.actorName() != null && !item.actorName().isBlank() ? item.actorName() : "WaveTalk";
        javafx.scene.Node avatar = com.example.social_network_application.Client.UI.AvatarFactory.createCircleAvatar(
                actorDisplay, item.actorAvatarUrl(), 40);

        Label msgLabel = new Label(item.message() != null ? item.message() : "");
        msgLabel.setWrapText(true);
        msgLabel.setStyle("-fx-font-size: 13.5px; -fx-text-fill: #0F172A;"
                + (item.read() ? "" : " -fx-font-weight: bold;"));

        String formattedTime = com.example.social_network_application.Client.UI.TimeFormatter.formatTimestamp(item.createdAt());
        Label metaLabel = new Label((formattedTime.isEmpty() ? "Vừa xong" : formattedTime)
                + (item.read() ? " • Đã đọc" : " • Chưa đọc"));
        metaLabel.getStyleClass().add("text-caption");

        VBox textCol = new VBox(4, msgLabel, metaLabel);
        javafx.scene.layout.HBox.setHgrow(textCol, javafx.scene.layout.Priority.ALWAYS);

        javafx.scene.shape.Circle unreadDot = new javafx.scene.shape.Circle(5,
                item.read() ? javafx.scene.paint.Color.TRANSPARENT : javafx.scene.paint.Color.web("#2563EB"));

        card.getChildren().addAll(avatar, textCol, unreadDot);
        card.setOnMouseClicked(e -> handleNotificationClick(item));
        return card;
    }

    private void handleNotificationClick(NotificationItem item) {
        if (!item.read() && isSocketValid()) {
            for (int i = 0; i < notifications.size(); i++) {
                if (notifications.get(i).id().equals(item.id())) {
                    notifications.set(i, new NotificationItem(
                            item.id(), item.actorId(), item.actorName(), item.actorAvatarUrl(),
                            item.type(), item.referenceId(), item.message(), true, item.createdAt()
                    ));
                    break;
                }
            }
            updateNotificationBadges();
            renderNotifications();
            bgExecutor.submit(() -> {
                try {
                    sendCommand(Protocol.MARK_NOTIFICATION_READ, item.id());
                } catch (IOException ignored) {
                }
            });
        }

        String type = item.type() != null ? item.type() : "";
        switch (type) {
            case Protocol.NOTIF_FRIEND_REQUEST -> {
                ban_Be();
                showRequestsTab();
            }
            case Protocol.NOTIF_FRIEND_ACCEPTED -> {
                ban_Be();
                showFriendsTab();
            }
            case Protocol.NOTIF_POST_COMMENT, Protocol.NOTIF_COMMENT_HIDDEN, Protocol.NOTIF_COMMENT_DELETED -> {
                bai_Viet();
                if (item.referenceId() != null && !item.referenceId().isBlank()) {
                    Xu_Ly_SK.PostViewHandle handle = feedPostHandles.get(item.referenceId());
                    if (handle != null) {
                        handle.setExpanded(true);
                    }
                }
            }
            default -> {
            }
        }
    }

    @FXML
    private void trang_Ca_Nhan() {
        showSection(NavSection.PROFILE);
        updatePersonalPage();
        loadProfilePosts();
        if (isSocketValid()) {
            bgExecutor.submit(() -> {
                try {
                    sendCommand(Protocol.GET_PROFILE);
                } catch (IOException ignored) {
                }
            });
        }
    }

    private void loadProfilePosts() {
        if (!isSocketValid()) {
            showGlobalBanner("Mất kết nối tới máy chủ. Không thể tải bài viết cá nhân.", "error", "Kết nối lại", this::reconnectToServer);
            return;
        }
        bgExecutor.submit(() -> {
            try {
                sendCommand(Protocol.POST_TCN);
            } catch (IOException e) {
                Platform.runLater(() -> showProfileErrorState(e.getMessage()));
            }
        });
    }

    private void applyLoadedProfile(com.example.social_network_application.Rmi.Dto.UserProfileDto profile) {
        if (profile == null) {
            return;
        }
        this.currentProfile = profile;
        String display = profile.displayName() != null && !profile.displayName().isBlank()
                ? profile.displayName().trim()
                : profile.username();
        if (display != null && !display.isBlank()) {
            this.nameUser = display;
            if (name_Client != null) {
                name_Client.setText(display);
            }
        }
        if (profile.email() != null && !profile.email().isBlank()) {
            UserSession.getInstance().setEmail(profile.email());
            if (sidebarEmailLabel != null) {
                sidebarEmailLabel.setText(profile.email());
            }
        }
        this.urlAvatar = profile.avatarUrl() != null ? profile.avatarUrl() : "";
        UserSession.getInstance().setUrlAvatar(this.urlAvatar);
        if (sidebarAvatarHost != null) {
            sidebarAvatarHost.getChildren().setAll(
                    com.example.social_network_application.Client.UI.AvatarFactory.createCircleAvatar(
                            this.nameUser, this.urlAvatar, 36));
        }
        updatePersonalPage();
    }

    private void saveUserProfile(
            ProfilePageFactory.ProfileUpdateRequest req,
            Runnable onSuccess,
            Consumer<String> onError) {
        if (!isSocketValid()) {
            if (onError != null) onError.accept("Mất kết nối tới máy chủ.");
            return;
        }
        String token = UserSession.getInstance().getSessionToken();
        String baseAvatar = currentProfile != null && currentProfile.avatarUrl() != null
                ? currentProfile.avatarUrl()
                : (urlAvatar != null ? urlAvatar : "");
        String username = currentProfile != null && currentProfile.username() != null && !currentProfile.username().isBlank()
                ? currentProfile.username()
                : UserSession.getInstance().getName();
        String email = currentProfile != null && currentProfile.email() != null
                ? currentProfile.email()
                : UserSession.getInstance().getEmail();

        bgExecutor.submit(() -> {
            try {
                String finalAvatarUrl;
                if (req.removeAvatar()) {
                    finalAvatarUrl = "";
                } else if (req.newAvatarFile() != null) {
                    RmiMediaClient.UploadResult up = new RmiMediaClient().uploadImage(token, req.newAvatarFile());
                    if (!up.ok()) {
                        Platform.runLater(() -> {
                            if (onError != null) onError.accept(up.message());
                        });
                        return;
                    }
                    finalAvatarUrl = up.mediaId();
                } else {
                    finalAvatarUrl = baseAvatar;
                }

                com.example.social_network_application.Rmi.Dto.UserProfileDto updatePayload =
                        new com.example.social_network_application.Rmi.Dto.UserProfileDto(
                                idUser,
                                username != null ? username : "",
                                email != null ? email : "",
                                finalAvatarUrl,
                                req.displayName(),
                                req.bio(),
                                req.phone(),
                                req.location(),
                                req.showEmail(),
                                req.showBio(),
                                req.showPhone(),
                                req.showLocation()
                        );
                com.example.social_network_application.Rmi.Dto.UserProfileDto updated =
                        rmiClient.updateMyProfile(updatePayload);
                Platform.runLater(() -> {
                    applyLoadedProfile(updated);
                    showToastBanner("Đã cập nhật thông tin trang cá nhân.", "success");
                    if (onSuccess != null) onSuccess.run();
                });
                sendCommand(Protocol.POST_TCN);
                sendCommand(Protocol.GET_POST);
            } catch (Exception e) {
                Platform.runLater(() -> {
                    String msg = e.getMessage() != null && !e.getMessage().isBlank()
                            ? e.getMessage()
                            : "Không thể cập nhật thông tin trang cá nhân.";
                    if (onError != null) onError.accept(msg);
                });
            }
        });
    }

    private void updatePersonalPage() {
        String email = UserSession.getInstance().getEmail();
        VBox profilePage = ProfilePageFactory.createProfilePage(
                currentProfile,
                nameUser,
                urlAvatar,
                email != null ? email : "",
                postListTcn,
                this::dang_Xuat,
                this::them_Bai_Viet,
                profileComposerBox,
                this::saveUserProfile
        );
        chat_List_Trang_Ca_Nhan.getChildren().setAll(profilePage);
    }

    @FXML
    private void them_Bai_Viet() {
        if (profileComposerBox == null) {
            profileComposerBox = PostComposerFactory.createAddPostBox(
                    postListTcn, chat_List_Trang_Ca_Nhan, nameUser, idUser, urlAvatar, this
            );
            updatePersonalPage();
        } else {
            boolean show = !profileComposerBox.isVisible();
            profileComposerBox.setVisible(show);
            profileComposerBox.setManaged(show);
        }
    }

    // --- Posts & Comments Actions ---
    private Xu_Ly_SK.PostActions createPostActions() {
        return new Xu_Ly_SK.PostActions() {
            @Override
            public void onSendComment(String postId, String content) {
                onSendComment(postId, content, null, null);
            }

            @Override
            public void onEditPost(String postId, String newContent, String newImageUrl) {
                onEditPost(postId, newContent, newImageUrl, null, null);
            }

            @Override
            public void onDeletePost(String postId) {
                onDeletePost(postId, null, null);
            }

            @Override
            public void onSendComment(String postId, String content, Runnable onSuccess, Consumer<String> onError) {
                sendComment(postId, content, onSuccess, onError);
            }

            @Override
            public void onEditPost(String postId, String newContent, String newImageUrl, Runnable onSuccess, Consumer<String> onError) {
                sendEditPost(postId, newContent, newImageUrl, onSuccess, onError);
            }

            @Override
            public void onDeletePost(String postId, Runnable onSuccess, Consumer<String> onError) {
                sendDeletePost(postId, onSuccess, onError);
            }

            @Override
            public void onEditComment(String commentId, String newContent, Runnable onSuccess, Consumer<String> onError) {
                sendEditComment(commentId, newContent, onSuccess, onError);
            }

            @Override
            public void onDeleteComment(String commentId, Runnable onSuccess, Consumer<String> onError) {
                sendDeleteComment(commentId, onSuccess, onError);
            }

            @Override
            public void onToggleHideComment(String commentId, boolean hidden, Runnable onSuccess, Consumer<String> onError) {
                sendToggleHideComment(commentId, hidden, onSuccess, onError);
            }
        };
    }

    public void sendEditComment(String commentId, String newContent, Runnable onSuccess, Consumer<String> onError) {
        if (!isSocketValid()) {
            if (onError != null) onError.accept("Mất kết nối tới máy chủ.");
            return;
        }
        if (commentId == null || commentId.isBlank() || newContent == null || newContent.trim().isEmpty()) {
            if (onError != null) onError.accept("Nội dung bình luận không được để trống.");
            return;
        }
        bgExecutor.submit(() -> {
            try {
                sendCommand(Protocol.EDIT_COMMENT, commentId.trim(), newContent.trim());
                Platform.runLater(() -> {
                    showToastBanner("Đã cập nhật bình luận.", "success");
                    if (onSuccess != null) onSuccess.run();
                });
            } catch (IOException e) {
                Platform.runLater(() -> {
                    if (onError != null) onError.accept(e.getMessage());
                });
            }
        });
    }

    public void sendDeleteComment(String commentId, Runnable onSuccess, Consumer<String> onError) {
        if (!isSocketValid()) {
            if (onError != null) onError.accept("Mất kết nối tới máy chủ.");
            return;
        }
        if (commentId == null || commentId.isBlank()) {
            if (onError != null) onError.accept("Mã bình luận không hợp lệ.");
            return;
        }
        bgExecutor.submit(() -> {
            try {
                sendCommand(Protocol.DELETE_COMMENT, commentId.trim());
                Platform.runLater(() -> {
                    showToastBanner("Đã xóa bình luận.", "info");
                    if (onSuccess != null) onSuccess.run();
                });
            } catch (IOException e) {
                Platform.runLater(() -> {
                    if (onError != null) onError.accept(e.getMessage());
                });
            }
        });
    }

    public void sendToggleHideComment(String commentId, boolean hidden, Runnable onSuccess, Consumer<String> onError) {
        if (!isSocketValid()) {
            if (onError != null) onError.accept("Mất kết nối tới máy chủ.");
            return;
        }
        if (commentId == null || commentId.isBlank()) {
            if (onError != null) onError.accept("Mã bình luận không hợp lệ.");
            return;
        }
        bgExecutor.submit(() -> {
            try {
                sendCommand(Protocol.HIDE_COMMENT, commentId.trim(), String.valueOf(hidden));
                Platform.runLater(() -> {
                    showToastBanner(hidden ? "Đã ẩn bình luận." : "Đã hiện lại bình luận.", "info");
                    if (onSuccess != null) onSuccess.run();
                });
            } catch (IOException e) {
                Platform.runLater(() -> {
                    if (onError != null) onError.accept(e.getMessage());
                });
            }
        });
    }

    public void sendComment(String postId, String content, Runnable onSuccess, Consumer<String> onError) {
        if (!isSocketValid()) {
            if (onError != null) onError.accept("Mất kết nối tới máy chủ.");
            return;
        }
        if (postId == null || postId.isEmpty() || content == null || content.trim().isEmpty()) {
            if (onError != null) onError.accept("Nội dung bình luận không hợp lệ.");
            return;
        }
        bgExecutor.submit(() -> {
            try {
                sendCommand(Protocol.ADD_COMMENT, postId, content.trim());
                Platform.runLater(() -> {
                    if (onSuccess != null) onSuccess.run();
                });
            } catch (IOException e) {
                Platform.runLater(() -> {
                    if (onError != null) onError.accept(e.getMessage());
                });
            }
        });
    }

    public void sendEditPost(String postId, String newContent, String newImageUrl, Runnable onSuccess, Consumer<String> onError) {
        if (!isSocketValid()) {
            if (onError != null) onError.accept("Mất kết nối tới máy chủ.");
            return;
        }
        if (postId == null || postId.isEmpty() || newContent == null || newContent.trim().isEmpty()) {
            if (onError != null) onError.accept("Nội dung bài viết không được để trống.");
            return;
        }
        bgExecutor.submit(() -> {
            try {
                String finalImageRef = newImageUrl != null ? newImageUrl.trim() : "";
                if (!finalImageRef.isEmpty() && !ImageCache.isServerMediaId(finalImageRef)) {
                    File localImg = new File(finalImageRef);
                    if (localImg.exists() && localImg.isFile()) {
                        RmiMediaClient.UploadResult up = new RmiMediaClient().uploadImage(
                                UserSession.getInstance().getSessionToken(), localImg);
                        if (!up.ok()) {
                            Platform.runLater(() -> {
                                if (onError != null) onError.accept(up.message());
                            });
                            return;
                        }
                        finalImageRef = up.mediaId();
                    }
                }
                sendCommand(Protocol.EDIT_POST, postId, newContent.trim(), finalImageRef);
                Platform.runLater(() -> {
                    showToastBanner("Đã cập nhật bài viết thành công.", "success");
                    if (onSuccess != null) onSuccess.run();
                });
            } catch (IOException e) {
                Platform.runLater(() -> {
                    if (onError != null) onError.accept(e.getMessage());
                });
            }
        });
    }

    public void sendDeletePost(String postId, Runnable onSuccess, Consumer<String> onError) {
        if (!isSocketValid()) {
            if (onError != null) onError.accept("Mất kết nối tới máy chủ.");
            return;
        }
        if (postId == null || postId.isEmpty()) {
            if (onError != null) onError.accept("Mã bài viết không hợp lệ.");
            return;
        }
        bgExecutor.submit(() -> {
            try {
                sendCommand(Protocol.DELETE_POST, postId);
                Platform.runLater(() -> {
                    showToastBanner("Đã xóa bài viết.", "info");
                    if (onSuccess != null) onSuccess.run();
                });
            } catch (IOException e) {
                Platform.runLater(() -> {
                    if (onError != null) onError.accept(e.getMessage());
                });
            }
        });
    }

    public void sendPost(String content, String picture, String time) throws IOException {
        ChatRmiClient client = rmiClient;
        if (client == null || !client.isConnected()) {
            throw new IOException("Mất kết nối tới máy chủ.");
        }
        client.sendPost(idUser, nameUser, urlAvatar, content, picture, time);
    }

    // --- Shutdown & Logout ---
    public void stop() {
        if (!stopped.compareAndSet(false, true)) {
            return;
        }
        voiceRecorderService.shutdown();
        bgExecutor.shutdownNow();
        ChatRmiClient client = this.rmiClient;
        this.rmiClient = null;
        if (client != null) {
            Thread cleanup = new Thread(client::disconnect, "wavetalk-disconnect");
            cleanup.setDaemon(true);
            cleanup.start();
        }
    }

    @FXML
    private void dang_Xuat() {
        stop();
        UserSession.getInstance().clear();
        try {
            Stage stage = (Stage) name_Client.getScene().getWindow();
            Main_Application.launchLoginStage(stage);
        } catch (Exception e) {
            e.printStackTrace();
            DialogHelper.showAlert(Alert.AlertType.ERROR, getOwnerWindow(), "Lỗi đăng xuất",
                    "Không thể quay lại màn hình đăng nhập: " + e.getMessage());
        }
    }
}
