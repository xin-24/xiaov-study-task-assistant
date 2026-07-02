package com.example.xiaovtask.model;

/** Current reminder prerequisites and the next settings action required from UI. */
public class ReminderSettingsState {
    private final boolean notificationsEnabled;
    private final boolean exactAlarmEnabled;
    private final String permissionToRequest;

    public ReminderSettingsState(
            boolean notificationsEnabled,
            boolean exactAlarmEnabled,
            String permissionToRequest
    ) {
        this.notificationsEnabled = notificationsEnabled;
        this.exactAlarmEnabled = exactAlarmEnabled;
        this.permissionToRequest = permissionToRequest;
    }

    public boolean isNotificationsEnabled() { return notificationsEnabled; }
    public boolean isExactAlarmEnabled() { return exactAlarmEnabled; }
    public String getPermissionToRequest() { return permissionToRequest; }
    public boolean isReady() { return notificationsEnabled && exactAlarmEnabled; }
}
