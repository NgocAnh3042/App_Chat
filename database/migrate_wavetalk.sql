-- Script migration an toàn cho database WaveTalk đang tồn tại (tương thích MySQL 8+ và MariaDB 10.4+).
-- Bổ sung bảng/cột/khóa chính/AUTO_INCREMENT/index còn thiếu; tuyệt đối không DROP bảng hay xóa dữ liệu.

CREATE DATABASE IF NOT EXISTS wavetalk
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_unicode_ci;

USE wavetalk;

CREATE TABLE IF NOT EXISTS users (
    id INT AUTO_INCREMENT PRIMARY KEY,
    username VARCHAR(100) NOT NULL,
    password VARCHAR(255) NOT NULL,
    email VARCHAR(255) NOT NULL,
    avatar_url VARCHAR(512) NOT NULL DEFAULT '',
    display_name VARCHAR(100) NOT NULL DEFAULT '',
    bio VARCHAR(300) NOT NULL DEFAULT '',
    phone VARCHAR(30) NOT NULL DEFAULT '',
    location VARCHAR(120) NOT NULL DEFAULT '',
    show_email TINYINT(1) NOT NULL DEFAULT 1,
    show_bio TINYINT(1) NOT NULL DEFAULT 1,
    show_phone TINYINT(1) NOT NULL DEFAULT 1,
    show_location TINYINT(1) NOT NULL DEFAULT 1,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uq_users_username (username),
    UNIQUE KEY uq_users_email (email)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS friends (
    id INT AUTO_INCREMENT PRIMARY KEY,
    user_id INT NOT NULL,
    friend_id INT NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'pending',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uq_friends_pair (user_id, friend_id),
    INDEX idx_friends_friend_status (friend_id, status),
    CONSTRAINT fk_friends_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_friends_friend FOREIGN KEY (friend_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS messages (
    id INT AUTO_INCREMENT PRIMARY KEY,
    sender_id INT NOT NULL,
    receiver_id INT NOT NULL,
    content LONGBLOB NOT NULL,
    type VARCHAR(20) NOT NULL DEFAULT 'MESSAGE',
    file_name VARCHAR(255) DEFAULT NULL,
    timestamp DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_messages_pair_time (sender_id, receiver_id, timestamp, id),
    INDEX idx_messages_receiver_time (receiver_id, sender_id, timestamp, id),
    CONSTRAINT fk_messages_sender FOREIGN KEY (sender_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_messages_receiver FOREIGN KEY (receiver_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS posts (
    id INT AUTO_INCREMENT PRIMARY KEY,
    user_id INT NOT NULL,
    content TEXT NOT NULL,
    image_url VARCHAR(512) DEFAULT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_posts_user_created (user_id, created_at, id),
    INDEX idx_posts_created (created_at, id),
    CONSTRAINT fk_posts_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS comments (
    id INT AUTO_INCREMENT PRIMARY KEY,
    post_id INT NOT NULL,
    user_id INT NOT NULL,
    content TEXT NOT NULL,
    is_hidden TINYINT(1) NOT NULL DEFAULT 0,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_comments_post (post_id, created_at, id),
    CONSTRAINT fk_comments_post FOREIGN KEY (post_id) REFERENCES posts(id) ON DELETE CASCADE,
    CONSTRAINT fk_comments_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS notifications (
    id INT AUTO_INCREMENT PRIMARY KEY,
    user_id INT NOT NULL,
    actor_id INT NOT NULL,
    type VARCHAR(40) NOT NULL,
    reference_id VARCHAR(64) DEFAULT NULL,
    message VARCHAR(500) NOT NULL,
    is_read TINYINT(1) NOT NULL DEFAULT 0,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_notifications_user_read_time (user_id, is_read, created_at, id),
    CONSTRAINT fk_notifications_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_notifications_actor FOREIGN KEY (actor_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

DROP PROCEDURE IF EXISTS wavetalk_ensure_column;
DROP PROCEDURE IF EXISTS wavetalk_ensure_pk_autoinc;
DROP PROCEDURE IF EXISTS wavetalk_migrate_v1;

DELIMITER $$
CREATE PROCEDURE wavetalk_ensure_column(IN tbl_name VARCHAR(64), IN col_name VARCHAR(64), IN col_def VARCHAR(255))
BEGIN
    DECLARE col_exists INT DEFAULT 0;
    SELECT COUNT(*) INTO col_exists
    FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND LOWER(TABLE_NAME) = LOWER(tbl_name) AND LOWER(COLUMN_NAME) = LOWER(col_name);

    IF col_exists = 0 THEN
        SET @add_col_sql = CONCAT('ALTER TABLE `', tbl_name, '` ADD COLUMN `', col_name, '` ', col_def);
        PREPARE stmt_col FROM @add_col_sql;
        EXECUTE stmt_col;
        DEALLOCATE PREPARE stmt_col;
    END IF;
END$$

CREATE PROCEDURE wavetalk_ensure_pk_autoinc(IN tbl_name VARCHAR(64))
BEGIN
    DECLARE has_pk INT DEFAULT 0;
    DECLARE dup_ids INT DEFAULT 0;
    DECLARE is_autoinc INT DEFAULT 0;

    SELECT COUNT(*) INTO has_pk
    FROM information_schema.TABLE_CONSTRAINTS
    WHERE TABLE_SCHEMA = DATABASE() AND LOWER(TABLE_NAME) = LOWER(tbl_name) AND CONSTRAINT_TYPE = 'PRIMARY KEY';

    IF has_pk = 0 THEN
        SET @dup_sql = CONCAT('SELECT COUNT(*) INTO @wt_dup_cnt FROM (SELECT 1 FROM `', tbl_name, '` GROUP BY id HAVING COUNT(*) > 1) AS d');
        PREPARE stmt_dup FROM @dup_sql;
        EXECUTE stmt_dup;
        DEALLOCATE PREPARE stmt_dup;
        SET dup_ids = IFNULL(@wt_dup_cnt, 0);

        IF dup_ids = 0 THEN
            SET @pk_sql = CONCAT('ALTER TABLE `', tbl_name, '` ADD PRIMARY KEY (id)');
            PREPARE stmt_pk FROM @pk_sql;
            EXECUTE stmt_pk;
            DEALLOCATE PREPARE stmt_pk;
            SET has_pk = 1;
        ELSE
            SELECT CONCAT('CANH BAO: Bang ', tbl_name, ' co id trung lap. Khong tu them PRIMARY KEY.') AS warning_message;
        END IF;
    END IF;

    IF has_pk > 0 THEN
        SELECT COUNT(*) INTO is_autoinc
        FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE() AND LOWER(TABLE_NAME) = LOWER(tbl_name) AND LOWER(COLUMN_NAME) = 'id'
          AND LOWER(EXTRA) LIKE '%auto_increment%';

        IF is_autoinc = 0 THEN
            SET @ai_sql = CONCAT('ALTER TABLE `', tbl_name, '` MODIFY COLUMN id INT NOT NULL AUTO_INCREMENT');
            PREPARE stmt_ai FROM @ai_sql;
            EXECUTE stmt_ai;
            DEALLOCATE PREPARE stmt_ai;
        END IF;
    END IF;
END$$

CREATE PROCEDURE wavetalk_migrate_v1()
BEGIN
    DECLARE dup_friends INT DEFAULT 0;
    DECLARE has_uq_friends INT DEFAULT 0;

    -- Đảm bảo khóa chính và AUTO_INCREMENT cho cả 6 bảng
    CALL wavetalk_ensure_pk_autoinc('users');
    CALL wavetalk_ensure_pk_autoinc('friends');
    CALL wavetalk_ensure_pk_autoinc('messages');
    CALL wavetalk_ensure_pk_autoinc('posts');
    CALL wavetalk_ensure_pk_autoinc('comments');
    CALL wavetalk_ensure_pk_autoinc('notifications');

    -- Bảng users: hồ sơ và tùy chọn hiển thị
    CALL wavetalk_ensure_column('users', 'avatar_url', "VARCHAR(512) NOT NULL DEFAULT ''");
    CALL wavetalk_ensure_column('users', 'display_name', "VARCHAR(100) NOT NULL DEFAULT ''");
    CALL wavetalk_ensure_column('users', 'bio', "VARCHAR(300) NOT NULL DEFAULT ''");
    CALL wavetalk_ensure_column('users', 'phone', "VARCHAR(30) NOT NULL DEFAULT ''");
    CALL wavetalk_ensure_column('users', 'location', "VARCHAR(120) NOT NULL DEFAULT ''");
    CALL wavetalk_ensure_column('users', 'show_email', 'TINYINT(1) NOT NULL DEFAULT 1');
    CALL wavetalk_ensure_column('users', 'show_bio', 'TINYINT(1) NOT NULL DEFAULT 1');
    CALL wavetalk_ensure_column('users', 'show_phone', 'TINYINT(1) NOT NULL DEFAULT 1');
    CALL wavetalk_ensure_column('users', 'show_location', 'TINYINT(1) NOT NULL DEFAULT 1');
    CALL wavetalk_ensure_column('users', 'created_at', 'DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP');

    -- Bảng messages
    CALL wavetalk_ensure_column('messages', 'file_name', 'VARCHAR(255) DEFAULT NULL');
    CALL wavetalk_ensure_column('messages', 'timestamp', 'DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP');

    IF EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE() AND LOWER(TABLE_NAME) = 'messages' AND LOWER(COLUMN_NAME) = 'content'
          AND LOWER(DATA_TYPE) <> 'longblob'
    ) THEN
        ALTER TABLE messages MODIFY COLUMN content LONGBLOB NOT NULL;
    END IF;

    -- Bảng friends
    CALL wavetalk_ensure_column('friends', 'created_at', 'DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP');

    SELECT COUNT(*) INTO has_uq_friends
    FROM (
        SELECT INDEX_NAME FROM information_schema.STATISTICS
        WHERE TABLE_SCHEMA = DATABASE() AND LOWER(TABLE_NAME) = 'friends' AND NON_UNIQUE = 0
        GROUP BY INDEX_NAME
        HAVING LOWER(GROUP_CONCAT(COLUMN_NAME ORDER BY SEQ_IN_INDEX)) = 'user_id,friend_id'
    ) AS uq_check;

    IF has_uq_friends = 0 THEN
        SELECT COUNT(*) INTO dup_friends
        FROM (
            SELECT 1 FROM friends GROUP BY user_id, friend_id HAVING COUNT(*) > 1
        ) AS dup_check;

        IF dup_friends = 0 THEN
            ALTER TABLE friends ADD UNIQUE KEY uq_friends_pair (user_id, friend_id);
        ELSE
            SELECT 'CANH BAO: Bang friends dang co cap (user_id, friend_id) trung lap. Khong tu xoa du lieu; vui long kiem tra thu cong truoc khi them UNIQUE KEY.' AS warning_message;
        END IF;
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM information_schema.STATISTICS
        WHERE TABLE_SCHEMA = DATABASE() AND LOWER(TABLE_NAME) = 'friends' AND INDEX_NAME = 'idx_friends_friend_status'
    ) THEN
        CREATE INDEX idx_friends_friend_status ON friends (friend_id, status);
    END IF;

    -- Bảng posts
    CALL wavetalk_ensure_column('posts', 'image_url', 'VARCHAR(512) DEFAULT NULL');
    CALL wavetalk_ensure_column('posts', 'created_at', 'DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP');

    IF NOT EXISTS (
        SELECT 1 FROM information_schema.STATISTICS
        WHERE TABLE_SCHEMA = DATABASE() AND LOWER(TABLE_NAME) = 'posts' AND INDEX_NAME = 'idx_posts_user_created'
    ) THEN
        CREATE INDEX idx_posts_user_created ON posts (user_id, created_at, id);
    END IF;

    -- Bảng comments: hỗ trợ ẩn bình luận
    CALL wavetalk_ensure_column('comments', 'is_hidden', 'TINYINT(1) NOT NULL DEFAULT 0');

    IF NOT EXISTS (
        SELECT 1 FROM information_schema.STATISTICS
        WHERE TABLE_SCHEMA = DATABASE() AND LOWER(TABLE_NAME) = 'comments' AND INDEX_NAME = 'idx_comments_post'
    ) THEN
        CREATE INDEX idx_comments_post ON comments (post_id, created_at, id);
    END IF;

    -- Bảng messages index
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.STATISTICS
        WHERE TABLE_SCHEMA = DATABASE() AND LOWER(TABLE_NAME) = 'messages' AND INDEX_NAME = 'idx_messages_pair_time'
    ) THEN
        CREATE INDEX idx_messages_pair_time ON messages (sender_id, receiver_id, timestamp, id);
    END IF;

    -- Bảng notifications index
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.STATISTICS
        WHERE TABLE_SCHEMA = DATABASE() AND LOWER(TABLE_NAME) = 'notifications' AND INDEX_NAME = 'idx_notifications_user_read_time'
    ) THEN
        CREATE INDEX idx_notifications_user_read_time ON notifications (user_id, is_read, created_at, id);
    END IF;
END$$
DELIMITER ;

CALL wavetalk_migrate_v1();
DROP PROCEDURE IF EXISTS wavetalk_migrate_v1;
DROP PROCEDURE IF EXISTS wavetalk_ensure_pk_autoinc;
DROP PROCEDURE IF EXISTS wavetalk_ensure_column;
