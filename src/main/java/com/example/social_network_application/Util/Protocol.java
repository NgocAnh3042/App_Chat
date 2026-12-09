package com.example.social_network_application.Util;

/**
 * Các hằng số tên lệnh và sự kiện giao thức TCP giữa Client và Server.
 */
public final class Protocol {
    private Protocol() {}

    // Kết nối & lỗi
    public static final String DISCONNECT = "DISCONNECT";
    public static final String ERROR = "ERROR";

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
