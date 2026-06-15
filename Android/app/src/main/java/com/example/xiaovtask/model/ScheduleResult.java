package com.example.xiaovtask.model;

public class ScheduleResult {
    private final boolean success;
    private final String externalEventId;
    private final String externalSource;
    private final String message;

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
