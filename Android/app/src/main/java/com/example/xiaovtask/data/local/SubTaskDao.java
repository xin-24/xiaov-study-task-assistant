package com.example.xiaovtask.data.local;

import android.content.ContentValues;
import android.database.sqlite.SQLiteDatabase;

import com.example.xiaovtask.model.SubTask;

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
}
