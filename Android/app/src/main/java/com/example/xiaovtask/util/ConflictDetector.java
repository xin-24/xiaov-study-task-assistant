package com.example.xiaovtask.util;

import com.example.xiaovtask.constant.TaskStatus;
import com.example.xiaovtask.model.LearningActionCard;
import com.example.xiaovtask.model.TimeConflict;
import com.example.xiaovtask.model.TimeSlot;

import java.util.ArrayList;
import java.util.List;

/** 纯计算：仅比较已保存计划时段与候选时段的真实重叠。 */
public class ConflictDetector {
    public List<TimeConflict> detectConflicts(
            TimeSlot candidateSlot,
            List<LearningActionCard> existingTasks
    ) {
        List<TimeConflict> conflicts = new ArrayList<>();
        for (LearningActionCard task : existingTasks) {
            if (!isActiveTask(task) || task.getPlannedStartTime() == null || task.getPlannedEndTime() == null) {
                continue;
            }
            long overlapStart = Math.max(candidateSlot.getStartMillis(), task.getPlannedStartTime());
            long overlapEnd = Math.min(candidateSlot.getEndMillis(), task.getPlannedEndTime());
            if (overlapStart < overlapEnd) {
                conflicts.add(new TimeConflict(task, new TimeSlot(overlapStart, overlapEnd)));
            }
        }
        return conflicts;
    }

    private boolean isActiveTask(LearningActionCard task) {
        return TaskStatus.TODO.equals(task.getStatus()) || TaskStatus.DOING.equals(task.getStatus());
    }
}
