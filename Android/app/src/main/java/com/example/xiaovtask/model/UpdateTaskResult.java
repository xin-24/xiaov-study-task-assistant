package com.example.xiaovtask.model;

/** 任务字段已落库后，表达关联提醒是否同步成功。 */
public class UpdateTaskResult {
    public static final String MESSAGE_SUCCESS = "TASK_UPDATE_SUCCESS";
    public static final String MESSAGE_REMINDER_UNAVAILABLE = "TASK_UPDATE_REMINDER_UNAVAILABLE";
    public static final String MESSAGE_REMINDER_PARTIAL = "TASK_UPDATE_REMINDER_PARTIAL";
    public static final String MESSAGE_CANCEL_WARNING = "TASK_UPDATE_CANCEL_WARNING";
    public static final String ERROR_INVALID = "TASK_UPDATE_INVALID";
    public static final String ERROR_TASK_NOT_FOUND = "TASK_UPDATE_NOT_FOUND";
    public static final String ERROR_STATE_CHANGED = "TASK_STATE_CHANGED";
    public static final String ERROR_FAILED = "TASK_UPDATE_FAILED";

    private final long cardId;
    private final boolean reminderUpdated;
    private final boolean needPermission;
    private final String permissionToRequest;
    private final String message;

    public UpdateTaskResult(
            long cardId,
            boolean reminderUpdated,
            boolean needPermission,
            String permissionToRequest,
            String message
    ) {
        this.cardId = cardId;
        this.reminderUpdated = reminderUpdated;
        this.needPermission = needPermission;
        this.permissionToRequest = permissionToRequest;
        this.message = message;
    }

    public long getCardId() { return cardId; }

    public boolean isReminderUpdated() { return reminderUpdated; }

    public boolean isNeedPermission() { return needPermission; }

    public String getPermissionToRequest() { return permissionToRequest; }

    public String getMessage() { return message; }
}
