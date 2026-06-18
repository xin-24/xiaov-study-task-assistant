package com.example.xiaovtask.data.local;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.example.xiaovtask.model.UserProfile;

/**
 * 用户档案 DAO，本地仅维护一条记录（id=1）。
 * 所有方法均为同步调用，调用方需确保在 diskIO 线程执行。
 */
public class UserProfileDao {

    private static final long SINGLETON_ID = 1L;

    /**
     * 插入或更新用户档案。若 id=1 已存在则替换。
     */
    public long insertOrUpdate(SQLiteDatabase db, UserProfile profile) {
        ContentValues values = new ContentValues();
        values.put("id", SINGLETON_ID);
        values.put("name", profile.getName());
        values.put("major", profile.getMajor());
        values.put("grade", profile.getGrade());
        values.put("task_preference", profile.getTaskPreference());
        values.put("notes", profile.getNotes());
        values.put("created_at", profile.getCreatedAt());
        values.put("updated_at", profile.getUpdatedAt());
        return db.insertWithOnConflict(
                DBHelper.TABLE_USER_PROFILE, null, values,
                SQLiteDatabase.CONFLICT_REPLACE
        );
    }

    /**
     * 查询用户档案，无记录时返回 null。
     */
    public UserProfile queryProfile(SQLiteDatabase db) {
        try (Cursor cursor = db.query(
                DBHelper.TABLE_USER_PROFILE,
                null,
                "id=?",
                new String[]{String.valueOf(SINGLETON_ID)},
                null, null, null
        )) {
            if (cursor.moveToFirst()) {
                return readProfile(cursor);
            }
        }
        return null;
    }

    private UserProfile readProfile(Cursor cursor) {
        return new UserProfile(
                cursor.getLong(cursor.getColumnIndexOrThrow("id")),
                cursor.getString(cursor.getColumnIndexOrThrow("name")),
                cursor.getString(cursor.getColumnIndexOrThrow("major")),
                cursor.getString(cursor.getColumnIndexOrThrow("grade")),
                cursor.getString(cursor.getColumnIndexOrThrow("task_preference")),
                cursor.getString(cursor.getColumnIndexOrThrow("notes")),
                cursor.getLong(cursor.getColumnIndexOrThrow("created_at")),
                cursor.getLong(cursor.getColumnIndexOrThrow("updated_at"))
        );
    }
}
