package com.example.xiaovtask.data.local;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

public class DBHelper extends SQLiteOpenHelper {
    private static final String DATABASE_NAME = "xiaov_task.db";
    private static final int DATABASE_VERSION = 2;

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
                + "title TEXT NOT NULL,"
                + "subject TEXT,"
                + "deadline_time INTEGER,"
                + "status TEXT NOT NULL,"
                + "created_at INTEGER NOT NULL,"
                + "updated_at INTEGER NOT NULL"
                + ")");
        db.execSQL("CREATE TABLE " + TABLE_SUB_TASK + " ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "card_id INTEGER NOT NULL,"
                + "title TEXT NOT NULL,"
                + "status TEXT NOT NULL,"
                + "sort_order INTEGER NOT NULL"
                + ")");
        db.execSQL("CREATE TABLE " + TABLE_REMINDER + " ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "card_id INTEGER NOT NULL,"
                + "title TEXT NOT NULL,"
                + "remind_time INTEGER NOT NULL,"
                + "remind_type TEXT NOT NULL,"
                + "status TEXT NOT NULL,"
                + "external_event_id TEXT,"
                + "external_source TEXT"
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
