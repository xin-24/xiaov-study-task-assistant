package com.example.xiaovtask.ui.mine;

import android.app.AlertDialog;
import android.app.Fragment;
import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.Button;
import android.widget.ProgressBar;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.core.content.ContextCompat;
import androidx.lifecycle.Observer;

import com.example.xiaovtask.R;
import com.example.xiaovtask.common.AppResult;
import com.example.xiaovtask.constant.AppConstants;
import com.example.xiaovtask.di.ServiceLocator;
import com.example.xiaovtask.model.ClearLearningDataResult;
import com.example.xiaovtask.model.MineLearningStats;
import com.example.xiaovtask.model.ReminderSettingsState;
import com.example.xiaovtask.model.UserProfile;
import com.example.xiaovtask.ui.main.MainActivity;

import java.util.Locale;

@SuppressWarnings("deprecation")
public class MineFragment extends Fragment {
    private TextView profileAvatar;
    private TextView profileName;
    private TextView profileMajorGrade;
    private TextView profilePreference;
    private TextView profileNotes;
    private TextView profileEditBtn;
    private TextView completionRateText;
    private TextView completedTasksText;
    private TextView focusMinutesText;
    private TextView streakDaysText;
    private TextView statsMessageText;
    private TextView reminderStatusText;
    private ProgressBar statsProgressBar;
    private ProgressBar dataProgressBar;
    private Button exportDataButton;
    private Button clearDataButton;
    private View reminderSettingsRow;
    private MineViewModel viewModel;
    private ReminderSettingsState currentReminderSettings;

    private Observer<UserProfile> profileObserver;
    private Observer<String> saveMessageObserver;
    private Observer<String> errorMessageObserver;
    private Observer<AppResult<MineLearningStats>> learningStatsObserver;
    private Observer<ReminderSettingsState> reminderSettingsObserver;
    private Observer<AppResult<Boolean>> exportObserver;
    private Observer<AppResult<ClearLearningDataResult>> clearObserver;

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_mine, container, false);
        bindViews(view);
        viewModel = new MineViewModel(ServiceLocator.provideAppContext());
        setupObservers();
        setupActions();
        viewModel.loadProfile();
        return view;
    }

    @Override
    public void onResume() {
        super.onResume();
        if (viewModel != null) {
            viewModel.loadLearningStats();
            viewModel.loadReminderSettings();
        }
    }

    private void bindViews(View view) {
        profileAvatar = view.findViewById(R.id.profileAvatar);
        profileName = view.findViewById(R.id.profileName);
        profileMajorGrade = view.findViewById(R.id.profileMajorGrade);
        profilePreference = view.findViewById(R.id.profilePreference);
        profileNotes = view.findViewById(R.id.profileNotes);
        profileEditBtn = view.findViewById(R.id.profileEditBtn);
        completionRateText = view.findViewById(R.id.mineCompletionRateText);
        completedTasksText = view.findViewById(R.id.mineCompletedTasksText);
        focusMinutesText = view.findViewById(R.id.mineFocusMinutesText);
        streakDaysText = view.findViewById(R.id.mineStreakDaysText);
        statsMessageText = view.findViewById(R.id.mineStatsMessageText);
        reminderStatusText = view.findViewById(R.id.mineReminderStatusText);
        statsProgressBar = view.findViewById(R.id.mineStatsProgressBar);
        dataProgressBar = view.findViewById(R.id.mineDataProgressBar);
        exportDataButton = view.findViewById(R.id.mineExportDataButton);
        clearDataButton = view.findViewById(R.id.mineClearDataButton);
        reminderSettingsRow = view.findViewById(R.id.mineReminderSettingsRow);
    }

    private void setupObservers() {
        profileObserver = this::updateProfileUI;
        viewModel.getProfileData().observeForever(profileObserver);
        saveMessageObserver = message -> {
            if (message != null) {
                Toast.makeText(getActivity(), message, Toast.LENGTH_SHORT).show();
            }
        };
        viewModel.getSaveMessage().observeForever(saveMessageObserver);
        errorMessageObserver = message -> {
            if (message != null) {
                Toast.makeText(getActivity(), message, Toast.LENGTH_SHORT).show();
            }
        };
        viewModel.getErrorMessage().observeForever(errorMessageObserver);
        learningStatsObserver = this::renderLearningStats;
        viewModel.getLearningStatsResult().observeForever(learningStatsObserver);
        reminderSettingsObserver = this::renderReminderSettings;
        viewModel.getReminderSettingsState().observeForever(reminderSettingsObserver);
        exportObserver = this::renderExportResult;
        viewModel.getExportResult().observeForever(exportObserver);
        clearObserver = this::renderClearResult;
        viewModel.getClearResult().observeForever(clearObserver);
    }

    private void setupActions() {
        profileEditBtn.setOnClickListener(v -> showEditDialog());
        reminderSettingsRow.setOnClickListener(v -> openReminderSettings());
        exportDataButton.setOnClickListener(v -> launchExportDocument());
        clearDataButton.setOnClickListener(v -> showClearDataDialog());
    }

    private void renderLearningStats(AppResult<MineLearningStats> result) {
        boolean loading = result.getStatus() == AppResult.Status.LOADING;
        statsProgressBar.setVisibility(loading ? View.VISIBLE : View.GONE);
        if (loading) {
            statsMessageText.setVisibility(View.GONE);
            return;
        }
        if (result.getStatus() != AppResult.Status.SUCCESS || result.getData() == null) {
            clearLearningStats();
            statsMessageText.setText(result.getMessage() == null
                    ? getString(R.string.mine_stats_load_error)
                    : result.getMessage());
            statsMessageText.setVisibility(View.VISIBLE);
            return;
        }
        statsMessageText.setVisibility(View.GONE);
        MineLearningStats stats = result.getData();
        completionRateText.setText(getString(
                R.string.mine_stats_percent_format,
                stats.getCompletionRate()
        ));
        completedTasksText.setText(getString(
                R.string.mine_stats_completed_format,
                stats.getCompletedTasks(),
                stats.getTotalTasks()
        ));
        focusMinutesText.setText(formatFocusMinutes(stats.getFocusMinutes()));
        streakDaysText.setText(getString(
                R.string.mine_stats_streak_format,
                stats.getStreakDays()
        ));
    }

    private void clearLearningStats() {
        completionRateText.setText(R.string.common_not_available);
        completedTasksText.setText(R.string.common_not_available);
        focusMinutesText.setText(R.string.common_not_available);
        streakDaysText.setText(R.string.common_not_available);
    }

    private String formatFocusMinutes(int totalMinutes) {
        if (totalMinutes < 60) {
            return getString(R.string.mine_stats_focus_minutes_format, totalMinutes);
        }
        return getString(
                R.string.mine_stats_focus_hours_format,
                totalMinutes / 60,
                totalMinutes % 60
        );
    }

    private void renderReminderSettings(ReminderSettingsState state) {
        currentReminderSettings = state;
        boolean ready = state != null && state.isReady();
        reminderStatusText.setText(ready
                ? R.string.mine_reminder_ready
                : R.string.mine_reminder_needs_setup);
        reminderStatusText.setTextColor(ContextCompat.getColor(
                getActivity(),
                ready ? R.color.color_success : R.color.color_warning
        ));
        reminderStatusText.setBackgroundResource(ready
                ? R.drawable.bg_chip_success
                : R.drawable.bg_chip_warning);
    }

    private void openReminderSettings() {
        if (currentReminderSettings == null) {
            viewModel.loadReminderSettings();
            return;
        }
        if (currentReminderSettings.isReady()) {
            Toast.makeText(
                    getActivity(),
                    R.string.mine_reminder_all_ready,
                    Toast.LENGTH_SHORT
            ).show();
            return;
        }
        if (getActivity() instanceof MainActivity) {
            ((MainActivity) getActivity()).requestReminderPermission(
                    currentReminderSettings.getPermissionToRequest()
            );
        }
    }

    private void launchExportDocument() {
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("application/json");
        intent.putExtra(Intent.EXTRA_TITLE, getString(R.string.mine_export_file_name));
        try {
            startActivityForResult(intent, AppConstants.REQUEST_EXPORT_LEARNING_DATA);
        } catch (Exception exception) {
            Log.e(AppConstants.TAG, "Unable to open export document picker", exception);
            Toast.makeText(getActivity(), R.string.mine_export_error, Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    public void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != AppConstants.REQUEST_EXPORT_LEARNING_DATA
                || resultCode != Activity.RESULT_OK
                || data == null) {
            return;
        }
        Uri destination = data.getData();
        if (destination != null) {
            viewModel.exportLearningData(destination);
        }
    }

    private void showClearDataDialog() {
        if (getActivity() == null) {
            return;
        }
        new AlertDialog.Builder(getActivity())
                .setTitle(R.string.mine_clear_title)
                .setMessage(R.string.mine_clear_message)
                .setNegativeButton(R.string.common_cancel, null)
                .setPositiveButton(
                        R.string.mine_clear_confirm,
                        (dialog, which) -> viewModel.clearLearningData()
                )
                .show();
    }

    private void renderExportResult(AppResult<Boolean> result) {
        boolean loading = result.getStatus() == AppResult.Status.LOADING;
        setDataOperationLoading(loading);
        if (loading) {
            return;
        }
        int messageRes = result.getStatus() == AppResult.Status.SUCCESS
                ? R.string.mine_export_success
                : R.string.mine_export_error;
        Toast.makeText(getActivity(), messageRes, Toast.LENGTH_SHORT).show();
    }

    private void renderClearResult(AppResult<ClearLearningDataResult> result) {
        boolean loading = result.getStatus() == AppResult.Status.LOADING;
        setDataOperationLoading(loading);
        if (loading) {
            return;
        }
        String message = result.getStatus() == AppResult.Status.SUCCESS && result.getData() != null
                ? result.getData().getMessage()
                : getString(R.string.mine_clear_error);
        Toast.makeText(getActivity(), message, Toast.LENGTH_SHORT).show();
    }

    private void setDataOperationLoading(boolean loading) {
        dataProgressBar.setVisibility(loading ? View.VISIBLE : View.GONE);
        exportDataButton.setEnabled(!loading);
        clearDataButton.setEnabled(!loading);
    }

    /**
     * 根据档案数据更新 UI。
     */
    private void updateProfileUI(UserProfile profile) {
        if (profile == null) {
            // 空状态：未填写
            profileAvatar.setText(R.string.mine_avatar_placeholder);
            profileName.setText(R.string.mine_profile_empty_name);
            profileMajorGrade.setText(R.string.mine_profile_empty_major_grade);
            profilePreference.setText(R.string.mine_profile_empty_preference);
            profileNotes.setVisibility(View.GONE);
            return;
        }

        // 头像字母
        String name = profile.getName();
        if (name != null && !name.isEmpty()) {
            profileAvatar.setText(name.substring(0, 1).toUpperCase(Locale.getDefault()));
        } else {
            profileAvatar.setText(R.string.mine_avatar_placeholder);
        }

        // 名字
        profileName.setText(name != null && !name.isEmpty()
                ? name
                : getString(R.string.mine_profile_empty_name));

        // 专业 · 年级
        String major = profile.getMajor();
        String grade = profile.getGrade();
        boolean hasMajor = major != null && !major.isEmpty();
        boolean hasGrade = grade != null && !grade.isEmpty();
        if (hasMajor && hasGrade) {
            profileMajorGrade.setText(getString(R.string.mine_profile_major_format, major, grade));
        } else if (hasMajor) {
            profileMajorGrade.setText(major);
        } else if (hasGrade) {
            profileMajorGrade.setText(grade);
        } else {
            profileMajorGrade.setText(R.string.mine_profile_empty_major_grade);
        }

        // 任务偏好
        profilePreference.setText(viewModel.getPreferenceDisplay(profile.getTaskPreference()));

        // 备注
        String notes = profile.getNotes();
        if (notes != null && !notes.isEmpty()) {
            profileNotes.setText(notes);
            profileNotes.setVisibility(View.VISIBLE);
        } else {
            profileNotes.setVisibility(View.GONE);
        }
    }

    /**
     * 弹出编辑个人信息对话框。
     */
    private void showEditDialog() {
        if (getActivity() == null) return;

        LayoutInflater inflater = LayoutInflater.from(getActivity());
        View dialogView = inflater.inflate(R.layout.dialog_edit_profile, null);

        EditText editName = dialogView.findViewById(R.id.editName);
        EditText editMajor = dialogView.findViewById(R.id.editMajor);
        Spinner editGrade = dialogView.findViewById(R.id.editGrade);
        Spinner editPreference = dialogView.findViewById(R.id.editPreference);
        EditText editNotes = dialogView.findViewById(R.id.editNotes);

        // 用当前数据预填
        UserProfile current = viewModel.getProfileData().getValue();
        if (current != null) {
            editName.setText(current.getName());
            editMajor.setText(current.getMajor());

            // 预选年级
            String[] gradeOptions = viewModel.getGradeOptions();
            int gradeIndex = findIndex(gradeOptions, current.getGrade());
            if (gradeIndex >= 0) {
                editGrade.setSelection(gradeIndex);
            }

            // 预选偏好
            String[] prefValues = viewModel.getPreferenceValues();
            int prefIndex = findIndex(prefValues, current.getTaskPreference());
            if (prefIndex >= 0) {
                editPreference.setSelection(prefIndex);
            }

            editNotes.setText(current.getNotes());
        }

        new AlertDialog.Builder(getActivity())
                .setTitle(R.string.mine_dialog_title)
                .setView(dialogView)
                .setPositiveButton(R.string.mine_dialog_save, (dialog, which) -> {
                    String name = editName.getText().toString().trim();
                    String major = editMajor.getText().toString().trim();
                    String grade = editGrade.getSelectedItem().toString();
                    String[] prefValues = viewModel.getPreferenceValues();
                    int prefPos = editPreference.getSelectedItemPosition();
                    String preference = prefPos >= 0 && prefPos < prefValues.length
                            ? prefValues[prefPos] : null;
                    String notes = editNotes.getText().toString().trim();

                    UserProfile profile = new UserProfile();
                    profile.setName(name);
                    profile.setMajor(major);
                    profile.setGrade(grade);
                    profile.setTaskPreference(preference);
                    profile.setNotes(notes);

                    // 保留原有的创建时间
                    if (current != null && current.getCreatedAt() > 0) {
                        profile.setCreatedAt(current.getCreatedAt());
                    }

                    viewModel.saveProfile(profile);
                })
                .setNegativeButton(R.string.mine_dialog_cancel, null)
                .show();
    }

    /**
     * 在数组中查找匹配的值，返回索引，未找到返回 -1。
     */
    private int findIndex(String[] array, String value) {
        if (array == null || value == null) return -1;
        for (int i = 0; i < array.length; i++) {
            if (value.equals(array[i])) return i;
        }
        return -1;
    }

    @Override
    public void onDestroyView() {
        if (viewModel != null) {
            if (profileObserver != null) {
                viewModel.getProfileData().removeObserver(profileObserver);
            }
            if (saveMessageObserver != null) {
                viewModel.getSaveMessage().removeObserver(saveMessageObserver);
            }
            if (errorMessageObserver != null) {
                viewModel.getErrorMessage().removeObserver(errorMessageObserver);
            }
            if (learningStatsObserver != null) {
                viewModel.getLearningStatsResult().removeObserver(learningStatsObserver);
            }
            if (reminderSettingsObserver != null) {
                viewModel.getReminderSettingsState().removeObserver(reminderSettingsObserver);
            }
            if (exportObserver != null) {
                viewModel.getExportResult().removeObserver(exportObserver);
            }
            if (clearObserver != null) {
                viewModel.getClearResult().removeObserver(clearObserver);
            }
        }
        super.onDestroyView();
    }
}
