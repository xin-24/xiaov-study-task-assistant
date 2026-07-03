package com.example.xiaovtask.model;

/** 持久化的独立学习时间块；同一个任务可以分配多个块。 */
public class StudyPlanBlock {
    public static final String STATUS_PLANNED = "planned";
    public static final String STATUS_COMPLETED = "completed";
    public static final String STATUS_CANCELED = "canceled";

    private long id;
    private final long cardId;
    private final long plannedStart;
    private final long plannedEnd;
    private final int plannedMinutes;
    private final String status;
    private final int sortOrder;
    private final String operationId;

    public StudyPlanBlock(
            long id,
            long cardId,
            long plannedStart,
            long plannedEnd,
            int plannedMinutes,
            String status,
            int sortOrder,
            String operationId
    ) {
        this.id = id;
        this.cardId = cardId;
        this.plannedStart = plannedStart;
        this.plannedEnd = plannedEnd;
        this.plannedMinutes = plannedMinutes;
        this.status = status;
        this.sortOrder = sortOrder;
        this.operationId = operationId;
    }

    public long getId() { return id; }

    public void setId(long id) { this.id = id; }

    public long getCardId() { return cardId; }

    public long getPlannedStart() { return plannedStart; }

    public long getPlannedEnd() { return plannedEnd; }

    public int getPlannedMinutes() { return plannedMinutes; }

    public String getStatus() { return status; }

    public int getSortOrder() { return sortOrder; }

    public String getOperationId() { return operationId; }
}
