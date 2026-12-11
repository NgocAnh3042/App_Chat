package com.example.social_network_application.Util;

/**
 * Các hằng số lệnh, loại tin nhắn và mã kết quả dùng chung giữa Client và Server qua RMI.
 */
public final class Protocol {
    private Protocol() {}

    // Mã kết quả xác thực
    public static final String AUTH_OK = "OK";
    public static final String AUTH_INVALID_CREDENTIALS = "INVALID_CREDENTIALS";
    public static final String AUTH_USER_EXISTS = "USER_EXISTS";
    public static final String AUTH_USER_NOT_FOUND = "USER_NOT_FOUND";
    public static final String AUTH_INVALID_INPUT = "INVALID_INPUT";
    public static final String AUTH_INVALID_OTP = "INVALID_OTP";
    public static final String AUTH_OTP_EXPIRED = "OTP_EXPIRED";
    public static final String AUTH_RATE_LIMITED = "RATE_LIMITED";
    public static final String AUTH_MAIL_ERROR = "MAIL_ERROR";
    public static final String AUTH_SERVER_ERROR = "SERVER_ERROR";

    // Mã kết quả media
    public static final String MEDIA_OK = "OK";
    public static final String MEDIA_TOO_LARGE = "TOO_LARGE";
    public static final String MEDIA_INVALID_TYPE = "INVALID_TYPE";
    public static final String MEDIA_INVALID_NAME = "INVALID_NAME";
    public static final String MEDIA_NOT_FOUND = "NOT_FOUND";
    public static final String MEDIA_UNAUTHORIZED = "UNAUTHORIZED";
    public static final String MEDIA_RATE_LIMITED = "RATE_LIMITED";
    public static final String MEDIA_ERROR = "MEDIA_ERROR";

    // Tin nhắn riêng tư & lịch sử
    public static final String MESSAGE = "MESSAGE";
    public static final String FILE = "FILE";
    public static final String IMAGE = "IMAGE";
    public static final String VOICE = "VOICE";
    public static final String GET_MESSAGES = "GET_MESSAGES";

    // Chat tổng (broadcast)
    public static final String TONG = "TONG";
    public static final String TONG_FILE = "TONG_FILE";
    public static final String TONG_IMAGE = "TONG_IMAGE";
    public static final String TONG_VOICE = "TONG_VOICE";
    public static final String TONG_EMOJI = "TONG_EMOJI";

    // Danh sách client & bạn bè
    public static final String GET_CLIENTS = "GET_CLIENTS";
    public static final String GET_FRIENDS = "GET_FRIENDS";
    public static final String GET_FRIEND_REQUESTS = "GET_FRIEND_REQUESTS";
    public static final String GET_SENT_FRIEND_REQUESTS = "GET_SENT_FRIEND_REQUESTS";
    public static final String SEARCH_USERS = "SEARCH_USERS";
    public static final String GET_SUGGESTED_FRIENDS = "GET_SUGGESTED_FRIENDS";
    public static final String ADD_FRIEND = "ADD_FRIEND";
    public static final String ACCEPT_FRIEND = "ACCEPT_FRIEND";
    public static final String REJECT_FRIEND = "REJECT_FRIEND";
    public static final String CANCEL_FRIEND_REQUEST = "CANCEL_FRIEND_REQUEST";
    public static final String REMOVE_FRIEND = "REMOVE_FRIEND";

    // Bài viết & bình luận
    public static final String GET_POST = "GET_POST";
    public static final String POST_TCN = "POST_TCN";
    public static final String ADD_COMMENT = "ADD_COMMENT";
    public static final String EDIT_COMMENT = "EDIT_COMMENT";
    public static final String DELETE_COMMENT = "DELETE_COMMENT";
    public static final String HIDE_COMMENT = "HIDE_COMMENT";
    public static final String EDIT_POST = "EDIT_POST";
    public static final String DELETE_POST = "DELETE_POST";

    // Thông báo & hồ sơ cá nhân
    public static final String GET_NOTIFICATIONS = "GET_NOTIFICATIONS";
    public static final String MARK_NOTIFICATION_READ = "MARK_NOTIFICATION_READ";
    public static final String MARK_ALL_NOTIFICATIONS_READ = "MARK_ALL_NOTIFICATIONS_READ";
    public static final String GET_PROFILE = "GET_PROFILE";
    public static final String UPDATE_PROFILE = "UPDATE_PROFILE";

    // Loại thông báo
    public static final String NOTIF_POST_COMMENT = "POST_COMMENT";
    public static final String NOTIF_FRIEND_REQUEST = "FRIEND_REQUEST";
    public static final String NOTIF_FRIEND_ACCEPTED = "FRIEND_ACCEPTED";
    public static final String NOTIF_COMMENT_HIDDEN = "COMMENT_HIDDEN";
    public static final String NOTIF_COMMENT_DELETED = "COMMENT_DELETED";
}
