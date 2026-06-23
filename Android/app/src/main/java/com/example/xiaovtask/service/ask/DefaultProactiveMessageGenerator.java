package com.example.xiaovtask.service.ask;

import com.example.xiaovtask.common.AppCallback;
import com.example.xiaovtask.common.AppResult;
import com.example.xiaovtask.constant.TaskStatus;
import com.example.xiaovtask.model.LearningActionCard;
import com.example.xiaovtask.model.ProactivePrompt;
import com.example.xiaovtask.util.TaskPressureCalculator;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/** 本地规则版关怀提示生成器，按明确优先级最多返回一条提示。 */
public class DefaultProactiveMessageGenerator implements ProactiveMessageGenerator {
    private static final long HOURS_12 = 12L * 60L * 60L * 1000L;
    private static final long HOURS_72 = 72L * 60L * 60L * 1000L;
    private static final long HOURS_48 = 48L * 60L * 60L * 1000L;

    private final TaskPressureCalculator pressureCalculator;

    public DefaultProactiveMessageGenerator(TaskPressureCalculator pressureCalculator) {
        this.pressureCalculator = pressureCalculator;
    }

    @Override
    public void generatePrompt(List<LearningActionCard> tasks, AppCallback<ProactivePrompt> callback) {
        long now = System.currentTimeMillis();
        String pressureLevel = pressureCalculator.calculate(tasks, now);
        ProactivePrompt prompt = findDueSoonPrompt(tasks, pressureLevel, now);
        if (prompt == null) {
            prompt = findStalledPrompt(tasks, pressureLevel, now);
        }
        if (prompt == null) {
            prompt = findHighLoadPrompt(tasks, pressureLevel, now);
        }
        if (prompt == null) {
            prompt = findCompletionPrompt(tasks, pressureLevel, now);
        }
        if (prompt == null) {
            callback.onResult(AppResult.empty(null));
            return;
        }
        callback.onResult(AppResult.success(prompt));
    }

    private ProactivePrompt findDueSoonPrompt(
            List<LearningActionCard> tasks,
            String pressureLevel,
            long now
    ) {
        List<LearningActionCard> candidates = new ArrayList<>();
        for (LearningActionCard task : tasks) {
            if (TaskStatus.TODO.equals(task.getStatus())
                    && task.getDeadline() > now
                    && task.getDeadline() <= now + HOURS_12) {
                candidates.add(task);
            }
        }
        if (candidates.isEmpty()) {
            return null;
        }
        Collections.sort(candidates, Comparator.comparingLong(LearningActionCard::getDeadline));
        LearningActionCard task = candidates.get(0);
        return new ProactivePrompt(
                ProactivePrompt.TYPE_DUE_SOON,
                pressureLevel,
                task.getId(),
                task.getTitle(),
                candidates.size(),
                now
        );
    }

    private ProactivePrompt findStalledPrompt(
            List<LearningActionCard> tasks,
            String pressureLevel,
            long now
    ) {
        List<LearningActionCard> candidates = new ArrayList<>();
        for (LearningActionCard task : tasks) {
            if (!pressureCalculator.isActive(task)
                    || task.getDeadline() <= now
                    || task.getDeadline() > now + HOURS_72) {
                continue;
            }
            long lastProgress = getLastProgressTime(task);
            if (lastProgress <= now - HOURS_48) {
                candidates.add(task);
            }
        }
        if (candidates.isEmpty()) {
            return null;
        }
        Collections.sort(candidates, Comparator.comparingLong(LearningActionCard::getDeadline));
        LearningActionCard task = candidates.get(0);
        return new ProactivePrompt(
                ProactivePrompt.TYPE_STALLED,
                pressureLevel,
                task.getId(),
                task.getTitle(),
                candidates.size(),
                now
        );
    }

    private ProactivePrompt findHighLoadPrompt(
            List<LearningActionCard> tasks,
            String pressureLevel,
            long now
    ) {
        if (!"overloaded".equals(pressureLevel)) {
            return null;
        }
        int dueCount = 0;
        for (LearningActionCard task : tasks) {
            if (pressureCalculator.isActive(task)
                    && task.getDeadline() > now
                    && task.getDeadline() <= now + HOURS_48) {
                dueCount++;
            }
        }
        return new ProactivePrompt(
                ProactivePrompt.TYPE_HIGH_LOAD,
                pressureLevel,
                null,
                null,
                dueCount,
                now
        );
    }

    private ProactivePrompt findCompletionPrompt(
            List<LearningActionCard> tasks,
            String pressureLevel,
            long now
    ) {
        int completedToday = 0;
        for (LearningActionCard task : tasks) {
            if (TaskStatus.DONE.equals(task.getStatus()) && isSameDay(task.getUpdatedAt(), now)) {
                completedToday++;
            }
        }
        if (completedToday < 2) {
            return null;
        }
        return new ProactivePrompt(
                ProactivePrompt.TYPE_COMPLETION,
                pressureLevel,
                null,
                null,
                completedToday,
                now
        );
    }

    private long getLastProgressTime(LearningActionCard task) {
        if (task.getLastProgressAt() != null) {
            return task.getLastProgressAt();
        }
        return Math.max(task.getUpdatedAt(), task.getCreatedAt());
    }

    private boolean isSameDay(long firstTime, long secondTime) {
        Calendar firstCalendar = Calendar.getInstance();
        firstCalendar.setTimeInMillis(firstTime);
        Calendar secondCalendar = Calendar.getInstance();
        secondCalendar.setTimeInMillis(secondTime);
        return firstCalendar.get(Calendar.YEAR) == secondCalendar.get(Calendar.YEAR)
                && firstCalendar.get(Calendar.DAY_OF_YEAR) == secondCalendar.get(Calendar.DAY_OF_YEAR);
    }
}
