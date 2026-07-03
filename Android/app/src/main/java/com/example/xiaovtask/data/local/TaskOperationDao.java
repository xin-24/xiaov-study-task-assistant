package com.example.xiaovtask.data.local;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.example.xiaovtask.model.TaskOperationRecord;

public class TaskOperationDao {
    public TaskOperationRecord getById(SQLiteDatabase db, String operationId) {
        if (!hasOperationId(operationId)) {
            return null;
        }
        try (Cursor cursor = db.query(
                DBHelper.TABLE_TASK_OPERATION,
                null,
                "operation_id=?",
                new String[]{operationId},
                null,
                null,
                null,
                "1"
        )) {
            if (!cursor.moveToFirst()) {
                return null;
            }
            return new TaskOperationRecord(
                    cursor.getString(cursor.getColumnIndexOrThrow("operation_id")),
                    cursor.getString(cursor.getColumnIndexOrThrow("action_type")),
                    cursor.getLong(cursor.getColumnIndexOrThrow("target_id")),
                    cursor.getInt(cursor.getColumnIndexOrThrow("result_value")),
                    cursor.getString(cursor.getColumnIndexOrThrow("result_message"))
            );
        }
    }

    public void insertSuccess(
            SQLiteDatabase db,
            String operationId,
            String actionType,
            long targetId,
            int resultValue,
            String resultMessage,
            long now
    ) {
        if (!hasOperationId(operationId)) {
            return;
        }
        ContentValues values = new ContentValues();
        values.put("operation_id", operationId);
        values.put("action_type", actionType);
        values.put("target_id", targetId);
        values.put("result_value", resultValue);
        values.put("result_message", resultMessage);
        values.put("created_at", now);
        values.put("updated_at", now);
        db.insertOrThrow(DBHelper.TABLE_TASK_OPERATION, null, values);
    }

    public int deleteAll(SQLiteDatabase db) {
        return db.delete(DBHelper.TABLE_TASK_OPERATION, null, null);
    }

    private boolean hasOperationId(String operationId) {
        return operationId != null && !operationId.trim().isEmpty();
    }
}
