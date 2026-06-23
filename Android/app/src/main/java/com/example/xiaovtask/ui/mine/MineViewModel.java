package com.example.xiaovtask.ui.mine;

import android.content.Context;
import android.util.Log;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.example.xiaovtask.BuildConfig;
import com.example.xiaovtask.R;
import com.example.xiaovtask.common.AppResult;
import com.example.xiaovtask.constant.AppConstants;
import com.example.xiaovtask.di.ServiceLocator;
import com.example.xiaovtask.model.UserProfile;
import com.example.xiaovtask.repository.UserProfileRepository;
import com.example.xiaovtask.util.PermissionUtil;

public class MineViewModel {
    private final Context appContext;
    private final UserProfileRepository userProfileRepository;
    private final MutableLiveData<String> mineInfo = new MutableLiveData<>();
    private final MutableLiveData<UserProfile> profileData = new MutableLiveData<>();
    private final MutableLiveData<String> saveMessage = new MutableLiveData<>();
    private final MutableLiveData<String> errorMessage = new MutableLiveData<>();

    public MineViewModel(Context context) {
        this.appContext = context.getApplicationContext();
        this.userProfileRepository = ServiceLocator.provideUserProfileRepository();
    }

    public LiveData<String> getMineInfo() {
        return mineInfo;
    }

    public LiveData<UserProfile> getProfileData() {
        return profileData;
    }

    public LiveData<String> getSaveMessage() {
        return saveMessage;
    }

    public LiveData<String> getErrorMessage() {
        return errorMessage;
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

    /**
     * 从数据库加载用户档案。
     */
    public void loadProfile() {
        userProfileRepository.getProfile(result -> {
            if (result.getStatus() == AppResult.Status.SUCCESS) {
                profileData.setValue(result.getData());
            } else if (result.getStatus() == AppResult.Status.EMPTY) {
                // 尚未填写档案，显示默认空状态
                profileData.setValue(null);
            } else {
                // 数据库查询失败，提示用户
                Log.e(AppConstants.TAG, "loadProfile failed", result.getThrowable());
                String msg = result.getMessage() != null
                        ? result.getMessage()
                        : appContext.getString(R.string.mine_profile_load_error);
                errorMessage.setValue(msg);
                profileData.setValue(null);
            }
        });
    }

    /**
     * 保存用户档案到数据库。
     */
    public void saveProfile(UserProfile profile) {
        userProfileRepository.saveProfile(profile, result -> {
            if (result.getStatus() == AppResult.Status.SUCCESS) {
                profileData.setValue(result.getData());
                saveMessage.setValue(appContext.getString(R.string.mine_profile_save_success));
            } else {
                String msg = result.getMessage() != null
                        ? result.getMessage()
                        : appContext.getString(R.string.mine_profile_save_error);
                saveMessage.setValue(msg);
            }
        });
    }

    /**
     * 根据 preference 值获取显示文案。
     */
    public String getPreferenceDisplay(String preference) {
        if (preference == null) {
            return appContext.getString(R.string.mine_profile_empty_preference);
        }
        switch (preference) {
            case UserProfile.PREF_GENERAL:
                return appContext.getString(R.string.mine_profile_pref_general);
            case UserProfile.PREF_COMPETITION:
                return appContext.getString(R.string.mine_profile_pref_competition);
            case UserProfile.PREF_MIXED:
                return appContext.getString(R.string.mine_profile_pref_mixed);
            default:
                return appContext.getString(R.string.mine_profile_empty_preference);
        }
    }

    /**
     * 获取所有年级选项。
     */
    public String[] getGradeOptions() {
        return appContext.getResources().getStringArray(R.array.grade_options);
    }

    /**
     * 获取所有偏好选项的值。
     */
    public String[] getPreferenceValues() {
        return appContext.getResources().getStringArray(R.array.preference_values);
    }

    /**
     * 获取偏好选项的显示文案。
     */
    public String[] getPreferenceOptions() {
        return appContext.getResources().getStringArray(R.array.preference_options);
    }
}
