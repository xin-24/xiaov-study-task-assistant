package com.example.xiaovtask.repository;

import com.example.xiaovtask.common.AppCallback;
import com.example.xiaovtask.model.PlanningAdvice;

/** 规划建议的异步数据入口。 */
public interface PlanningRepository {
    void getPlanningAdvice(AppCallback<PlanningAdvice> callback);
}
