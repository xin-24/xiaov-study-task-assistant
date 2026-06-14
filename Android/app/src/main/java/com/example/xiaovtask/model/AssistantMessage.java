package com.example.xiaovtask.model;

public class AssistantMessage {
    private long id;
    private String role;
    private String content;
    private long createdAt;

    public AssistantMessage(long id, String role, String content, long createdAt) {
        this.id = id;
        this.role = role;
        this.content = content;
        this.createdAt = createdAt;
    }

    public long getId() {
        return id;
    }

    public String getRole() {
        return role;
    }

    public String getContent() {
        return content;
    }

    public long getCreatedAt() {
        return createdAt;
    }
}
