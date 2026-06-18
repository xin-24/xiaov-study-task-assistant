package com.example.xiaovtask.repository;

import android.database.sqlite.SQLiteDatabase;

import com.example.xiaovtask.common.AppCallback;
import com.example.xiaovtask.common.AppResult;
import com.example.xiaovtask.data.local.DBHelper;
import com.example.xiaovtask.data.local.UserProfileDao;
import com.example.xiaovtask.model.UserProfile;
import com.example.xiaovtask.util.AppExecutors;

/**
 * 基于 SQLite 的用户档案仓库实现。
 * 本地仅保存一条记录，通过 insertWithOnConflict(REPLACE) 实现 upsert。
 */
public class SqliteUserProfileRepository implements UserProfileRepository {
    private final DBHelper dbHelper;
    private final UserProfileDao userProfileDao;
    private final AppExecutors appExecutors;

    public SqliteUserProfileRepository(
            DBHelper dbHelper,
            UserProfileDao userProfileDao,
            AppExecutors appExecutors
    ) {
        this.dbHelper = dbHelper;
        this.userProfileDao = userProfileDao;
        this.appExecutors = appExecutors;
    }

    @Override
    public void getProfile(AppCallback<UserProfile> callback) {
        appExecutors.mainThread(() -> callback.onResult(AppResult.loading()));
        appExecutors.diskIO(() -> {
            try {
                SQLiteDatabase db = dbHelper.getReadableDatabase();
                UserProfile profile = userProfileDao.queryProfile(db);
                if (profile == null) {
                    appExecutors.mainThread(() ->
                            callback.onResult(AppResult.empty("还没有填写个人信息"))
                    );
                    return;
                }
                appExecutors.mainThread(() ->
                        callback.onResult(AppResult.success(profile))
                );
            } catch (Exception exception) {
                appExecutors.mainThread(() ->
                        callback.onResult(AppResult.error("读取个人信息失败", exception))
                );
            }
        });
    }

    @Override
    public void saveProfile(UserProfile profile, AppCallback<UserProfile> callback) {
        appExecutors.mainThread(() -> callback.onResult(AppResult.loading()));
        appExecutors.diskIO(() -> {
            try {
                SQLiteDatabase db = dbHelper.getWritableDatabase();
                long now = System.currentTimeMillis();
                if (profile.getCreatedAt() <= 0) {
                    profile.setCreatedAt(now);
                }
                profile.setUpdatedAt(now);
                userProfileDao.insertOrUpdate(db, profile);

                UserProfile saved = userProfileDao.queryProfile(db);
                appExecutors.mainThread(() ->
                        callback.onResult(AppResult.success(saved))
                );
            } catch (Exception exception) {
                appExecutors.mainThread(() ->
                        callback.onResult(AppResult.error("保存个人信息失败", exception))
                );
            }
        });
    }
}
