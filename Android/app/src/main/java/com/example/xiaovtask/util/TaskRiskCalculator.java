package com.example.xiaovtask.util;

import com.example.xiaovtask.constant.ReasonCode;
import com.example.xiaovtask.constant.RecommendationType;
import com.example.xiaovtask.constant.RiskLevel;
import com.example.xiaovtask.constant.TaskStatus;
import com.example.xiaovtask.model.LearningActionCard;
import com.example.xiaovtask.model.SubTask;
import com.example.xiaovtask.model.TaskRisk;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * 学习任务风险评分器。
 *
 * 这是纯计算工具：不访问数据库、网络、Context 或系统服务，因此保持同步接口。
 */
public class TaskRiskCalculator {
    private static final long HOURS_24 = 24L * 60L * 60L * 1000L;
    private static final long HOURS_72 = 72L * 60L * 60L * 1000L;

    public TaskRisk calculate(LearningActionCard task, long now) {
        List<String> reasonCodes = new ArrayList<>();
        String status = task.getStatus();
        if (TaskStatus.DONE.equals(status) || TaskStatus.CANCELED.equals(status)) {
            return createRisk(task, 0, reasonCodes);
        }

        int score = 0;
        boolean overdue = task.getDeadline() <= now;
        if (overdue && isUnfinishedStatus(status)) {
            score += 100;
            reasonCodes.add(ReasonCode.PAST_DEADLINE);
        } else if (isActiveStatus(status)) {
            long deadlineDistance = task.getDeadline() - now;
            if (deadlineDistance <= HOURS_24) {
                score += 40;
                reasonCodes.add(ReasonCode.DUE_WITHIN_24_HOURS);
            } else if (deadlineDistance <= HOURS_72) {
                score += 25;
                reasonCodes.add(ReasonCode.DUE_WITHIN_72_HOURS);
            }

            if (task.getLatestStartTime() <= now) {
                score += 25;
                reasonCodes.add(ReasonCode.PAST_LATEST_START_TIME);
            }
            score += calculateIncompleteSubtaskScore(task, reasonCodes);
            if ("urgent".equalsIgnoreCase(task.getUrgency())) {
                score += 10;
                reasonCodes.add(ReasonCode.URGENT_NOTICE);
            }
            if (TaskStatus.DOING.equals(status)) {
                score -= 5;
                reasonCodes.add(ReasonCode.ALREADY_DOING);
            }
        }
        return createRisk(task, Math.max(0, Math.min(100, score)), reasonCodes);
    }

    /** 计算并排序所有需要用户关注的风险任务。 */
    public List<TaskRisk> calculateRiskTasks(List<LearningActionCard> tasks, long now) {
        List<TaskRisk> riskTasks = new ArrayList<>();
        for (LearningActionCard task : tasks) {
            TaskRisk taskRisk = calculate(task, now);
            if (!RiskLevel.NORMAL.equals(taskRisk.getLevel())) {
                riskTasks.add(taskRisk);
            }
        }
        Collections.sort(riskTasks, new TaskRiskComparator());
        return riskTasks;
    }

    private int calculateIncompleteSubtaskScore(
            LearningActionCard task,
            List<String> reasonCodes
    ) {
        List<SubTask> subtasks = task.getSubtasks();
        if (subtasks.isEmpty()) {
            return 0;
        }
        int incompleteCount = 0;
        for (SubTask subTask : subtasks) {
            if (!TaskStatus.DONE.equals(subTask.getStatus())) {
                incompleteCount++;
            }
        }
        double incompleteRatio = (double) incompleteCount / subtasks.size();
        if (incompleteRatio <= 0.5d) {
            return 0;
        }
        reasonCodes.add(ReasonCode.SUBTASKS_INCOMPLETE);
        return (int) Math.round(incompleteRatio * 15d);
    }

    private TaskRisk createRisk(
            LearningActionCard task,
            int score,
            List<String> reasonCodes
    ) {
        String level = getRiskLevel(score);
        String recommendationType = RiskLevel.NORMAL.equals(level)
                ? RecommendationType.NONE
                : RecommendationType.VIEW_TASK;
        return new TaskRisk(task, score, level, reasonCodes, recommendationType);
    }

    private boolean isActiveStatus(String status) {
        return TaskStatus.TODO.equals(status) || TaskStatus.DOING.equals(status);
    }

    private boolean isUnfinishedStatus(String status) {
        return isActiveStatus(status) || TaskStatus.ENDED.equals(status);
    }

    private String getRiskLevel(int score) {
        if (score >= 80) {
            return RiskLevel.CRITICAL;
        }
        if (score >= 50) {
            return RiskLevel.HIGH;
        }
        if (score >= 25) {
            return RiskLevel.ATTENTION;
        }
        return RiskLevel.NORMAL;
    }

    private static class TaskRiskComparator implements Comparator<TaskRisk> {
        @Override
        public int compare(TaskRisk left, TaskRisk right) {
            int scoreCompare = Integer.compare(right.getScore(), left.getScore());
            if (scoreCompare != 0) {
                return scoreCompare;
            }
            int levelCompare = Integer.compare(
                    getLevelPriority(right.getLevel()),
                    getLevelPriority(left.getLevel())
            );
            if (levelCompare != 0) {
                return levelCompare;
            }
            int deadlineCompare = Long.compare(
                    left.getTask().getDeadline(),
                    right.getTask().getDeadline()
            );
            if (deadlineCompare != 0) {
                return deadlineCompare;
            }
            return Long.compare(left.getTask().getId(), right.getTask().getId());
        }

        private static int getLevelPriority(String level) {
            if (RiskLevel.CRITICAL.equals(level)) {
                return 4;
            }
            if (RiskLevel.HIGH.equals(level)) {
                return 3;
            }
            if (RiskLevel.ATTENTION.equals(level)) {
                return 2;
            }
            return 1;
        }
    }
}
