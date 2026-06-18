package com.example.xiaovtask.ui.task;

import android.app.Fragment;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.lifecycle.Observer;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.xiaovtask.R;
import com.example.xiaovtask.common.AppResult;
import com.example.xiaovtask.constant.TaskStatus;
import com.example.xiaovtask.di.ServiceLocator;
import com.example.xiaovtask.model.DeleteCardResult;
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

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_task, container, false);
        bindViews(view);
        setupRecyclerView();
        setupViewModel();
        setupStatusTabs();
        taskViewModel.loadTasks();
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
        taskViewModel = new TaskViewModel(ServiceLocator.provideTaskRepository());
        taskObserver = this::renderTaskResult;
        actionObserver = this::renderActionResult;
        taskViewModel.getTaskResult().observeForever(taskObserver);
        taskViewModel.getActionResult().observeForever(actionObserver);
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
            Toast.makeText(getActivity(), result.getData().getMessage(), Toast.LENGTH_SHORT).show();
        }
    }
}
