package com.example.xiaovtask.service.planning;

import com.example.xiaovtask.common.AppCallback;
import com.example.xiaovtask.model.LearningActionCard;
import com.example.xiaovtask.model.PlanPreview;
import com.example.xiaovtask.model.PlanRequest;

import java.util.List;

/** 可替换的时间规划能力，未来可扩展为远程 AI 排程。 */
public interface PlanManager {
    void previewPlan(
            PlanRequest request,
            List<LearningActionCard> existingTasks,
            AppCallback<PlanPreview> callback
    );
}
