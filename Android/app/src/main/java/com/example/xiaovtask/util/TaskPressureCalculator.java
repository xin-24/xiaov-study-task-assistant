package com.example.xiaovtask.util;

import com.example.xiaovtask.constant.TaskPressureLevel;
import com.example.xiaovtask.constant.TaskStatus;
import com.example.xiaovtask.model.LearningActionCard;

import java.util.List;

/** 纯计算：根据活跃任务数量和临期任务密度评估任务负荷。 */
public class TaskPressureCalculator {
    private static final long HOURS_48 = 48L * 60L * 60L * 1000L;

    public String calculate(List<LearningActionCard> tasks, long now) {
        int activeCount = 0;
        int dueIn48Hours = 0;
        for (LearningActionCard task : tasks) {
            if (!isActive(task)) {
                continue;
            }
            activeCount++;
            if (task.getDeadline() > now && task.getDeadline() <= now + HOURS_48) {
                dueIn48Hours++;
            }
        }
        if (activeCount >= 6 && dueIn48Hours >= 3) {
            return TaskPressureLevel.OVERLOADED;
        }
        if (activeCount >= 4 || dueIn48Hours >= 2) {
            return TaskPressureLevel.PRESSURED;
        }
        return activeCount == 0 ? TaskPressureLevel.RELAXED : TaskPressureLevel.NORMAL;
    }

    public boolean isActive(LearningActionCard task) {
        return TaskStatus.TODO.equals(task.getStatus()) || TaskStatus.DOING.equals(task.getStatus());
    }
}
