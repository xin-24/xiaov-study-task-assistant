package com.example.xiaovtask.repository;

import android.database.sqlite.SQLiteDatabase;
import android.util.Log;

import com.example.xiaovtask.common.AppCallback;
import com.example.xiaovtask.common.AppResult;
import com.example.xiaovtask.constant.AppConstants;
import com.example.xiaovtask.data.local.DBHelper;
import com.example.xiaovtask.data.local.SubTaskDao;
import com.example.xiaovtask.data.local.TaskDao;
import com.example.xiaovtask.model.LearningActionCard;
import com.example.xiaovtask.model.PlanningAdvice;
import com.example.xiaovtask.model.PlanPreview;
import com.example.xiaovtask.model.PlanRequest;
import com.example.xiaovtask.service.planning.PlanManager;
import com.example.xiaovtask.service.planning.PlanningAdvisor;
import com.example.xiaovtask.util.AppExecutors;

import java.util.List;

/**
 * 从 SQLite 读取任务快照并在后台调用规划建议服务。
 * 数据查询和服务发起均不在主线程执行。
 */
public class SqlitePlanningRepository implements PlanningRepository {
    private final DBHelper dbHelper;
    private final TaskDao taskDao;
    private final SubTaskDao subTaskDao;
    private final PlanningAdvisor planningAdvisor;
    private final PlanManager planManager;
    private final AppExecutors appExecutors;

    public SqlitePlanningRepository(
            DBHelper dbHelper,
            TaskDao taskDao,
            SubTaskDao subTaskDao,
            PlanningAdvisor planningAdvisor,
            PlanManager planManager,
            AppExecutors appExecutors
    ) {
        this.dbHelper = dbHelper;
        this.taskDao = taskDao;
        this.subTaskDao = subTaskDao;
        this.planningAdvisor = planningAdvisor;
        this.planManager = planManager;
        this.appExecutors = appExecutors;
    }

    @Override
    public void getPlanningAdvice(AppCallback<PlanningAdvice> callback) {
        appExecutors.mainThread(() -> callback.onResult(AppResult.loading()));
        appExecutors.diskIO(() -> loadTaskSnapshot(callback));
    }

    @Override
    public void previewPlan(PlanRequest request, AppCallback<PlanPreview> callback) {
        appExecutors.mainThread(() -> callback.onResult(AppResult.loading()));
        appExecutors.diskIO(() -> loadTasksForPlanPreview(request, callback));
    }

    private void loadTaskSnapshot(AppCallback<PlanningAdvice> callback) {
        try {
            SQLiteDatabase db = dbHelper.getWritableDatabase();
            long now = System.currentTimeMillis();
            taskDao.updateExpiredActiveTasksToEnded(db, now, now);
            List<LearningActionCard> tasks = taskDao.queryAllCards(db);
            for (LearningActionCard task : tasks) {
                task.getSubtasks().addAll(subTaskDao.getSubtasksByCardId(db, task.getId()));
            }
            appExecutors.networkIO(() -> generateAdvice(tasks, callback));
        } catch (Exception exception) {
            deliverPlanningError(callback, "Failed to load planning advice", exception);
        }
    }

    private void loadTasksForPlanPreview(
            PlanRequest request,
            AppCallback<PlanPreview> callback
    ) {
        try {
            SQLiteDatabase db = dbHelper.getWritableDatabase();
            long now = System.currentTimeMillis();
            taskDao.updateExpiredActiveTasksToEnded(db, now, now);
            List<LearningActionCard> tasks = taskDao.queryAllCards(db);
            appExecutors.networkIO(() -> generatePlanPreview(request, tasks, callback));
        } catch (Exception exception) {
            deliverPlanPreviewError(callback, "Failed to load tasks for plan preview", exception);
        }
    }

    private void generateAdvice(
            List<LearningActionCard> tasks,
            AppCallback<PlanningAdvice> callback
    ) {
        try {
            planningAdvisor.generateAdvice(tasks, result ->
                    appExecutors.mainThread(() -> callback.onResult(result))
            );
        } catch (Exception exception) {
            deliverPlanningError(callback, "Failed to generate planning advice", exception);
        }
    }

    private void generatePlanPreview(
            PlanRequest request,
            List<LearningActionCard> tasks,
            AppCallback<PlanPreview> callback
    ) {
        try {
            planManager.previewPlan(request, tasks, result ->
                    appExecutors.mainThread(() -> callback.onResult(result))
            );
        } catch (Exception exception) {
            deliverPlanPreviewError(callback, "Failed to generate plan preview", exception);
        }
    }

    private void deliverPlanningError(
            AppCallback<PlanningAdvice> callback,
            String logMessage,
            Exception exception
    ) {
        Log.e(AppConstants.TAG, logMessage, exception);
        appExecutors.mainThread(() -> callback.onResult(AppResult.error(null, exception)));
    }

    private void deliverPlanPreviewError(
            AppCallback<PlanPreview> callback,
            String logMessage,
            Exception exception
    ) {
        Log.e(AppConstants.TAG, logMessage, exception);
        appExecutors.mainThread(() -> callback.onResult(AppResult.error(null, exception)));
    }
}
