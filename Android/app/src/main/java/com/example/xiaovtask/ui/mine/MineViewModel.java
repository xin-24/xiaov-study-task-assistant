package com.example.xiaovtask.ui.mine;

import android.content.Context;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.example.xiaovtask.BuildConfig;
import com.example.xiaovtask.R;
import com.example.xiaovtask.util.PermissionUtil;

public class MineViewModel {
    private final Context appContext;
    private final MutableLiveData<String> mineInfo = new MutableLiveData<>();

    public MineViewModel(Context context) {
        this.appContext = context.getApplicationContext();
    }

    public LiveData<String> getMineInfo() {
        return mineInfo;
    }

    public void loadInfo() {
        String notificationStatus = PermissionUtil.hasPostNotificationPermission(appContext)
                ? appContext.getString(R.string.permission_granted)
                : appContext.getString(R.string.permission_denied);
        String exactAlarmStatus = PermissionUtil.canScheduleExactAlarms(appContext)
                ? appContext.getString(R.string.permission_granted)
                : appContext.getString(R.string.permission_denied);
        String info = appContext.getString(
                R.string.mine_info_format,
                appContext.getString(R.string.app_name),
                BuildConfig.VERSION_NAME,
                notificationStatus,
                exactAlarmStatus
        );
        mineInfo.setValue(info);
    }
}
