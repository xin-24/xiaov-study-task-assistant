package com.example.xiaovtask.constant;

public final class AppConstants {
    public static final String TAG = "XiaoVTask";
    public static final String SOURCE_CHAT_FC = "CHAT_FC";
    public static final String ERROR_CHAT_CREATE_INVALID = "CHAT_CREATE_INVALID";
    public static final String ERROR_CHAT_CREATE_FAILED = "CHAT_CREATE_FAILED";
    public static final String ERROR_TASK_CREATE_INVALID = "TASK_CREATE_INVALID";
    public static final String ERROR_FOCUS_START_FAILED = "FOCUS_START_FAILED";
    public static final String ERROR_FOCUS_INVALID_DURATION = "FOCUS_INVALID_DURATION";
    public static final String ERROR_AI_ANALYSIS_TIMEOUT = "AI_ANALYSIS_TIMEOUT";
    public static final String ERROR_AI_RATE_LIMITED = "AI_RATE_LIMITED";
    public static final String ERROR_AI_BUSY = "AI_BUSY";
    public static final String ERROR_AI_NETWORK_UNAVAILABLE = "AI_NETWORK_UNAVAILABLE";
    public static final String ERROR_AI_OPERATION_CONFLICT = "AI_OPERATION_CONFLICT";
    public static final String ERROR_AI_REQUEST_FAILED = "AI_REQUEST_FAILED";
    public static final String EXTRA_REMINDER_ID = "extra_reminder_id";
    public static final String ACTION_REMINDER_ALARM = "com.example.xiaovtask.ACTION_REMINDER_ALARM";
    public static final String ACTION_APP_NOTIFICATION_SETTINGS = "android.settings.APP_NOTIFICATION_SETTINGS";
    public static final String ACTION_REQUEST_SCHEDULE_EXACT_ALARM =
            "android.settings.REQUEST_SCHEDULE_EXACT_ALARM";
    public static final String EXTRA_APP_PACKAGE = "android.provider.extra.APP_PACKAGE";
    public static final String ACTION_EXACT_ALARM_PERMISSION_CHANGED =
            "android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED";
    public static final String API_PREFIX = "/api/v1";
    public static final String ASK_V_CHAT_PATH = "/ai/chat";
    public static final String ASK_V_CHAT_STREAM_PATH = "/ai/chat/stream";
    public static final String NOTICE_RECOGNIZE_PATH = "/ai/notice/recognize";
    public static final String NOTICE_RECOGNIZE_IMAGE_PATH = "/ai/notice/recognize-image";
    public static final String TASK_ACTION_PARSE_PATH = "/ai/task/parse-action";
    public static final String TASK_ACTION_PARSE_STREAM_PATH = "/ai/task/parse-action/stream";
    public static final String NOTICE_RECOGNIZE_AUDIO_PATH = "/ai/notice/recognize-audio";
    public static final String ASR_TRANSCRIBE_PATH = "/ai/audio/transcribe";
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
    public static final String STATE_SELECTED_NAV_ITEM = "state_selected_nav_item";
    public static final int REQUEST_EXPORT_LEARNING_DATA = 2101;

    private AppConstants() {
    }
}
