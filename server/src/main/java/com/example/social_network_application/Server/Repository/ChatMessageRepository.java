package com.example.social_network_application.Server.Repository;

import com.example.social_network_application.Database.DataBaseConnection;
import com.example.social_network_application.Server.Model.Message;

import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;

public class ChatMessageRepository {
    private static volatile boolean fileNameColumnChecked = false;

    private static void ensureFileNameColumn(Connection conn) throws SQLException {
        if (fileNameColumnChecked) return;
        synchronized (ChatMessageRepository.class) {
            if (fileNameColumnChecked) return;
            DatabaseMetaData md = conn.getMetaData();
            try (ResultSet rs = md.getColumns(conn.getCatalog(), null, "messages", "file_name")) {
                if (!rs.next()) {
                    try (Statement st = conn.createStatement()) {
                        st.executeUpdate("ALTER TABLE messages ADD COLUMN file_name VARCHAR(255) DEFAULT NULL");
                    }
                }
            }
            fileNameColumnChecked = true;
        }
    }

    public void saveMessage(Message message) throws SQLException {
        String query = "INSERT INTO messages (sender_id, receiver_id, content, type, file_name) VALUES (?, ?, ?, ?, ?)";
        try (Connection conn = DataBaseConnection.getConnectionOrThrow()) {
            ensureFileNameColumn(conn);
            try (PreparedStatement stmt = conn.prepareStatement(query)) {
                stmt.setString(1, message.getSenderId());
                stmt.setString(2, message.getReceiverId());
                stmt.setBytes(3, message.getContent());
                stmt.setString(4, message.getType());
                if (message.getFileName() != null && !message.getFileName().isEmpty()) {
                    stmt.setString(5, message.getFileName());
                } else {
                    stmt.setNull(5, Types.VARCHAR);
                }
                int affected = stmt.executeUpdate();
                if (affected <= 0) {
                    throw new SQLException("Không thể lưu tin nhắn vào cơ sở dữ liệu.");
                }
            }
        }
    }

    public List<Message> getMessages(String senderId, String receiverId) throws SQLException {
        String query = "SELECT m.sender_id, m.receiver_id, m.content, m.type, m.file_name, m.timestamp " +
                "FROM messages m " +
                "WHERE (m.sender_id = ? AND m.receiver_id = ?) " +
                "   OR (m.sender_id = ? AND m.receiver_id = ?) " +
                "ORDER BY m.timestamp ASC, m.id ASC";
        List<Message> messages = new ArrayList<>();
        try (Connection conn = DataBaseConnection.getConnectionOrThrow()) {
            ensureFileNameColumn(conn);
            try (PreparedStatement stmt = conn.prepareStatement(query)) {
                stmt.setString(1, senderId);
                stmt.setString(2, receiverId);
                stmt.setString(3, receiverId);
                stmt.setString(4, senderId);
                try (ResultSet rs = stmt.executeQuery()) {
                    while (rs.next()) {
                        Message msg = new Message();
                        msg.setSenderId(rs.getString("sender_id"));
                        msg.setReceiverId(rs.getString("receiver_id"));
                        msg.setContent(rs.getBytes("content"));
                        msg.setType(rs.getString("type"));
                        msg.setFileName(rs.getString("file_name"));
                        msg.setTimestamp(rs.getTimestamp("timestamp"));
                        messages.add(msg);
                    }
                }
            }
        }
        return messages;
    }
}
