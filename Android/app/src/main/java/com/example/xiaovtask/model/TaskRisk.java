package com.example.xiaovtask.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** 纯计算得到的单个任务风险，不承载任何 UI 展示文案。 */
public class TaskRisk {
    private final LearningActionCard task;
    private final int score;
    private final String level;
    private final List<String> reasonCodes;
    private final String recommendationType;

    public TaskRisk(
            LearningActionCard task,
            int score,
            String level,
            List<String> reasonCodes,
            String recommendationType
    ) {
        this.task = task;
        this.score = score;
        this.level = level;
        this.reasonCodes = Collections.unmodifiableList(new ArrayList<>(reasonCodes));
        this.recommendationType = recommendationType;
    }

    public LearningActionCard getTask() {
        return task;
    }

    public int getScore() {
        return score;
    }

    public String getLevel() {
        return level;
    }

    public List<String> getReasonCodes() {
        return reasonCodes;
    }

    public String getRecommendationType() {
        return recommendationType;
    }
}
