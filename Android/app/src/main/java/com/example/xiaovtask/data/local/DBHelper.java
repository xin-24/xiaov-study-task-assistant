package com.example.xiaovtask.data.local;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

public class DBHelper extends SQLiteOpenHelper {
    private static final String DATABASE_NAME = "xiaov_task.db";
    private static final int DATABASE_VERSION = 1;

    public static final String TABLE_LEARNING_CARD = "learning_card";
    public static final String TABLE_SUB_TASK = "sub_task";
    public static final String TABLE_REMINDER = "reminder";

    public DBHelper(Context context) {
        super(context.getApplicationContext(), DATABASE_NAME, null, DATABASE_VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE " + TABLE_LEARNING_CARD + " ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "source_evidence_id TEXT,"
                + "course TEXT,"
                + "title TEXT NOT NULL,"
                + "deadline INTEGER NOT NULL,"
                + "materials_json TEXT,"
                + "entry_url TEXT,"
                + "confidence_course REAL,"
                + "confidence_task REAL,"
                + "confidence_deadline REAL,"
                + "confidence_materials REAL,"
                + "confidence_entry REAL,"
                + "reminder_before_hours_json TEXT,"
                + "same_day_voice INTEGER DEFAULT 0,"
                + "status TEXT NOT NULL,"
                + "created_at INTEGER NOT NULL,"
                + "updated_at INTEGER NOT NULL"
                + ")");

        db.execSQL("CREATE TABLE " + TABLE_SUB_TASK + " ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "card_id INTEGER NOT NULL,"
                + "title TEXT NOT NULL,"
                + "status TEXT NOT NULL,"
                + "sort_order INTEGER NOT NULL,"
                + "FOREIGN KEY(card_id) REFERENCES " + TABLE_LEARNING_CARD + "(id)"
                + ")");

        db.execSQL("CREATE TABLE " + TABLE_REMINDER + " ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "card_id INTEGER NOT NULL,"
                + "title TEXT NOT NULL,"
                + "remind_time INTEGER NOT NULL,"
                + "remind_type TEXT NOT NULL,"
                + "status TEXT NOT NULL,"
                + "external_event_id TEXT,"
                + "external_source TEXT,"
                + "FOREIGN KEY(card_id) REFERENCES " + TABLE_LEARNING_CARD + "(id)"
                + ")");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        db.execSQL("DROP TABLE IF EXISTS " + TABLE_REMINDER);
        db.execSQL("DROP TABLE IF EXISTS " + TABLE_SUB_TASK);
        db.execSQL("DROP TABLE IF EXISTS " + TABLE_LEARNING_CARD);
        onCreate(db);
    }
}
