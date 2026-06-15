package com.example.xiaovtask.model;

public class NoticeSource {
    private final String rawText;
    private final long createdAt;

    public NoticeSource(String rawText, long createdAt) {
        this.rawText = rawText;
        this.createdAt = createdAt;
    }

    public String getRawText() {
        return rawText;
    }

    public long getCreatedAt() {
        return createdAt;
    }
}
