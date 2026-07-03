package com.example.xiaovtask.data.local;

import android.content.ContentValues;
import android.database.sqlite.SQLiteDatabase;

import com.example.xiaovtask.constant.TaskStatus;
import com.example.xiaovtask.model.SubTask;

import java.util.ArrayList;
import java.util.List;

public class SubTaskDao {
    public long insertSubTask(SQLiteDatabase db, SubTask subTask) {
        ContentValues values = new ContentValues();
        values.put("card_id", subTask.getCardId());
        values.put("title", subTask.getTitle());
        values.put("status", subTask.getStatus());
        values.put("sort_order", subTask.getSortOrder());
        return db.insertOrThrow(DBHelper.TABLE_SUB_TASK, null, values);
    }

    public void deleteSubTasksByCardId(SQLiteDatabase db, long cardId) {
        db.delete(DBHelper.TABLE_SUB_TASK, "card_id=?", new String[]{String.valueOf(cardId)});
    }

    /** 保留已完成步骤，只用新计划替换尚未完成的部分。 */
    public void deletePendingSubTasksByCardId(SQLiteDatabase db, long cardId) {
        db.delete(
                DBHelper.TABLE_SUB_TASK,
                "card_id=? AND status<>?",
                new String[]{String.valueOf(cardId), TaskStatus.DONE}
        );
    }

    public int deleteAllSubTasks(SQLiteDatabase db) {
        return db.delete(DBHelper.TABLE_SUB_TASK, null, null);
    }

    public int updateSubtaskStatus(SQLiteDatabase db, long subtaskId, String status) {
        ContentValues values = new ContentValues();
        values.put("status", status);
        return db.update(DBHelper.TABLE_SUB_TASK, values, "id=?", new String[]{String.valueOf(subtaskId)});
    }

    public List<SubTask> getSubtasksByCardId(SQLiteDatabase db, long cardId) {
        List<SubTask> subtasks = new ArrayList<>();
        try (android.database.Cursor cursor = db.query(
                DBHelper.TABLE_SUB_TASK,
                null,
                "card_id=?",
                new String[]{String.valueOf(cardId)},
                null,
                null,
                "sort_order ASC"
        )) {
            while (cursor.moveToNext()) {
                subtasks.add(new SubTask(
                        cursor.getLong(cursor.getColumnIndexOrThrow("id")),
                        cursor.getLong(cursor.getColumnIndexOrThrow("card_id")),
                        cursor.getString(cursor.getColumnIndexOrThrow("title")),
                        cursor.getString(cursor.getColumnIndexOrThrow("status")),
                        cursor.getInt(cursor.getColumnIndexOrThrow("sort_order"))
                ));
            }
        }
        return subtasks;
    }
}
