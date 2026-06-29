package com.example.xiaovtask.constant;

public final class AppConstants {
    public static final String TAG = "XiaoVTask";
    public static final String EXTRA_REMINDER_ID = "extra_reminder_id";
    public static final String API_PREFIX = "/api/v1";
    public static final String ASK_V_CHAT_PATH = "/ai/chat";
    public static final String ASK_V_CHAT_STREAM_PATH = "/ai/chat/stream";
    public static final String NOTICE_RECOGNIZE_PATH = "/ai/notice/recognize";
    public static final String NOTICE_RECOGNIZE_IMAGE_PATH = "/ai/notice/recognize-image";
    public static final String TASK_ACTION_PARSE_PATH = "/ai/task/parse-action";
    public static final String NOTICE_RECOGNIZE_AUDIO_PATH = "/ai/notice/recognize-audio";
    public static final String AUTH_REGISTER_PATH = "/auth/register";
    public static final String AUTH_LOGIN_PATH = "/auth/login";
    public static final String AUTH_PREFERENCES = "auth_session";
    public static final String AUTH_ACCESS_TOKEN_KEY = "access_token";
    public static final String AUTH_TOKEN_TYPE_KEY = "token_type";
    public static final String AUTH_EXPIRES_AT_KEY = "expires_at";
    public static final String AUTH_USER_ID_KEY = "auth_user_id";
    public static final String AUTH_USERNAME_KEY = "auth_username";
    public static final String ACTION_AUTH_EXPIRED = "com.example.xiaovtask.ACTION_AUTH_EXPIRED";
    public static final String EXTRA_AUTH_EXPIRED = "extra_auth_expired";

    private AppConstants() {
    }
}
