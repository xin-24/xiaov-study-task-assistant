package com.example.xiaovtask.ui.task;

import android.app.AlertDialog;
import android.app.Fragment;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.lifecycle.Observer;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.xiaovtask.R;
import com.example.xiaovtask.common.AppResult;
import com.example.xiaovtask.constant.FocusSessionStatus;
import com.example.xiaovtask.constant.TaskStatus;
import com.example.xiaovtask.di.ServiceLocator;
import com.example.xiaovtask.model.DeleteCardResult;
import com.example.xiaovtask.model.FocusSession;
import com.example.xiaovtask.model.FocusTimerState;
import com.example.xiaovtask.model.LearningActionCard;
import com.example.xiaovtask.model.SubTask;
import com.example.xiaovtask.ui.main.MainActivity;

import java.util.List;

@SuppressWarnings("deprecation")
public class TaskFragment extends Fragment {
    private RecyclerView taskRecyclerView;
    private ProgressBar loadingProgress;
    private TextView messageText;
    private TextView allTab;
    private TextView todoTab;
    private TextView doingTab;
    private TextView doneTab;
    private Button createFromNoticeButton;
    private TaskAdapter taskAdapter;
    private TaskViewModel taskViewModel;
    private Observer<AppResult<List<LearningActionCard>>> taskObserver;
    private Observer<AppResult<DeleteCardResult>> actionObserver;
    private Observer<AppResult<FocusSession>> focusObserver;
    private Observer<FocusTimerState> focusTimerObserver;
    private AlertDialog focusDialog;
    private TextView focusTimeText;
    private FocusTimerState currentFocusTimerState;

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_task, container, false);
        bindViews(view);
        setupRecyclerView();
        setupViewModel();
        setupStatusTabs();
        taskViewModel.loadTasks();
        taskViewModel.restoreActiveFocusSession();
        return view;
    }

    @Override
    public void onDestroyView() {
        if (taskViewModel != null && taskObserver != null) {
            taskViewModel.getTaskResult().removeObserver(taskObserver);
        }
        if (taskViewModel != null && actionObserver != null) {
            taskViewModel.getActionResult().removeObserver(actionObserver);
        }
        if (taskViewModel != null && focusObserver != null) {
            taskViewModel.getFocusResult().removeObserver(focusObserver);
        }
        if (taskViewModel != null && focusTimerObserver != null) {
            taskViewModel.getFocusTimerState().removeObserver(focusTimerObserver);
            taskViewModel.detachFocusTimer();
        }
        dismissFocusDialog();
        super.onDestroyView();
    }

    private void bindViews(View view) {
        taskRecyclerView = view.findViewById(R.id.taskRecyclerView);
        loadingProgress = view.findViewById(R.id.taskLoadingProgress);
        messageText = view.findViewById(R.id.taskMessageText);
        allTab = view.findViewById(R.id.taskTabAll);
        todoTab = view.findViewById(R.id.taskTabTodo);
        doingTab = view.findViewById(R.id.taskTabDoing);
        doneTab = view.findViewById(R.id.taskTabDone);
        createFromNoticeButton = view.findViewById(R.id.createFromNoticeButton);
    }

    private void setupRecyclerView() {
        taskAdapter = new TaskAdapter();
        taskAdapter.setOnTaskActionListener(new TaskAdapter.OnTaskActionListener() {
            @Override
            public void onStartTask(LearningActionCard task) {
                taskViewModel.startTask(task.getId());
            }

            @Override
            public void onDeleteTask(LearningActionCard task) {
                taskViewModel.deleteTask(task.getId());
            }

            @Override
            public void onCancelTask(LearningActionCard task) {
                taskViewModel.cancelTask(task.getId());
            }

            @Override
            public void onCompleteTask(LearningActionCard task) {
                taskViewModel.completeTask(task.getId());
            }

            @Override
            public void onFocusTask(LearningActionCard task) {
                taskViewModel.startFocusSession(task.getId());
            }

            @Override
            public void onToggleSubtask(LearningActionCard task, SubTask subTask) {
                boolean newChecked = !TaskStatus.DONE.equals(subTask.getStatus());
                taskViewModel.toggleSubtask(subTask.getId(), newChecked);
            }
        });
        taskRecyclerView.setLayoutManager(new LinearLayoutManager(getActivity()));
        taskRecyclerView.setAdapter(taskAdapter);
        createFromNoticeButton.setOnClickListener(view -> {
            if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).openInputPage();
            }
        });
    }

    private void setupViewModel() {
        taskViewModel = new TaskViewModel(
                ServiceLocator.provideTaskRepository(),
                ServiceLocator.provideFocusRepository(),
                ServiceLocator.provideFocusTimerManager()
        );
        taskObserver = this::renderTaskResult;
        actionObserver = this::renderActionResult;
        focusObserver = this::renderFocusResult;
        focusTimerObserver = this::renderFocusTimer;
        taskViewModel.getTaskResult().observeForever(taskObserver);
        taskViewModel.getActionResult().observeForever(actionObserver);
        taskViewModel.getFocusResult().observeForever(focusObserver);
        taskViewModel.getFocusTimerState().observeForever(focusTimerObserver);
    }

    private void setupStatusTabs() {
        allTab.setOnClickListener(view -> selectStatusFilter(null));
        todoTab.setOnClickListener(view -> selectStatusFilter(TaskStatus.TODO));
        doingTab.setOnClickListener(view -> selectStatusFilter(TaskStatus.DOING));
        doneTab.setOnClickListener(view -> selectStatusFilter(TaskStatus.DONE));
        updateStatusTabs(null);
    }

    private void selectStatusFilter(String statusFilter) {
        updateStatusTabs(statusFilter);
        taskViewModel.setStatusFilter(statusFilter);
    }

    private void updateStatusTabs(String selectedStatus) {
        updateTab(allTab, selectedStatus == null);
        updateTab(todoTab, TaskStatus.TODO.equals(selectedStatus));
        updateTab(doingTab, TaskStatus.DOING.equals(selectedStatus));
        updateTab(doneTab, TaskStatus.DONE.equals(selectedStatus));
    }

    private void updateTab(TextView tab, boolean selected) {
        tab.setSelected(selected);
        tab.setTypeface(null, selected ? Typeface.BOLD : Typeface.NORMAL);
        tab.setTextColor(getActivity().getColor(selected ? R.color.primary : R.color.text_secondary));
        if (selected) {
            tab.setBackgroundResource(R.drawable.bg_chip_blue);
        } else {
            tab.setBackground(null);
        }
    }

    private void renderTaskResult(AppResult<List<LearningActionCard>> result) {
        if (result.getStatus() == AppResult.Status.LOADING) {
            showLoading();
            return;
        }
        if (result.getStatus() == AppResult.Status.SUCCESS) {
            showTasks(result.getData());
            return;
        }
        if (result.getStatus() == AppResult.Status.EMPTY) {
            showMessage(result.getMessage());
            return;
        }
        showMessage(getString(R.string.task_list_error));
    }

    private void showLoading() {
        loadingProgress.setVisibility(View.VISIBLE);
        taskRecyclerView.setVisibility(View.GONE);
        messageText.setVisibility(View.GONE);
    }

    private void showTasks(List<LearningActionCard> tasks) {
        loadingProgress.setVisibility(View.GONE);
        messageText.setVisibility(View.GONE);
        taskRecyclerView.setVisibility(View.VISIBLE);
        taskAdapter.submitTasks(tasks);
    }

    private void showMessage(String message) {
        loadingProgress.setVisibility(View.GONE);
        taskRecyclerView.setVisibility(View.GONE);
        messageText.setVisibility(View.VISIBLE);
        messageText.setText(message);
    }

    private void renderActionResult(AppResult<DeleteCardResult> result) {
        if (result.getStatus() == AppResult.Status.SUCCESS && result.getData() != null) {
            Toast.makeText(getActivity(), getActionMessage(result.getData()), Toast.LENGTH_SHORT).show();
        }
    }

    private String getActionMessage(DeleteCardResult actionResult) {
        if ("TASK_COMPLETED".equals(actionResult.getMessage())) {
            return getString(actionResult.isReminderCancelled()
                    ? R.string.task_completed
                    : R.string.task_completed_reminder_cancel_failed);
        }
        return actionResult.getMessage();
    }

    private void renderFocusResult(AppResult<FocusSession> result) {
        if (result.getStatus() == AppResult.Status.ERROR) {
            Toast.makeText(getActivity(), getFocusErrorMessage(result.getMessage()), Toast.LENGTH_SHORT).show();
            return;
        }
        if (result.getStatus() != AppResult.Status.SUCCESS || result.getData() == null) {
            return;
        }
        FocusSession session = result.getData();
        if (FocusSessionStatus.COMPLETED.equals(session.getStatus())) {
            Toast.makeText(getActivity(), R.string.focus_completed, Toast.LENGTH_SHORT).show();
        } else if (FocusSessionStatus.CANCELED.equals(session.getStatus())) {
            Toast.makeText(getActivity(), R.string.focus_canceled, Toast.LENGTH_SHORT).show();
        }
    }

    private String getFocusErrorMessage(String errorCode) {
        if ("FOCUS_ALREADY_ACTIVE".equals(errorCode)) {
            return getString(R.string.focus_already_active);
        }
        if ("FOCUS_TASK_UNAVAILABLE".equals(errorCode)) {
            return getString(R.string.focus_task_unavailable);
        }
        return getString(R.string.focus_error);
    }

    private void renderFocusTimer(FocusTimerState state) {
        currentFocusTimerState = state;
        if (state == null) {
            dismissFocusDialog();
            return;
        }
        showFocusDialogIfNeeded();
        updateFocusDialog(state);
    }

    private void showFocusDialogIfNeeded() {
        if (focusDialog != null || getActivity() == null) {
            return;
        }
        LinearLayout content = new LinearLayout(getActivity());
        content.setOrientation(LinearLayout.VERTICAL);
        content.setGravity(Gravity.CENTER);
        int padding = (int) (24 * getResources().getDisplayMetrics().density);
        content.setPadding(padding, padding, padding, padding);
        focusTimeText = new TextView(getActivity());
        focusTimeText.setGravity(Gravity.CENTER);
        focusTimeText.setTextColor(getActivity().getColor(R.color.primary));
        focusTimeText.setTextSize(34);
        focusTimeText.setTypeface(null, Typeface.BOLD);
        content.addView(focusTimeText, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        ));

        focusDialog = new AlertDialog.Builder(getActivity())
                .setTitle(R.string.focus_dialog_title)
                .setView(content)
                .setNeutralButton(R.string.focus_pause, null)
                .setPositiveButton(R.string.focus_complete, null)
                .setNegativeButton(R.string.focus_end, null)
                .create();
        focusDialog.setCanceledOnTouchOutside(false);
        focusDialog.setCancelable(false);
        focusDialog.setOnShowListener(dialog -> {
            focusDialog.getButton(AlertDialog.BUTTON_NEUTRAL)
                    .setOnClickListener(view -> toggleFocusPauseState());
            focusDialog.getButton(AlertDialog.BUTTON_POSITIVE)
                    .setOnClickListener(view -> taskViewModel.finishFocusSession(true));
            focusDialog.getButton(AlertDialog.BUTTON_NEGATIVE)
                    .setOnClickListener(view -> taskViewModel.finishFocusSession(false));
        });
        focusDialog.show();
    }

    private void updateFocusDialog(FocusTimerState state) {
        if (focusDialog == null || focusTimeText == null) {
            return;
        }
        long minutes = state.getRemainingSeconds() / 60L;
        long seconds = state.getRemainingSeconds() % 60L;
        focusTimeText.setText(getString(R.string.focus_dialog_time_format, minutes, seconds));
        focusDialog.getButton(AlertDialog.BUTTON_NEUTRAL).setText(
                state.isPaused() ? R.string.focus_resume : R.string.focus_pause
        );
    }

    private void toggleFocusPauseState() {
        if (currentFocusTimerState == null) {
            return;
        }
        if (currentFocusTimerState.isPaused()) {
            taskViewModel.resumeFocusSession();
        } else {
            taskViewModel.pauseFocusSession();
        }
    }

    private void dismissFocusDialog() {
        if (focusDialog != null) {
            focusDialog.dismiss();
        }
        focusDialog = null;
        focusTimeText = null;
    }
}
