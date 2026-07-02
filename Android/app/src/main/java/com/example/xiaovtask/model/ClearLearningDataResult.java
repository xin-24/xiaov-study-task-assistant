package com.example.xiaovtask.model;

/** Database clearing is successful even when external reminder cancellation partially fails. */
public class ClearLearningDataResult {
    private final boolean remindersCancelled;
    private final String message;

    public ClearLearningDataResult(boolean remindersCancelled, String message) {
        this.remindersCancelled = remindersCancelled;
        this.message = message;
    }

    public boolean isRemindersCancelled() { return remindersCancelled; }
    public String getMessage() { return message; }
}
