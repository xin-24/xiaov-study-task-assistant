package com.example.xiaovtask.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** 首页风险雷达的聚合结果。 */
public class PlanningAdvice {
    private final TaskRisk primaryRecommendation;
    private final List<TaskRisk> riskTasks;
    private final long generatedAt;

    public PlanningAdvice(
            TaskRisk primaryRecommendation,
            List<TaskRisk> riskTasks,
            long generatedAt
    ) {
        this.primaryRecommendation = primaryRecommendation;
        this.riskTasks = Collections.unmodifiableList(new ArrayList<>(riskTasks));
        this.generatedAt = generatedAt;
    }

    public TaskRisk getPrimaryRecommendation() {
        return primaryRecommendation;
    }

    public List<TaskRisk> getRiskTasks() {
        return riskTasks;
    }

    public long getGeneratedAt() {
        return generatedAt;
    }
}
