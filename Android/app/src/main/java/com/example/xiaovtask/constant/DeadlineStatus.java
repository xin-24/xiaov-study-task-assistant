package com.example.xiaovtask.constant;

/** 通知截止时间的证据状态；MISSING 时必须由用户补充后才能保存。 */
public final class DeadlineStatus {
    public static final String EXPLICIT = "explicit";
    public static final String TIME_DEFAULTED = "time_defaulted";
    public static final String MISSING = "missing";
    public static final String USER_CONFIRMED = "user_confirmed";

    private DeadlineStatus() {
    }
}
