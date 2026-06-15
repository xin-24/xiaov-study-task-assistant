package com.example.xiaovtask.data.local;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.example.xiaovtask.model.LearningActionCard;

import java.util.ArrayList;
import java.util.List;

public class TaskDao {
    public long insertCard(SQLiteDatabase db, LearningActionCard card) {
        ContentValues values = new ContentValues();
        values.put("title", card.getTitle());
        values.put("subject", card.getCourse());
        values.put("deadline_time", card.getDeadline());
        values.put("status", card.getStatus());
        values.put("created_at", card.getCreatedAt());
        values.put("updated_at", card.getUpdatedAt());
        return db.insertOrThrow(DBHelper.TABLE_LEARNING_CARD, null, values);
    }

    public List<LearningActionCard> queryAllCards(SQLiteDatabase db) {
        List<LearningActionCard> cards = new ArrayList<>();
        try (Cursor cursor = db.query(
                DBHelper.TABLE_LEARNING_CARD,
                null,
                null,
                null,
                null,
                null,
                "deadline_time ASC"
        )) {
            while (cursor.moveToNext()) {
                cards.add(readCard(cursor));
            }
        }
        return cards;
    }

    public int deleteCardById(SQLiteDatabase db, long cardId) {
        return db.delete(DBHelper.TABLE_LEARNING_CARD, "id=?", new String[]{String.valueOf(cardId)});
    }

    public int updateStatus(SQLiteDatabase db, long cardId, String status, long updatedAt) {
        ContentValues values = new ContentValues();
        values.put("status", status);
        values.put("updated_at", updatedAt);
        return db.update(DBHelper.TABLE_LEARNING_CARD, values, "id=?", new String[]{String.valueOf(cardId)});
    }

    private LearningActionCard readCard(Cursor cursor) {
        return new LearningActionCard(
                cursor.getLong(cursor.getColumnIndexOrThrow("id")),
                cursor.getString(cursor.getColumnIndexOrThrow("title")),
                cursor.getString(cursor.getColumnIndexOrThrow("subject")),
                cursor.getLong(cursor.getColumnIndexOrThrow("deadline_time")),
                cursor.getString(cursor.getColumnIndexOrThrow("status")),
                cursor.getLong(cursor.getColumnIndexOrThrow("created_at")),
                cursor.getLong(cursor.getColumnIndexOrThrow("updated_at"))
        );
    }
}
