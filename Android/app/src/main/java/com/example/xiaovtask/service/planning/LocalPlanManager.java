package com.example.xiaovtask.service.planning;

import com.example.xiaovtask.common.AppCallback;
import com.example.xiaovtask.common.AppResult;
import com.example.xiaovtask.constant.TaskStatus;
import com.example.xiaovtask.model.LearningActionCard;
import com.example.xiaovtask.model.PlanPreview;
import com.example.xiaovtask.model.PlanRequest;
import com.example.xiaovtask.model.TimeConflict;
import com.example.xiaovtask.model.TimeSlot;
import com.example.xiaovtask.util.ConflictDetector;
import com.example.xiaovtask.util.TimeSlotFinder;

import java.util.ArrayList;
import java.util.List;

/** 当前本地规则规划实现，仅使用用户确认的时长与已有计划时段。 */
public class LocalPlanManager implements PlanManager {
    private static final int MAX_ALTERNATIVES = 3;
    private final TimeSlotFinder timeSlotFinder;
    private final ConflictDetector conflictDetector;

    public LocalPlanManager(TimeSlotFinder timeSlotFinder, ConflictDetector conflictDetector) {
        this.timeSlotFinder = timeSlotFinder;
        this.conflictDetector = conflictDetector;
    }

    @Override
    public void previewPlan(
            PlanRequest request,
            List<LearningActionCard> existingTasks,
            AppCallback<PlanPreview> callback
    ) {
        long now = System.currentTimeMillis();
        List<TimeSlot> occupiedSlots = getOccupiedSlots(existingTasks);
        List<TimeSlot> alternatives = timeSlotFinder.findAvailableSlots(
                request.getEstimatedDurationMinutes(),
                request.getDeadlineMillis(),
                occupiedSlots,
                now,
                MAX_ALTERNATIVES
        );
        TimeSlot preferredSlot = createPreferredSlot(request);
        if (preferredSlot != null) {
            List<TimeConflict> conflicts = conflictDetector.detectConflicts(preferredSlot, existingTasks);
            callback.onResult(AppResult.success(new PlanPreview(preferredSlot, alternatives, conflicts)));
            return;
        }
        TimeSlot suggestedSlot = alternatives.isEmpty() ? null : alternatives.get(0);
        callback.onResult(AppResult.success(new PlanPreview(
                suggestedSlot,
                alternatives,
                new ArrayList<>()
        )));
    }

    private List<TimeSlot> getOccupiedSlots(List<LearningActionCard> existingTasks) {
        List<TimeSlot> occupiedSlots = new ArrayList<>();
        for (LearningActionCard task : existingTasks) {
            if (isActiveTask(task)
                    && task.getPlannedStartTime() != null
                    && task.getPlannedEndTime() != null) {
                occupiedSlots.add(new TimeSlot(task.getPlannedStartTime(), task.getPlannedEndTime()));
            }
        }
        return occupiedSlots;
    }

    private boolean isActiveTask(LearningActionCard task) {
        return TaskStatus.TODO.equals(task.getStatus()) || TaskStatus.DOING.equals(task.getStatus());
    }

    private TimeSlot createPreferredSlot(PlanRequest request) {
        Long preferredStart = request.getPreferredStartMillis();
        if (preferredStart == null) {
            return null;
        }
        long durationMillis = request.getEstimatedDurationMinutes() * 60L * 1000L;
        return new TimeSlot(preferredStart, preferredStart + durationMillis);
    }
}
