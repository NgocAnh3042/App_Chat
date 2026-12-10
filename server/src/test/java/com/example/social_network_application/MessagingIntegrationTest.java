package com.example.social_network_application;

import com.example.social_network_application.Database.DataBaseConnection;
import com.example.social_network_application.Server.Model.MessageRepository;
import com.example.social_network_application.Server.Server;
import org.junit.jupiter.api.*;

import java.io.*;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class MessagingIntegrationTest {

    private Server server;
    private Thread serverThread;
    private int port;
    private int maxMessageIdBefore;
    private int maxPostIdBefore;
    private int maxCommentIdBefore;

    @BeforeEach
    void setUp() throws Exception {
        MessageRepository.getAllPosts(); // Đảm bảo bảng comments đã được khởi tạo
        try (Connection conn = DataBaseConnection.getConnection();
             Statement st = conn.createStatement()) {
            assertNotNull(conn, "MySQL wavetalk phải đang chạy để chạy test tích hợp.");
            try (ResultSet rs = st.executeQuery("SELECT COALESCE(MAX(id), 0) FROM messages")) {
                if (rs.next()) maxMessageIdBefore = rs.getInt(1);
            }
            try (ResultSet rs = st.executeQuery("SELECT COALESCE(MAX(id), 0) FROM posts")) {
                if (rs.next()) maxPostIdBefore = rs.getInt(1);
            }
            try (ResultSet rs = st.executeQuery("SELECT COALESCE(MAX(id), 0) FROM comments")) {
                if (rs.next()) maxCommentIdBefore = rs.getInt(1);
            }
        }

        server = new Server(0);
        serverThread = new Thread(() -> {
            try {
                server.start();
            } catch (IOException e) {
                // Server stopped
            }
        });
        serverThread.setDaemon(true);
        serverThread.start();

        long deadline = System.currentTimeMillis() + 5000;
        while (server.getLocalPort() <= 0 && System.currentTimeMillis() < deadline) {
            Thread.sleep(20);
        }
        port = server.getLocalPort();
        assertTrue(port > 0, "Server phải mở cổng lắng nghe hợp lệ.");
    }

    @AfterEach
    void tearDown() throws Exception {
        if (server != null) {
            server.stop();
        }
        if (serverThread != null) {
            serverThread.join(2000);
        }
        try (Connection conn = DataBaseConnection.getConnection()) {
            try (PreparedStatement ps = conn.prepareStatement("DELETE FROM comments WHERE id > ?")) {
                ps.setInt(1, maxCommentIdBefore);
                ps.executeUpdate();
            }
            try (PreparedStatement ps = conn.prepareStatement("DELETE FROM posts WHERE id > ?")) {
                ps.setInt(1, maxPostIdBefore);
                ps.executeUpdate();
            }
            try (PreparedStatement ps = conn.prepareStatement("DELETE FROM messages WHERE id > ?")) {
                ps.setInt(1, maxMessageIdBefore);
                ps.executeUpdate();
            }
        }
    }

    private static class TestClient implements Closeable {
        final Socket socket;
        final DataInputStream in;
        final DataOutputStream out;

        TestClient(int port, String userId, String username) throws IOException {
            this.socket = new Socket("127.0.0.1", port);
            this.socket.setSoTimeout(5000);
            this.in = new DataInputStream(socket.getInputStream());
            this.out = new DataOutputStream(socket.getOutputStream());
            out.writeUTF(userId);
            out.writeUTF(username);
            out.flush();
        }

        void sendText(String receiverId, String text) throws IOException {
            out.writeUTF("MESSAGE");
            out.writeUTF(receiverId);
            out.writeUTF(text);
            out.flush();
        }

        void sendMedia(String type, String receiverId, String fileName, byte[] data) throws IOException {
            out.writeUTF(type);
            if (!type.startsWith("TONG_")) {
                out.writeUTF(receiverId);
            }
            out.writeUTF(fileName);
            out.writeLong(data.length);
            out.write(data);
            out.flush();
        }

        void sendBroadcastText(String text) throws IOException {
            out.writeUTF("TONG");
            out.writeUTF(text);
            out.flush();
        }

        void requestMessages(String partnerId) throws IOException {
            out.writeUTF("GET_MESSAGES");
            out.writeUTF(partnerId);
            out.flush();
        }

        void addPost(String userId, String username, String content) throws IOException {
            out.writeUTF("PHAT_POST");
            out.writeUTF(userId);
            out.writeUTF(username);
            out.writeUTF("");
            out.writeUTF(content);
            out.writeUTF("");
            out.writeUTF("now");
            out.flush();
        }

        void requestPosts(String command) throws IOException {
            out.writeUTF(command);
            out.flush();
        }

        void addComment(String postId, String content) throws IOException {
            out.writeUTF("ADD_COMMENT");
            out.writeUTF(postId);
            out.writeUTF(content);
            out.flush();
        }

        void editPost(String postId, String newContent, String newImageUrl) throws IOException {
            out.writeUTF("EDIT_POST");
            out.writeUTF(postId);
            out.writeUTF(newContent);
            out.writeUTF(newImageUrl != null ? newImageUrl : "");
            out.flush();
        }

        void deletePost(String postId) throws IOException {
            out.writeUTF("DELETE_POST");
            out.writeUTF(postId);
            out.flush();
        }

        Packet nextPacketSkippingPresence() throws IOException {
            while (true) {
                String type = in.readUTF();
                switch (type) {
                    case "CLIENT_LIST" -> in.readUTF();
                    case "FRIEND_STATUS" -> {
                        in.readUTF();
                        in.readBoolean();
                    }
                    case "TEXT" -> {
                        return Packet.text(in.readUTF(), in.readUTF(), in.readUTF());
                    }
                    case "IMAGE", "FILE", "VOICE" -> {
                        String senderId = in.readUTF();
                        String senderName = in.readUTF();
                        String fileName = in.readUTF();
                        long size = in.readLong();
                        byte[] data = new byte[(int) size];
                        in.readFully(data);
                        return Packet.media(type, senderId, senderName, fileName, data);
                    }
                    case "TONG" -> {
                        String senderId = in.readUTF();
                        String msg = in.readUTF();
                        if (msg.contains("đã tham gia chat") || msg.contains("đã rời khỏi chat")) {
                            continue;
                        }
                        return Packet.broadcastText(senderId, msg);
                    }
                    case "TONG_IMAGE", "TONG_FILE", "TONG_VOICE" -> {
                        String senderName = in.readUTF();
                        String fileName = in.readUTF();
                        long size = in.readLong();
                        byte[] data = new byte[(int) size];
                        in.readFully(data);
                        return Packet.media(type, "", senderName, fileName, data);
                    }
                    case "MESSAGES" -> {
                        String partnerId = in.readUTF();
                        int count = in.readInt();
                        List<HistoryItem> items = new ArrayList<>();
                        for (int i = 0; i < count; i++) {
                            String senderId = in.readUTF();
                            String msgType = in.readUTF();
                            byte[] content;
                            if ("MESSAGE".equals(msgType)) {
                                content = in.readUTF().getBytes(StandardCharsets.UTF_8);
                            } else {
                                long size = in.readLong();
                                content = new byte[(int) size];
                                in.readFully(content);
                            }
                            String fileName = in.readUTF();
                            items.add(new HistoryItem(senderId, msgType, content, fileName));
                        }
                        return Packet.history(partnerId, items);
                    }
                    case "POST", "POST_TCN" -> {
                        int count = in.readInt();
                        List<PostItem> posts = new ArrayList<>();
                        for (int i = 0; i < count; i++) {
                            String postId = in.readUTF();
                            String authorId = in.readUTF();
                            String author = in.readUTF();
                            in.readUTF(); // avatar
                            String content = in.readUTF();
                            String imageUrl = in.readUTF();
                            in.readUTF(); // createdAt
                            int cCount = in.readInt();
                            List<CommentData> cmts = new ArrayList<>();
                            for (int j = 0; j < cCount; j++) {
                                String cId = in.readUTF();
                                String cUser = in.readUTF();
                                in.readUTF(); // cAvatar
                                String cContent = in.readUTF();
                                String cTime = in.readUTF();
                                cmts.add(new CommentData(cId, "", cUser, cContent, cTime));
                            }
                            posts.add(new PostItem(postId, authorId, author, content, imageUrl, cmts));
                        }
                        return Packet.posts(type, posts);
                    }
                    case "POST_EDITED" -> {
                        String postId = in.readUTF();
                        String newContent = in.readUTF();
                        String newImageUrl = in.readUTF();
                        return Packet.postEdited(postId, newContent, newImageUrl);
                    }
                    case "POST_DELETED" -> {
                        String postId = in.readUTF();
                        return Packet.postDeleted(postId);
                    }
                    case "NEW_COMMENT" -> {
                        String postId = in.readUTF();
                        String cId = in.readUTF();
                        String cUserId = in.readUTF();
                        String cUser = in.readUTF();
                        in.readUTF(); // cAvatar
                        String cContent = in.readUTF();
                        String cTime = in.readUTF();
                        return Packet.newComment(postId, new CommentData(cId, cUserId, cUser, cContent, cTime));
                    }
                    default -> throw new AssertionError("Unexpected packet type: " + type);
                }
            }
        }

        @Override
        public void close() throws IOException {
            socket.close();
        }
    }

    record HistoryItem(String senderId, String type, byte[] content, String fileName) {}

    record CommentData(String id, String userId, String username, String content, String createdAt) {}

    record PostItem(String id, String authorId, String username, String content, String imageUrl, List<CommentData> comments) {}

    record Packet(String type, String id, String name, String textOrFileName, byte[] data,
                  List<HistoryItem> history, List<PostItem> posts, CommentData comment) {
        static Packet text(String senderId, String senderName, String msg) {
            return new Packet("TEXT", senderId, senderName, msg, null, null, null, null);
        }
        static Packet broadcastText(String senderId, String msg) {
            return new Packet("TONG", senderId, "", msg, null, null, null, null);
        }
        static Packet media(String type, String senderId, String senderName, String fileName, byte[] data) {
            return new Packet(type, senderId, senderName, fileName, data, null, null, null);
        }
        static Packet history(String partnerId, List<HistoryItem> items) {
            return new Packet("MESSAGES", partnerId, "", "", null, items, null, null);
        }
        static Packet posts(String type, List<PostItem> posts) {
            return new Packet(type, "", "", "", null, null, posts, null);
        }
        static Packet newComment(String postId, CommentData comment) {
            return new Packet("NEW_COMMENT", postId, "", "", null, null, null, comment);
        }
        static Packet postEdited(String postId, String newContent, String newImageUrl) {
            return new Packet("POST_EDITED", postId, newContent, newImageUrl, null, null, null, null);
        }
        static Packet postDeleted(String postId) {
            return new Packet("POST_DELETED", postId, "", "", null, null, null, null);
        }
    }

    private static byte[] sampleWavBytes() {
        byte[] pcm = new byte[]{1, 2, 3, 4, 5, 6, 7, 8};
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        try {
            baos.write(new byte[]{'R', 'I', 'F', 'F', 44, 0, 0, 0, 'W', 'A', 'V', 'E'});
            baos.write(pcm);
        } catch (IOException ignored) {
        }
        return baos.toByteArray();
    }

    @Test
    void testPrivateTextAndMediaDeliveredRealtime() throws Exception {
        try (TestClient c1 = new TestClient(port, "1", "Anh");
             TestClient c2 = new TestClient(port, "2", "bao")) {

            // 1. Tin nhắn chữ tiếng Việt có dấu
            String textMsg = "Xin chào Bảo! Tin nhắn tức thời 🚀";
            c1.sendText("2", textMsg);
            Packet pText = c2.nextPacketSkippingPresence();
            assertEquals("TEXT", pText.type());
            assertEquals("1", pText.id());
            assertEquals("Anh", pText.name());
            assertEquals(textMsg, pText.textOrFileName());

            // 2. Gửi ảnh
            byte[] pngBytes = new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 1, 2, 3};
            c1.sendMedia("IMAGE", "2", "anh_test.png", pngBytes);
            Packet pImg = c2.nextPacketSkippingPresence();
            assertEquals("IMAGE", pImg.type());
            assertEquals("1", pImg.id());
            assertEquals("Anh", pImg.name());
            assertEquals("anh_test.png", pImg.textOrFileName());
            assertArrayEquals(pngBytes, pImg.data());

            // 3. Gửi file
            byte[] fileBytes = "Nội dung file đính kèm test".getBytes(StandardCharsets.UTF_8);
            c1.sendMedia("FILE", "2", "bao_cao.txt", fileBytes);
            Packet pFile = c2.nextPacketSkippingPresence();
            assertEquals("FILE", pFile.type());
            assertEquals("1", pFile.id());
            assertEquals("Anh", pFile.name());
            assertEquals("bao_cao.txt", pFile.textOrFileName());
            assertArrayEquals(fileBytes, pFile.data());

            // 4. Gửi ghi âm WAV
            byte[] wavBytes = sampleWavBytes();
            c1.sendMedia("VOICE", "2", "ghi_am.wav", wavBytes);
            Packet pVoice = c2.nextPacketSkippingPresence();
            assertEquals("VOICE", pVoice.type());
            assertEquals("1", pVoice.id());
            assertEquals("Anh", pVoice.name());
            assertEquals("ghi_am.wav", pVoice.textOrFileName());
            assertArrayEquals(wavBytes, pVoice.data());
        }
    }

    @Test
    void testHistoryMessagesReloadPreservesOriginalFileNamesForBothSides() throws Exception {
        byte[] imgBytes = new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 10, 20, 30};
        byte[] docBytes = "PDF_DATA_SAMPLE".getBytes(StandardCharsets.UTF_8);
        byte[] wavBytes = sampleWavBytes();

        try (TestClient c1 = new TestClient(port, "1", "Anh");
             TestClient c2 = new TestClient(port, "2", "bao")) {

            c1.sendText("2", "Tin nhắn 1");
            c2.nextPacketSkippingPresence();

            c1.sendMedia("IMAGE", "2", "hinh_nen.jpg", imgBytes);
            c2.nextPacketSkippingPresence();

            c1.sendMedia("FILE", "2", "tai_lieu.pdf", docBytes);
            c2.nextPacketSkippingPresence();

            c1.sendMedia("VOICE", "2", "am_thanh.wav", wavBytes);
            c2.nextPacketSkippingPresence();

            // Người gửi tải lại lịch sử
            c1.requestMessages("2");
            Packet h1 = c1.nextPacketSkippingPresence();
            assertEquals("MESSAGES", h1.type());
            assertEquals("2", h1.id());
            assertTrue(h1.history().size() >= 4);
            List<HistoryItem> tail1 = h1.history().subList(h1.history().size() - 4, h1.history().size());
            assertEquals("MESSAGE", tail1.get(0).type());
            assertEquals("Tin nhắn 1", new String(tail1.get(0).content(), StandardCharsets.UTF_8));
            assertEquals("IMAGE", tail1.get(1).type());
            assertEquals("hinh_nen.jpg", tail1.get(1).fileName());
            assertArrayEquals(imgBytes, tail1.get(1).content());
            assertEquals("FILE", tail1.get(2).type());
            assertEquals("tai_lieu.pdf", tail1.get(2).fileName());
            assertArrayEquals(docBytes, tail1.get(2).content());
            assertEquals("VOICE", tail1.get(3).type());
            assertEquals("am_thanh.wav", tail1.get(3).fileName());
            assertArrayEquals(wavBytes, tail1.get(3).content());

            // Người nhận tải lại lịch sử
            c2.requestMessages("1");
            Packet h2 = c2.nextPacketSkippingPresence();
            assertEquals("MESSAGES", h2.type());
            assertEquals("1", h2.id());
            assertTrue(h2.history().size() >= 4);
            List<HistoryItem> tail2 = h2.history().subList(h2.history().size() - 4, h2.history().size());
            assertEquals("hinh_nen.jpg", tail2.get(1).fileName());
            assertEquals("tai_lieu.pdf", tail2.get(2).fileName());
            assertEquals("am_thanh.wav", tail2.get(3).fileName());
        }
    }

    @Test
    void testBroadcastAndStaleSocketResilience() throws Exception {
        byte[] imgBytes = new byte[]{1, 3, 5, 7};
        byte[] fileBytes = new byte[]{2, 4, 6, 8};
        byte[] wavBytes = sampleWavBytes();

        // Tạo 1 kết nối cũ của user 2 rồi ngắt đột ngột
        TestClient staleC2 = new TestClient(port, "2", "bao");
        staleC2.close();
        Thread.sleep(100);

        try (TestClient c1 = new TestClient(port, "1", "Anh");
             TestClient liveC2 = new TestClient(port, "2", "bao")) {

            // Gửi riêng qua user 2 đang sống dù trước đó có stale socket
            c1.sendText("2", "Tin qua kết nối mới");
            Packet pPrivate = liveC2.nextPacketSkippingPresence();
            assertEquals("TEXT", pPrivate.type());
            assertEquals("Tin qua kết nối mới", pPrivate.textOrFileName());

            // Gửi Chat Tổng đủ 4 loại
            c1.sendBroadcastText("Chào cả nhà");
            Packet pTong = liveC2.nextPacketSkippingPresence();
            assertEquals("TONG", pTong.type());
            assertTrue(pTong.textOrFileName().contains("Chào cả nhà"));

            c1.sendMedia("TONG_IMAGE", null, "tong.png", imgBytes);
            Packet pTongImg = liveC2.nextPacketSkippingPresence();
            assertEquals("TONG_IMAGE", pTongImg.type());
            assertEquals("tong.png", pTongImg.textOrFileName());
            assertArrayEquals(imgBytes, pTongImg.data());

            c1.sendMedia("TONG_FILE", null, "tong.zip", fileBytes);
            Packet pTongFile = liveC2.nextPacketSkippingPresence();
            assertEquals("TONG_FILE", pTongFile.type());
            assertEquals("tong.zip", pTongFile.textOrFileName());
            assertArrayEquals(fileBytes, pTongFile.data());

            c1.sendMedia("TONG_VOICE", null, "tong.wav", wavBytes);
            Packet pTongVoice = liveC2.nextPacketSkippingPresence();
            assertEquals("TONG_VOICE", pTongVoice.type());
            assertEquals("tong.wav", pTongVoice.textOrFileName());
            assertArrayEquals(wavBytes, pTongVoice.data());
        }
    }

    @Test
    void testPostCommentsPersistAndBroadcastRealtime() throws Exception {
        try (TestClient c1 = new TestClient(port, "1", "Anh");
             TestClient c2 = new TestClient(port, "2", "bao")) {

            c1.addPost("1", "Anh", "Bài viết kiểm thử bình luận");
            c1.requestPosts("GET_POST");
            Packet feed = c1.nextPacketSkippingPresence();
            assertEquals("POST", feed.type());
            assertFalse(feed.posts().isEmpty());
            String postId = feed.posts().get(0).id();

            String cmtText = "Bình luận tiếng Việt hiển thị tức thời!";
            c2.addComment(postId, cmtText);

            Packet p1 = c1.nextPacketSkippingPresence();
            Packet p2 = c2.nextPacketSkippingPresence();
            assertEquals("NEW_COMMENT", p1.type());
            assertEquals("NEW_COMMENT", p2.type());
            assertEquals(postId, p1.id());
            assertEquals("2", p1.comment().userId());
            assertEquals("bao", p1.comment().username());
            assertEquals(cmtText, p1.comment().content());
            assertEquals(cmtText, p2.comment().content());

            // Kiểm tra reload Trang chủ & Trang cá nhân đều có bình luận vừa lưu
            c1.requestPosts("GET_POST");
            Packet reloadFeed = c1.nextPacketSkippingPresence();
            PostItem foundFeed = reloadFeed.posts().stream()
                    .filter(p -> p.id().equals(postId))
                    .findFirst()
                    .orElseThrow();
            assertEquals(1, foundFeed.comments().size());
            assertEquals("bao", foundFeed.comments().get(0).username());
            assertEquals(cmtText, foundFeed.comments().get(0).content());

            c1.requestPosts("POST_TCN");
            Packet reloadProfile = c1.nextPacketSkippingPresence();
            assertEquals("POST_TCN", reloadProfile.type());
            PostItem foundProfile = reloadProfile.posts().stream()
                    .filter(p -> p.id().equals(postId))
                    .findFirst()
                    .orElseThrow();
            assertEquals(1, foundProfile.comments().size());
            assertEquals(cmtText, foundProfile.comments().get(0).content());
        }
    }

    @Test
    void testEditAndDeletePostWithAuthorizationAndRealtimeBroadcast() throws Exception {
        try (TestClient c1 = new TestClient(port, "1", "Anh");
             TestClient c2 = new TestClient(port, "2", "bao")) {

            c1.addPost("1", "Anh", "Tiêu đề ban đầu");
            c1.requestPosts("GET_POST");
            Packet feed = c1.nextPacketSkippingPresence();
            assertEquals("POST", feed.type());
            PostItem created = feed.posts().get(0);
            String postId = created.id();
            assertEquals("1", created.authorId());
            assertEquals("Tiêu đề ban đầu", created.content());

            // Người khác (user 2) không được phép sửa hoặc xóa bài của user 1
            c2.editPost(postId, "Bị sửa trái phép", "C:/fake.png");
            c2.deletePost(postId);
            Thread.sleep(100);
            c2.requestPosts("GET_POST");
            Packet afterUnauthorized = c2.nextPacketSkippingPresence();
            PostItem unchanged = afterUnauthorized.posts().stream()
                    .filter(p -> p.id().equals(postId))
                    .findFirst()
                    .orElseThrow();
            assertEquals("Tiêu đề ban đầu", unchanged.content());

            // Chủ bài viết (user 1) sửa tiêu đề và đổi ảnh
            c1.editPost(postId, "Tiêu đề đã sửa", "C:/images/updated.png");
            Packet editP1 = c1.nextPacketSkippingPresence();
            Packet editP2 = c2.nextPacketSkippingPresence();
            assertEquals("POST_EDITED", editP1.type());
            assertEquals("POST_EDITED", editP2.type());
            assertEquals(postId, editP1.id());
            assertEquals("Tiêu đề đã sửa", editP1.name());
            assertEquals("C:/images/updated.png", editP1.textOrFileName());
            assertEquals("Tiêu đề đã sửa", editP2.name());

            c1.requestPosts("GET_POST");
            Packet afterEdit = c1.nextPacketSkippingPresence();
            PostItem updated = afterEdit.posts().stream()
                    .filter(p -> p.id().equals(postId))
                    .findFirst()
                    .orElseThrow();
            assertEquals("Tiêu đề đã sửa", updated.content());
            assertEquals("C:/images/updated.png", updated.imageUrl());

            // Chủ bài viết (user 1) xóa bài viết
            c1.deletePost(postId);
            Packet delP1 = c1.nextPacketSkippingPresence();
            Packet delP2 = c2.nextPacketSkippingPresence();
            assertEquals("POST_DELETED", delP1.type());
            assertEquals("POST_DELETED", delP2.type());
            assertEquals(postId, delP1.id());
            assertEquals(postId, delP2.id());

            c1.requestPosts("GET_POST");
            Packet afterDelete = c1.nextPacketSkippingPresence();
            assertTrue(afterDelete.posts().stream().noneMatch(p -> p.id().equals(postId)));
        }
    }
}
