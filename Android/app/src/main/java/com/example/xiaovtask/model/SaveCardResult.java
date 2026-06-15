package com.example.xiaovtask.model;

public class SaveCardResult {
    private final long cardId;
    private final boolean reminderScheduled;
    private final boolean needPermission;
    private final String permissionToRequest;
    private final String message;

    public SaveCardResult(
            long cardId,
            boolean reminderScheduled,
            boolean needPermission,
            String permissionToRequest,
            String message
    ) {
        this.cardId = cardId;
        this.reminderScheduled = reminderScheduled;
        this.needPermission = needPermission;
        this.permissionToRequest = permissionToRequest;
        this.message = message;
    }

    public long getCardId() {
        return cardId;
    }

    public boolean isReminderScheduled() {
        return reminderScheduled;
    }

    public boolean isNeedPermission() {
        return needPermission;
    }

    public String getPermissionToRequest() {
        return permissionToRequest;
    }

    public String getMessage() {
        return message;
    }
}
