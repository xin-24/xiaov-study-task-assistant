package com.example.xiaovtask.data.local;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.example.xiaovtask.model.ConfidenceScore;
import com.example.xiaovtask.model.LearningActionCard;
import com.example.xiaovtask.model.ReminderPolicy;
import com.example.xiaovtask.util.JsonUtil;

import org.json.JSONException;

import java.util.ArrayList;
import java.util.List;

public class TaskDao {
    public long insertCard(SQLiteDatabase db, LearningActionCard card) {
        ContentValues values = new ContentValues();
        values.put("source_evidence_id", card.getSourceEvidenceId());
        values.put("course", card.getCourse());
        values.put("title", card.getTitle());
        values.put("deadline", card.getDeadline());
        values.put("materials_json", JsonUtil.stringListToJson(card.getMaterials()));
        values.put("entry_url", card.getEntryUrl());
        putConfidence(values, card.getConfidenceScore());
        putReminderPolicy(values, card.getReminderPolicy());
        values.put("status", card.getStatus());
        values.put("created_at", card.getCreatedAt());
        values.put("updated_at", card.getUpdatedAt());
        return db.insertOrThrow(DBHelper.TABLE_LEARNING_CARD, null, values);
    }

    public List<LearningActionCard> getAllCards(SQLiteDatabase db) throws JSONException {
        List<LearningActionCard> cards = new ArrayList<>();
        try (Cursor cursor = db.query(
                DBHelper.TABLE_LEARNING_CARD,
                null,
                null,
                null,
                null,
                null,
                "deadline ASC"
        )) {
            while (cursor.moveToNext()) {
                cards.add(readCard(cursor));
            }
        }
        return cards;
    }

    public LearningActionCard getCardById(SQLiteDatabase db, long cardId) throws JSONException {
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

    public void deleteCard(SQLiteDatabase db, long cardId) {
        db.delete(DBHelper.TABLE_LEARNING_CARD, "id=?", new String[]{String.valueOf(cardId)});
    }

    public void updateStatus(SQLiteDatabase db, long cardId, String status, long updatedAt) {
        ContentValues values = new ContentValues();
        values.put("status", status);
        values.put("updated_at", updatedAt);
        db.update(DBHelper.TABLE_LEARNING_CARD, values, "id=?", new String[]{String.valueOf(cardId)});
    }

    private void putConfidence(ContentValues values, ConfidenceScore score) {
        if (score == null) {
            return;
        }
        values.put("confidence_course", score.getCourse());
        values.put("confidence_task", score.getTask());
        values.put("confidence_deadline", score.getDeadline());
        values.put("confidence_materials", score.getMaterials());
        values.put("confidence_entry", score.getEntry());
    }

    private void putReminderPolicy(ContentValues values, ReminderPolicy policy) {
        if (policy == null) {
            values.put("reminder_before_hours_json", JsonUtil.intListToJson(null));
            values.put("same_day_voice", 0);
            return;
        }
        values.put("reminder_before_hours_json", JsonUtil.intListToJson(policy.getBeforeHours()));
        values.put("same_day_voice", policy.isSameDayVoice() ? 1 : 0);
    }

    private LearningActionCard readCard(Cursor cursor) throws JSONException {
        LearningActionCard card = new LearningActionCard();
        card.setId(cursor.getLong(cursor.getColumnIndexOrThrow("id")));
        card.setSourceEvidenceId(cursor.getString(cursor.getColumnIndexOrThrow("source_evidence_id")));
        card.setCourse(cursor.getString(cursor.getColumnIndexOrThrow("course")));
        card.setTitle(cursor.getString(cursor.getColumnIndexOrThrow("title")));
        card.setDeadline(cursor.getLong(cursor.getColumnIndexOrThrow("deadline")));
        card.setMaterials(JsonUtil.jsonToStringList(cursor.getString(cursor.getColumnIndexOrThrow("materials_json"))));
        card.setEntryUrl(cursor.getString(cursor.getColumnIndexOrThrow("entry_url")));
        card.setConfidenceScore(new ConfidenceScore(
                cursor.getDouble(cursor.getColumnIndexOrThrow("confidence_course")),
                cursor.getDouble(cursor.getColumnIndexOrThrow("confidence_task")),
                cursor.getDouble(cursor.getColumnIndexOrThrow("confidence_deadline")),
                cursor.getDouble(cursor.getColumnIndexOrThrow("confidence_materials")),
                cursor.getDouble(cursor.getColumnIndexOrThrow("confidence_entry"))
        ));
        card.setReminderPolicy(new ReminderPolicy(
                JsonUtil.jsonToIntList(cursor.getString(cursor.getColumnIndexOrThrow("reminder_before_hours_json"))),
                cursor.getInt(cursor.getColumnIndexOrThrow("same_day_voice")) == 1
        ));
        card.setStatus(cursor.getString(cursor.getColumnIndexOrThrow("status")));
        card.setCreatedAt(cursor.getLong(cursor.getColumnIndexOrThrow("created_at")));
        card.setUpdatedAt(cursor.getLong(cursor.getColumnIndexOrThrow("updated_at")));
        return card;
    }
}
