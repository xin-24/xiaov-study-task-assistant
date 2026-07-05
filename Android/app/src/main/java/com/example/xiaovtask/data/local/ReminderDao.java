package com.example.xiaovtask.data.local;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.example.xiaovtask.constant.ReminderStatus;
import com.example.xiaovtask.model.Reminder;

import java.util.ArrayList;
import java.util.List;

public class ReminderDao {
    public long insertReminder(SQLiteDatabase db, Reminder reminder) {
        ContentValues values = new ContentValues();
        values.put("card_id", reminder.getCardId());
        values.put("title", reminder.getTitle());
        values.put("remind_time", reminder.getRemindTime());
        values.put("remind_type", reminder.getRemindType());
        values.put("status", reminder.getStatus());
        values.put("external_event_id", reminder.getExternalEventId());
        values.put("external_source", reminder.getExternalSource());
        return db.insertOrThrow(DBHelper.TABLE_REMINDER, null, values);
    }

    public void updateExternalInfo(SQLiteDatabase db, long reminderId, String externalEventId, String externalSource) {
        ContentValues values = new ContentValues();
        values.put("external_event_id", externalEventId);
        values.put("external_source", externalSource);
        db.update(DBHelper.TABLE_REMINDER, values, "id=?", new String[]{String.valueOf(reminderId)});
    }

    public Reminder getReminderById(SQLiteDatabase db, long reminderId) {
        try (Cursor cursor = db.query(
                DBHelper.TABLE_REMINDER,
                null,
                "id=?",
                new String[]{String.valueOf(reminderId)},
                null,
                null,
                null
        )) {
            if (cursor.moveToFirst()) {
                return readReminder(cursor);
            }
            return null;
        }
    }

    public List<Reminder> getPendingReminders(SQLiteDatabase db) {
        List<Reminder> reminders = new ArrayList<>();
        try (Cursor cursor = db.query(
                DBHelper.TABLE_REMINDER,
                null,
                "status=?",
                new String[]{ReminderStatus.PENDING},
                null,
                null,
                "remind_time ASC"
        )) {
            while (cursor.moveToNext()) {
                reminders.add(readReminder(cursor));
            }
        }
        return reminders;
    }

    public int markReminderFired(SQLiteDatabase db, long reminderId) {
        ContentValues values = new ContentValues();
        values.put("status", ReminderStatus.FIRED);
        return db.update(
                DBHelper.TABLE_REMINDER,
                values,
                "id=? AND status=?",
                new String[]{String.valueOf(reminderId), ReminderStatus.PENDING}
        );
    }

    public List<Reminder> getRemindersByCardId(SQLiteDatabase db, long cardId) {
        List<Reminder> reminders = new ArrayList<>();
        try (Cursor cursor = db.query(
                DBHelper.TABLE_REMINDER,
                null,
                "card_id=?",
                new String[]{String.valueOf(cardId)},
                null,
                null,
                "remind_time ASC"
        )) {
            while (cursor.moveToNext()) {
                reminders.add(readReminder(cursor));
            }
        }
        return reminders;
    }

    public List<Reminder> getPlanStartReminders(SQLiteDatabase db, long cardId) {
        List<Reminder> reminders = new ArrayList<>();
        try (Cursor cursor = db.query(
                DBHelper.TABLE_REMINDER,
                null,
                "card_id=? AND remind_type LIKE ?",
                new String[]{String.valueOf(cardId), "PLAN_START%"},
                null,
                null,
                "remind_time ASC"
        )) {
            while (cursor.moveToNext()) {
                reminders.add(readReminder(cursor));
            }
        }
        return reminders;
    }

    public List<Reminder> getPendingDeadlineReminders(SQLiteDatabase db, long cardId) {
        List<Reminder> reminders = new ArrayList<>();
        try (Cursor cursor = db.query(
                DBHelper.TABLE_REMINDER,
                null,
                "card_id=? AND status=? AND remind_type NOT LIKE ?",
                new String[]{String.valueOf(cardId), ReminderStatus.PENDING, "PLAN_START%"},
                null,
                null,
                "remind_time ASC"
        )) {
            while (cursor.moveToNext()) {
                reminders.add(readReminder(cursor));
            }
        }
        return reminders;
    }

    public int updateTitleByCardId(SQLiteDatabase db, long cardId, String title) {
        ContentValues values = new ContentValues();
        values.put("title", title);
        return db.update(
                DBHelper.TABLE_REMINDER,
                values,
                "card_id=?",
                new String[]{String.valueOf(cardId)}
        );
    }

    public int updateReminderTime(SQLiteDatabase db, long reminderId, long remindTime) {
        ContentValues values = new ContentValues();
        values.put("remind_time", remindTime);
        values.putNull("external_event_id");
        values.putNull("external_source");
        return db.update(
                DBHelper.TABLE_REMINDER,
                values,
                "id=?",
                new String[]{String.valueOf(reminderId)}
        );
    }

    public int deleteReminderById(SQLiteDatabase db, long reminderId) {
        return db.delete(
                DBHelper.TABLE_REMINDER,
                "id=?",
                new String[]{String.valueOf(reminderId)}
        );
    }

    public void deletePlanStartReminders(SQLiteDatabase db, long cardId) {
        db.delete(
                DBHelper.TABLE_REMINDER,
                "card_id=? AND remind_type LIKE ?",
                new String[]{String.valueOf(cardId), "PLAN_START%"}
        );
    }

    public List<Reminder> getAllReminders(SQLiteDatabase db) {
        List<Reminder> reminders = new ArrayList<>();
        try (Cursor cursor = db.query(
                DBHelper.TABLE_REMINDER,
                null,
                null,
                null,
                null,
                null,
                "remind_time ASC"
        )) {
            while (cursor.moveToNext()) {
                reminders.add(readReminder(cursor));
            }
        }
        return reminders;
    }

    public void deleteRemindersByCardId(SQLiteDatabase db, long cardId) {
        db.delete(DBHelper.TABLE_REMINDER, "card_id=?", new String[]{String.valueOf(cardId)});
    }

    public int deleteAllReminders(SQLiteDatabase db) {
        return db.delete(DBHelper.TABLE_REMINDER, null, null);
    }

    private Reminder readReminder(Cursor cursor) {
        Reminder reminder = new Reminder();
        reminder.setId(cursor.getLong(cursor.getColumnIndexOrThrow("id")));
        reminder.setCardId(cursor.getLong(cursor.getColumnIndexOrThrow("card_id")));
        reminder.setTitle(cursor.getString(cursor.getColumnIndexOrThrow("title")));
        reminder.setRemindTime(cursor.getLong(cursor.getColumnIndexOrThrow("remind_time")));
        reminder.setRemindType(cursor.getString(cursor.getColumnIndexOrThrow("remind_type")));
        reminder.setStatus(cursor.getString(cursor.getColumnIndexOrThrow("status")));
        reminder.setExternalEventId(cursor.getString(cursor.getColumnIndexOrThrow("external_event_id")));
        reminder.setExternalSource(cursor.getString(cursor.getColumnIndexOrThrow("external_source")));
        return reminder;
    }
}
