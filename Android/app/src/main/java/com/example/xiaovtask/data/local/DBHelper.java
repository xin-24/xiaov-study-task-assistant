package com.example.xiaovtask.data.local;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

public class DBHelper extends SQLiteOpenHelper {
    private static final String DATABASE_NAME = "xiaov_task.db";
    private static final int DATABASE_VERSION = 13;

    public static final String TABLE_LEARNING_CARD = "learning_card";
    public static final String TABLE_SUB_TASK = "sub_task";
    public static final String TABLE_REMINDER = "reminder";
    public static final String TABLE_CHAT_MESSAGE = "chat_message";
    public static final String TABLE_USER_PROFILE = "user_profile";
    public static final String TABLE_FOCUS_SESSION = "focus_session";
    public static final String TABLE_TASK_OPERATION = "task_operation";
    public static final String TABLE_STUDY_PLAN_BLOCK = "study_plan_block";

    public DBHelper(Context context) {
        super(context.getApplicationContext(), DATABASE_NAME, null, DATABASE_VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        createLearningCardTable(db);
        createSubTaskTable(db);
        createReminderTable(db);
        createChatMessageTable(db);
        createUserProfileTable(db);
        createFocusSessionTable(db);
        createTaskOperationTable(db);
        createStudyPlanBlockTable(db);
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        if (oldVersion < 3) {
            createChatMessageTable(db);
        }
        if (oldVersion < 4) {
            db.execSQL("ALTER TABLE " + TABLE_LEARNING_CARD + " ADD COLUMN latest_start_time INTEGER");
            db.execSQL("UPDATE " + TABLE_LEARNING_CARD
                    + " SET latest_start_time = deadline_time WHERE latest_start_time IS NULL");
        }
        if (oldVersion < 5) {
            db.execSQL("ALTER TABLE " + TABLE_LEARNING_CARD + " ADD COLUMN source_type TEXT");
            db.execSQL("ALTER TABLE " + TABLE_LEARNING_CARD + " ADD COLUMN evidence_text TEXT");
            db.execSQL("ALTER TABLE " + TABLE_LEARNING_CARD + " ADD COLUMN ai_inference TEXT");
        }
        if (oldVersion < 6) {
            db.execSQL("ALTER TABLE " + TABLE_LEARNING_CARD + " ADD COLUMN submit_entry TEXT");
            db.execSQL("ALTER TABLE " + TABLE_LEARNING_CARD + " ADD COLUMN clarification_notes TEXT");
        }
        if (oldVersion < 7) {
            db.execSQL("ALTER TABLE " + TABLE_LEARNING_CARD + " ADD COLUMN confidence_json TEXT");
            db.execSQL("ALTER TABLE " + TABLE_LEARNING_CARD + " ADD COLUMN materials_json TEXT");
            db.execSQL("ALTER TABLE " + TABLE_LEARNING_CARD + " ADD COLUMN urgency TEXT");
        }
        if (oldVersion < 8) {
            createUserProfileTable(db);
        }
        if (oldVersion < 9) {
            db.execSQL("ALTER TABLE " + TABLE_LEARNING_CARD
                    + " ADD COLUMN estimated_duration_minutes INTEGER");
            db.execSQL("ALTER TABLE " + TABLE_LEARNING_CARD
                    + " ADD COLUMN planned_start_time INTEGER");
            db.execSQL("ALTER TABLE " + TABLE_LEARNING_CARD
                    + " ADD COLUMN planned_end_time INTEGER");
            db.execSQL("ALTER TABLE " + TABLE_LEARNING_CARD
                    + " ADD COLUMN last_progress_at INTEGER");
        }
        if (oldVersion < 10) {
            db.execSQL("ALTER TABLE " + TABLE_LEARNING_CARD + " ADD COLUMN completed_at INTEGER");
            createFocusSessionTable(db);
        }
        if (oldVersion >= 3 && oldVersion < 11) {
            db.execSQL("ALTER TABLE " + TABLE_CHAT_MESSAGE
                    + " ADD COLUMN status TEXT NOT NULL DEFAULT 'success'");
            db.execSQL("ALTER TABLE " + TABLE_CHAT_MESSAGE + " ADD COLUMN request_id TEXT");
            db.execSQL("ALTER TABLE " + TABLE_CHAT_MESSAGE + " ADD COLUMN error_message TEXT");
        }
        if (oldVersion < 12) {
            createTaskOperationTable(db);
        }
        if (oldVersion < 13) {
            createStudyPlanBlockTable(db);
        }
    }

    private void createLearningCardTable(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE " + TABLE_LEARNING_CARD + " ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "title TEXT NOT NULL,"
                + "subject TEXT,"
                + "latest_start_time INTEGER,"
                + "deadline_time INTEGER,"
                + "status TEXT NOT NULL,"
                + "source_type TEXT,"
                + "evidence_text TEXT,"
                + "ai_inference TEXT,"
                + "submit_entry TEXT,"
                + "clarification_notes TEXT,"
                + "confidence_json TEXT,"
                + "materials_json TEXT,"
                + "urgency TEXT,"
                + "estimated_duration_minutes INTEGER,"
                + "planned_start_time INTEGER,"
                + "planned_end_time INTEGER,"
                + "last_progress_at INTEGER,"
                + "completed_at INTEGER,"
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
                + "status TEXT NOT NULL DEFAULT 'success',"
                + "request_id TEXT,"
                + "error_message TEXT,"
                + "created_at INTEGER NOT NULL,"
                + "updated_at INTEGER NOT NULL"
                + ")");
    }

    private void createUserProfileTable(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE IF NOT EXISTS " + TABLE_USER_PROFILE + " ("
                + "id INTEGER PRIMARY KEY,"
                + "name TEXT,"
                + "major TEXT,"
                + "grade TEXT,"
                + "task_preference TEXT,"
                + "notes TEXT,"
                + "created_at INTEGER NOT NULL,"
                + "updated_at INTEGER NOT NULL"
                + ")");
    }

    /**
     * 专注会话独立于界面倒计时保存。暂停字段用于在进程恢复后继续准确计算。
     */
    private void createFocusSessionTable(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE IF NOT EXISTS " + TABLE_FOCUS_SESSION + " ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "card_id INTEGER NOT NULL,"
                + "start_time INTEGER NOT NULL,"
                + "end_time INTEGER,"
                + "planned_minutes INTEGER NOT NULL,"
                + "actual_minutes INTEGER NOT NULL DEFAULT 0,"
                + "status TEXT NOT NULL,"
                + "pause_started_at INTEGER,"
                + "paused_duration_millis INTEGER NOT NULL DEFAULT 0"
                + ")");
    }

    /** FC幂等记录与业务数据写入同一事务，进程重启后仍能识别重复操作。 */
    private void createTaskOperationTable(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE IF NOT EXISTS " + TABLE_TASK_OPERATION + " ("
                + "operation_id TEXT PRIMARY KEY,"
                + "action_type TEXT NOT NULL,"
                + "target_id INTEGER NOT NULL DEFAULT 0,"
                + "result_value INTEGER NOT NULL DEFAULT 0,"
                + "result_message TEXT,"
                + "created_at INTEGER NOT NULL,"
                + "updated_at INTEGER NOT NULL"
                + ")");
    }

    /** 一个任务可拥有多个独立计划块，避免把整日安排压缩成单个起止时间。 */
    private void createStudyPlanBlockTable(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE IF NOT EXISTS " + TABLE_STUDY_PLAN_BLOCK + " ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "card_id INTEGER NOT NULL,"
                + "planned_start INTEGER NOT NULL,"
                + "planned_end INTEGER NOT NULL,"
                + "planned_minutes INTEGER NOT NULL,"
                + "status TEXT NOT NULL,"
                + "sort_order INTEGER NOT NULL,"
                + "operation_id TEXT,"
                + "created_at INTEGER NOT NULL,"
                + "updated_at INTEGER NOT NULL"
                + ")");
    }
}
