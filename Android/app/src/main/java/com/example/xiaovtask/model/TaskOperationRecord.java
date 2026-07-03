package com.example.xiaovtask.model;

/** 已成功提交的FC操作结果，用于跨进程幂等返回。 */
public class TaskOperationRecord {
    private final String operationId;
    private final String actionType;
    private final long targetId;
    private final int resultValue;
    private final String resultMessage;

    public TaskOperationRecord(
            String operationId,
            String actionType,
            long targetId,
            int resultValue,
            String resultMessage
    ) {
        this.operationId = operationId;
        this.actionType = actionType;
        this.targetId = targetId;
        this.resultValue = resultValue;
        this.resultMessage = resultMessage;
    }

    public String getOperationId() { return operationId; }

    public String getActionType() { return actionType; }

    public long getTargetId() { return targetId; }

    public int getResultValue() { return resultValue; }

    public String getResultMessage() { return resultMessage; }
}
