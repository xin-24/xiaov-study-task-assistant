package com.example.xiaovtask.repository;

import com.example.xiaovtask.common.AppCallback;
import com.example.xiaovtask.model.FocusSession;

import java.util.List;

/** 专注会话的数据编排入口；所有方法均异步回调。 */
public interface FocusRepository {
    void startFocusSession(long cardId, int plannedMinutes, AppCallback<FocusSession> callback);

    void startFocusSession(
            long cardId,
            int plannedMinutes,
            long expectedUpdatedAt,
            String operationId,
            AppCallback<FocusSession> callback
    );

    void getActiveFocusSession(AppCallback<FocusSession> callback);

    void getFocusHistory(AppCallback<List<FocusSession>> callback);

    void pauseFocusSession(long sessionId, AppCallback<FocusSession> callback);

    void resumeFocusSession(long sessionId, AppCallback<FocusSession> callback);

    void finishFocusSession(long sessionId, boolean completed, AppCallback<FocusSession> callback);
}
