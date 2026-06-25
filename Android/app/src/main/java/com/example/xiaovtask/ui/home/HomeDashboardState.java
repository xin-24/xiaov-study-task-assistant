package com.example.xiaovtask.ui.home;

import com.example.xiaovtask.constant.TaskStatus;
import com.example.xiaovtask.model.LearningActionCard;
import com.example.xiaovtask.model.PlanningAdvice;
import com.example.xiaovtask.model.ProactivePrompt;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.List;

public class HomeDashboardState {
    private static final long MILLIS_IN_HOUR = 60L * 60L * 1000L;
    private static final long MILLIS_IN_DAY = 24L * MILLIS_IN_HOUR;

    private final int todoCount;
    private final int doingCount;
    private final int doneCount;
    private final int endedCount;
    private final int totalCount;
    private final LearningActionCard firstPendingTask;
    private final LearningActionCard secondPendingTask;
    private final LearningActionCard firstDeadlineTask;
    private final LearningActionCard secondDeadlineTask;
    /** 最晚开始时间 ≤ 今天的任务 */
    private final List<LearningActionCard> mustStartToday;
    /** DDL 在 24 小时内的任务 */
    private final List<LearningActionCard> dueIn24Hours;
    /** 已逾期但状态仍为 TODO/DOING 的任务 */
    private final List<LearningActionCard> overdue;
    /** 风险雷达生成的首页主建议；无风险时为 null。 */
    private final PlanningAdvice planningAdvice;
    /** M7 基于任务事实产生的应用内小V关怀提示；无触发时为 null。 */
    private final ProactivePrompt proactivePrompt;

    private HomeDashboardState(
            int todoCount,
            int doingCount,
            int doneCount,
            int endedCount,
            int totalCount,
            LearningActionCard firstPendingTask,
            LearningActionCard secondPendingTask,
            LearningActionCard firstDeadlineTask,
            LearningActionCard secondDeadlineTask,
            List<LearningActionCard> mustStartToday,
            List<LearningActionCard> dueIn24Hours,
            List<LearningActionCard> overdue,
            PlanningAdvice planningAdvice,
            ProactivePrompt proactivePrompt
    ) {
        this.todoCount = todoCount;
        this.doingCount = doingCount;
        this.doneCount = doneCount;
        this.endedCount = endedCount;
        this.totalCount = totalCount;
        this.firstPendingTask = firstPendingTask;
        this.secondPendingTask = secondPendingTask;
        this.firstDeadlineTask = firstDeadlineTask;
        this.secondDeadlineTask = secondDeadlineTask;
        this.mustStartToday = mustStartToday;
        this.dueIn24Hours = dueIn24Hours;
        this.overdue = overdue;
        this.planningAdvice = planningAdvice;
        this.proactivePrompt = proactivePrompt;
    }

    public static HomeDashboardState empty() {
        return new HomeDashboardState(0, 0, 0, 0, 0, null, null, null, null,
                new ArrayList<>(), new ArrayList<>(), new ArrayList<>(), null, null);
    }

    public static HomeDashboardState fromTasks(List<LearningActionCard> tasks) {
        if (tasks == null || tasks.isEmpty()) {
            return empty();
        }
        long now = System.currentTimeMillis();
        long todayEnd = getTodayEnd(now);
        int todoCount = 0;
        int doingCount = 0;
        int doneCount = 0;
        int endedCount = 0;
        List<LearningActionCard> pendingTasks = new ArrayList<>();
        List<LearningActionCard> deadlineTasks = new ArrayList<>();
        List<LearningActionCard> mustStartToday = new ArrayList<>();
        List<LearningActionCard> dueIn24Hours = new ArrayList<>();
        List<LearningActionCard> overdue = new ArrayList<>();

        for (LearningActionCard task : tasks) {
            String status = getEffectiveStatus(task, now);
            if (TaskStatus.TODO.equals(status)) {
                todoCount++;
                pendingTasks.add(task);
                deadlineTasks.add(task);
                // 今日必须开始：最晚开始时间 ≤ 今天结束
                if (task.getLatestStartTime() <= todayEnd) {
                    mustStartToday.add(task);
                }
            } else if (TaskStatus.DOING.equals(status)) {
                doingCount++;
                deadlineTasks.add(task);
            } else if (TaskStatus.DONE.equals(status)) {
                doneCount++;
            } else if (TaskStatus.ENDED.equals(status)) {
                endedCount++;
            }
            // 24小时内截止：DDL在[now, now+24h]之间，且状态为TODO/DOING
            if (isTaskActive(task, now) && task.getDeadline() > now && task.getDeadline() <= now + MILLIS_IN_DAY) {
                dueIn24Hours.add(task);
            }
            // 已逾期未完成：包含尚未刷新状态的 TODO/DOING，以及已自动转为 ENDED 的任务。
            if (isOverdueUnfinished(task, now)) {
                overdue.add(task);
            }
        }

        Collections.sort(pendingTasks, (left, right) -> {
            int latestStartCompare = Long.compare(left.getLatestStartTime(), right.getLatestStartTime());
            if (latestStartCompare != 0) {
                return latestStartCompare;
            }
            return Long.compare(left.getDeadline(), right.getDeadline());
        });
        Collections.sort(deadlineTasks, (left, right) -> Long.compare(left.getDeadline(), right.getDeadline()));
        Collections.sort(mustStartToday, (left, right) -> Long.compare(left.getLatestStartTime(), right.getLatestStartTime()));
        Collections.sort(dueIn24Hours, (left, right) -> Long.compare(left.getDeadline(), right.getDeadline()));
        Collections.sort(overdue, (left, right) -> Long.compare(left.getDeadline(), right.getDeadline()));

        return new HomeDashboardState(
                todoCount,
                doingCount,
                doneCount,
                endedCount,
                tasks.size(),
                getTaskAt(pendingTasks, 0),
                getTaskAt(pendingTasks, 1),
                getTaskAt(deadlineTasks, 0),
                getTaskAt(deadlineTasks, 1),
                mustStartToday,
                dueIn24Hours,
                overdue,
                null,
                null
        );
    }

    private static boolean isTaskActive(LearningActionCard task, long now) {
        String status = task.getStatus();
        return (TaskStatus.TODO.equals(status) || TaskStatus.DOING.equals(status))
                && now < task.getDeadline();
    }

    private static boolean isOverdueUnfinished(LearningActionCard task, long now) {
        String status = task.getStatus();
        if (TaskStatus.ENDED.equals(status)) {
            return true;
        }
        return (TaskStatus.TODO.equals(status) || TaskStatus.DOING.equals(status))
                && task.getDeadline() < now;
    }

    private static long getTodayEnd(long now) {
        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(now);
        cal.set(Calendar.HOUR_OF_DAY, 23);
        cal.set(Calendar.MINUTE, 59);
        cal.set(Calendar.SECOND, 59);
        cal.set(Calendar.MILLISECOND, 999);
        return cal.getTimeInMillis();
    }

    private static LearningActionCard getTaskAt(List<LearningActionCard> tasks, int index) {
        return tasks.size() > index ? tasks.get(index) : null;
    }

    private static String getEffectiveStatus(LearningActionCard task, long now) {
        if (TaskStatus.CANCELED.equals(task.getStatus())
                || TaskStatus.DONE.equals(task.getStatus())
                || TaskStatus.ENDED.equals(task.getStatus())) {
            return task.getStatus();
        }
        if (now >= task.getDeadline()) {
            return TaskStatus.ENDED;
        }
        return task.getStatus();
    }

    public int getTodoCount() {
        return todoCount;
    }

    public int getDoingCount() {
        return doingCount;
    }

    public int getDoneCount() {
        return doneCount;
    }

    public int getEndedCount() {
        return endedCount;
    }

    public int getTotalCount() {
        return totalCount;
    }

    public LearningActionCard getFirstPendingTask() {
        return firstPendingTask;
    }

    public LearningActionCard getSecondPendingTask() {
        return secondPendingTask;
    }

    public LearningActionCard getFirstDeadlineTask() {
        return firstDeadlineTask;
    }

    public LearningActionCard getSecondDeadlineTask() {
        return secondDeadlineTask;
    }

    public List<LearningActionCard> getMustStartToday() {
        return mustStartToday;
    }

    public List<LearningActionCard> getDueIn24Hours() {
        return dueIn24Hours;
    }

    public List<LearningActionCard> getOverdue() {
        return overdue;
    }

    public PlanningAdvice getPlanningAdvice() {
        return planningAdvice;
    }

    public ProactivePrompt getProactivePrompt() {
        return proactivePrompt;
    }

    public HomeDashboardState withPlanningAdvice(PlanningAdvice advice) {
        return new HomeDashboardState(
                todoCount,
                doingCount,
                doneCount,
                endedCount,
                totalCount,
                firstPendingTask,
                secondPendingTask,
                firstDeadlineTask,
                secondDeadlineTask,
                mustStartToday,
                dueIn24Hours,
                overdue,
                advice,
                proactivePrompt
        );
    }

    public HomeDashboardState withProactivePrompt(ProactivePrompt prompt) {
        return new HomeDashboardState(
                todoCount,
                doingCount,
                doneCount,
                endedCount,
                totalCount,
                firstPendingTask,
                secondPendingTask,
                firstDeadlineTask,
                secondDeadlineTask,
                mustStartToday,
                dueIn24Hours,
                overdue,
                planningAdvice,
                prompt
        );
    }
}
