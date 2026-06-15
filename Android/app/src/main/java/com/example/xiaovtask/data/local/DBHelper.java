package com.example.xiaovtask.data.local;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

public class DBHelper extends SQLiteOpenHelper {
    private static final String DATABASE_NAME = "xiaov_task.db";
    private static final int DATABASE_VERSION = 3;

    public static final String TABLE_LEARNING_CARD = "learning_card";
    public static final String TABLE_SUB_TASK = "sub_task";
    public static final String TABLE_REMINDER = "reminder";
    public static final String TABLE_CHAT_MESSAGE = "chat_message";

    public DBHelper(Context context) {
        super(context.getApplicationContext(), DATABASE_NAME, null, DATABASE_VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        createLearningCardTable(db);
        createSubTaskTable(db);
        createReminderTable(db);
        createChatMessageTable(db);
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        if (oldVersion < 3) {
            createChatMessageTable(db);
        }
    }

    private void createLearningCardTable(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE " + TABLE_LEARNING_CARD + " ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "title TEXT NOT NULL,"
                + "subject TEXT,"
                + "deadline_time INTEGER,"
                + "status TEXT NOT NULL,"
                + "created_at INTEGER NOT NULL,"
                + "updated_at INTEGER NOT NULL"
                + ")");
    }

    private void createSubTaskTable(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE " + TABLE_SUB_TASK + " ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "card_id INTEGER NOT NULL,"
                + "title TEXT NOT NULL,"
                + "status TEXT NOT NULL,"
                + "sort_order INTEGER NOT NULL"
                + ")");
    }

    private void createReminderTable(SQLiteDatabase db) {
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

    private void createChatMessageTable(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE IF NOT EXISTS " + TABLE_CHAT_MESSAGE + " ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "role TEXT NOT NULL,"
                + "content TEXT NOT NULL,"
                + "created_at INTEGER NOT NULL,"
                + "updated_at INTEGER NOT NULL"
                + ")");
    }
}
