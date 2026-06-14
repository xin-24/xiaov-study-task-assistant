package com.example.xiaovtask.model;

public class NoticeSource {
    private String id;
    private String sourceType;
    private String sourceText;
    private String sourceFileId;
    private long createdAt;

    public NoticeSource(String id, String sourceType, String sourceText, String sourceFileId, long createdAt) {
        this.id = id;
        this.sourceType = sourceType;
        this.sourceText = sourceText;
        this.sourceFileId = sourceFileId;
        this.createdAt = createdAt;
    }

    public String getId() {
        return id;
    }

    public String getSourceType() {
        return sourceType;
    }

    public String getSourceText() {
        return sourceText;
    }

    public String getSourceFileId() {
        return sourceFileId;
    }

    public long getCreatedAt() {
        return createdAt;
    }
}
