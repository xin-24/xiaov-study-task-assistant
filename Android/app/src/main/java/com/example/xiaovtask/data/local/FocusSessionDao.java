package com.example.xiaovtask.data.local;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.example.xiaovtask.constant.FocusSessionStatus;
import com.example.xiaovtask.model.FocusSession;

import java.util.ArrayList;
import java.util.List;

public class FocusSessionDao {
    public long insertSession(SQLiteDatabase db, FocusSession session) {
        ContentValues values = new ContentValues();
        values.put("card_id", session.getCardId());
        values.put("start_time", session.getStartTime());
        values.put("end_time", session.getEndTime());
        values.put("planned_minutes", session.getPlannedMinutes());
        values.put("actual_minutes", session.getActualMinutes());
        values.put("status", session.getStatus());
        values.put("pause_started_at", session.getPauseStartedAt());
        values.put("paused_duration_millis", session.getPausedDurationMillis());
        return db.insertOrThrow(DBHelper.TABLE_FOCUS_SESSION, null, values);
    }

    public FocusSession getSessionById(SQLiteDatabase db, long sessionId) {
        try (Cursor cursor = db.query(
                DBHelper.TABLE_FOCUS_SESSION, null, "id=?", new String[]{String.valueOf(sessionId)},
                null, null, null
        )) {
            return cursor.moveToFirst() ? readSession(cursor) : null;
        }
    }

    public FocusSession getActiveSession(SQLiteDatabase db) {
        try (Cursor cursor = db.query(
                DBHelper.TABLE_FOCUS_SESSION,
                null,
                "status IN (?,?)",
                new String[]{FocusSessionStatus.RUNNING, FocusSessionStatus.PAUSED},
                null,
                null,
                "start_time DESC",
                "1"
        )) {
            return cursor.moveToFirst() ? readSession(cursor) : null;
        }
    }

    public FocusSession getActiveSessionByCardId(SQLiteDatabase db, long cardId) {
        try (Cursor cursor = db.query(
                DBHelper.TABLE_FOCUS_SESSION,
                null,
                "card_id=? AND status IN (?,?)",
                new String[]{
                        String.valueOf(cardId),
                        FocusSessionStatus.RUNNING,
                        FocusSessionStatus.PAUSED
                },
                null,
                null,
                "start_time DESC",
                "1"
        )) {
            return cursor.moveToFirst() ? readSession(cursor) : null;
        }
    }

    public List<FocusSession> queryAllSessions(SQLiteDatabase db) {
        List<FocusSession> sessions = new ArrayList<>();
        try (Cursor cursor = db.query(
                DBHelper.TABLE_FOCUS_SESSION,
                null,
                null,
                null,
                null,
                null,
                "start_time DESC"
        )) {
            while (cursor.moveToNext()) {
                sessions.add(readSession(cursor));
            }
        }
        return sessions;
    }

    public void pauseSession(SQLiteDatabase db, long sessionId, long pausedAt) {
        ContentValues values = new ContentValues();
        values.put("status", FocusSessionStatus.PAUSED);
        values.put("pause_started_at", pausedAt);
        db.update(DBHelper.TABLE_FOCUS_SESSION, values, "id=?", new String[]{String.valueOf(sessionId)});
    }

    public void resumeSession(SQLiteDatabase db, FocusSession session, long resumedAt) {
        long pauseStartedAt = session.getPauseStartedAt() == null ? resumedAt : session.getPauseStartedAt();
        ContentValues values = new ContentValues();
        values.put("status", FocusSessionStatus.RUNNING);
        values.putNull("pause_started_at");
        values.put("paused_duration_millis", session.getPausedDurationMillis() + resumedAt - pauseStartedAt);
        db.update(DBHelper.TABLE_FOCUS_SESSION, values, "id=?", new String[]{String.valueOf(session.getId())});
    }

    public void finishSession(
            SQLiteDatabase db,
            long sessionId,
            long endTime,
            int actualMinutes,
            String status,
            long pausedDurationMillis
    ) {
        ContentValues values = new ContentValues();
        values.put("end_time", endTime);
        values.put("actual_minutes", actualMinutes);
        values.put("status", status);
        values.putNull("pause_started_at");
        values.put("paused_duration_millis", pausedDurationMillis);
        db.update(DBHelper.TABLE_FOCUS_SESSION, values, "id=?", new String[]{String.valueOf(sessionId)});
    }

    public void deleteSessionsByCardId(SQLiteDatabase db, long cardId) {
        db.delete(DBHelper.TABLE_FOCUS_SESSION, "card_id=?", new String[]{String.valueOf(cardId)});
    }

    public int deleteAllSessions(SQLiteDatabase db) {
        return db.delete(DBHelper.TABLE_FOCUS_SESSION, null, null);
    }

    public int sumActualMinutesByCardId(SQLiteDatabase db, long cardId) {
        try (Cursor cursor = db.rawQuery(
                "SELECT COALESCE(SUM(actual_minutes), 0) FROM "
                        + DBHelper.TABLE_FOCUS_SESSION + " WHERE card_id=?",
                new String[]{String.valueOf(cardId)}
        )) {
            return cursor.moveToFirst() ? cursor.getInt(0) : 0;
        }
    }

    private FocusSession readSession(Cursor cursor) {
        return new FocusSession(
                cursor.getLong(cursor.getColumnIndexOrThrow("id")),
                cursor.getLong(cursor.getColumnIndexOrThrow("card_id")),
                cursor.getLong(cursor.getColumnIndexOrThrow("start_time")),
                readOptionalLong(cursor, "end_time"),
                cursor.getInt(cursor.getColumnIndexOrThrow("planned_minutes")),
                cursor.getInt(cursor.getColumnIndexOrThrow("actual_minutes")),
                cursor.getString(cursor.getColumnIndexOrThrow("status")),
                readOptionalLong(cursor, "pause_started_at"),
                cursor.getLong(cursor.getColumnIndexOrThrow("paused_duration_millis"))
        );
    }

    private Long readOptionalLong(Cursor cursor, String column) {
        int index = cursor.getColumnIndex(column);
        return index == -1 || cursor.isNull(index) ? null : cursor.getLong(index);
    }
}
