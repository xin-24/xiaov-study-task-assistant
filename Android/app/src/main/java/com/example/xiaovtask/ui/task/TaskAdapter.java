package com.example.xiaovtask.ui.task;

import android.transition.AutoTransition;
import android.transition.TransitionManager;
import android.text.TextUtils;
import android.text.format.DateFormat;
import android.util.Log;
import android.util.TypedValue;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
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
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class TaskAdapter extends RecyclerView.Adapter<TaskAdapter.TaskViewHolder> {
    private static final long DETAIL_TRANSITION_DURATION_MS = 180L;
    private final List<LearningActionCard> tasks = new ArrayList<>();
    private final Set<Long> expandedTaskIds = new HashSet<>();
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
        Set<Long> availableTaskIds = new HashSet<>();
        for (LearningActionCard task : tasks) {
            availableTaskIds.add(task.getId());
        }
        expandedTaskIds.retainAll(availableTaskIds);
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
        holder.courseText.setVisibility(TextUtils.isEmpty(task.getCourse()) ? View.GONE : View.VISIBLE);
        String deadline = DateFormat.format("M月d日 HH:mm", task.getDeadline()).toString();
        bindExecutionTime(holder, task);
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
        holder.focusButton.setVisibility(canFocus ? View.VISIBLE : View.GONE);
        holder.focusButton.setEnabled(canFocus);
        holder.completeButton.setVisibility(canComplete ? View.VISIBLE : View.GONE);
        holder.completeButton.setEnabled(canComplete);
        holder.startButton.setOnClickListener(view -> {
            if (onTaskActionListener != null) {
                onTaskActionListener.onStartTask(task);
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
        bindDetailToggle(holder, task);
        bindMoreActions(holder, task, canCancel);
    }

    private void bindExecutionTime(TaskViewHolder holder, LearningActionCard task) {
        if (task.getPlannedStartTime() != null) {
            String plannedStart = DateFormat.format(
                    "M月d日 HH:mm",
                    task.getPlannedStartTime()
            ).toString();
            int durationMinutes = task.getEstimatedDurationMinutes() == null
                    ? 0
                    : task.getEstimatedDurationMinutes();
            holder.startText.setText(holder.itemView.getContext().getString(
                    R.string.task_planned_start_format,
                    plannedStart,
                    durationMinutes
            ));
            return;
        }
        String latestStart = DateFormat.format("M月d日 HH:mm", task.getLatestStartTime()).toString();
        holder.startText.setText(holder.itemView.getContext().getString(
                R.string.task_start_format,
                latestStart
        ));
    }

    private void bindDetailToggle(TaskViewHolder holder, LearningActionCard task) {
        boolean expanded = expandedTaskIds.contains(task.getId());
        renderDetailState(holder, expanded);
        holder.detailToggleButton.setOnClickListener(view -> {
            boolean shouldExpand = !expandedTaskIds.contains(task.getId());
            if (shouldExpand) {
                expandedTaskIds.add(task.getId());
            } else {
                expandedTaskIds.remove(task.getId());
            }
            AutoTransition transition = new AutoTransition();
            transition.setDuration(DETAIL_TRANSITION_DURATION_MS);
            TransitionManager.beginDelayedTransition((ViewGroup) holder.itemView, transition);
            renderDetailState(holder, shouldExpand);
        });
    }

    private void renderDetailState(TaskViewHolder holder, boolean expanded) {
        holder.detailContainer.setVisibility(expanded ? View.VISIBLE : View.GONE);
        holder.detailToggleButton.setText(expanded
                ? R.string.task_detail_collapse
                : R.string.task_detail_expand);
        holder.detailToggleButton.setSelected(expanded);
    }

    private void bindMoreActions(
            TaskViewHolder holder,
            LearningActionCard task,
            boolean canCancel
    ) {
        holder.moreButton.setOnClickListener(anchor -> {
            PopupMenu popupMenu = new PopupMenu(anchor.getContext(), anchor);
            popupMenu.inflate(R.menu.menu_task_actions);
            popupMenu.getMenu().findItem(R.id.actionCancelTask).setVisible(canCancel);
            popupMenu.setOnMenuItemClickListener(item -> handleMoreAction(item.getItemId(), task));
            popupMenu.show();
        });
    }

    private boolean handleMoreAction(int itemId, LearningActionCard task) {
        if (onTaskActionListener == null) {
            return false;
        }
        if (itemId == R.id.actionCancelTask) {
            onTaskActionListener.onCancelTask(task);
            return true;
        }
        if (itemId == R.id.actionDeleteTask) {
            onTaskActionListener.onDeleteTask(task);
            return true;
        }
        return false;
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
            return R.drawable.bg_chip_primary;
        }
        if (TaskStatus.DONE.equals(status)) {
            return R.drawable.bg_chip_success;
        }
        if (TaskStatus.ENDED.equals(status)) {
            return R.drawable.bg_task_status_neutral;
        }
        if (TaskStatus.CANCELED.equals(status)) {
            return R.drawable.bg_task_status_neutral;
        }
        return R.drawable.bg_chip_warning;
    }

    private int toStatusTextColor(String status) {
        if (TaskStatus.DOING.equals(status)) {
            return R.color.color_primary;
        }
        if (TaskStatus.DONE.equals(status)) {
            return R.color.color_success;
        }
        if (TaskStatus.ENDED.equals(status)) {
            return R.color.color_text_secondary;
        }
        if (TaskStatus.CANCELED.equals(status)) {
            return R.color.color_text_secondary;
        }
        return R.color.color_warning;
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
        holder.clarificationOptionsText.setVisibility(hasNotes ? View.VISIBLE : View.GONE);
        if (hasSubmitEntry) {
            holder.submitEntryText.setText(holder.itemView.getContext().getString(
                    R.string.task_submit_entry_format,
                    task.getSubmitEntry().trim()
            ));
        }
        if (hasNotes) {
            holder.clarificationOptionsText.setText(holder.itemView.getContext().getString(
                    R.string.task_clarification_notes_format,
                    task.getClarificationNotes().trim()
            ));
        }
    }

    private void bindSubtasks(TaskViewHolder holder, LearningActionCard task) {
        List<SubTask> subtasks = task.getSubtasks();
        if (subtasks == null || subtasks.isEmpty()) {
            holder.subtaskContainer.setVisibility(View.GONE);
            holder.subtaskDetailBlock.setVisibility(View.GONE);
            holder.subtaskList.removeAllViews();
            return;
        }
        holder.subtaskContainer.setVisibility(View.VISIBLE);
        holder.subtaskDetailBlock.setVisibility(View.VISIBLE);
        int doneCount = 0;
        for (SubTask st : subtasks) {
            if (TaskStatus.DONE.equals(st.getStatus())) doneCount++;
        }
        holder.subtaskProgressText.setText(holder.itemView.getContext().getString(
                R.string.task_subtask_progress_format,
                doneCount,
                subtasks.size()
        ));
        holder.subtaskList.removeAllViews();
        for (SubTask subTask : subtasks) {
            CheckBox cb = new CheckBox(holder.itemView.getContext());
            cb.setText(subTask.getTitle());
            cb.setChecked(TaskStatus.DONE.equals(subTask.getStatus()));
            cb.setTextColor(holder.itemView.getContext().getColor(R.color.color_text_primary));
            cb.setTextSize(
                    TypedValue.COMPLEX_UNIT_PX,
                    holder.itemView.getResources().getDimension(R.dimen.text_size_body_small)
            );
            int horizontalPadding = holder.itemView.getResources()
                    .getDimensionPixelSize(R.dimen.spacing_4);
            int verticalPadding = holder.itemView.getResources()
                    .getDimensionPixelSize(R.dimen.spacing_2);
            cb.setPadding(horizontalPadding, verticalPadding, horizontalPadding, verticalPadding);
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
            StringBuilder sb = new StringBuilder(holder.itemView.getContext().getString(
                    R.string.task_materials_label
            ));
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
            StringBuilder sb = new StringBuilder(holder.itemView.getContext().getString(
                    R.string.task_confidence_label
            )).append("：");
            appendConfidence(
                    sb,
                    holder.itemView.getContext().getString(R.string.confirm_title_label),
                    conf.optDouble("title", -1)
            );
            appendConfidence(
                    sb,
                    holder.itemView.getContext().getString(R.string.confirm_deadline_label),
                    conf.optDouble("deadline", -1)
            );
            appendConfidence(
                    sb,
                    holder.itemView.getContext().getString(R.string.confirm_submit_entry_label),
                    conf.optDouble("submit_entry", -1)
            );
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
        private final TextView clarificationOptionsText;
        private final LinearLayout evidenceBlock;
        private final TextView sourceTypeText;
        private final TextView evidenceText;
        private final TextView aiInferenceText;
        private final TextView statusText;
        private final LinearLayout subtaskContainer;
        private final TextView subtaskProgressText;
        private final LinearLayout subtaskList;
        private final ProgressBar subtaskProgress;
        private final LinearLayout subtaskDetailBlock;
        private final TextView materialsText;
        private final TextView confidenceSummary;
        private final Button startButton;
        private final Button focusButton;
        private final Button completeButton;
        private final Button detailToggleButton;
        private final Button moreButton;
        private final LinearLayout detailContainer;

        TaskViewHolder(@NonNull View itemView) {
            super(itemView);
            titleText = itemView.findViewById(R.id.taskTitleText);
            courseText = itemView.findViewById(R.id.taskCourseText);
            startText = itemView.findViewById(R.id.taskStartText);
            deadlineText = itemView.findViewById(R.id.taskDeadlineText);
            clarificationBlock = itemView.findViewById(R.id.taskClarificationBlock);
            submitEntryText = itemView.findViewById(R.id.taskSubmitEntryText);
            clarificationOptionsText = itemView.findViewById(R.id.taskClarificationOptionsText);
            evidenceBlock = itemView.findViewById(R.id.taskEvidenceBlock);
            sourceTypeText = itemView.findViewById(R.id.taskSourceTypeText);
            evidenceText = itemView.findViewById(R.id.taskEvidenceText);
            aiInferenceText = itemView.findViewById(R.id.taskAiInferenceText);
            statusText = itemView.findViewById(R.id.taskStatusText);
            subtaskContainer = itemView.findViewById(R.id.taskSubtaskContainer);
            subtaskProgressText = itemView.findViewById(R.id.taskSubtaskProgressText);
            subtaskList = itemView.findViewById(R.id.taskSubtaskList);
            subtaskProgress = itemView.findViewById(R.id.taskSubtaskProgress);
            subtaskDetailBlock = itemView.findViewById(R.id.taskSubtaskDetailBlock);
            materialsText = itemView.findViewById(R.id.taskMaterialsText);
            confidenceSummary = itemView.findViewById(R.id.taskConfidenceSummary);
            startButton = itemView.findViewById(R.id.taskStartButton);
            focusButton = itemView.findViewById(R.id.taskFocusButton);
            completeButton = itemView.findViewById(R.id.taskCompleteButton);
            detailToggleButton = itemView.findViewById(R.id.taskDetailToggleButton);
            moreButton = itemView.findViewById(R.id.taskMoreButton);
            detailContainer = itemView.findViewById(R.id.taskDetailContainer);
        }
    }
}
