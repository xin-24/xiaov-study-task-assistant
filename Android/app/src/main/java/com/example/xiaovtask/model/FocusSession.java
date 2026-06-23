package com.example.xiaovtask.model;

/** 持久化的专注会话；时间戳而非 Handler 是真实耗时依据。 */
public class FocusSession {
    private final long id;
    private final long cardId;
    private final long startTime;
    private final Long endTime;
    private final int plannedMinutes;
    private final int actualMinutes;
    private final String status;
    private final Long pauseStartedAt;
    private final long pausedDurationMillis;

    public FocusSession(
            long id,
            long cardId,
            long startTime,
            Long endTime,
            int plannedMinutes,
            int actualMinutes,
            String status,
            Long pauseStartedAt,
            long pausedDurationMillis
    ) {
        this.id = id;
        this.cardId = cardId;
        this.startTime = startTime;
        this.endTime = endTime;
        this.plannedMinutes = plannedMinutes;
        this.actualMinutes = actualMinutes;
        this.status = status;
        this.pauseStartedAt = pauseStartedAt;
        this.pausedDurationMillis = pausedDurationMillis;
    }

    public long getId() { return id; }
    public long getCardId() { return cardId; }
    public long getStartTime() { return startTime; }
    public Long getEndTime() { return endTime; }
    public int getPlannedMinutes() { return plannedMinutes; }
    public int getActualMinutes() { return actualMinutes; }
    public String getStatus() { return status; }
    public Long getPauseStartedAt() { return pauseStartedAt; }
    public long getPausedDurationMillis() { return pausedDurationMillis; }
}
