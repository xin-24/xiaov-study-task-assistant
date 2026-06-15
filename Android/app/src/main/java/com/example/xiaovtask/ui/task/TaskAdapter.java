package com.example.xiaovtask.ui.task;

import android.text.format.DateFormat;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.xiaovtask.R;
import com.example.xiaovtask.constant.TaskStatus;
import com.example.xiaovtask.model.LearningActionCard;

import java.util.ArrayList;
import java.util.List;

public class TaskAdapter extends RecyclerView.Adapter<TaskAdapter.TaskViewHolder> {
    private final List<LearningActionCard> tasks = new ArrayList<>();
    private OnTaskActionListener onTaskActionListener;

    public interface OnTaskActionListener {
        void onDeleteTask(LearningActionCard task);

        void onCancelTask(LearningActionCard task);
    }

    public void setOnTaskActionListener(OnTaskActionListener onTaskActionListener) {
        this.onTaskActionListener = onTaskActionListener;
    }

    public void submitTasks(List<LearningActionCard> newTasks) {
        tasks.clear();
        if (newTasks != null) {
            tasks.addAll(newTasks);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public TaskViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_learning_card, parent, false);
        return new TaskViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull TaskViewHolder holder, int position) {
        LearningActionCard task = tasks.get(position);
        holder.titleText.setText(task.getTitle());
        holder.courseText.setText(task.getCourse());
        String deadline = DateFormat.format("M月d日 HH:mm", task.getDeadline()).toString();
        holder.deadlineText.setText(holder.itemView.getContext().getString(
                R.string.task_deadline_format,
                deadline
        ));
        holder.statusText.setText(toStatusLabel(task.getStatus(), holder.itemView));
        holder.deleteButton.setOnClickListener(view -> {
            if (onTaskActionListener != null) {
                onTaskActionListener.onDeleteTask(task);
            }
        });
        holder.cancelButton.setOnClickListener(view -> {
            if (onTaskActionListener != null) {
                onTaskActionListener.onCancelTask(task);
            }
        });
    }

    @Override
    public int getItemCount() {
        return tasks.size();
    }

    private String toStatusLabel(String status, View view) {
        if (TaskStatus.DOING.equals(status)) {
            return view.getContext().getString(R.string.task_status_doing);
        }
        if (TaskStatus.DONE.equals(status)) {
            return view.getContext().getString(R.string.task_status_done);
        }
        if (TaskStatus.CANCELED.equals(status)) {
            return view.getContext().getString(R.string.task_status_canceled);
        }
        return view.getContext().getString(R.string.task_status_todo);
    }

    static class TaskViewHolder extends RecyclerView.ViewHolder {
        private final TextView titleText;
        private final TextView courseText;
        private final TextView deadlineText;
        private final TextView statusText;
        private final Button cancelButton;
        private final Button deleteButton;

        TaskViewHolder(@NonNull View itemView) {
            super(itemView);
            titleText = itemView.findViewById(R.id.taskTitleText);
            courseText = itemView.findViewById(R.id.taskCourseText);
            deadlineText = itemView.findViewById(R.id.taskDeadlineText);
            statusText = itemView.findViewById(R.id.taskStatusText);
            cancelButton = itemView.findViewById(R.id.taskCancelButton);
            deleteButton = itemView.findViewById(R.id.taskDeleteButton);
        }
    }
}
