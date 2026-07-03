package com.example.xiaovtask.model;

/** Database success remains success even when some external alarms cannot be updated. */
public class StudyPlanApplyResult {
    public static final String ERROR_INVALID = "STUDY_PLAN_INVALID";
    public static final String ERROR_CONFLICT = "STUDY_PLAN_CONFLICT";
    public static final String ERROR_TASK_UNAVAILABLE = "STUDY_PLAN_TASK_UNAVAILABLE";
    public static final String ERROR_STATE_CHANGED = "STUDY_PLAN_STATE_CHANGED";
    public static final String ERROR_APPLY_FAILED = "STUDY_PLAN_APPLY_FAILED";
    public static final String MESSAGE_SUCCESS = "STUDY_PLAN_SAVED";
    public static final String MESSAGE_REMINDER_UNAVAILABLE = "STUDY_PLAN_REMINDER_UNAVAILABLE";
    public static final String MESSAGE_REMINDER_PARTIAL = "STUDY_PLAN_REMINDER_PARTIAL";
    public static final String MESSAGE_CANCEL_WARNING = "STUDY_PLAN_CANCEL_WARNING";

    private final int updatedTaskCount;
    private final int scheduledReminderCount;
    private final boolean previousRemindersCancelled;
    private final boolean needPermission;
    private final String permissionToRequest;
    private final String message;

    public StudyPlanApplyResult(
            int updatedTaskCount,
            int scheduledReminderCount,
            boolean previousRemindersCancelled,
            boolean needPermission,
            String permissionToRequest,
            String message
    ) {
        this.updatedTaskCount = updatedTaskCount;
        this.scheduledReminderCount = scheduledReminderCount;
        this.previousRemindersCancelled = previousRemindersCancelled;
        this.needPermission = needPermission;
        this.permissionToRequest = permissionToRequest;
        this.message = message;
    }

    public int getUpdatedTaskCount() { return updatedTaskCount; }

    public int getScheduledReminderCount() { return scheduledReminderCount; }

    public boolean isPreviousRemindersCancelled() { return previousRemindersCancelled; }

    public boolean isNeedPermission() { return needPermission; }

    public String getPermissionToRequest() { return permissionToRequest; }

    public String getMessage() { return message; }
}
