package com.example.social_network_application.Server.Rmi;

import com.example.social_network_application.Rmi.Api.ChatService;
import com.example.social_network_application.Rmi.Api.ClientCallback;
import com.example.social_network_application.Rmi.Dto.CommentDto;
import com.example.social_network_application.Rmi.Dto.FriendEntryDto;
import com.example.social_network_application.Rmi.Dto.HistoryMessageDto;
import com.example.social_network_application.Rmi.Dto.PostDto;
import com.example.social_network_application.Rmi.Dto.UserSummaryDto;
import com.example.social_network_application.Server.Model.Client;
import com.example.social_network_application.Server.Model.Comment;
import com.example.social_network_application.Server.Model.Message;
import com.example.social_network_application.Server.Model.Post;
import com.example.social_network_application.Server.Repository.ChatMessageRepository;
import com.example.social_network_application.Server.Repository.FriendRepository;
import com.example.social_network_application.Server.Repository.PostRepository;
import com.example.social_network_application.Server.Rmi.SessionRegistry.AttachResult;
import com.example.social_network_application.Server.Rmi.SessionRegistry.RemoveResult;
import com.example.social_network_application.Server.Rmi.SessionRegistry.SessionEntry;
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
 * Cài đặt RMI cho chat 1-1, chat tổng, bài viết, bình luận, bạn bè và đẩy realtime qua ClientCallback.
 */
public class ChatServiceImpl implements ChatService {

    private final SessionRegistry sessionRegistry;
    private final ChatMessageRepository messageRepository = new ChatMessageRepository();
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

    private boolean validateBinaryPayload(SessionEntry caller, byte[] data, String overLimitMsg) {
        if (data == null || data.length == 0) {
            dispatchToSession(caller, cb -> cb.onServerError("Dữ liệu đính kèm không hợp lệ."));
            return false;
        }
        if (data.length > Constants.MAX_FILE_SIZE) {
            dispatchToSession(caller, cb -> cb.onServerError(overLimitMsg));
            return false;
        }
        return true;
    }

    @Override
    public void sendPrivateText(String sessionToken, String receiverId, String content) throws RemoteException {
        SessionEntry sender = requireSession(sessionToken);
        String msgText = safeStr(content);
        Message message = new Message();
        message.setSenderId(sender.userId());
        message.setReceiverId(receiverId);
        message.setContent(msgText.getBytes(StandardCharsets.UTF_8));
        message.setType(Protocol.MESSAGE);
        try {
            messageRepository.saveMessage(message);
        } catch (SQLException e) {
            System.err.println("[RMI CHAT] Lỗi lưu tin nhắn: " + e.getMessage());
        }
        dispatchToUser(receiverId, cb -> cb.onPrivateText(sender.userId(), sender.username(), msgText));
    }

    @Override
    public void sendPrivateFile(String sessionToken, String receiverId, String fileName, byte[] data)
            throws RemoteException {
        SessionEntry sender = requireSession(sessionToken);
        if (!validateBinaryPayload(sender, data, "File vượt quá giới hạn 10MB.")) {
            return;
        }
        Message message = new Message();
        message.setSenderId(sender.userId());
        message.setReceiverId(receiverId);
        message.setContent(data);
        message.setType(Protocol.FILE);
        message.setFileName(safeStr(fileName));
        try {
            messageRepository.saveMessage(message);
        } catch (SQLException e) {
            System.err.println("[RMI CHAT] Lỗi lưu file: " + e.getMessage());
        }
        dispatchToUser(receiverId, cb -> cb.onPrivateFile(sender.userId(), sender.username(), safeStr(fileName), data));
    }

    @Override
    public void sendPrivateImage(String sessionToken, String receiverId, String imageName, byte[] data)
            throws RemoteException {
        SessionEntry sender = requireSession(sessionToken);
        if (!validateBinaryPayload(sender, data, "Ảnh vượt quá giới hạn 10MB.")) {
            return;
        }
        Message message = new Message();
        message.setSenderId(sender.userId());
        message.setReceiverId(receiverId);
        message.setContent(data);
        message.setType(Protocol.IMAGE);
        message.setFileName(safeStr(imageName));
        try {
            messageRepository.saveMessage(message);
        } catch (SQLException e) {
            System.err.println("[RMI CHAT] Lỗi lưu ảnh: " + e.getMessage());
        }
        dispatchToUser(receiverId, cb -> cb.onPrivateImage(sender.userId(), sender.username(), safeStr(imageName), data));
    }

    @Override
    public void sendPrivateVoice(String sessionToken, String receiverId, String voiceName, byte[] data)
            throws RemoteException {
        SessionEntry sender = requireSession(sessionToken);
        if (!validateBinaryPayload(sender, data, "Ghi âm vượt quá giới hạn 10MB.")) {
            return;
        }
        Message message = new Message();
        message.setSenderId(sender.userId());
        message.setReceiverId(receiverId);
        message.setContent(data);
        message.setType(Protocol.VOICE);
        message.setFileName(safeStr(voiceName));
        try {
            messageRepository.saveMessage(message);
        } catch (SQLException e) {
            System.err.println("[RMI CHAT] Lỗi lưu ghi âm: " + e.getMessage());
        }
        dispatchToUser(receiverId, cb -> cb.onPrivateVoice(sender.userId(), sender.username(), safeStr(voiceName), data));
    }

    @Override
    public List<HistoryMessageDto> getMessages(String sessionToken, String partnerId) throws RemoteException {
        SessionEntry caller = requireSession(sessionToken);
        try {
            List<Message> messages = messageRepository.getMessages(caller.userId(), partnerId);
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
        String line = sender.username() + ": " + safeStr(content);
        broadcastToOthers(sender, cb -> cb.onPublicText(sender.userId(), line));
    }

    @Override
    public void sendPublicFile(String sessionToken, String fileName, byte[] data) throws RemoteException {
        SessionEntry sender = requireSession(sessionToken);
        if (!validateBinaryPayload(sender, data, "File vượt quá giới hạn 10MB.")) {
            return;
        }
        broadcastToOthers(sender, cb -> cb.onPublicFile(sender.username(), safeStr(fileName), data));
    }

    @Override
    public void sendPublicImage(String sessionToken, String imageName, byte[] data) throws RemoteException {
        SessionEntry sender = requireSession(sessionToken);
        if (!validateBinaryPayload(sender, data, "Ảnh vượt quá giới hạn 10MB.")) {
            return;
        }
        broadcastToOthers(sender, cb -> cb.onPublicImage(sender.username(), safeStr(imageName), data));
    }

    @Override
    public void sendPublicVoice(String sessionToken, String voiceName, byte[] data) throws RemoteException {
        SessionEntry sender = requireSession(sessionToken);
        if (!validateBinaryPayload(sender, data, "Ghi âm vượt quá giới hạn 10MB.")) {
            return;
        }
        broadcastToOthers(sender, cb -> cb.onPublicVoice(sender.username(), safeStr(voiceName), data));
    }

    @Override
    public void sendPublicEmoji(String sessionToken, String emoji) throws RemoteException {
        SessionEntry sender = requireSession(sessionToken);
        broadcastToOthers(sender, cb -> cb.onPublicEmoji(sender.username(), safeStr(emoji)));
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
    public List<UserSummaryDto> searchUsers(String sessionToken, String query) throws RemoteException {
        SessionEntry caller = requireSession(sessionToken);
        try {
            return mapClientListToSummary(FriendRepository.searchUsers(safeStr(query), caller.userId()));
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
        try {
            String userId = caller.userId();
            FriendRepository.addFriendRequest(userId, targetId);
            String senderName = FriendRepository.getUsernameById(userId);
            String senderAvatar = FriendRepository.getAvatarUrlById(userId);
            List<UserSummaryDto> targetSuggestions = mapClientListToSummary(FriendRepository.getSuggestedFriends(targetId));
            List<UserSummaryDto> callerSuggestions = mapClientListToSummary(FriendRepository.getSuggestedFriends(userId));

            dispatchToUser(targetId, cb -> {
                cb.onNewFriendRequest(userId, safeStr(senderName), safeStr(senderAvatar));
                cb.onSuggestedFriends(targetSuggestions);
            });
            dispatchToUser(userId, cb -> cb.onSuggestedFriends(callerSuggestions));
        } catch (SQLException e) {
            throw new RemoteException("Lỗi gửi lời mời kết bạn: " + e.getMessage(), e);
        }
    }

    @Override
    public void acceptFriend(String sessionToken, String requesterId) throws RemoteException {
        SessionEntry caller = requireSession(sessionToken);
        try {
            String userId = caller.userId();
            FriendRepository.acceptFriendRequest(userId, requesterId);
            String requesterName = FriendRepository.getUsernameById(requesterId);
            String callerName = caller.username();

            List<FriendEntryDto> userFriends = buildFriendEntries(userId);
            List<UserSummaryDto> userSuggestions = mapClientListToSummary(FriendRepository.getSuggestedFriends(userId));
            List<FriendEntryDto> reqFriends = buildFriendEntries(requesterId);
            List<UserSummaryDto> reqSuggestions = mapClientListToSummary(FriendRepository.getSuggestedFriends(requesterId));

            dispatchToUser(userId, cb -> {
                cb.onFriendAccepted(requesterId, safeStr(requesterName));
                cb.onFriendList(userFriends);
                cb.onSuggestedFriends(userSuggestions);
            });
            dispatchToUser(requesterId, cb -> {
                cb.onFriendAccepted(userId, safeStr(callerName));
                cb.onFriendList(reqFriends);
                cb.onSuggestedFriends(reqSuggestions);
            });
        } catch (SQLException e) {
            throw new RemoteException("Lỗi chấp nhận kết bạn: " + e.getMessage(), e);
        }
    }

    @Override
    public void rejectFriend(String sessionToken, String requesterId) throws RemoteException {
        SessionEntry caller = requireSession(sessionToken);
        try {
            String userId = caller.userId();
            FriendRepository.rejectFriendRequest(userId, requesterId);
            List<UserSummaryDto> userSuggestions = mapClientListToSummary(FriendRepository.getSuggestedFriends(userId));
            List<UserSummaryDto> reqSuggestions = mapClientListToSummary(FriendRepository.getSuggestedFriends(requesterId));

            dispatchToUser(userId, cb -> cb.onSuggestedFriends(userSuggestions));
            dispatchToUser(requesterId, cb -> cb.onSuggestedFriends(reqSuggestions));
        } catch (SQLException e) {
            throw new RemoteException("Lỗi từ chối kết bạn: " + e.getMessage(), e);
        }
    }

    @Override
    public void removeFriend(String sessionToken, String friendId) throws RemoteException {
        SessionEntry caller = requireSession(sessionToken);
        try {
            String userId = caller.userId();
            FriendRepository.removeFriend(userId, friendId);
            String friendName = FriendRepository.getUsernameById(friendId);
            String callerName = caller.username();

            List<FriendEntryDto> userFriends = buildFriendEntries(userId);
            List<UserSummaryDto> userSuggestions = mapClientListToSummary(FriendRepository.getSuggestedFriends(userId));
            List<FriendEntryDto> friendFriends = buildFriendEntries(friendId);
            List<UserSummaryDto> friendSuggestions = mapClientListToSummary(FriendRepository.getSuggestedFriends(friendId));

            dispatchToUser(userId, cb -> {
                cb.onFriendRemoved(friendId, safeStr(friendName));
                cb.onFriendList(userFriends);
                cb.onSuggestedFriends(userSuggestions);
            });
            dispatchToUser(friendId, cb -> {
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
                        safeStr(c.getCreatedAt())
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
        PostRepository.addPost(caller.userId(), safeStr(content), safeStr(picture));
    }

    @Override
    public void addComment(String sessionToken, String postId, String content) throws RemoteException {
        SessionEntry caller = requireSession(sessionToken);
        try {
            Comment saved = PostRepository.addComment(postId, caller.userId(), safeStr(content));
            if (saved != null) {
                CommentDto dto = new CommentDto(
                        safeStr(saved.getId()),
                        safeStr(saved.getPostId()),
                        safeStr(saved.getUserId()),
                        safeStr(saved.getUsername()),
                        safeStr(saved.getAvatarUrl()),
                        safeStr(saved.getContent()),
                        safeStr(saved.getCreatedAt())
                );
                broadcastToAll(cb -> cb.onNewComment(dto));
            }
        } catch (SQLException e) {
            dispatchToSession(caller, cb -> cb.onServerError("Lỗi lưu bình luận: " + e.getMessage()));
        }
    }

    @Override
    public void editPost(String sessionToken, String postId, String newContent, String newImageUrl)
            throws RemoteException {
        SessionEntry caller = requireSession(sessionToken);
        try {
            if (PostRepository.updatePost(postId, caller.userId(), newContent, newImageUrl)) {
                String pId = safeStr(postId);
                String c = safeStr(newContent);
                String img = safeStr(newImageUrl);
                broadcastToAll(cb -> cb.onPostEdited(pId, c, img));
            }
        } catch (SQLException e) {
            dispatchToSession(caller, cb -> cb.onServerError("Lỗi cập nhật bài viết: " + e.getMessage()));
        }
    }

    @Override
    public void deletePost(String sessionToken, String postId) throws RemoteException {
        SessionEntry caller = requireSession(sessionToken);
        try {
            if (PostRepository.deletePost(postId, caller.userId())) {
                String pId = safeStr(postId);
                broadcastToAll(cb -> cb.onPostDeleted(pId));
            }
        } catch (SQLException e) {
            dispatchToSession(caller, cb -> cb.onServerError("Lỗi xóa bài viết: " + e.getMessage()));
        }
    }
}
