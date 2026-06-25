package com.example.xiaovtask.model;

import com.example.xiaovtask.constant.ChatMessageStatus;

public class ChatMessage {
    private long id;
    private String role;
    private String content;
    private String status;
    private String requestId;
    private String errorMessage;
    private long createdAt;
    private long updatedAt;

    public ChatMessage(long id, String role, String content, long createdAt, long updatedAt) {
        this(id, role, content, ChatMessageStatus.SUCCESS, null, null, createdAt, updatedAt);
    }

    public ChatMessage(
            long id,
            String role,
            String content,
            String status,
            String requestId,
            String errorMessage,
            long createdAt,
            long updatedAt
    ) {
        this.id = id;
        this.role = role;
        this.content = content;
        this.status = status;
        this.requestId = requestId;
        this.errorMessage = errorMessage;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public long getId() {
        return id;
    }

    public void setId(long id) {
        this.id = id;
    }

    public String getRole() {
        return role;
    }

    public void setRole(String role) {
        this.role = role;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getRequestId() {
        return requestId;
    }

    public void setRequestId(String requestId) {
        this.requestId = requestId;
    }

    public String getErrorMessage() {
        return errorMessage;
    }

    public void setErrorMessage(String errorMessage) {
        this.errorMessage = errorMessage;
    }

    public long getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(long createdAt) {
        this.createdAt = createdAt;
    }

    public long getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(long updatedAt) {
        this.updatedAt = updatedAt;
    }
}
