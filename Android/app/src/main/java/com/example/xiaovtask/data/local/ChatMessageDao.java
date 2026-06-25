package com.example.xiaovtask.data.local;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.example.xiaovtask.constant.ChatMessageStatus;
import com.example.xiaovtask.constant.ChatRole;
import com.example.xiaovtask.model.ChatMessage;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class ChatMessageDao {
    public long insertMessage(SQLiteDatabase db, ChatMessage message) {
        ContentValues values = new ContentValues();
        values.put("role", message.getRole());
        values.put("content", message.getContent());
        values.put("status", message.getStatus());
        values.put("request_id", message.getRequestId());
        values.put("error_message", message.getErrorMessage());
        values.put("created_at", message.getCreatedAt());
        values.put("updated_at", message.getUpdatedAt());
        return db.insertOrThrow(DBHelper.TABLE_CHAT_MESSAGE, null, values);
    }

    public int markAssistantMessageSuccess(
            SQLiteDatabase db,
            long messageId,
            String content,
            long updatedAt
    ) {
        ContentValues values = new ContentValues();
        values.put("content", content);
        values.put("status", ChatMessageStatus.SUCCESS);
        values.putNull("error_message");
        values.put("updated_at", updatedAt);
        return updateById(db, messageId, values);
    }

    public int markAssistantMessageFailed(
            SQLiteDatabase db,
            long messageId,
            String errorMessage,
            long updatedAt
    ) {
        ContentValues values = new ContentValues();
        values.put("content", "");
        values.put("status", ChatMessageStatus.FAILED);
        values.put("error_message", errorMessage);
        values.put("updated_at", updatedAt);
        return updateById(db, messageId, values);
    }

    public int markAssistantMessagePending(SQLiteDatabase db, long messageId, long updatedAt) {
        ContentValues values = new ContentValues();
        values.put("content", "");
        values.put("status", ChatMessageStatus.PENDING);
        values.putNull("error_message");
        values.put("updated_at", updatedAt);
        return updateById(db, messageId, values);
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

    public List<ChatMessage> queryRecentSuccessfulMessages(SQLiteDatabase db, int limit) {
        List<ChatMessage> messages = new ArrayList<>();
        try (Cursor cursor = db.query(
                DBHelper.TABLE_CHAT_MESSAGE,
                null,
                "status=?",
                new String[]{ChatMessageStatus.SUCCESS},
                null,
                null,
                "created_at DESC, id DESC",
                String.valueOf(limit)
        )) {
            while (cursor.moveToNext()) {
                messages.add(readMessage(cursor));
            }
        }
        Collections.reverse(messages);
        return messages;
    }

    public List<ChatMessage> queryPendingAssistantMessages(SQLiteDatabase db) {
        List<ChatMessage> messages = new ArrayList<>();
        try (Cursor cursor = db.query(
                DBHelper.TABLE_CHAT_MESSAGE,
                null,
                "role=? AND status=?",
                new String[]{ChatRole.ASSISTANT, ChatMessageStatus.PENDING},
                null,
                null,
                "created_at ASC, id ASC"
        )) {
            while (cursor.moveToNext()) {
                messages.add(readMessage(cursor));
            }
        }
        return messages;
    }

    public ChatMessage queryMessageById(SQLiteDatabase db, long messageId) {
        try (Cursor cursor = db.query(
                DBHelper.TABLE_CHAT_MESSAGE,
                null,
                "id=?",
                new String[]{String.valueOf(messageId)},
                null,
                null,
                null
        )) {
            return cursor.moveToFirst() ? readMessage(cursor) : null;
        }
    }

    public ChatMessage queryUserMessageByRequestId(SQLiteDatabase db, String requestId) {
        try (Cursor cursor = db.query(
                DBHelper.TABLE_CHAT_MESSAGE,
                null,
                "request_id=? AND role=?",
                new String[]{requestId, ChatRole.USER},
                null,
                null,
                "created_at ASC, id ASC",
                "1"
        )) {
            return cursor.moveToFirst() ? readMessage(cursor) : null;
        }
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
                cursor.getString(cursor.getColumnIndexOrThrow("status")),
                cursor.getString(cursor.getColumnIndexOrThrow("request_id")),
                cursor.getString(cursor.getColumnIndexOrThrow("error_message")),
                cursor.getLong(cursor.getColumnIndexOrThrow("created_at")),
                cursor.getLong(cursor.getColumnIndexOrThrow("updated_at"))
        );
    }

    private int updateById(SQLiteDatabase db, long messageId, ContentValues values) {
        return db.update(
                DBHelper.TABLE_CHAT_MESSAGE,
                values,
                "id=?",
                new String[]{String.valueOf(messageId)}
        );
    }
}
