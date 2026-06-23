package com.example.xiaovtask.model;

/** 任务规划使用的真实执行时间段。 */
public class TimeSlot {
    private final long startMillis;
    private final long endMillis;

    public TimeSlot(long startMillis, long endMillis) {
        this.startMillis = startMillis;
        this.endMillis = endMillis;
    }

    public long getStartMillis() {
        return startMillis;
    }

    public long getEndMillis() {
        return endMillis;
    }
}
