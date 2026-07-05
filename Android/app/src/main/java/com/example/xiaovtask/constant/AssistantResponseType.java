package com.example.xiaovtask.constant;

/** 小V单回合响应类型，避免把非法FC当成普通回答。 */
public final class AssistantResponseType {
    public static final String REPLY = "reply";
    public static final String PROPOSAL = "proposal";
    public static final String CLARIFICATION = "clarification";
    public static final String INVALID_PROPOSAL = "invalid_proposal";
    public static final String PROGRESS = "progress";

    private AssistantResponseType() {
    }
}
