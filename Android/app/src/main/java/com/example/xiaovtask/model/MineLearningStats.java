package com.example.xiaovtask.model;

/** Immutable learning summary rendered by the Mine page. */
public class MineLearningStats {
    private final int totalTasks;
    private final int completedTasks;
    private final int completionRate;
    private final int focusMinutes;
    private final int streakDays;

    public MineLearningStats(
            int totalTasks,
            int completedTasks,
            int completionRate,
            int focusMinutes,
            int streakDays
    ) {
        this.totalTasks = totalTasks;
        this.completedTasks = completedTasks;
        this.completionRate = completionRate;
        this.focusMinutes = focusMinutes;
        this.streakDays = streakDays;
    }

    public int getTotalTasks() { return totalTasks; }
    public int getCompletedTasks() { return completedTasks; }
    public int getCompletionRate() { return completionRate; }
    public int getFocusMinutes() { return focusMinutes; }
    public int getStreakDays() { return streakDays; }
}
