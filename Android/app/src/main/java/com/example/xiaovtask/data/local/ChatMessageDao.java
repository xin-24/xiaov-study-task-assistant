package com.example.xiaovtask.data.local;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.example.xiaovtask.model.ChatMessage;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class ChatMessageDao {
    public long insertMessage(SQLiteDatabase db, ChatMessage message) {
        ContentValues values = new ContentValues();
        values.put("role", message.getRole());
        values.put("content", message.getContent());
        values.put("created_at", message.getCreatedAt());
        values.put("updated_at", message.getUpdatedAt());
        return db.insertOrThrow(DBHelper.TABLE_CHAT_MESSAGE, null, values);
    }

    public int updateMessageContent(SQLiteDatabase db, long messageId, String content, long updatedAt) {
        ContentValues values = new ContentValues();
        values.put("content", content);
        values.put("updated_at", updatedAt);
        return db.update(
                DBHelper.TABLE_CHAT_MESSAGE,
                values,
                "id=?",
                new String[]{String.valueOf(messageId)}
        );
    }

    public int deleteAllMessages(SQLiteDatabase db) {
        return db.delete(DBHelper.TABLE_CHAT_MESSAGE, null, null);
    }

    public List<ChatMessage> queryAllMessages(SQLiteDatabase db) {
        return queryMessages(db, null);
    }

    public List<ChatMessage> queryRecentMessages(SQLiteDatabase db, int limit) {
        List<ChatMessage> messages = queryMessages(db, String.valueOf(limit));
        Collections.reverse(messages);
        return messages;
    }

    private List<ChatMessage> queryMessages(SQLiteDatabase db, String limit) {
        List<ChatMessage> messages = new ArrayList<>();
        try (Cursor cursor = db.query(
                DBHelper.TABLE_CHAT_MESSAGE,
                null,
                null,
                null,
                null,
                null,
                limit == null ? "created_at ASC, id ASC" : "created_at DESC, id DESC",
                limit
        )) {
            while (cursor.moveToNext()) {
                messages.add(readMessage(cursor));
            }
        }
        return messages;
    }

    private ChatMessage readMessage(Cursor cursor) {
        return new ChatMessage(
                cursor.getLong(cursor.getColumnIndexOrThrow("id")),
                cursor.getString(cursor.getColumnIndexOrThrow("role")),
                cursor.getString(cursor.getColumnIndexOrThrow("content")),
                cursor.getLong(cursor.getColumnIndexOrThrow("created_at")),
                cursor.getLong(cursor.getColumnIndexOrThrow("updated_at"))
        );
    }
}
