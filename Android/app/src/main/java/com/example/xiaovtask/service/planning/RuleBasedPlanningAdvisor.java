package com.example.xiaovtask.service.planning;

import com.example.xiaovtask.common.AppCallback;
import com.example.xiaovtask.common.AppResult;
import com.example.xiaovtask.model.LearningActionCard;
import com.example.xiaovtask.model.PlanningAdvice;
import com.example.xiaovtask.model.TaskRisk;
import com.example.xiaovtask.util.TaskRiskCalculator;

import java.util.List;

/** 当前本地规则实现，后续可由远程规划服务替换。 */
public class RuleBasedPlanningAdvisor implements PlanningAdvisor {
    private final TaskRiskCalculator taskRiskCalculator;

    public RuleBasedPlanningAdvisor(TaskRiskCalculator taskRiskCalculator) {
        this.taskRiskCalculator = taskRiskCalculator;
    }

    @Override
    public void generateAdvice(List<LearningActionCard> tasks, AppCallback<PlanningAdvice> callback) {
        long now = System.currentTimeMillis();
        List<TaskRisk> riskTasks = taskRiskCalculator.calculateRiskTasks(tasks, now);
        if (riskTasks.isEmpty()) {
            callback.onResult(AppResult.empty(null));
            return;
        }
        callback.onResult(AppResult.success(new PlanningAdvice(
                riskTasks.get(0),
                riskTasks,
                now
        )));
    }
}
