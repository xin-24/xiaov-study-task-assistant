package com.example.xiaovtask.constant;

/**
 * 仅持久化的聊天消息状态。
 * 用户消息在本地保存后即为 SUCCESS；小V消息会经历 PENDING、SUCCESS 或 FAILED。
 */
public final class ChatMessageStatus {
    public static final String PENDING = "pending";
    public static final String SUCCESS = "success";
    public static final String FAILED = "failed";

    private ChatMessageStatus() {
    }
}
