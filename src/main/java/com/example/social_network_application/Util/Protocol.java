package com.example.social_network_application.Util;

/**
 * Các hằng số tên lệnh và sự kiện giao thức TCP giữa Client và Server.
 */
public final class Protocol {
    private Protocol() {}

    // Kết nối & lỗi
    public static final String DISCONNECT = "DISCONNECT";
    public static final String ERROR = "ERROR";

    // Xác thực (Authentication)
    public static final String AUTH_PREFIX = "__AUTH__";
    public static final String AUTH_LOGIN = "AUTH_LOGIN";
    public static final String AUTH_CHECK_EXISTS = "AUTH_CHECK_EXISTS";
    public static final String AUTH_REGISTER = "AUTH_REGISTER";
    public static final String AUTH_REGISTER_WITH_AVATAR = "AUTH_REGISTER_WITH_AVATAR";
    public static final String AUTH_SEND_OTP = "AUTH_SEND_OTP";
    public static final String AUTH_VERIFY_OTP = "AUTH_VERIFY_OTP";
    public static final String AUTH_RESET_PASSWORD = "AUTH_RESET_PASSWORD";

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

    // Media (lưu trữ và tải ảnh qua Server)
    public static final String MEDIA_PREFIX = "__MEDIA__";
    public static final String MEDIA_UPLOAD = "MEDIA_UPLOAD";
    public static final String MEDIA_DOWNLOAD = "MEDIA_DOWNLOAD";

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
    public static final String TEXT = "TEXT";
    public static final String FILE = "FILE";
    public static final String IMAGE = "IMAGE";
    public static final String VOICE = "VOICE";
    public static final String GET_MESSAGES = "GET_MESSAGES";
    public static final String MESSAGES = "MESSAGES";

    // Chat tổng (broadcast)
    public static final String TONG = "TONG";
    public static final String TONG_FILE = "TONG_FILE";
    public static final String TONG_IMAGE = "TONG_IMAGE";
    public static final String TONG_VOICE = "TONG_VOICE";
    public static final String TONG_EMOJI = "TONG_EMOJI";

    // Danh sách client & bạn bè
    public static final String GET_CLIENTS = "GET_CLIENTS";
    public static final String CLIENT_LIST = "CLIENT_LIST";
    public static final String GET_FRIENDS = "GET_FRIENDS";
    public static final String FRIEND_LIST = "FRIEND_LIST";
    public static final String FRIEND_STATUS = "FRIEND_STATUS";
    public static final String GET_FRIEND_REQUESTS = "GET_FRIEND_REQUESTS";
    public static final String FRIEND_REQUESTS = "FRIEND_REQUESTS";
    public static final String NEW_FRIEND_REQUEST = "NEW_FRIEND_REQUEST";
    public static final String SEARCH_USERS = "SEARCH_USERS";
    public static final String SEARCH_RESULTS = "SEARCH_RESULTS";
    public static final String GET_SUGGESTED_FRIENDS = "GET_SUGGESTED_FRIENDS";
    public static final String SUGGESTED_FRIENDS = "SUGGESTED_FRIENDS";
    public static final String ADD_FRIEND = "ADD_FRIEND";
    public static final String ACCEPT_FRIEND = "ACCEPT_FRIEND";
    public static final String REJECT_FRIEND = "REJECT_FRIEND";
    public static final String REMOVE_FRIEND = "REMOVE_FRIEND";
    public static final String FRIEND_ACCEPTED = "FRIEND_ACCEPTED";
    public static final String FRIEND_REMOVED = "FRIEND_REMOVED";

    // Bài viết & bình luận
    public static final String GET_POST = "GET_POST";
    public static final String POST = "POST";
    public static final String POST_TCN = "POST_TCN";
    public static final String PHAT_POST = "PHAT_POST";
    public static final String ADD_COMMENT = "ADD_COMMENT";
    public static final String NEW_COMMENT = "NEW_COMMENT";
    public static final String EDIT_POST = "EDIT_POST";
    public static final String POST_EDITED = "POST_EDITED";
    public static final String DELETE_POST = "DELETE_POST";
    public static final String POST_DELETED = "POST_DELETED";
}
