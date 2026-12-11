package com.example.social_network_application;

import com.example.social_network_application.Login.Service.PasswordValidator;
import com.example.social_network_application.Rmi.Client.ChatRmiClient;
import org.junit.jupiter.api.Test;

import java.io.EOFException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.rmi.ConnectException;
import java.rmi.RemoteException;
import java.rmi.ServerException;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.*;

class WaveTalkUnitTest {

    @Test
    void passwordValidatorEnforcesRules() {
        assertNotNull(PasswordValidator.validate("Ab1!"));
        assertNotNull(PasswordValidator.validate("abcdef1!"));
        assertNotNull(PasswordValidator.validate("Abcdef12"));
        assertNotNull(PasswordValidator.validate("Abcdef!!"));
        assertNull(PasswordValidator.validate("Wave@2026"));
    }

    @Test
    void chatRmiClientDistinguishesServerBusinessErrorFromTransportLoss() {
        ServerException businessEx = new ServerException(
                "RemoteException occurred in server thread",
                new RemoteException("Bạn không có quyền xóa bài viết này hoặc bài viết không tồn tại.")
        );
        assertFalse(ChatRmiClient.isTransportOrSessionFailure(businessEx));
        assertEquals(
                "Bạn không có quyền xóa bài viết này hoặc bài viết không tồn tại.",
                ChatRmiClient.extractCleanMessage(businessEx)
        );

        ServerException expiredSessionEx = new ServerException(
                "RemoteException occurred in server thread",
                new RemoteException("Phiên đăng nhập không hợp lệ hoặc đã hết hạn.")
        );
        assertTrue(ChatRmiClient.isTransportOrSessionFailure(expiredSessionEx));

        assertTrue(ChatRmiClient.isTransportOrSessionFailure(new ConnectException("Connection refused")));
        assertTrue(ChatRmiClient.isTransportOrSessionFailure(new RemoteException("Socket closed", new EOFException())));
    }

    @Test
    void databaseScriptsContainAllTablesAndNoDestructiveTableDrops() throws Exception {
        Path initSql = Path.of("database", "init_wavetalk.sql");
        if (!Files.isRegularFile(initSql)) {
            initSql = Path.of("..", "database", "init_wavetalk.sql");
        }
        Path migrateSql = initSql.getParent().resolve("migrate_wavetalk.sql");

        assertTrue(Files.isRegularFile(initSql), "Phải có database/init_wavetalk.sql");
        assertTrue(Files.isRegularFile(migrateSql), "Phải có database/migrate_wavetalk.sql");

        String initText = stripSqlComments(Files.readString(initSql)).toLowerCase(Locale.ROOT);
        String migrateText = stripSqlComments(Files.readString(migrateSql)).toLowerCase(Locale.ROOT);

        for (String table : new String[]{"users", "friends", "messages", "posts", "comments", "notifications"}) {
            assertTrue(initText.contains("create table if not exists " + table), "init thiếu bảng " + table);
            assertTrue(migrateText.contains("create table if not exists " + table), "migrate thiếu bảng " + table);
        }
        assertFalse(initText.contains("drop table"), "init không được DROP TABLE");
        assertFalse(migrateText.contains("drop table"), "migrate không được DROP TABLE");
        assertFalse(initText.contains("drop database"), "init không được DROP DATABASE");
        assertFalse(migrateText.contains("drop database"), "migrate không được DROP DATABASE");
    }

    private static String stripSqlComments(String sql) {
        StringBuilder sb = new StringBuilder();
        for (String line : sql.split("\\R")) {
            if (!line.trim().startsWith("--")) {
                sb.append(line).append('\n');
            }
        }
        return sb.toString();
    }
}
