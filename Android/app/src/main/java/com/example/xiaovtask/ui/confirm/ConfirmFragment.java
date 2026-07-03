package com.example.xiaovtask.ui.confirm;

import android.app.Fragment;
import android.graphics.drawable.GradientDrawable;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.Log;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.lifecycle.Observer;

import com.example.xiaovtask.R;
import com.example.xiaovtask.common.AppResult;
import com.example.xiaovtask.constant.AppConstants;
import com.example.xiaovtask.constant.DeadlineStatus;
import com.example.xiaovtask.constant.FieldEvidenceSource;
import com.example.xiaovtask.di.ServiceLocator;
import com.example.xiaovtask.model.RecognitionResult;
import com.example.xiaovtask.model.PlanPreview;
import com.example.xiaovtask.model.SaveCardResult;
import com.example.xiaovtask.model.TimeConflict;
import com.example.xiaovtask.model.TimeSlot;
import com.example.xiaovtask.ui.main.MainActivity;
import com.example.xiaovtask.util.LearningCardValidator;

import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

@SuppressWarnings("deprecation")
public class ConfirmFragment extends Fragment {
    private static final String ARG_RAW_TEXT = "raw_text";
    private static final String ARG_TITLE = "title";
    private static final String ARG_SUBJECT = "subject";
    private static final String ARG_DEADLINE = "deadline";
    private static final String ARG_DEADLINE_STATUS = "deadline_status";
    private static final String ARG_REMINDER_MINUTES = "reminder_minutes";
    private static final String ARG_SOURCE_TYPE = "source_type";
    private static final String ARG_EVIDENCE_TEXT = "evidence_text";
    private static final String ARG_AI_INFERENCE = "ai_inference";
    private static final String ARG_SUBMIT_ENTRY = "submit_entry";
    private static final String ARG_DEADLINE_TIME_DEFAULTED = "deadline_time_defaulted";
    private static final String ARG_SUBMIT_ENTRY_MISSING = "submit_entry_missing";
    private static final String ARG_CLARIFICATION_QUESTIONS = "clarification_questions";
    private static final String ARG_SUBTASKS = "subtasks";
    private static final String ARG_CONFIDENCE_JSON = "confidence_json";
    private static final String ARG_FIELD_SOURCES_JSON = "field_sources_json";
    private static final String ARG_MATERIALS = "materials";
    private static final String ARG_URGENCY = "urgency";

    private EditText titleEditText;
    private EditText subjectEditText;
    private EditText deadlineEditText;
    private EditText reminderEditText;
    private EditText durationEditText;
    private EditText preferredStartEditText;
    private EditText submitEntryEditText;
    private TextView sourceText;
    private TextView sourceTypeText;
    private TextView evidenceText;
    private TextView aiInferenceText;
    private LinearLayout clarificationBlock;
    private TextView clarificationText;
    private TextView messageText;
    private ProgressBar progressBar;
    private Button saveButton;
    private Button previewPlanButton;
    private LinearLayout planPreviewBlock;
    private TextView planPreviewText;
    private CheckBox usePlanCheckBox;
    private CheckBox planStartReminderCheckBox;
    // 置信度标签
    private TextView titleConfidenceText;
    private TextView subjectConfidenceText;
    private TextView deadlineConfidenceText;
    private TextView submitEntryConfidenceText;
    // 材料清单
    private LinearLayout materialsBlock;
    private EditText subtasksEditText;
    private EditText materialsText;
    private ConfirmViewModel viewModel;
    private Observer<AppResult<SaveCardResult>> saveObserver;
    private Observer<AppResult<PlanPreview>> planPreviewObserver;
    private ArrayList<String> suggestedSubtasks;
    private ArrayList<String> materials;
    private boolean deadlineTimeDefaulted;
    private boolean deadlineMissing;
    private boolean submitEntryMissing;
    private String confidenceJson;
    private String fieldSourcesJson;
    private String initialTitle;
    private String initialSubject;
    private String initialDeadlineText;
    private String initialSubmitEntry;
    private PlanPreview latestPlanPreview;
    private long previewDeadline;
    private int previewDuration;
    private Long previewPreferredStart;

    public static ConfirmFragment newInstance(RecognitionResult result) {
        ConfirmFragment fragment = new ConfirmFragment();
        Bundle args = new Bundle();
        args.putString(ARG_RAW_TEXT, result.getRawText());
        args.putString(ARG_TITLE, result.getTitle());
        args.putString(ARG_SUBJECT, result.getSubject());
        args.putLong(ARG_DEADLINE, result.getDeadline());
        args.putString(ARG_DEADLINE_STATUS, result.getDeadlineStatus());
        args.putInt(ARG_REMINDER_MINUTES, result.getReminderBeforeMinutes());
        args.putString(ARG_SOURCE_TYPE, result.getSourceType());
        args.putString(ARG_EVIDENCE_TEXT, result.getEvidenceText());
        args.putString(ARG_AI_INFERENCE, result.getAiInference());
        args.putString(ARG_SUBMIT_ENTRY, result.getSubmitEntry());
        args.putBoolean(ARG_DEADLINE_TIME_DEFAULTED, result.isDeadlineTimeDefaulted());
        args.putBoolean(ARG_SUBMIT_ENTRY_MISSING, result.isSubmitEntryMissing());
        args.putStringArrayList(ARG_CLARIFICATION_QUESTIONS, new ArrayList<>(result.getClarificationQuestions()));
        args.putStringArrayList(ARG_SUBTASKS, new ArrayList<>(result.getSuggestedSubtasks()));
        args.putString(ARG_CONFIDENCE_JSON, result.getConfidenceJson());
        args.putString(ARG_FIELD_SOURCES_JSON, result.getFieldSourcesJson());
        args.putStringArrayList(ARG_MATERIALS, new ArrayList<>(result.getMaterials()));
        args.putString(ARG_URGENCY, result.getUrgency());
        fragment.setArguments(args);
        return fragment;
    }

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_confirm, container, false);
        bindViews(view);
        setupInitialValues();
        setupDeadlineValidation();
        setupEditableEvidenceTracking();
        setupViewModel();
        saveButton.setOnClickListener(button -> saveEditedResult());
        previewPlanButton.setOnClickListener(button -> previewPlan());
        usePlanCheckBox.setOnCheckedChangeListener((button, checked) -> {
            planStartReminderCheckBox.setEnabled(checked);
            if (!checked) {
                planStartReminderCheckBox.setChecked(false);
            }
        });
        return view;
    }

    @Override
    public void onDestroyView() {
        if (viewModel != null && saveObserver != null) {
            viewModel.getSaveResult().removeObserver(saveObserver);
        }
        if (viewModel != null && planPreviewObserver != null) {
            viewModel.getPlanPreviewResult().removeObserver(planPreviewObserver);
        }
        super.onDestroyView();
    }

    private void bindViews(View view) {
        titleEditText = view.findViewById(R.id.confirmTitleEditText);
        subjectEditText = view.findViewById(R.id.confirmSubjectEditText);
        deadlineEditText = view.findViewById(R.id.confirmDeadlineEditText);
        reminderEditText = view.findViewById(R.id.confirmReminderEditText);
        durationEditText = view.findViewById(R.id.confirmDurationEditText);
        preferredStartEditText = view.findViewById(R.id.confirmPreferredStartEditText);
        submitEntryEditText = view.findViewById(R.id.confirmSubmitEntryEditText);
        sourceText = view.findViewById(R.id.confirmSourceText);
        sourceTypeText = view.findViewById(R.id.confirmSourceTypeText);
        evidenceText = view.findViewById(R.id.confirmEvidenceText);
        aiInferenceText = view.findViewById(R.id.confirmAiInferenceText);
        clarificationBlock = view.findViewById(R.id.confirmClarificationBlock);
        clarificationText = view.findViewById(R.id.confirmClarificationText);
        messageText = view.findViewById(R.id.confirmMessageText);
        progressBar = view.findViewById(R.id.confirmProgressBar);
        saveButton = view.findViewById(R.id.confirmSaveButton);
        previewPlanButton = view.findViewById(R.id.confirmPreviewPlanButton);
        planPreviewBlock = view.findViewById(R.id.confirmPlanPreviewBlock);
        planPreviewText = view.findViewById(R.id.confirmPlanPreviewText);
        usePlanCheckBox = view.findViewById(R.id.confirmUsePlanCheckBox);
        planStartReminderCheckBox = view.findViewById(R.id.confirmPlanStartReminderCheckBox);
        // 置信度标签
        titleConfidenceText = view.findViewById(R.id.confirmTitleConfidence);
        subjectConfidenceText = view.findViewById(R.id.confirmSubjectConfidence);
        deadlineConfidenceText = view.findViewById(R.id.confirmDeadlineConfidence);
        submitEntryConfidenceText = view.findViewById(R.id.confirmSubmitEntryConfidence);
        // 材料清单
        materialsBlock = view.findViewById(R.id.confirmMaterialsBlock);
        subtasksEditText = view.findViewById(R.id.confirmSubtasksEditText);
        materialsText = view.findViewById(R.id.confirmMaterialsText);
    }

    private void setupInitialValues() {
        Bundle args = getArguments();
        if (args == null) {
            return;
        }
        titleEditText.setText(args.getString(ARG_TITLE));
        subjectEditText.setText(args.getString(ARG_SUBJECT));
        long recognizedDeadline = args.getLong(ARG_DEADLINE);
        deadlineEditText.setText(recognizedDeadline > 0L ? formatDeadline(recognizedDeadline) : "");
        reminderEditText.setText(String.valueOf(args.getInt(ARG_REMINDER_MINUTES)));
        durationEditText.setText(R.string.confirm_default_duration);
        submitEntryEditText.setText(args.getString(ARG_SUBMIT_ENTRY));
        sourceText.setText(args.getString(ARG_RAW_TEXT));
        sourceTypeText.setText(getString(
                R.string.confirm_source_type_format,
                orDefault(args.getString(ARG_SOURCE_TYPE), getString(R.string.notice_source_text))
        ));
        evidenceText.setText(getString(
                R.string.confirm_evidence_format,
                orDefault(args.getString(ARG_EVIDENCE_TEXT), args.getString(ARG_RAW_TEXT))
        ));
        aiInferenceText.setText(getString(
                R.string.confirm_ai_inference_format,
                orDefault(args.getString(ARG_AI_INFERENCE), buildAiInference(args.getLong(ARG_DEADLINE)))
        ));
        suggestedSubtasks = args.getStringArrayList(ARG_SUBTASKS);
        if (suggestedSubtasks == null) {
            suggestedSubtasks = new ArrayList<>();
        }
        subtasksEditText.setText(joinLinesWithoutBullets(suggestedSubtasks));
        deadlineTimeDefaulted = args.getBoolean(ARG_DEADLINE_TIME_DEFAULTED);
        deadlineMissing = DeadlineStatus.MISSING.equals(args.getString(ARG_DEADLINE_STATUS));
        submitEntryMissing = args.getBoolean(ARG_SUBMIT_ENTRY_MISSING);
        renderClarificationQuestions(args.getStringArrayList(ARG_CLARIFICATION_QUESTIONS));
        // 置信度
        confidenceJson = args.getString(ARG_CONFIDENCE_JSON);
        fieldSourcesJson = args.getString(ARG_FIELD_SOURCES_JSON);
        renderFieldEvidenceTags(fieldSourcesJson);
        // 材料清单
        materials = args.getStringArrayList(ARG_MATERIALS);
        renderMaterials(materials);
        initialTitle = normalizedText(titleEditText);
        initialSubject = normalizedText(subjectEditText);
        initialDeadlineText = normalizedText(deadlineEditText);
        initialSubmitEntry = normalizedText(submitEntryEditText);
    }

    private void setupViewModel() {
        viewModel = new ConfirmViewModel(
                ServiceLocator.provideTaskRepository(),
                ServiceLocator.providePlanningRepository()
        );
        saveObserver = this::renderSaveResult;
        viewModel.getSaveResult().observeForever(saveObserver);
        planPreviewObserver = this::renderPlanPreview;
        viewModel.getPlanPreviewResult().observeForever(planPreviewObserver);
    }

    private void saveEditedResult() {
        String title = normalizedText(titleEditText);
        if (!LearningCardValidator.isValidTitle(title)) {
            showMessage(R.string.confirm_title_error);
            return;
        }
        Long deadline = parseDeadline(deadlineEditText.getText().toString());
        if (deadline == null) {
            showMessage(R.string.confirm_deadline_error);
            return;
        }
        if (deadline <= System.currentTimeMillis()) {
            showMessage(R.string.confirm_deadline_past_error);
            return;
        }
        Integer reminderMinutes = parseReminderMinutes();
        if (!LearningCardValidator.isValidReminderMinutes(reminderMinutes)) {
            showMessage(R.string.confirm_reminder_error);
            return;
        }
        Integer durationMinutes = parseDurationMinutes();
        if (durationMinutes == null) {
            showMessage(R.string.confirm_duration_error);
            return;
        }
        TimeSlot plannedSlot = resolveSelectedPlan(deadline, durationMinutes);
        if (usePlanCheckBox.isChecked() && plannedSlot == null) {
            return;
        }
        boolean deadlineEdited = hasChanged(
                initialDeadlineText,
                normalizedText(deadlineEditText)
        );
        boolean effectiveTimeDefaulted = deadlineTimeDefaulted && !deadlineEdited;
        RecognitionResult result = new RecognitionResult();
        result.setRawText(sourceText.getText().toString());
        result.setTitle(title);
        result.setSubject(normalizedText(subjectEditText));
        result.setDeadline(deadline);
        result.setDeadlineStatus(deadlineMissing || deadlineEdited
                ? DeadlineStatus.USER_CONFIRMED
                : getArguments().getString(ARG_DEADLINE_STATUS, DeadlineStatus.EXPLICIT));
        result.setReminderBeforeMinutes(reminderMinutes);
        result.setSourceType(readFormattedValue(sourceTypeText.getText().toString(), "来源："));
        result.setEvidenceText(readFormattedValue(evidenceText.getText().toString(), "证据："));
        result.setAiInference(buildAiInference(deadline));
        result.setSubmitEntry(normalizedText(submitEntryEditText));
        result.setDeadlineTimeDefaulted(effectiveTimeDefaulted);
        result.setSubmitEntryMissing(submitEntryMissing && result.getSubmitEntry().isEmpty());
        result.setClarificationQuestions(buildCurrentClarificationNotes(
                result.getSubmitEntry(), effectiveTimeDefaulted
        ));
        suggestedSubtasks = parseEditableList(subtasksEditText.getText().toString(), 12);
        result.setSuggestedSubtasks(suggestedSubtasks);
        result.setConfidenceJson(confidenceJson);
        result.setFieldSourcesJson(buildCurrentFieldSourcesJson());
        materials = parseEditableList(materialsText.getText().toString(), 6);
        result.setMaterials(materials);
        result.setUrgency(getArguments() != null ? getArguments().getString(ARG_URGENCY, "normal") : "normal");
        viewModel.saveRecognitionResult(
                result,
                durationMinutes,
                plannedSlot,
                planStartReminderCheckBox.isChecked()
        );
    }

    private void previewPlan() {
        Long deadline = parseDeadline(deadlineEditText.getText().toString());
        if (deadline == null) {
            showMessage(R.string.confirm_deadline_error);
            return;
        }
        if (deadline <= System.currentTimeMillis()) {
            showMessage(R.string.confirm_deadline_past_error);
            return;
        }
        Integer durationMinutes = parseDurationMinutes();
        if (durationMinutes == null) {
            showMessage(R.string.confirm_duration_error);
            return;
        }
        Long preferredStart = parsePreferredStart();
        if (!preferredStartEditText.getText().toString().trim().isEmpty() && preferredStart == null) {
            showMessage(R.string.confirm_preferred_start_error);
            return;
        }
        if (preferredStart != null && preferredStart <= System.currentTimeMillis()) {
            showMessage(R.string.confirm_preferred_start_past_error);
            return;
        }
        if (preferredStart != null
                && preferredStart + durationMinutes * 60L * 1000L > deadline) {
            showMessage(R.string.confirm_preferred_start_exceeds_deadline_error);
            return;
        }
        latestPlanPreview = null;
        usePlanCheckBox.setChecked(false);
        usePlanCheckBox.setEnabled(false);
        planStartReminderCheckBox.setChecked(false);
        planStartReminderCheckBox.setEnabled(false);
        previewDeadline = deadline;
        previewDuration = durationMinutes;
        previewPreferredStart = preferredStart;
        viewModel.previewPlan(deadline, durationMinutes, preferredStart);
    }

    private void renderSaveResult(AppResult<SaveCardResult> result) {
        if (result.getStatus() == AppResult.Status.LOADING) {
            progressBar.setVisibility(View.VISIBLE);
            saveButton.setEnabled(false);
            messageText.setVisibility(View.GONE);
            return;
        }
        progressBar.setVisibility(View.GONE);
        saveButton.setEnabled(true);
        if (result.getStatus() == AppResult.Status.SUCCESS) {
            SaveCardResult saveData = result.getData();
            if (saveData != null && saveData.isNeedPermission()) {
                ((MainActivity) getActivity()).requestReminderPermission(
                        saveData.getPermissionToRequest()
                );
            }
            String message = saveData == null || saveData.getMessage() == null
                    ? getString(R.string.confirm_save_error)
                    : saveData.getMessage();
            Toast.makeText(getActivity(), message, Toast.LENGTH_SHORT).show();
            ((MainActivity) getActivity()).openTaskPage();
            return;
        }
        String errorMessage = AppConstants.ERROR_TASK_CREATE_INVALID.equals(result.getMessage())
                ? getString(R.string.confirm_save_invalid)
                : result.getMessage() == null
                ? getString(R.string.confirm_save_error)
                : result.getMessage();
        messageText.setText(errorMessage);
        messageText.setVisibility(View.VISIBLE);
    }

    private void renderPlanPreview(AppResult<PlanPreview> result) {
        if (result.getStatus() == AppResult.Status.LOADING) {
            previewPlanButton.setEnabled(false);
            planPreviewBlock.setVisibility(View.VISIBLE);
            planPreviewText.setText(R.string.confirm_plan_loading);
            return;
        }
        previewPlanButton.setEnabled(true);
        planPreviewBlock.setVisibility(View.VISIBLE);
        if (result.getStatus() != AppResult.Status.SUCCESS || result.getData() == null) {
            latestPlanPreview = null;
            usePlanCheckBox.setEnabled(false);
            planStartReminderCheckBox.setEnabled(false);
            planPreviewText.setText(R.string.confirm_plan_preview_error);
            return;
        }
        latestPlanPreview = result.getData();
        TimeSlot suggestedSlot = latestPlanPreview.getSuggestedSlot();
        if (suggestedSlot == null) {
            usePlanCheckBox.setEnabled(false);
            planStartReminderCheckBox.setEnabled(false);
            planPreviewText.setText(R.string.confirm_plan_no_slot);
            return;
        }
        if (latestPlanPreview.hasConflict()) {
            usePlanCheckBox.setEnabled(false);
            planStartReminderCheckBox.setEnabled(false);
            planPreviewText.setText(formatConflicts(latestPlanPreview));
            return;
        }
        usePlanCheckBox.setEnabled(true);
        planPreviewText.setText(formatPlanSuggestion(latestPlanPreview));
    }

    private TimeSlot resolveSelectedPlan(long deadline, int durationMinutes) {
        if (!usePlanCheckBox.isChecked()) {
            return null;
        }
        Long preferredStart = parsePreferredStart();
        if (preferredStart != null
                && (preferredStart <= System.currentTimeMillis()
                || preferredStart + durationMinutes * 60L * 1000L > deadline)) {
            showMessage(R.string.confirm_plan_refresh_required);
            return null;
        }
        if (latestPlanPreview == null
                || latestPlanPreview.getSuggestedSlot() == null
                || latestPlanPreview.hasConflict()
                || previewDeadline != deadline
                || previewDuration != durationMinutes
                || !sameOptionalTime(previewPreferredStart, preferredStart)) {
            showMessage(R.string.confirm_plan_refresh_required);
            return null;
        }
        return latestPlanPreview.getSuggestedSlot();
    }

    private Integer parseDurationMinutes() {
        try {
            int duration = Integer.parseInt(durationEditText.getText().toString().trim());
            return duration >= 1 && duration <= 720 ? duration : null;
        } catch (Exception exception) {
            return null;
        }
    }

    private Long parsePreferredStart() {
        String value = preferredStartEditText.getText().toString().trim();
        return value.isEmpty() ? null : parseDeadline(value);
    }

    private boolean sameOptionalTime(Long left, Long right) {
        return left == null ? right == null : left.equals(right);
    }

    private String formatPlanSuggestion(PlanPreview preview) {
        StringBuilder text = new StringBuilder(getString(
                R.string.confirm_plan_suggested_format,
                formatDeadline(preview.getSuggestedSlot().getStartMillis())
                        + " - " + formatTime(preview.getSuggestedSlot().getEndMillis())
        ));
        if (preview.getAlternatives().size() > 1) {
            text.append('\n').append(getString(
                    R.string.confirm_plan_alternatives_format,
                    formatAlternativeSlots(preview.getAlternatives(), 1)
            ));
        }
        return text.toString();
    }

    private String formatConflicts(PlanPreview preview) {
        StringBuilder text = new StringBuilder();
        for (TimeConflict conflict : preview.getConflicts()) {
            if (text.length() > 0) {
                text.append('\n');
            }
            text.append(getString(
                    R.string.confirm_plan_conflict_format,
                    conflict.getConflictingTask().getTitle(),
                    formatDeadline(conflict.getOverlapSlot().getStartMillis())
                            + " - " + formatTime(conflict.getOverlapSlot().getEndMillis())
            ));
        }
        if (!preview.getAlternatives().isEmpty()) {
            text.append('\n').append(getString(
                    R.string.confirm_plan_alternatives_format,
                    formatAlternativeSlots(preview.getAlternatives(), 0)
            ));
        }
        return text.toString();
    }

    private String formatAlternativeSlots(java.util.List<TimeSlot> slots, int startIndex) {
        StringBuilder text = new StringBuilder();
        for (int index = startIndex; index < slots.size(); index++) {
            if (text.length() > 0) {
                text.append("；");
            }
            TimeSlot slot = slots.get(index);
            text.append(formatDeadline(slot.getStartMillis()))
                    .append(" - ")
                    .append(formatTime(slot.getEndMillis()));
        }
        return text.toString();
    }

    private String formatTime(long time) {
        SimpleDateFormat formatter = new SimpleDateFormat("HH:mm", Locale.CHINA);
        formatter.setTimeZone(TimeZone.getTimeZone("Asia/Shanghai"));
        return formatter.format(new Date(time));
    }

    private void showMessage(int messageResId) {
        messageText.setText(messageResId);
        messageText.setVisibility(View.VISIBLE);
    }

    /** 展示字段来自原文、规则还是AI推断；不把模型自评数值伪装成统计置信度。 */
    private void renderFieldEvidenceTags(String sourcesJson) {
        if (sourcesJson == null || sourcesJson.isEmpty()) {
            return;
        }
        try {
            JSONObject sources = new JSONObject(sourcesJson);
            setEvidenceTag(titleConfidenceText, sources.optString("title", FieldEvidenceSource.MISSING));
            setEvidenceTag(subjectConfidenceText, sources.optString("subject", FieldEvidenceSource.MISSING));
            setEvidenceTag(deadlineConfidenceText, sources.optString("deadline", FieldEvidenceSource.MISSING));
            setEvidenceTag(submitEntryConfidenceText, sources.optString("submit_entry", FieldEvidenceSource.MISSING));
        } catch (Exception e) {
            Log.e(AppConstants.TAG, "Failed to parse field evidence JSON", e);
        }
    }

    private void updateEditedEvidenceTags() {
        JSONObject sources = parseFieldSources();
        setEvidenceTag(
                titleConfidenceText,
                resolvedSource(sources, "title", hasChanged(initialTitle, normalizedText(titleEditText)))
        );
        setEvidenceTag(
                subjectConfidenceText,
                resolvedSource(sources, "subject", hasChanged(initialSubject, normalizedText(subjectEditText)))
        );
        boolean deadlineConfirmed = hasChanged(initialDeadlineText, normalizedText(deadlineEditText))
                || (deadlineMissing && !normalizedText(deadlineEditText).isEmpty());
        setEvidenceTag(
                deadlineConfidenceText,
                resolvedSource(sources, "deadline", deadlineConfirmed)
        );
        setEvidenceTag(
                submitEntryConfidenceText,
                resolvedSource(
                        sources,
                        "submit_entry",
                        hasChanged(initialSubmitEntry, normalizedText(submitEntryEditText))
                )
        );
    }

    private String buildCurrentFieldSourcesJson() {
        JSONObject sources = parseFieldSources();
        try {
            sources.put("title", currentSource(sources, "title", initialTitle, titleEditText));
            sources.put("subject", currentSource(sources, "subject", initialSubject, subjectEditText));
            boolean deadlineConfirmed = hasChanged(
                    initialDeadlineText, normalizedText(deadlineEditText)
            ) || (deadlineMissing && !normalizedText(deadlineEditText).isEmpty());
            sources.put("deadline", resolvedSource(sources, "deadline", deadlineConfirmed));
            sources.put("submit_entry", currentSource(
                    sources, "submit_entry", initialSubmitEntry, submitEntryEditText
            ));
        } catch (Exception exception) {
            Log.e(AppConstants.TAG, "Failed to build confirmed field sources", exception);
        }
        return sources.toString();
    }

    private String currentSource(
            JSONObject sources,
            String field,
            String initialValue,
            EditText editText
    ) {
        return resolvedSource(
                sources,
                field,
                hasChanged(initialValue, normalizedText(editText))
        );
    }

    private String resolvedSource(JSONObject sources, String field, boolean userConfirmed) {
        return userConfirmed
                ? FieldEvidenceSource.USER_CONFIRMED
                : sources.optString(field, FieldEvidenceSource.MISSING);
    }

    private JSONObject parseFieldSources() {
        if (fieldSourcesJson == null || fieldSourcesJson.trim().isEmpty()) {
            return new JSONObject();
        }
        try {
            return new JSONObject(fieldSourcesJson);
        } catch (Exception exception) {
            Log.e(AppConstants.TAG, "Failed to parse field sources", exception);
            return new JSONObject();
        }
    }

    private void setEvidenceTag(TextView tagView, String source) {
        if (tagView == null) {
            return;
        }
        String label;
        int bgColor;
        int textColor;
        if (FieldEvidenceSource.EXPLICIT_TEXT.equals(source)) {
            label = getString(R.string.confirm_evidence_explicit);
            bgColor = getResources().getColor(R.color.color_success_soft);
            textColor = getResources().getColor(R.color.color_success);
        } else if (FieldEvidenceSource.RULE_DERIVED.equals(source)) {
            label = getString(R.string.confirm_evidence_rule);
            bgColor = getResources().getColor(R.color.color_warning_soft);
            textColor = getResources().getColor(R.color.color_warning);
        } else if (FieldEvidenceSource.AI_INFERRED.equals(source)) {
            label = getString(R.string.confirm_evidence_ai);
            bgColor = getResources().getColor(R.color.color_warning_soft);
            textColor = getResources().getColor(R.color.color_warning);
        } else if (FieldEvidenceSource.USER_CONFIRMED.equals(source)) {
            label = getString(R.string.confirm_evidence_user_confirmed);
            bgColor = getResources().getColor(R.color.color_primary_soft);
            textColor = getResources().getColor(R.color.color_primary);
        } else {
            label = getString(R.string.confirm_evidence_missing);
            bgColor = getResources().getColor(R.color.color_danger_soft);
            textColor = getResources().getColor(R.color.color_danger);
        }
        tagView.setText(label);
        tagView.setTextColor(textColor);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(bgColor);
        bg.setCornerRadius(getResources().getDimension(R.dimen.radius_pill));
        tagView.setBackground(bg);
        tagView.setVisibility(View.VISIBLE);
    }

    private void renderMaterials(ArrayList<String> materialsList) {
        if (materialsBlock != null) materialsBlock.setVisibility(View.VISIBLE);
        if (materialsText != null) {
            materialsText.setText(joinLinesWithoutBullets(materialsList));
        }
    }

    private ArrayList<String> parseEditableList(String value, int maxItems) {
        ArrayList<String> result = new ArrayList<>();
        if (value == null) {
            return result;
        }
        for (String item : value.split("[\\n,，、;；]+")) {
            String normalized = item.trim();
            if (!normalized.isEmpty() && !result.contains(normalized)) {
                result.add(normalized);
            }
            if (result.size() >= maxItems) {
                break;
            }
        }
        return result;
    }

    private String joinLinesWithoutBullets(ArrayList<String> values) {
        if (values == null || values.isEmpty()) {
            return "";
        }
        StringBuilder result = new StringBuilder();
        for (String value : values) {
            if (result.length() > 0) {
                result.append('\n');
            }
            result.append(value);
        }
        return result.toString();
    }

    private String formatDeadline(long deadline) {
        SimpleDateFormat formatter = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.CHINA);
        formatter.setTimeZone(TimeZone.getTimeZone("Asia/Shanghai"));
        return formatter.format(new Date(deadline));
    }

    private void setupDeadlineValidation() {
        updateDeadlineActions();
        deadlineEditText.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence text, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence text, int start, int before, int count) {
                updateDeadlineActions();
                updateEditedEvidenceTags();
            }

            @Override
            public void afterTextChanged(Editable editable) {
            }
        });
    }

    private void setupEditableEvidenceTracking() {
        TextWatcher watcher = new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence text, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence text, int start, int before, int count) {
                updateEditedEvidenceTags();
            }

            @Override
            public void afterTextChanged(Editable editable) {
            }
        };
        titleEditText.addTextChangedListener(watcher);
        subjectEditText.addTextChangedListener(watcher);
        submitEntryEditText.addTextChangedListener(watcher);
        updateEditedEvidenceTags();
    }

    private void updateDeadlineActions() {
        Long deadline = parseDeadline(deadlineEditText.getText().toString());
        saveButton.setEnabled(deadline != null);
        previewPlanButton.setEnabled(
                deadline != null && deadline > System.currentTimeMillis()
        );
    }

    private Long parseDeadline(String value) {
        try {
            SimpleDateFormat formatter = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.CHINA);
            formatter.setTimeZone(TimeZone.getTimeZone("Asia/Shanghai"));
            formatter.setLenient(false);
            Date date = formatter.parse(value);
            return date == null ? null : date.getTime();
        } catch (Exception exception) {
            return null;
        }
    }

    private Integer parseReminderMinutes() {
        try {
            return Integer.parseInt(reminderEditText.getText().toString());
        } catch (Exception exception) {
            return null;
        }
    }

    private String normalizedText(EditText editText) {
        return editText == null || editText.getText() == null
                ? ""
                : editText.getText().toString().trim();
    }

    private boolean hasChanged(String initialValue, String currentValue) {
        String initial = initialValue == null ? "" : initialValue.trim();
        String current = currentValue == null ? "" : currentValue.trim();
        return !initial.equals(current);
    }

    private String orDefault(String value, String fallback) {
        if (value == null || value.trim().isEmpty()) {
            return fallback == null ? "" : fallback;
        }
        return value;
    }

    private String buildAiInference(long deadline) {
        return getString(R.string.confirm_deadline_inference_format, formatDeadline(deadline));
    }

    private String readFormattedValue(String value, String prefix) {
        if (value == null) {
            return "";
        }
        String normalized = value.trim();
        if (normalized.startsWith(prefix)) {
            return normalized.substring(prefix.length()).trim();
        }
        return normalized;
    }

    private void renderClarificationQuestions(ArrayList<String> questions) {
        ArrayList<String> displayQuestions = new ArrayList<>();
        if (questions != null) {
            for (String question : questions) {
                addQuestion(displayQuestions, question);
            }
        }
        if (deadlineTimeDefaulted) {
            addQuestion(displayQuestions, getString(R.string.confirm_deadline_default_question));
        }
        if (deadlineMissing) {
            addQuestion(displayQuestions, getString(R.string.confirm_deadline_missing_question));
        }
        if (submitEntryMissing) {
            addQuestion(displayQuestions, getString(R.string.confirm_submit_entry_missing_question));
        }
        if (displayQuestions.isEmpty()) {
            clarificationBlock.setVisibility(View.GONE);
            return;
        }
        clarificationBlock.setVisibility(View.VISIBLE);
        clarificationText.setText(joinLines(displayQuestions));
    }

    private ArrayList<String> buildCurrentClarificationNotes(
            String submitEntry,
            boolean effectiveTimeDefaulted
    ) {
        ArrayList<String> notes = new ArrayList<>();
        if (effectiveTimeDefaulted) {
            addQuestion(notes, getString(R.string.confirm_deadline_default_note));
        }
        if (submitEntryMissing && (submitEntry == null || submitEntry.trim().isEmpty())) {
            addQuestion(notes, getString(R.string.confirm_submit_entry_missing_note));
        }
        return notes;
    }

    private void addQuestion(ArrayList<String> questions, String question) {
        if (question == null) {
            return;
        }
        String normalized = question.trim();
        if (!normalized.isEmpty() && !questions.contains(normalized)) {
            questions.add(normalized);
        }
    }

    private String joinLines(ArrayList<String> values) {
        StringBuilder builder = new StringBuilder();
        for (int i = 0; i < values.size(); i++) {
            if (i > 0) {
                builder.append('\n');
            }
            builder.append("· ").append(values.get(i));
        }
        return builder.toString();
    }
}
