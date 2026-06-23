package com.example.xiaovtask.ui.task;

import android.graphics.Color;
import android.text.TextUtils;
import android.util.Log;
import android.text.format.DateFormat;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.xiaovtask.R;
import com.example.xiaovtask.constant.AppConstants;
import com.example.xiaovtask.constant.TaskStatus;
import com.example.xiaovtask.model.LearningActionCard;
import com.example.xiaovtask.model.SubTask;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

public class TaskAdapter extends RecyclerView.Adapter<TaskAdapter.TaskViewHolder> {
    private final List<LearningActionCard> tasks = new ArrayList<>();
    private OnTaskActionListener onTaskActionListener;

    public interface OnTaskActionListener {
        void onStartTask(LearningActionCard task);

        void onDeleteTask(LearningActionCard task);

        void onCancelTask(LearningActionCard task);

        void onCompleteTask(LearningActionCard task);

        void onFocusTask(LearningActionCard task);

        void onToggleSubtask(LearningActionCard task, SubTask subTask);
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
        String status = getDisplayStatus(task);
        holder.titleText.setText(task.getTitle());
        holder.courseText.setText(task.getCourse());
        String latestStart = DateFormat.format("M月d日 HH:mm", task.getLatestStartTime()).toString();
        String deadline = DateFormat.format("M月d日 HH:mm", task.getDeadline()).toString();
        holder.startText.setText(holder.itemView.getContext().getString(
                R.string.task_start_format,
                latestStart
        ));
        holder.deadlineText.setText(holder.itemView.getContext().getString(
                R.string.task_deadline_format,
                deadline
        ));
        holder.statusText.setText(toStatusLabel(status, holder.itemView));
        holder.statusText.setBackgroundResource(toStatusBackground(status));
        holder.statusText.setTextColor(holder.itemView.getContext().getColor(toStatusTextColor(status)));
        bindClarification(holder, task);
        bindEvidence(holder, task);
        bindSubtasks(holder, task);
        bindMaterials(holder, task);
        bindConfidenceSummary(holder, task);
        boolean canStart = TaskStatus.TODO.equals(status);
        boolean canCancel = !TaskStatus.CANCELED.equals(status)
                && !TaskStatus.DONE.equals(status)
                && !TaskStatus.ENDED.equals(status);
        boolean canFocus = TaskStatus.DOING.equals(status);
        boolean canComplete = TaskStatus.TODO.equals(status) || TaskStatus.DOING.equals(status);
        holder.startButton.setVisibility(canStart ? View.VISIBLE : View.GONE);
        holder.startButton.setEnabled(canStart);
        holder.startButton.setAlpha(canStart ? 1.0f : 0.45f);
        holder.cancelButton.setEnabled(canCancel);
        holder.cancelButton.setAlpha(canCancel ? 1.0f : 0.45f);
        holder.focusButton.setVisibility(canFocus ? View.VISIBLE : View.GONE);
        holder.focusButton.setEnabled(canFocus);
        holder.completeButton.setVisibility(canComplete ? View.VISIBLE : View.GONE);
        holder.completeButton.setEnabled(canComplete);
        holder.startButton.setOnClickListener(view -> {
            if (onTaskActionListener != null) {
                onTaskActionListener.onStartTask(task);
            }
        });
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
        holder.focusButton.setOnClickListener(view -> {
            if (onTaskActionListener != null) {
                onTaskActionListener.onFocusTask(task);
            }
        });
        holder.completeButton.setOnClickListener(view -> {
            if (onTaskActionListener != null) {
                onTaskActionListener.onCompleteTask(task);
            }
        });
    }

    @Override
    public int getItemCount() {
        return tasks.size();
    }

    private String getDisplayStatus(LearningActionCard task) {
        if (TaskStatus.CANCELED.equals(task.getStatus()) || TaskStatus.DONE.equals(task.getStatus())) {
            return task.getStatus();
        }
        if (System.currentTimeMillis() >= task.getDeadline()) {
            return TaskStatus.ENDED;
        }
        return task.getStatus();
    }

    private String toStatusLabel(String status, View view) {
        if (TaskStatus.DOING.equals(status)) {
            return view.getContext().getString(R.string.task_status_doing);
        }
        if (TaskStatus.DONE.equals(status)) {
            return view.getContext().getString(R.string.task_status_done);
        }
        if (TaskStatus.ENDED.equals(status)) {
            return view.getContext().getString(R.string.task_status_ended);
        }
        if (TaskStatus.CANCELED.equals(status)) {
            return view.getContext().getString(R.string.task_status_canceled);
        }
        return view.getContext().getString(R.string.task_status_todo);
    }

    private int toStatusBackground(String status) {
        if (TaskStatus.DOING.equals(status)) {
            return R.drawable.bg_chip_green;
        }
        if (TaskStatus.DONE.equals(status)) {
            return R.drawable.bg_chip_purple;
        }
        if (TaskStatus.ENDED.equals(status)) {
            return R.drawable.bg_chip_gray;
        }
        if (TaskStatus.CANCELED.equals(status)) {
            return R.drawable.bg_chip_gray;
        }
        return R.drawable.bg_chip_orange;
    }

    private int toStatusTextColor(String status) {
        if (TaskStatus.DOING.equals(status)) {
            return R.color.accent_mint;
        }
        if (TaskStatus.DONE.equals(status)) {
            return R.color.accent_lavender;
        }
        if (TaskStatus.ENDED.equals(status)) {
            return R.color.text_secondary;
        }
        if (TaskStatus.CANCELED.equals(status)) {
            return R.color.text_secondary;
        }
        return R.color.accent_warning;
    }

    private void bindEvidence(TaskViewHolder holder, LearningActionCard task) {
        boolean hasEvidence = !TextUtils.isEmpty(task.getSourceType())
                || !TextUtils.isEmpty(task.getEvidenceText())
                || !TextUtils.isEmpty(task.getAiInference());
        holder.evidenceBlock.setVisibility(hasEvidence ? View.VISIBLE : View.GONE);
        if (!hasEvidence) {
            return;
        }
        bindEvidenceLine(
                holder.sourceTypeText,
                R.string.task_source_type_format,
                task.getSourceType()
        );
        bindEvidenceLine(
                holder.evidenceText,
                R.string.task_evidence_format,
                task.getEvidenceText()
        );
        bindEvidenceLine(
                holder.aiInferenceText,
                R.string.task_ai_inference_format,
                task.getAiInference()
        );
    }

    private void bindEvidenceLine(TextView targetText, int formatResId, String value) {
        if (TextUtils.isEmpty(value)) {
            targetText.setVisibility(View.GONE);
            return;
        }
        targetText.setVisibility(View.VISIBLE);
        targetText.setText(targetText.getContext().getString(formatResId, value.trim()));
    }

    private void bindClarification(TaskViewHolder holder, LearningActionCard task) {
        boolean hasSubmitEntry = !TextUtils.isEmpty(task.getSubmitEntry());
        boolean hasNotes = !TextUtils.isEmpty(task.getClarificationNotes());
        holder.clarificationBlock.setVisibility(hasSubmitEntry || hasNotes ? View.VISIBLE : View.GONE);
        if (!hasSubmitEntry && !hasNotes) {
            return;
        }
        holder.submitEntryText.setVisibility(hasSubmitEntry ? View.VISIBLE : View.GONE);
        holder.clarificationNotesText.setVisibility(hasNotes ? View.VISIBLE : View.GONE);
        if (hasSubmitEntry) {
            holder.submitEntryText.setText(holder.itemView.getContext().getString(
                    R.string.task_submit_entry_format,
                    task.getSubmitEntry().trim()
            ));
        }
        if (hasNotes) {
            holder.clarificationNotesText.setText(holder.itemView.getContext().getString(
                    R.string.task_clarification_notes_format,
                    task.getClarificationNotes().trim()
            ));
        }
    }

    private void bindSubtasks(TaskViewHolder holder, LearningActionCard task) {
        List<SubTask> subtasks = task.getSubtasks();
        if (subtasks == null || subtasks.isEmpty()) {
            holder.subtaskBlock.setVisibility(View.GONE);
            return;
        }
        holder.subtaskBlock.setVisibility(View.VISIBLE);
        int doneCount = 0;
        for (SubTask st : subtasks) {
            if (TaskStatus.DONE.equals(st.getStatus())) doneCount++;
        }
        holder.subtaskTitle.setText("📋 子任务 " + doneCount + "/" + subtasks.size());
        holder.subtaskList.removeAllViews();
        for (SubTask subTask : subtasks) {
            CheckBox cb = new CheckBox(holder.itemView.getContext());
            cb.setText(subTask.getTitle());
            cb.setChecked(TaskStatus.DONE.equals(subTask.getStatus()));
            cb.setTextSize(13);
            cb.setPadding(4, 2, 4, 2);
            cb.setOnCheckedChangeListener((buttonView, isChecked) -> {
                if (onTaskActionListener != null) {
                    onTaskActionListener.onToggleSubtask(task, subTask);
                }
            });
            holder.subtaskList.addView(cb);
        }
        int progress = subtasks.isEmpty() ? 0 : (doneCount * 100 / subtasks.size());
        holder.subtaskProgress.setProgress(progress);
    }

    private void bindMaterials(TaskViewHolder holder, LearningActionCard task) {
        String materialsJson = task.getMaterialsJson();
        if (TextUtils.isEmpty(materialsJson)) {
            holder.materialsText.setVisibility(View.GONE);
            return;
        }
        try {
            JSONArray arr = new JSONArray(materialsJson);
            if (arr.length() == 0) {
                holder.materialsText.setVisibility(View.GONE);
                return;
            }
            StringBuilder sb = new StringBuilder("📎 材料：");
            for (int i = 0; i < arr.length(); i++) {
                if (i > 0) sb.append("、");
                sb.append(arr.getString(i));
            }
            holder.materialsText.setText(sb.toString());
            holder.materialsText.setVisibility(View.VISIBLE);
        } catch (Exception e) {
            Log.e(AppConstants.TAG, "Failed to parse materials JSON", e);
            holder.materialsText.setVisibility(View.GONE);
        }
    }

    private void bindConfidenceSummary(TaskViewHolder holder, LearningActionCard task) {
        String confidenceJson = task.getConfidenceJson();
        if (TextUtils.isEmpty(confidenceJson)) {
            holder.confidenceSummary.setVisibility(View.GONE);
            return;
        }
        try {
            JSONObject conf = new JSONObject(confidenceJson);
            StringBuilder sb = new StringBuilder("置信度：");
            appendConfidence(sb, "标题", conf.optDouble("title", -1));
            appendConfidence(sb, "DDL", conf.optDouble("deadline", -1));
            appendConfidence(sb, "提交入口", conf.optDouble("submit_entry", -1));
            holder.confidenceSummary.setText(sb.toString());
            holder.confidenceSummary.setVisibility(View.VISIBLE);
        } catch (Exception e) {
            Log.e(AppConstants.TAG, "Failed to parse confidence JSON", e);
            holder.confidenceSummary.setVisibility(View.GONE);
        }
    }

    private void appendConfidence(StringBuilder sb, String label, double value) {
        if (value < 0) return;
        if (sb.length() > 4) sb.append("  ");
        sb.append(label);
        if (value >= 0.8) sb.append("✓");
        else if (value >= 0.5) sb.append("⚠");
        else sb.append("✗");
    }

    static class TaskViewHolder extends RecyclerView.ViewHolder {
        private final TextView titleText;
        private final TextView courseText;
        private final TextView startText;
        private final TextView deadlineText;
        private final LinearLayout clarificationBlock;
        private final TextView submitEntryText;
        private final TextView clarificationNotesText;
        private final LinearLayout evidenceBlock;
        private final TextView sourceTypeText;
        private final TextView evidenceText;
        private final TextView aiInferenceText;
        private final TextView statusText;
        private final LinearLayout subtaskBlock;
        private final TextView subtaskTitle;
        private final LinearLayout subtaskList;
        private final ProgressBar subtaskProgress;
        private final TextView materialsText;
        private final TextView confidenceSummary;
        private final Button startButton;
        private final Button focusButton;
        private final Button completeButton;
        private final Button cancelButton;
        private final Button deleteButton;

        TaskViewHolder(@NonNull View itemView) {
            super(itemView);
            titleText = itemView.findViewById(R.id.taskTitleText);
            courseText = itemView.findViewById(R.id.taskCourseText);
            startText = itemView.findViewById(R.id.taskStartText);
            deadlineText = itemView.findViewById(R.id.taskDeadlineText);
            clarificationBlock = itemView.findViewById(R.id.taskClarificationBlock);
            submitEntryText = itemView.findViewById(R.id.taskSubmitEntryText);
            clarificationNotesText = itemView.findViewById(R.id.taskClarificationNotesText);
            evidenceBlock = itemView.findViewById(R.id.taskEvidenceBlock);
            sourceTypeText = itemView.findViewById(R.id.taskSourceTypeText);
            evidenceText = itemView.findViewById(R.id.taskEvidenceText);
            aiInferenceText = itemView.findViewById(R.id.taskAiInferenceText);
            statusText = itemView.findViewById(R.id.taskStatusText);
            subtaskBlock = itemView.findViewById(R.id.taskSubtaskBlock);
            subtaskTitle = itemView.findViewById(R.id.taskSubtaskTitle);
            subtaskList = itemView.findViewById(R.id.taskSubtaskList);
            subtaskProgress = itemView.findViewById(R.id.taskSubtaskProgress);
            materialsText = itemView.findViewById(R.id.taskMaterialsText);
            confidenceSummary = itemView.findViewById(R.id.taskConfidenceSummary);
            startButton = itemView.findViewById(R.id.taskStartButton);
            focusButton = itemView.findViewById(R.id.taskFocusButton);
            completeButton = itemView.findViewById(R.id.taskCompleteButton);
            cancelButton = itemView.findViewById(R.id.taskCancelButton);
            deleteButton = itemView.findViewById(R.id.taskDeleteButton);
        }
    }
}
