package com.example.xiaovtask.model;

/** 计划数据已落库后，同时表达新旧系统提醒的处理结果。 */
public class PlanTaskResult {
    public static final String MESSAGE_SUCCESS = "PLAN_APPLIED";
    public static final String MESSAGE_REMINDER_UNAVAILABLE = "PLAN_REMINDER_UNAVAILABLE";
    public static final String MESSAGE_REMINDER_FAILED = "PLAN_REMINDER_FAILED";
    public static final String MESSAGE_OLD_REMINDER_CANCEL_FAILED = "PLAN_OLD_REMINDER_CANCEL_FAILED";

    public static final String ERROR_TASK_NOT_FOUND = "PLAN_TASK_NOT_FOUND";
    public static final String ERROR_TASK_INACTIVE = "PLAN_TASK_INACTIVE";
    public static final String ERROR_TIME_INVALID = "PLAN_TIME_INVALID";
    public static final String ERROR_TIME_CONFLICT = "PLAN_TIME_CONFLICT";
    public static final String ERROR_STATE_CHANGED = "PLAN_STATE_CHANGED";
    public static final String ERROR_APPLY_FAILED = "PLAN_APPLY_FAILED";

    private final long cardId;
    private final boolean reminderScheduled;
    private final boolean previousReminderCancelled;
    private final boolean needPermission;
    private final String permissionToRequest;
    private final String message;

    public PlanTaskResult(
            long cardId,
            boolean reminderScheduled,
            boolean previousReminderCancelled,
            boolean needPermission,
            String permissionToRequest,
            String message
    ) {
        this.cardId = cardId;
        this.reminderScheduled = reminderScheduled;
        this.previousReminderCancelled = previousReminderCancelled;
        this.needPermission = needPermission;
        this.permissionToRequest = permissionToRequest;
        this.message = message;
    }

    public long getCardId() { return cardId; }

    public boolean isReminderScheduled() { return reminderScheduled; }

    public boolean isPreviousReminderCancelled() { return previousReminderCancelled; }

    public boolean isNeedPermission() { return needPermission; }

    public String getPermissionToRequest() { return permissionToRequest; }

    public String getMessage() { return message; }
}
