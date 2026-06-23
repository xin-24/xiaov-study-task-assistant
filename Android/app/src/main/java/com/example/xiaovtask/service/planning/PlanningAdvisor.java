package com.example.xiaovtask.service.planning;

import com.example.xiaovtask.common.AppCallback;
import com.example.xiaovtask.model.LearningActionCard;
import com.example.xiaovtask.model.PlanningAdvice;

import java.util.List;

/** 可替换的规划建议能力；未来可接入远程 AI 实现。 */
public interface PlanningAdvisor {
    void generateAdvice(List<LearningActionCard> tasks, AppCallback<PlanningAdvice> callback);
}
