package com.example.xiaovtask.ui.mine;

import android.app.AlertDialog;
import android.app.Fragment;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.lifecycle.Observer;

import com.example.xiaovtask.R;
import com.example.xiaovtask.di.ServiceLocator;
import com.example.xiaovtask.model.UserProfile;

@SuppressWarnings("deprecation")
public class MineFragment extends Fragment {
    private TextView mineInfoText;
    private TextView profileAvatar;
    private TextView profileName;
    private TextView profileMajorGrade;
    private TextView profilePreference;
    private TextView profileNotes;
    private TextView profileEditBtn;
    private MineViewModel viewModel;

    private Observer<String> mineObserver;
    private Observer<UserProfile> profileObserver;
    private Observer<String> saveMessageObserver;
    private Observer<String> errorMessageObserver;

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_mine, container, false);

        mineInfoText = view.findViewById(R.id.mineInfoText);
        profileAvatar = view.findViewById(R.id.profileAvatar);
        profileName = view.findViewById(R.id.profileName);
        profileMajorGrade = view.findViewById(R.id.profileMajorGrade);
        profilePreference = view.findViewById(R.id.profilePreference);
        profileNotes = view.findViewById(R.id.profileNotes);
        profileEditBtn = view.findViewById(R.id.profileEditBtn);

        viewModel = new MineViewModel(ServiceLocator.provideAppContext());

        // 系统信息
        mineObserver = mineInfoText::setText;
        viewModel.getMineInfo().observeForever(mineObserver);

        // 用户档案
        profileObserver = this::updateProfileUI;
        viewModel.getProfileData().observeForever(profileObserver);

        // 保存结果提示
        saveMessageObserver = message -> {
            if (message != null) {
                Toast.makeText(getActivity(), message, Toast.LENGTH_SHORT).show();
            }
        };
        viewModel.getSaveMessage().observeForever(saveMessageObserver);

        // 加载失败提示
        errorMessageObserver = message -> {
            if (message != null) {
                Toast.makeText(getActivity(), message, Toast.LENGTH_SHORT).show();
            }
        };
        viewModel.getErrorMessage().observeForever(errorMessageObserver);

        // 编辑按钮
        profileEditBtn.setOnClickListener(v -> showEditDialog());

        viewModel.loadInfo();
        viewModel.loadProfile();

        return view;
    }

    /**
     * 根据档案数据更新 UI。
     */
    private void updateProfileUI(UserProfile profile) {
        if (profile == null) {
            // 空状态：未填写
            profileAvatar.setText("?");
            profileName.setText(R.string.mine_profile_empty_name);
            profileMajorGrade.setText(R.string.mine_profile_empty_major_grade);
            profilePreference.setText(R.string.mine_profile_empty_preference);
            profileNotes.setVisibility(View.GONE);
            return;
        }

        // 头像字母
        String name = profile.getName();
        if (name != null && !name.isEmpty()) {
            profileAvatar.setText(name.substring(0, 1).toUpperCase());
        } else {
            profileAvatar.setText("?");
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
            if (mineObserver != null) {
                viewModel.getMineInfo().removeObserver(mineObserver);
            }
            if (profileObserver != null) {
                viewModel.getProfileData().removeObserver(profileObserver);
            }
            if (saveMessageObserver != null) {
                viewModel.getSaveMessage().removeObserver(saveMessageObserver);
            }
            if (errorMessageObserver != null) {
                viewModel.getErrorMessage().removeObserver(errorMessageObserver);
            }
        }
        super.onDestroyView();
    }
}
