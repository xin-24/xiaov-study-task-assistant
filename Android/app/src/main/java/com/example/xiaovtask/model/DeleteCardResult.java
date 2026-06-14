package com.example.xiaovtask.model;

public class DeleteCardResult {
    private long cardId;
    private boolean reminderCancelled;
    private String message;

    public DeleteCardResult(long cardId, boolean reminderCancelled, String message) {
        this.cardId = cardId;
        this.reminderCancelled = reminderCancelled;
        this.message = message;
    }

    public long getCardId() {
        return cardId;
    }

    public boolean isReminderCancelled() {
        return reminderCancelled;
    }

    public String getMessage() {
        return message;
    }
}
