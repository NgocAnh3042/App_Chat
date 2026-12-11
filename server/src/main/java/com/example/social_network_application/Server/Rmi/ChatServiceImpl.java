package com.example.social_network_application.Server.Rmi;

import com.example.social_network_application.Rmi.Api.ChatService;
import com.example.social_network_application.Rmi.Api.ClientCallback;
import com.example.social_network_application.Rmi.Dto.CommentDto;
import com.example.social_network_application.Rmi.Dto.FriendEntryDto;
import com.example.social_network_application.Rmi.Dto.HistoryMessageDto;
import com.example.social_network_application.Rmi.Dto.NotificationDto;
import com.example.social_network_application.Rmi.Dto.PostDto;
import com.example.social_network_application.Rmi.Dto.UserProfileDto;
import com.example.social_network_application.Rmi.Dto.UserSummaryDto;
import com.example.social_network_application.Server.Model.Client;
import com.example.social_network_application.Server.Model.Comment;
import com.example.social_network_application.Server.Model.Message;
import com.example.social_network_application.Server.Model.Post;
import com.example.social_network_application.Server.Repository.AuthRepository;
import com.example.social_network_application.Server.Repository.ChatMessageRepository;
import com.example.social_network_application.Server.Repository.FriendRepository;
import com.example.social_network_application.Server.Repository.NotificationRepository;
import com.example.social_network_application.Server.Repository.PostRepository;
import com.example.social_network_application.Server.Repository.PostRepository.ActionOutcome;
import com.example.social_network_application.Server.Repository.PostRepository.CommentActionResult;
import com.example.social_network_application.Server.Repository.PostRepository.CommentMeta;
import com.example.social_network_application.Server.Rmi.SessionRegistry.AttachResult;
import com.example.social_network_application.Server.Rmi.SessionRegistry.RemoveResult;
import com.example.social_network_application.Server.Rmi.SessionRegistry.SessionEntry;
import com.example.social_network_application.Server.Service.MediaStorageService;
import com.example.social_network_application.Util.Constants;
import com.example.social_network_application.Util.Protocol;

import java.nio.charset.StandardCharsets;
import java.rmi.RemoteException;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Cài đặt RMI cho chat 1-1, chat tổng, bài viết, bình luận, thông báo, hồ sơ, bạn bè và callback realtime.
 */
public class ChatServiceImpl implements ChatService {

    private final SessionRegistry sessionRegistry;
    private final ChatMessageRepository messageRepository = new ChatMessageRepository();
    private final AuthRepository authRepository = new AuthRepository();
    private final ScheduledExecutorService heartbeatReaper;

    @FunctionalInterface
    private interface CallbackAction {
        void invoke(ClientCallback callback) throws RemoteException;
    }

    public ChatServiceImpl(SessionRegistry sessionRegistry) {
        this.sessionRegistry = sessionRegistry;
        this.heartbeatReaper = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "rmi-session-reaper");
            t.setDaemon(true);
            return t;
        });
        this.heartbeatReaper.scheduleAtFixedRate(
                this::reapStaleSessions,
                Constants.RMI_HEARTBEAT_INTERVAL_MS,
                Constants.RMI_HEARTBEAT_INTERVAL_MS,
                TimeUnit.MILLISECONDS
        );
    }

    public void shutdown() {
        heartbeatReaper.shutdownNow();
    }

    private SessionEntry requireSession(String sessionToken) throws RemoteException {
        SessionEntry entry = sessionRegistry.validate(sessionToken);
        if (entry == null) {
            throw new RemoteException("Phiên đăng nhập không hợp lệ hoặc đã hết hạn.");
        }
        entry.touch();
        return entry;
    }

    private static String safeStr(String value) {
        return value != null ? value : "";
    }

    private static String requireReceiver(SessionEntry sender, String receiverId) throws RemoteException {
        String clean = safeStr(receiverId).trim();
        if (clean.isEmpty()) {
            throw new RemoteException("Vui lòng chọn người nhận hợp lệ.");
        }
        if (clean.equals(sender.userId())) {
            throw new RemoteException("Không thể gửi tin nhắn cho chính mình.");
        }
        return clean;
    }

    private void dispatchToSession(SessionEntry target, CallbackAction action) {
        if (target == null) {
            return;
        }
        target.submitDispatch(() -> {
            ClientCallback cb = target.callback();
            if (cb == null) {
                return;
            }
            try {
                action.invoke(cb);
            } catch (RemoteException e) {
                System.err.println("[RMI CHAT] Mất callback tới " + target.username() + ": " + e.getMessage());
                handleBrokenSession(target.token());
            }
        });
    }

    private void dispatchToUser(String userId, CallbackAction action) {
        for (SessionEntry entry : sessionRegistry.getOnlineSessionsForUser(userId)) {
            dispatchToSession(entry, action);
        }
    }

    private void broadcastToOthers(SessionEntry sender, CallbackAction action) {
        for (SessionEntry entry : sessionRegistry.getAllOnlineSessions()) {
            if (!entry.userId().equals(sender.userId())) {
                dispatchToSession(entry, action);
            }
        }
    }

    private void broadcastToAll(CallbackAction action) {
        for (SessionEntry entry : sessionRegistry.getAllOnlineSessions()) {
            dispatchToSession(entry, action);
        }
    }

    private void createAndPushNotification(String targetUserId, String actorId, String type, String refId, String message) {
        if (targetUserId == null || actorId == null || targetUserId.equals(actorId)) {
            return;
        }
        try {
            NotificationDto dto = NotificationRepository.createNotification(targetUserId, actorId, type, refId, message);
            if (dto != null) {
                dispatchToUser(targetUserId, cb -> cb.onNewNotification(dto));
            }
        } catch (SQLException e) {
            System.err.println("[RMI CHAT] Lỗi tạo thông báo: " + e.getMessage());
        }
    }

    private void handleBrokenSession(String token) {
        RemoveResult removed = sessionRegistry.removeSession(token);
        if (removed == null) {
            return;
        }
        SessionEntry entry = removed.session();
        System.out.println("[RMI CHAT] Đã gỡ phiên mất kết nối của user: " + entry.username());
        if (removed.becameOffline()) {
            notifyFriendsOnlineStatus(entry.userId(), false);
            broadcastLeaveMessage(entry);
        }
    }

    private void reapStaleSessions() {
        try {
            List<SessionEntry> stale = sessionRegistry.getStaleOnlineSessions(Constants.RMI_SESSION_STALE_MS);
            for (SessionEntry entry : stale) {
                ClientCallback cb = entry.callback();
                boolean alive = false;
                if (cb != null) {
                    try {
                        cb.ping();
                        entry.touch();
                        alive = true;
                    } catch (RemoteException ignored) {
                    }
                }
                if (!alive) {
                    handleBrokenSession(entry.token());
                }
            }
        } catch (Exception ignored) {
        }
    }

    private void notifyFriendsOnlineStatus(String userId, boolean isOnline) {
        try {
            List<Client> friends = FriendRepository.getFriends(userId);
            for (Client friend : friends) {
                dispatchToUser(friend.getId(), cb -> cb.onFriendStatus(userId, isOnline));
            }
        } catch (Exception e) {
            System.err.println("[RMI CHAT] Lỗi thông báo trạng thái bạn bè: " + e.getMessage());
        }
    }

    private void broadcastLeaveMessage(SessionEntry entry) {
        String leaveMsg = "[Máy chủ] " + entry.username() + " đã rời khỏi chat.";
        for (SessionEntry other : sessionRegistry.getAllOnlineSessions()) {
            if (!other.userId().equals(entry.userId())) {
                dispatchToSession(other, cb -> cb.onPublicText(entry.userId(), entry.username() + ": " + leaveMsg));
            }
        }
    }

    @Override
    public boolean registerSession(String sessionToken, ClientCallback callback) throws RemoteException {
        if (sessionToken == null || sessionToken.isBlank() || callback == null) {
            return false;
        }
        AttachResult attach = sessionRegistry.attachCallback(sessionToken, callback);
        if (attach == null) {
            return false;
        }
        SessionEntry session = attach.session();
        if (attach.becameOnline()) {
            notifyFriendsOnlineStatus(session.userId(), true);
        }
        String joinMsg = "[Máy chủ] " + session.username() + " đã tham gia chat.";
        broadcastToOthers(session, cb -> cb.onPublicText(session.userId(), session.username() + ": " + joinMsg));
        return true;
    }

    @Override
    public void disconnect(String sessionToken) throws RemoteException {
        RemoveResult removed = sessionRegistry.removeSession(sessionToken);
        if (removed == null) {
            return;
        }
        SessionEntry entry = removed.session();
        System.out.println("[RMI CHAT] Client " + entry.username() + " yêu cầu ngắt kết nối.");
        if (removed.becameOffline()) {
            notifyFriendsOnlineStatus(entry.userId(), false);
            broadcastLeaveMessage(entry);
        }
    }

    @Override
    public void ping(String sessionToken) throws RemoteException {
        requireSession(sessionToken);
    }

    private void validateBinaryPayload(SessionEntry caller, byte[] data, String overLimitMsg) throws RemoteException {
        if (data == null || data.length == 0) {
            String msg = "Dữ liệu đính kèm không hợp lệ.";
            dispatchToSession(caller, cb -> cb.onServerError(msg));
            throw new RemoteException(msg);
        }
        if (data.length > Constants.MAX_FILE_SIZE) {
            dispatchToSession(caller, cb -> cb.onServerError(overLimitMsg));
            throw new RemoteException(overLimitMsg);
        }
    }

    @Override
    public void sendPrivateText(String sessionToken, String receiverId, String content) throws RemoteException {
        SessionEntry sender = requireSession(sessionToken);
        String targetId = requireReceiver(sender, receiverId);
        String msgText = safeStr(content);
        if (msgText.trim().isEmpty()) {
            throw new RemoteException("Nội dung tin nhắn không được để trống.");
        }
        Message message = new Message();
        message.setSenderId(sender.userId());
        message.setReceiverId(targetId);
        message.setContent(msgText.getBytes(StandardCharsets.UTF_8));
        message.setType(Protocol.MESSAGE);
        try {
            messageRepository.saveMessage(message);
        } catch (SQLException e) {
            System.err.println("[RMI CHAT] Lỗi lưu tin nhắn: " + e.getMessage());
            throw new RemoteException("Không thể lưu tin nhắn vào cơ sở dữ liệu.", e);
        }
        dispatchToUser(targetId, cb -> cb.onPrivateText(sender.userId(), sender.username(), msgText));
    }

    @Override
    public void sendPrivateFile(String sessionToken, String receiverId, String fileName, byte[] data)
            throws RemoteException {
        SessionEntry sender = requireSession(sessionToken);
        String targetId = requireReceiver(sender, receiverId);
        validateBinaryPayload(sender, data, "File vượt quá giới hạn 10MB.");
        String cleanName = safeStr(fileName);
        Message message = new Message();
        message.setSenderId(sender.userId());
        message.setReceiverId(targetId);
        message.setContent(data);
        message.setType(Protocol.FILE);
        message.setFileName(cleanName);
        try {
            messageRepository.saveMessage(message);
        } catch (SQLException e) {
            System.err.println("[RMI CHAT] Lỗi lưu file: " + e.getMessage());
            throw new RemoteException("Không thể lưu tệp đính kèm vào cơ sở dữ liệu.", e);
        }
        dispatchToUser(targetId, cb -> cb.onPrivateFile(sender.userId(), sender.username(), cleanName, data));
    }

    @Override
    public void sendPrivateImage(String sessionToken, String receiverId, String imageName, byte[] data)
            throws RemoteException {
        SessionEntry sender = requireSession(sessionToken);
        String targetId = requireReceiver(sender, receiverId);
        validateBinaryPayload(sender, data, "Ảnh vượt quá giới hạn 10MB.");
        String cleanName = safeStr(imageName);
        Message message = new Message();
        message.setSenderId(sender.userId());
        message.setReceiverId(targetId);
        message.setContent(data);
        message.setType(Protocol.IMAGE);
        message.setFileName(cleanName);
        try {
            messageRepository.saveMessage(message);
        } catch (SQLException e) {
            System.err.println("[RMI CHAT] Lỗi lưu ảnh: " + e.getMessage());
            throw new RemoteException("Không thể lưu ảnh vào cơ sở dữ liệu.", e);
        }
        dispatchToUser(targetId, cb -> cb.onPrivateImage(sender.userId(), sender.username(), cleanName, data));
    }

    @Override
    public void sendPrivateVoice(String sessionToken, String receiverId, String voiceName, byte[] data)
            throws RemoteException {
        SessionEntry sender = requireSession(sessionToken);
        String targetId = requireReceiver(sender, receiverId);
        validateBinaryPayload(sender, data, "Ghi âm vượt quá giới hạn 10MB.");
        String cleanName = safeStr(voiceName);
        Message message = new Message();
        message.setSenderId(sender.userId());
        message.setReceiverId(targetId);
        message.setContent(data);
        message.setType(Protocol.VOICE);
        message.setFileName(cleanName);
        try {
            messageRepository.saveMessage(message);
        } catch (SQLException e) {
            System.err.println("[RMI CHAT] Lỗi lưu ghi âm: " + e.getMessage());
            throw new RemoteException("Không thể lưu ghi âm vào cơ sở dữ liệu.", e);
        }
        dispatchToUser(targetId, cb -> cb.onPrivateVoice(sender.userId(), sender.username(), cleanName, data));
    }

    @Override
    public List<HistoryMessageDto> getMessages(String sessionToken, String partnerId) throws RemoteException {
        SessionEntry caller = requireSession(sessionToken);
        String cleanPartnerId = safeStr(partnerId).trim();
        if (cleanPartnerId.isEmpty()) {
            throw new RemoteException("Thiếu mã người trò chuyện.");
        }
        try {
            List<Message> messages = messageRepository.getMessages(caller.userId(), cleanPartnerId);
            List<HistoryMessageDto> result = new ArrayList<>(messages.size());
            for (Message m : messages) {
                result.add(new HistoryMessageDto(
                        safeStr(m.getSenderId()),
                        safeStr(m.getType()),
                        m.getContent() != null ? m.getContent() : new byte[0],
                        safeStr(m.getFileName())
                ));
            }
            return result;
        } catch (SQLException e) {
            throw new RemoteException("Lỗi truy vấn lịch sử tin nhắn: " + e.getMessage(), e);
        }
    }

    @Override
    public void sendPublicText(String sessionToken, String content) throws RemoteException {
        SessionEntry sender = requireSession(sessionToken);
        String msg = safeStr(content);
        if (msg.trim().isEmpty()) {
            throw new RemoteException("Nội dung tin nhắn không được để trống.");
        }
        String line = sender.username() + ": " + msg;
        broadcastToOthers(sender, cb -> cb.onPublicText(sender.userId(), line));
    }

    @Override
    public void sendPublicFile(String sessionToken, String fileName, byte[] data) throws RemoteException {
        SessionEntry sender = requireSession(sessionToken);
        validateBinaryPayload(sender, data, "File vượt quá giới hạn 10MB.");
        String cleanName = safeStr(fileName);
        broadcastToOthers(sender, cb -> cb.onPublicFile(sender.username(), cleanName, data));
    }

    @Override
    public void sendPublicImage(String sessionToken, String imageName, byte[] data) throws RemoteException {
        SessionEntry sender = requireSession(sessionToken);
        validateBinaryPayload(sender, data, "Ảnh vượt quá giới hạn 10MB.");
        String cleanName = safeStr(imageName);
        broadcastToOthers(sender, cb -> cb.onPublicImage(sender.username(), cleanName, data));
    }

    @Override
    public void sendPublicVoice(String sessionToken, String voiceName, byte[] data) throws RemoteException {
        SessionEntry sender = requireSession(sessionToken);
        validateBinaryPayload(sender, data, "Ghi âm vượt quá giới hạn 10MB.");
        String cleanName = safeStr(voiceName);
        broadcastToOthers(sender, cb -> cb.onPublicVoice(sender.username(), cleanName, data));
    }

    @Override
    public void sendPublicEmoji(String sessionToken, String emoji) throws RemoteException {
        SessionEntry sender = requireSession(sessionToken);
        String cleanEmoji = safeStr(emoji).trim();
        if (cleanEmoji.isEmpty()) {
            throw new RemoteException("Biểu tượng cảm xúc không hợp lệ.");
        }
        broadcastToOthers(sender, cb -> cb.onPublicEmoji(sender.username(), cleanEmoji));
    }

    private List<FriendEntryDto> buildFriendEntries(String userId) throws SQLException {
        List<Client> friends = FriendRepository.getFriends(userId);
        List<FriendEntryDto> result = new ArrayList<>(friends.size());
        for (Client f : friends) {
            result.add(new FriendEntryDto(
                    safeStr(f.getId()),
                    safeStr(f.getUsername()),
                    safeStr(f.getAvatarUrl()),
                    sessionRegistry.isUserOnline(f.getId())
            ));
        }
        return result;
    }

    private List<UserSummaryDto> mapClientListToSummary(List<Client> list) {
        List<UserSummaryDto> result = new ArrayList<>(list.size());
        for (Client c : list) {
            result.add(new UserSummaryDto(safeStr(c.getId()), safeStr(c.getUsername()), safeStr(c.getAvatarUrl())));
        }
        return result;
    }

    @Override
    public List<FriendEntryDto> getFriends(String sessionToken) throws RemoteException {
        SessionEntry caller = requireSession(sessionToken);
        try {
            return buildFriendEntries(caller.userId());
        } catch (SQLException e) {
            throw new RemoteException("Lỗi lấy danh sách bạn bè: " + e.getMessage(), e);
        }
    }

    @Override
    public List<UserSummaryDto> getFriendRequests(String sessionToken) throws RemoteException {
        SessionEntry caller = requireSession(sessionToken);
        try {
            return mapClientListToSummary(FriendRepository.getFriendRequests(caller.userId()));
        } catch (SQLException e) {
            throw new RemoteException("Lỗi lấy danh sách lời mời kết bạn: " + e.getMessage(), e);
        }
    }

    @Override
    public List<UserSummaryDto> getSentFriendRequests(String sessionToken) throws RemoteException {
        SessionEntry caller = requireSession(sessionToken);
        try {
            return mapClientListToSummary(FriendRepository.getSentFriendRequests(caller.userId()));
        } catch (SQLException e) {
            throw new RemoteException("Lỗi lấy danh sách lời mời đã gửi: " + e.getMessage(), e);
        }
    }

    @Override
    public List<UserSummaryDto> searchUsers(String sessionToken, String query) throws RemoteException {
        SessionEntry caller = requireSession(sessionToken);
        try {
            return mapClientListToSummary(FriendRepository.searchUsers(safeStr(query).trim(), caller.userId()));
        } catch (SQLException e) {
            throw new RemoteException("Lỗi tìm kiếm người dùng: " + e.getMessage(), e);
        }
    }

    @Override
    public List<UserSummaryDto> getSuggestedFriends(String sessionToken) throws RemoteException {
        SessionEntry caller = requireSession(sessionToken);
        try {
            return mapClientListToSummary(FriendRepository.getSuggestedFriends(caller.userId()));
        } catch (SQLException e) {
            throw new RemoteException("Lỗi lấy danh sách gợi ý bạn bè: " + e.getMessage(), e);
        }
    }

    @Override
    public List<UserSummaryDto> getOnlineClients(String sessionToken) throws RemoteException {
        SessionEntry caller = requireSession(sessionToken);
        List<UserSummaryDto> result = new ArrayList<>();
        for (SessionEntry entry : sessionRegistry.getAllOnlineSessions()) {
            if (!entry.userId().equals(caller.userId())) {
                result.add(new UserSummaryDto(entry.userId(), entry.username(), ""));
            }
        }
        return result;
    }

    @Override
    public void addFriend(String sessionToken, String targetId) throws RemoteException {
        SessionEntry caller = requireSession(sessionToken);
        String cleanTargetId = safeStr(targetId).trim();
        if (cleanTargetId.isEmpty() || cleanTargetId.equals(caller.userId())) {
            throw new RemoteException("Không thể gửi lời mời kết bạn tới người dùng này.");
        }
        try {
            String userId = caller.userId();
            if (!FriendRepository.userExists(cleanTargetId)) {
                throw new RemoteException("Không tìm thấy người dùng mục tiêu.");
            }
            boolean inserted = FriendRepository.addFriendRequest(userId, cleanTargetId);
            if (!inserted) {
                throw new RemoteException("Đã tồn tại lời mời kết bạn hoặc hai người đã là bạn bè.");
            }
            String senderName = FriendRepository.getUsernameById(userId);
            String senderAvatar = FriendRepository.getAvatarUrlById(userId);
            List<UserSummaryDto> targetSuggestions = mapClientListToSummary(FriendRepository.getSuggestedFriends(cleanTargetId));
            List<UserSummaryDto> callerSuggestions = mapClientListToSummary(FriendRepository.getSuggestedFriends(userId));

            dispatchToUser(cleanTargetId, cb -> {
                cb.onNewFriendRequest(userId, safeStr(senderName), safeStr(senderAvatar));
                cb.onSuggestedFriends(targetSuggestions);
            });
            dispatchToUser(userId, cb -> cb.onSuggestedFriends(callerSuggestions));
            createAndPushNotification(
                    cleanTargetId, userId, Protocol.NOTIF_FRIEND_REQUEST, userId,
                    safeStr(senderName) + " đã gửi cho bạn lời mời kết bạn."
            );
        } catch (SQLException e) {
            throw new RemoteException("Lỗi gửi lời mời kết bạn: " + e.getMessage(), e);
        }
    }

    @Override
    public void acceptFriend(String sessionToken, String requesterId) throws RemoteException {
        SessionEntry caller = requireSession(sessionToken);
        String cleanRequesterId = safeStr(requesterId).trim();
        if (cleanRequesterId.isEmpty()) {
            throw new RemoteException("Thiếu thông tin người gửi lời mời.");
        }
        try {
            String userId = caller.userId();
            boolean accepted = FriendRepository.acceptFriendRequest(userId, cleanRequesterId);
            if (!accepted) {
                throw new RemoteException("Lời mời kết bạn không tồn tại hoặc đã được xử lý.");
            }
            String requesterName = FriendRepository.getUsernameById(cleanRequesterId);
            String callerName = caller.username();

            List<FriendEntryDto> userFriends = buildFriendEntries(userId);
            List<UserSummaryDto> userSuggestions = mapClientListToSummary(FriendRepository.getSuggestedFriends(userId));
            List<FriendEntryDto> reqFriends = buildFriendEntries(cleanRequesterId);
            List<UserSummaryDto> reqSuggestions = mapClientListToSummary(FriendRepository.getSuggestedFriends(cleanRequesterId));

            dispatchToUser(userId, cb -> {
                cb.onFriendAccepted(cleanRequesterId, safeStr(requesterName));
                cb.onFriendList(userFriends);
                cb.onSuggestedFriends(userSuggestions);
            });
            dispatchToUser(cleanRequesterId, cb -> {
                cb.onFriendAccepted(userId, safeStr(callerName));
                cb.onFriendList(reqFriends);
                cb.onSuggestedFriends(reqSuggestions);
            });
            createAndPushNotification(
                    cleanRequesterId, userId, Protocol.NOTIF_FRIEND_ACCEPTED, userId,
                    safeStr(callerName) + " đã chấp nhận lời mời kết bạn của bạn."
            );
        } catch (SQLException e) {
            throw new RemoteException("Lỗi chấp nhận kết bạn: " + e.getMessage(), e);
        }
    }

    @Override
    public void rejectFriend(String sessionToken, String requesterId) throws RemoteException {
        SessionEntry caller = requireSession(sessionToken);
        String cleanRequesterId = safeStr(requesterId).trim();
        if (cleanRequesterId.isEmpty()) {
            throw new RemoteException("Thiếu thông tin người gửi lời mời.");
        }
        try {
            String userId = caller.userId();
            boolean rejected = FriendRepository.rejectFriendRequest(userId, cleanRequesterId);
            if (!rejected) {
                throw new RemoteException("Lời mời kết bạn không tồn tại hoặc đã được xử lý.");
            }
            List<UserSummaryDto> userSuggestions = mapClientListToSummary(FriendRepository.getSuggestedFriends(userId));
            List<UserSummaryDto> reqSuggestions = mapClientListToSummary(FriendRepository.getSuggestedFriends(cleanRequesterId));

            dispatchToUser(userId, cb -> cb.onSuggestedFriends(userSuggestions));
            dispatchToUser(cleanRequesterId, cb -> cb.onSuggestedFriends(reqSuggestions));
        } catch (SQLException e) {
            throw new RemoteException("Lỗi từ chối kết bạn: " + e.getMessage(), e);
        }
    }

    @Override
    public void cancelFriendRequest(String sessionToken, String targetId) throws RemoteException {
        SessionEntry caller = requireSession(sessionToken);
        String cleanTargetId = safeStr(targetId).trim();
        if (cleanTargetId.isEmpty()) {
            throw new RemoteException("Thiếu thông tin người nhận lời mời.");
        }
        try {
            String userId = caller.userId();
            boolean cancelled = FriendRepository.cancelFriendRequest(userId, cleanTargetId);
            if (!cancelled) {
                throw new RemoteException("Lời mời đã gửi không tồn tại hoặc đã được xử lý.");
            }
            List<UserSummaryDto> targetRequests = mapClientListToSummary(FriendRepository.getFriendRequests(cleanTargetId));
            List<UserSummaryDto> targetSuggestions = mapClientListToSummary(FriendRepository.getSuggestedFriends(cleanTargetId));
            List<UserSummaryDto> userSuggestions = mapClientListToSummary(FriendRepository.getSuggestedFriends(userId));

            dispatchToUser(cleanTargetId, cb -> {
                cb.onFriendRequests(targetRequests);
                cb.onSuggestedFriends(targetSuggestions);
            });
            dispatchToUser(userId, cb -> cb.onSuggestedFriends(userSuggestions));
        } catch (SQLException e) {
            throw new RemoteException("Lỗi thu hồi lời mời kết bạn: " + e.getMessage(), e);
        }
    }

    @Override
    public void removeFriend(String sessionToken, String friendId) throws RemoteException {
        SessionEntry caller = requireSession(sessionToken);
        String cleanFriendId = safeStr(friendId).trim();
        if (cleanFriendId.isEmpty()) {
            throw new RemoteException("Thiếu thông tin bạn bè.");
        }
        try {
            String userId = caller.userId();
            boolean removed = FriendRepository.removeFriend(userId, cleanFriendId);
            if (!removed) {
                throw new RemoteException("Không tìm thấy bạn bè để hủy kết bạn.");
            }
            String friendName = FriendRepository.getUsernameById(cleanFriendId);
            String callerName = caller.username();

            List<FriendEntryDto> userFriends = buildFriendEntries(userId);
            List<UserSummaryDto> userSuggestions = mapClientListToSummary(FriendRepository.getSuggestedFriends(userId));
            List<FriendEntryDto> friendFriends = buildFriendEntries(cleanFriendId);
            List<UserSummaryDto> friendSuggestions = mapClientListToSummary(FriendRepository.getSuggestedFriends(cleanFriendId));

            dispatchToUser(userId, cb -> {
                cb.onFriendRemoved(cleanFriendId, safeStr(friendName));
                cb.onFriendList(userFriends);
                cb.onSuggestedFriends(userSuggestions);
            });
            dispatchToUser(cleanFriendId, cb -> {
                cb.onFriendRemoved(userId, safeStr(callerName));
                cb.onFriendList(friendFriends);
                cb.onSuggestedFriends(friendSuggestions);
            });
        } catch (SQLException e) {
            throw new RemoteException("Lỗi xóa bạn bè: " + e.getMessage(), e);
        }
    }

    private List<PostDto> mapPosts(List<Post> posts) {
        List<PostDto> dtos = new ArrayList<>(posts.size());
        for (Post p : posts) {
            List<Comment> comments = p.getComments();
            List<CommentDto> commentDtos = new ArrayList<>(comments.size());
            for (Comment c : comments) {
                commentDtos.add(new CommentDto(
                        safeStr(c.getId()),
                        safeStr(c.getPostId()),
                        safeStr(c.getUserId()),
                        safeStr(c.getUsername()),
                        safeStr(c.getAvatarUrl()),
                        safeStr(c.getContent()),
                        safeStr(c.getCreatedAt()),
                        c.isHidden()
                ));
            }
            dtos.add(new PostDto(
                    safeStr(p.getId()),
                    safeStr(p.getUserId()),
                    safeStr(p.getUsername()),
                    safeStr(p.getAvatarUrl()),
                    safeStr(p.getContent()),
                    safeStr(p.getImageUrl()),
                    safeStr(p.getCreatedAt()),
                    commentDtos
            ));
        }
        return dtos;
    }

    @Override
    public List<PostDto> getAllPosts(String sessionToken) throws RemoteException {
        requireSession(sessionToken);
        try {
            return mapPosts(PostRepository.getAllPosts());
        } catch (SQLException e) {
            throw new RemoteException("Lỗi truy vấn bài viết: " + e.getMessage(), e);
        }
    }

    @Override
    public List<PostDto> getUserPosts(String sessionToken) throws RemoteException {
        SessionEntry caller = requireSession(sessionToken);
        try {
            return mapPosts(PostRepository.getAllPostsByUserId(caller.userId()));
        } catch (SQLException e) {
            throw new RemoteException("Lỗi truy vấn bài viết: " + e.getMessage(), e);
        }
    }

    @Override
    public void addPost(String sessionToken, String content, String picture) throws RemoteException {
        SessionEntry caller = requireSession(sessionToken);
        String cleanContent = safeStr(content).trim();
        if (cleanContent.isEmpty()) {
            throw new RemoteException("Nội dung bài viết không được để trống.");
        }
        try {
            boolean saved = PostRepository.addPost(caller.userId(), cleanContent, safeStr(picture));
            if (!saved) {
                throw new RemoteException("Không thể lưu bài viết vào cơ sở dữ liệu.");
            }
        } catch (SQLException e) {
            System.err.println("[RMI CHAT] Lỗi lưu bài viết: " + e.getMessage());
            throw new RemoteException("Không thể lưu bài viết vào cơ sở dữ liệu.", e);
        }
    }

    @Override
    public void addComment(String sessionToken, String postId, String content) throws RemoteException {
        SessionEntry caller = requireSession(sessionToken);
        String cleanPostId = safeStr(postId).trim();
        String cleanContent = safeStr(content).trim();
        if (cleanPostId.isEmpty() || cleanContent.isEmpty()) {
            throw new RemoteException("Nội dung bình luận không được để trống.");
        }
        try {
            Comment saved = PostRepository.addComment(cleanPostId, caller.userId(), cleanContent);
            if (saved == null) {
                throw new RemoteException("Bài viết không tồn tại hoặc đã bị xóa.");
            }
            CommentDto dto = new CommentDto(
                    safeStr(saved.getId()),
                    safeStr(saved.getPostId()),
                    safeStr(saved.getUserId()),
                    safeStr(saved.getUsername()),
                    safeStr(saved.getAvatarUrl()),
                    safeStr(saved.getContent()),
                    safeStr(saved.getCreatedAt()),
                    saved.isHidden()
            );
            broadcastToAll(cb -> cb.onNewComment(dto));

            String postAuthorId = PostRepository.getPostAuthorId(cleanPostId);
            if (postAuthorId != null && !postAuthorId.equals(caller.userId())) {
                String snippet = cleanContent.length() > 60 ? cleanContent.substring(0, 60) + "..." : cleanContent;
                createAndPushNotification(
                        postAuthorId, caller.userId(), Protocol.NOTIF_POST_COMMENT, cleanPostId,
                        safeStr(saved.getUsername()) + " đã bình luận về bài viết của bạn: \"" + snippet + "\""
                );
            }
        } catch (SQLException e) {
            System.err.println("[RMI CHAT] Lỗi lưu bình luận: " + e.getMessage());
            throw new RemoteException("Không thể lưu bình luận vào cơ sở dữ liệu.", e);
        }
    }

    @Override
    public void editComment(String sessionToken, String commentId, String newContent) throws RemoteException {
        SessionEntry caller = requireSession(sessionToken);
        String cleanCommentId = safeStr(commentId).trim();
        String cleanContent = safeStr(newContent).trim();
        if (cleanCommentId.isEmpty() || cleanContent.isEmpty()) {
            throw new RemoteException("Nội dung bình luận không được để trống.");
        }
        try {
            CommentActionResult res = PostRepository.editComment(cleanCommentId, caller.userId(), cleanContent);
            if (res.outcome() == ActionOutcome.FORBIDDEN) {
                throw new RemoteException("Bạn chỉ có thể chỉnh sửa bình luận của chính mình.");
            }
            if (res.outcome() != ActionOutcome.OK || res.meta() == null) {
                throw new RemoteException("Bình luận không tồn tại hoặc đã bị xóa.");
            }
            String pId = res.meta().postId();
            broadcastToAll(cb -> cb.onCommentEdited(pId, cleanCommentId, cleanContent));
        } catch (SQLException e) {
            System.err.println("[RMI CHAT] Lỗi sửa bình luận: " + e.getMessage());
            throw new RemoteException("Lỗi cập nhật bình luận trong cơ sở dữ liệu.", e);
        }
    }

    @Override
    public void deleteComment(String sessionToken, String commentId) throws RemoteException {
        SessionEntry caller = requireSession(sessionToken);
        String cleanCommentId = safeStr(commentId).trim();
        if (cleanCommentId.isEmpty()) {
            throw new RemoteException("Mã bình luận không hợp lệ.");
        }
        try {
            CommentActionResult res = PostRepository.deleteComment(cleanCommentId, caller.userId());
            if (res.outcome() == ActionOutcome.FORBIDDEN) {
                throw new RemoteException("Bạn không có quyền xóa bình luận này.");
            }
            if (res.outcome() != ActionOutcome.OK || res.meta() == null) {
                throw new RemoteException("Bình luận không tồn tại hoặc đã bị xóa.");
            }
            CommentMeta meta = res.meta();
            broadcastToAll(cb -> cb.onCommentDeleted(meta.postId(), cleanCommentId));
            if (caller.userId().equals(meta.postAuthorId()) && !caller.userId().equals(meta.commentAuthorId())) {
                createAndPushNotification(
                        meta.commentAuthorId(), caller.userId(), Protocol.NOTIF_COMMENT_DELETED, meta.postId(),
                        caller.username() + " đã xóa bình luận của bạn trên bài viết của họ."
                );
            }
        } catch (SQLException e) {
            System.err.println("[RMI CHAT] Lỗi xóa bình luận: " + e.getMessage());
            throw new RemoteException("Lỗi xóa bình luận trong cơ sở dữ liệu.", e);
        }
    }

    @Override
    public void setCommentHidden(String sessionToken, String commentId, boolean hidden) throws RemoteException {
        SessionEntry caller = requireSession(sessionToken);
        String cleanCommentId = safeStr(commentId).trim();
        if (cleanCommentId.isEmpty()) {
            throw new RemoteException("Mã bình luận không hợp lệ.");
        }
        try {
            CommentActionResult res = PostRepository.setCommentHidden(cleanCommentId, caller.userId(), hidden);
            if (res.outcome() == ActionOutcome.FORBIDDEN) {
                throw new RemoteException("Chỉ chủ bài viết mới có quyền ẩn hoặc hiện bình luận.");
            }
            if (res.outcome() != ActionOutcome.OK || res.meta() == null) {
                throw new RemoteException("Bình luận không tồn tại hoặc đã bị xóa.");
            }
            CommentMeta meta = res.meta();
            broadcastToAll(cb -> cb.onCommentHiddenChanged(meta.postId(), cleanCommentId, hidden));
            if (hidden && !caller.userId().equals(meta.commentAuthorId())) {
                createAndPushNotification(
                        meta.commentAuthorId(), caller.userId(), Protocol.NOTIF_COMMENT_HIDDEN, meta.postId(),
                        caller.username() + " đã ẩn bình luận của bạn trên bài viết của họ."
                );
            }
        } catch (SQLException e) {
            System.err.println("[RMI CHAT] Lỗi ẩn/hiện bình luận: " + e.getMessage());
            throw new RemoteException("Lỗi cập nhật trạng thái bình luận trong cơ sở dữ liệu.", e);
        }
    }

    @Override
    public void editPost(String sessionToken, String postId, String newContent, String newImageUrl)
            throws RemoteException {
        SessionEntry caller = requireSession(sessionToken);
        String cleanPostId = safeStr(postId).trim();
        String cleanContent = safeStr(newContent).trim();
        if (cleanPostId.isEmpty() || cleanContent.isEmpty()) {
            throw new RemoteException("Nội dung bài viết không được để trống.");
        }
        try {
            if (!PostRepository.updatePost(cleanPostId, caller.userId(), cleanContent, safeStr(newImageUrl))) {
                throw new RemoteException("Bạn không có quyền chỉnh sửa bài viết này hoặc bài viết không tồn tại.");
            }
            String img = safeStr(newImageUrl).trim();
            broadcastToAll(cb -> cb.onPostEdited(cleanPostId, cleanContent, img));
        } catch (SQLException e) {
            System.err.println("[RMI CHAT] Lỗi cập nhật bài viết: " + e.getMessage());
            throw new RemoteException("Lỗi cập nhật bài viết trong cơ sở dữ liệu.", e);
        }
    }

    @Override
    public void deletePost(String sessionToken, String postId) throws RemoteException {
        SessionEntry caller = requireSession(sessionToken);
        String cleanPostId = safeStr(postId).trim();
        if (cleanPostId.isEmpty()) {
            throw new RemoteException("Mã bài viết không hợp lệ.");
        }
        try {
            if (!PostRepository.deletePost(cleanPostId, caller.userId())) {
                throw new RemoteException("Bạn không có quyền xóa bài viết này hoặc bài viết không tồn tại.");
            }
            broadcastToAll(cb -> cb.onPostDeleted(cleanPostId));
        } catch (SQLException e) {
            System.err.println("[RMI CHAT] Lỗi xóa bài viết: " + e.getMessage());
            throw new RemoteException("Lỗi xóa bài viết trong cơ sở dữ liệu.", e);
        }
    }

    @Override
    public List<NotificationDto> getNotifications(String sessionToken) throws RemoteException {
        SessionEntry caller = requireSession(sessionToken);
        try {
            return NotificationRepository.getNotificationsForUser(caller.userId(), 50);
        } catch (SQLException e) {
            throw new RemoteException("Lỗi tải danh sách thông báo: " + e.getMessage(), e);
        }
    }

    @Override
    public void markNotificationRead(String sessionToken, String notificationId) throws RemoteException {
        SessionEntry caller = requireSession(sessionToken);
        try {
            NotificationRepository.markAsRead(safeStr(notificationId), caller.userId());
        } catch (SQLException e) {
            throw new RemoteException("Lỗi cập nhật trạng thái thông báo: " + e.getMessage(), e);
        }
    }

    @Override
    public void markAllNotificationsRead(String sessionToken) throws RemoteException {
        SessionEntry caller = requireSession(sessionToken);
        try {
            NotificationRepository.markAllAsRead(caller.userId());
        } catch (SQLException e) {
            throw new RemoteException("Lỗi đánh dấu đã đọc thông báo: " + e.getMessage(), e);
        }
    }

    @Override
    public UserProfileDto getMyProfile(String sessionToken) throws RemoteException {
        SessionEntry caller = requireSession(sessionToken);
        try {
            UserProfileDto profile = authRepository.getUserProfileById(caller.userId());
            if (profile == null) {
                throw new RemoteException("Không tìm thấy thông tin người dùng.");
            }
            return profile;
        } catch (SQLException e) {
            throw new RemoteException("Lỗi tải hồ sơ cá nhân: " + e.getMessage(), e);
        }
    }

    @Override
    public UserProfileDto updateMyProfile(String sessionToken, UserProfileDto profileUpdate) throws RemoteException {
        SessionEntry caller = requireSession(sessionToken);
        if (profileUpdate == null) {
            throw new RemoteException("Dữ liệu cập nhật hồ sơ không hợp lệ.");
        }
        String displayName = safeStr(profileUpdate.displayName()).trim();
        String bio = safeStr(profileUpdate.bio()).trim();
        String phone = safeStr(profileUpdate.phone()).trim();
        String location = safeStr(profileUpdate.location()).trim();
        String avatarUrl = safeStr(profileUpdate.avatarUrl()).trim();

        if (displayName.length() > 100) {
            throw new RemoteException("Tên hiển thị không được vượt quá 100 ký tự.");
        }
        if (bio.length() > 300) {
            throw new RemoteException("Giới thiệu không được vượt quá 300 ký tự.");
        }
        if (phone.length() > 30) {
            throw new RemoteException("Số điện thoại không được vượt quá 30 ký tự.");
        }
        if (location.length() > 120) {
            throw new RemoteException("Nơi sống không được vượt quá 120 ký tự.");
        }

        try {
            UserProfileDto current = authRepository.getUserProfileById(caller.userId());
            if (current == null) {
                throw new RemoteException("Không tìm thấy tài khoản người dùng.");
            }
            if (!avatarUrl.isEmpty() && !avatarUrl.equals(current.avatarUrl())
                    && !MediaStorageService.isValidMediaId(avatarUrl)) {
                throw new RemoteException("Mã ảnh đại diện không hợp lệ.");
            }
            UserProfileDto updated = authRepository.updateUserProfile(
                    caller.userId(),
                    avatarUrl,
                    displayName,
                    bio,
                    phone,
                    location,
                    profileUpdate.showEmail(),
                    profileUpdate.showBio(),
                    profileUpdate.showPhone(),
                    profileUpdate.showLocation()
            );
            if (updated == null) {
                throw new RemoteException("Không thể cập nhật thông tin cá nhân.");
            }
            return updated;
        } catch (SQLException e) {
            throw new RemoteException("Lỗi lưu thông tin cá nhân: " + e.getMessage(), e);
        }
    }
}
