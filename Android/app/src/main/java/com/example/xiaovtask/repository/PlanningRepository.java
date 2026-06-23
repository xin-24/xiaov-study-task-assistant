package com.example.xiaovtask.repository;

import com.example.xiaovtask.common.AppCallback;
import com.example.xiaovtask.model.PlanningAdvice;
import com.example.xiaovtask.model.PlanPreview;
import com.example.xiaovtask.model.PlanRequest;

/** 规划建议的异步数据入口。 */
public interface PlanningRepository {
    void getPlanningAdvice(AppCallback<PlanningAdvice> callback);

    void previewPlan(PlanRequest request, AppCallback<PlanPreview> callback);
}
