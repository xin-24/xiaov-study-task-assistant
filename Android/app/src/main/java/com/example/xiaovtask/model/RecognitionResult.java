package com.example.xiaovtask.model;

import java.util.ArrayList;
import java.util.List;

public class RecognitionResult {
    private String rawText;
    private String title;
    private String subject;
    private long deadline;
    private int reminderBeforeMinutes;
    private List<String> suggestedSubtasks = new ArrayList<>();

    public String getRawText() {
        return rawText;
    }

    public void setRawText(String rawText) {
        this.rawText = rawText;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getSubject() {
        return subject;
    }

    public void setSubject(String subject) {
        this.subject = subject;
    }

    public long getDeadline() {
        return deadline;
    }

    public void setDeadline(long deadline) {
        this.deadline = deadline;
    }

    public int getReminderBeforeMinutes() {
        return reminderBeforeMinutes;
    }

    public void setReminderBeforeMinutes(int reminderBeforeMinutes) {
        this.reminderBeforeMinutes = reminderBeforeMinutes;
    }

    public List<String> getSuggestedSubtasks() {
        return suggestedSubtasks;
    }

    public void setSuggestedSubtasks(List<String> suggestedSubtasks) {
        this.suggestedSubtasks = suggestedSubtasks == null ? new ArrayList<>() : suggestedSubtasks;
    }
}
