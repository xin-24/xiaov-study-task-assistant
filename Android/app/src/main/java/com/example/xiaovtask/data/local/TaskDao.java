package com.example.xiaovtask.data.local;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.example.xiaovtask.constant.TaskStatus;
import com.example.xiaovtask.model.LearningActionCard;

import java.util.ArrayList;
import java.util.List;

public class TaskDao {
    public long insertCard(SQLiteDatabase db, LearningActionCard card) {
        ContentValues values = new ContentValues();
        values.put("title", card.getTitle());
        values.put("subject", card.getCourse());
        values.put("latest_start_time", card.getLatestStartTime());
        values.put("deadline_time", card.getDeadline());
        values.put("status", card.getStatus());
        values.put("source_type", card.getSourceType());
        values.put("evidence_text", card.getEvidenceText());
        values.put("ai_inference", card.getAiInference());
        values.put("submit_entry", card.getSubmitEntry());
        values.put("clarification_notes", card.getClarificationNotes());
        values.put("confidence_json", card.getConfidenceJson());
        values.put("materials_json", card.getMaterialsJson());
        values.put("urgency", card.getUrgency());
        values.put("estimated_duration_minutes", card.getEstimatedDurationMinutes());
        values.put("planned_start_time", card.getPlannedStartTime());
        values.put("planned_end_time", card.getPlannedEndTime());
        values.put("last_progress_at", card.getLastProgressAt());
        if (TaskStatus.DONE.equals(card.getStatus())) {
            Long completedAt = card.getCompletedAt();
            values.put("completed_at", completedAt == null ? card.getUpdatedAt() : completedAt);
        } else {
            values.putNull("completed_at");
        }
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
                "latest_start_time ASC, deadline_time ASC"
        )) {
            while (cursor.moveToNext()) {
                cards.add(readCard(cursor));
            }
        }
        return cards;
    }

    public LearningActionCard getCardById(SQLiteDatabase db, long cardId) {
        try (Cursor cursor = db.query(
                DBHelper.TABLE_LEARNING_CARD,
                null,
                "id=?",
                new String[]{String.valueOf(cardId)},
                null,
                null,
                null
        )) {
            if (cursor.moveToFirst()) {
                return readCard(cursor);
            }
            return null;
        }
    }

    public int deleteCardById(SQLiteDatabase db, long cardId) {
        return db.delete(DBHelper.TABLE_LEARNING_CARD, "id=?", new String[]{String.valueOf(cardId)});
    }

    public int deleteAllCards(SQLiteDatabase db) {
        return db.delete(DBHelper.TABLE_LEARNING_CARD, null, null);
    }

    public int updateStatus(SQLiteDatabase db, long cardId, String status, long updatedAt) {
        ContentValues values = new ContentValues();
        values.put("status", status);
        values.put("updated_at", updatedAt);
        if (TaskStatus.DONE.equals(status)) {
            values.put("completed_at", updatedAt);
        }
        return db.update(DBHelper.TABLE_LEARNING_CARD, values, "id=?", new String[]{String.valueOf(cardId)});
    }

    public int updateLastProgressAt(SQLiteDatabase db, long cardId, long progressAt) {
        ContentValues values = new ContentValues();
        values.put("last_progress_at", progressAt);
        values.put("updated_at", progressAt);
        return db.update(DBHelper.TABLE_LEARNING_CARD, values, "id=?", new String[]{String.valueOf(cardId)});
    }

    public int updateTitle(SQLiteDatabase db, long cardId, String title, long updatedAt) {
        ContentValues values = new ContentValues();
        values.put("title", title);
        values.put("updated_at", updatedAt);
        return updateCard(db, cardId, values);
    }

    public int updateCourse(SQLiteDatabase db, long cardId, String course, long updatedAt) {
        ContentValues values = new ContentValues();
        values.put("subject", course);
        values.put("updated_at", updatedAt);
        return updateCard(db, cardId, values);
    }

    public int updateDeadline(
            SQLiteDatabase db,
            long cardId,
            long deadline,
            long latestStart,
            long updatedAt
    ) {
        ContentValues values = new ContentValues();
        values.put("deadline_time", deadline);
        values.put("latest_start_time", latestStart);
        values.put("updated_at", updatedAt);
        return updateCard(db, cardId, values);
    }

    public int updateEstimatedDuration(
            SQLiteDatabase db,
            long cardId,
            int estimatedDurationMinutes,
            long latestStart,
            long updatedAt
    ) {
        ContentValues values = new ContentValues();
        values.put("estimated_duration_minutes", estimatedDurationMinutes);
        values.put("latest_start_time", latestStart);
        values.put("updated_at", updatedAt);
        return updateCard(db, cardId, values);
    }

    private int updateCard(SQLiteDatabase db, long cardId, ContentValues values) {
        return db.update(
                DBHelper.TABLE_LEARNING_CARD,
                values,
                "id=?",
                new String[]{String.valueOf(cardId)}
        );
    }

    public int updatePlanWindow(
            SQLiteDatabase db,
            long cardId,
            long plannedStartTime,
            long plannedEndTime,
            long latestStartTime,
            long updatedAt
    ) {
        ContentValues values = new ContentValues();
        values.put("planned_start_time", plannedStartTime);
        values.put("planned_end_time", plannedEndTime);
        values.put("latest_start_time", latestStartTime);
        values.put("updated_at", updatedAt);
        return db.update(
                DBHelper.TABLE_LEARNING_CARD,
                values,
                "id=?",
                new String[]{String.valueOf(cardId)}
        );
    }

    public int updateExpiredActiveTasksToEnded(SQLiteDatabase db, long now, long updatedAt) {
        ContentValues values = new ContentValues();
        values.put("status", TaskStatus.ENDED);
        values.put("updated_at", updatedAt);
        return db.update(
                DBHelper.TABLE_LEARNING_CARD,
                values,
                "deadline_time<=? AND status IN (?,?)",
                new String[]{
                        String.valueOf(now),
                        TaskStatus.TODO,
                        TaskStatus.DOING
                }
        );
    }

    private LearningActionCard readCard(Cursor cursor) {
        long deadline = cursor.getLong(cursor.getColumnIndexOrThrow("deadline_time"));
        return new LearningActionCard(
                cursor.getLong(cursor.getColumnIndexOrThrow("id")),
                cursor.getString(cursor.getColumnIndexOrThrow("title")),
                cursor.getString(cursor.getColumnIndexOrThrow("subject")),
                readLatestStartTime(cursor, deadline),
                deadline,
                cursor.getString(cursor.getColumnIndexOrThrow("status")),
                readOptionalString(cursor, "source_type"),
                readOptionalString(cursor, "evidence_text"),
                readOptionalString(cursor, "ai_inference"),
                readOptionalString(cursor, "submit_entry"),
                readOptionalString(cursor, "clarification_notes"),
                readOptionalString(cursor, "confidence_json"),
                readOptionalString(cursor, "materials_json"),
                readOptionalString(cursor, "urgency"),
                cursor.getLong(cursor.getColumnIndexOrThrow("created_at")),
                cursor.getLong(cursor.getColumnIndexOrThrow("updated_at")),
                readOptionalInteger(cursor, "estimated_duration_minutes"),
                readOptionalLong(cursor, "planned_start_time"),
                readOptionalLong(cursor, "planned_end_time"),
                readOptionalLong(cursor, "last_progress_at"),
                readOptionalLong(cursor, "completed_at")
        );
    }

    private long readLatestStartTime(Cursor cursor, long fallbackDeadline) {
        int columnIndex = cursor.getColumnIndex("latest_start_time");
        if (columnIndex == -1 || cursor.isNull(columnIndex)) {
            return fallbackDeadline;
        }
        return cursor.getLong(columnIndex);
    }

    private String readOptionalString(Cursor cursor, String columnName) {
        int columnIndex = cursor.getColumnIndex(columnName);
        if (columnIndex == -1 || cursor.isNull(columnIndex)) {
            return "";
        }
        return cursor.getString(columnIndex);
    }

    private Integer readOptionalInteger(Cursor cursor, String columnName) {
        int columnIndex = cursor.getColumnIndex(columnName);
        if (columnIndex == -1 || cursor.isNull(columnIndex)) {
            return null;
        }
        return cursor.getInt(columnIndex);
    }

    private Long readOptionalLong(Cursor cursor, String columnName) {
        int columnIndex = cursor.getColumnIndex(columnName);
        if (columnIndex == -1 || cursor.isNull(columnIndex)) {
            return null;
        }
        return cursor.getLong(columnIndex);
    }
}
