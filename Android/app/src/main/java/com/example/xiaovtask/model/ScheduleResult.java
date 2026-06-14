package com.example.xiaovtask.model;

public class ScheduleResult {
    private boolean success;
    private String externalEventId;
    private String externalSource;
    private String message;

    public ScheduleResult(boolean success, String externalEventId, String externalSource, String message) {
        this.success = success;
        this.externalEventId = externalEventId;
        this.externalSource = externalSource;
        this.message = message;
    }

    public boolean isSuccess() {
        return success;
    }

    public String getExternalEventId() {
        return externalEventId;
    }

    public String getExternalSource() {
        return externalSource;
    }

    public String getMessage() {
        return message;
    }
}
