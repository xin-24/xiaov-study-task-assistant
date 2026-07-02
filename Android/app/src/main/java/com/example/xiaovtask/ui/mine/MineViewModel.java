package com.example.xiaovtask.ui.mine;

import android.Manifest;
import android.content.Context;
import android.net.Uri;
import android.util.Log;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.example.xiaovtask.R;
import com.example.xiaovtask.common.AppResult;
import com.example.xiaovtask.constant.AppConstants;
import com.example.xiaovtask.di.ServiceLocator;
import com.example.xiaovtask.model.ClearLearningDataResult;
import com.example.xiaovtask.model.FocusSession;
import com.example.xiaovtask.model.LearningActionCard;
import com.example.xiaovtask.model.MineLearningStats;
import com.example.xiaovtask.model.ReminderSettingsState;
import com.example.xiaovtask.model.UserProfile;
import com.example.xiaovtask.repository.DataManagementRepository;
import com.example.xiaovtask.repository.FocusRepository;
import com.example.xiaovtask.repository.TaskRepository;
import com.example.xiaovtask.repository.UserProfileRepository;
import com.example.xiaovtask.util.AppExecutors;
import com.example.xiaovtask.util.LearningStatsCalculator;
import com.example.xiaovtask.util.PermissionUtil;

import java.util.Collections;
import java.util.List;

public class MineViewModel {
    private final Context appContext;
    private final UserProfileRepository userProfileRepository;
    private final TaskRepository taskRepository;
    private final FocusRepository focusRepository;
    private final DataManagementRepository dataManagementRepository;
    private final AppExecutors appExecutors;
    private final LearningStatsCalculator learningStatsCalculator;
    private final MutableLiveData<UserProfile> profileData = new MutableLiveData<>();
    private final MutableLiveData<String> saveMessage = new MutableLiveData<>();
    private final MutableLiveData<String> errorMessage = new MutableLiveData<>();
    private final MutableLiveData<AppResult<MineLearningStats>> learningStatsResult =
            new MutableLiveData<>();
    private final MutableLiveData<ReminderSettingsState> reminderSettingsState =
            new MutableLiveData<>();
    private final MutableLiveData<AppResult<Boolean>> exportResult = new MutableLiveData<>();
    private final MutableLiveData<AppResult<ClearLearningDataResult>> clearResult =
            new MutableLiveData<>();

    public MineViewModel(Context context) {
        this.appContext = context.getApplicationContext();
        this.userProfileRepository = ServiceLocator.provideUserProfileRepository();
        this.taskRepository = ServiceLocator.provideTaskRepository();
        this.focusRepository = ServiceLocator.provideFocusRepository();
        this.dataManagementRepository = ServiceLocator.provideDataManagementRepository();
        this.appExecutors = ServiceLocator.provideAppExecutors();
        this.learningStatsCalculator = new LearningStatsCalculator();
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

    public LiveData<AppResult<MineLearningStats>> getLearningStatsResult() {
        return learningStatsResult;
    }

    public LiveData<ReminderSettingsState> getReminderSettingsState() {
        return reminderSettingsState;
    }

    public LiveData<AppResult<Boolean>> getExportResult() {
        return exportResult;
    }

    public LiveData<AppResult<ClearLearningDataResult>> getClearResult() {
        return clearResult;
    }

    public void loadDashboard() {
        loadProfile();
        loadLearningStats();
        loadReminderSettings();
    }

    public void loadLearningStats() {
        learningStatsResult.setValue(AppResult.loading());
        taskRepository.getAllTasks(taskResult -> {
            if (taskResult.getStatus() == AppResult.Status.LOADING) {
                return;
            }
            if (taskResult.getStatus() == AppResult.Status.ERROR) {
                learningStatsResult.setValue(AppResult.error(
                        appContext.getString(R.string.mine_stats_load_error),
                        taskResult.getThrowable()
                ));
                return;
            }
            List<LearningActionCard> tasks = taskResult.getStatus() == AppResult.Status.SUCCESS
                    ? taskResult.getData()
                    : Collections.emptyList();
            loadFocusStats(tasks);
        });
    }

    private void loadFocusStats(List<LearningActionCard> tasks) {
        focusRepository.getFocusHistory(focusResult -> {
            if (focusResult.getStatus() == AppResult.Status.LOADING) {
                return;
            }
            if (focusResult.getStatus() == AppResult.Status.ERROR) {
                learningStatsResult.setValue(AppResult.error(
                        appContext.getString(R.string.mine_stats_load_error),
                        focusResult.getThrowable()
                ));
                return;
            }
            List<FocusSession> sessions = focusResult.getStatus() == AppResult.Status.SUCCESS
                    ? focusResult.getData()
                    : Collections.emptyList();
            MineLearningStats stats = learningStatsCalculator.calculate(
                    tasks,
                    sessions,
                    System.currentTimeMillis()
            );
            learningStatsResult.setValue(AppResult.success(stats));
        });
    }

    public void loadReminderSettings() {
        appExecutors.networkIO(() -> {
            boolean notificationsEnabled = PermissionUtil.canShowNotifications(appContext);
            boolean exactAlarmEnabled = PermissionUtil.canScheduleExactAlarms(appContext);
            String permissionToRequest = resolveReminderPermission(
                    notificationsEnabled,
                    exactAlarmEnabled
            );
            ReminderSettingsState state = new ReminderSettingsState(
                    notificationsEnabled,
                    exactAlarmEnabled,
                    permissionToRequest
            );
            appExecutors.mainThread(() -> reminderSettingsState.setValue(state));
        });
    }

    private String resolveReminderPermission(
            boolean notificationsEnabled,
            boolean exactAlarmEnabled
    ) {
        if (!notificationsEnabled) {
            return PermissionUtil.hasPostNotificationPermission(appContext)
                    ? AppConstants.ACTION_APP_NOTIFICATION_SETTINGS
                    : Manifest.permission.POST_NOTIFICATIONS;
        }
        return exactAlarmEnabled ? null : AppConstants.ACTION_REQUEST_SCHEDULE_EXACT_ALARM;
    }

    public void exportLearningData(Uri destination) {
        dataManagementRepository.exportLearningData(destination, exportResult::setValue);
    }

    public void clearLearningData() {
        dataManagementRepository.clearLearningData(result -> {
            clearResult.setValue(result);
            if (result.getStatus() == AppResult.Status.SUCCESS) {
                loadLearningStats();
            }
        });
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
