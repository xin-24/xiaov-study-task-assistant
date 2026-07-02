package com.example.xiaovtask.repository;

import android.net.Uri;

import com.example.xiaovtask.common.AppCallback;
import com.example.xiaovtask.model.ClearLearningDataResult;

/** Asynchronous export and destructive learning-data operations. */
public interface DataManagementRepository {
    void exportLearningData(Uri destination, AppCallback<Boolean> callback);

    void clearLearningData(AppCallback<ClearLearningDataResult> callback);
}
