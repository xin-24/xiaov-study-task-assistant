package com.example.xiaovtask.data.local;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.example.xiaovtask.model.SubTask;

import java.util.ArrayList;
import java.util.List;

public class SubTaskDao {
    public void insertSubTask(SQLiteDatabase db, SubTask subTask) {
        ContentValues values = new ContentValues();
        values.put("card_id", subTask.getCardId());
        values.put("title", subTask.getTitle());
        values.put("status", subTask.getStatus());
        values.put("sort_order", subTask.getSortOrder());
        db.insertOrThrow(DBHelper.TABLE_SUB_TASK, null, values);
    }

    public List<SubTask> getSubTasksByCardId(SQLiteDatabase db, long cardId) {
        List<SubTask> subtasks = new ArrayList<>();
        try (Cursor cursor = db.query(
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

    public void deleteSubTasksByCardId(SQLiteDatabase db, long cardId) {
        db.delete(DBHelper.TABLE_SUB_TASK, "card_id=?", new String[]{String.valueOf(cardId)});
    }
}
