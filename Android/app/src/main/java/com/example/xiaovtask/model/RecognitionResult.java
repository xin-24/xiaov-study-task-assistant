package com.example.xiaovtask.model;

import java.util.ArrayList;
import java.util.List;

public class RecognitionResult {
    private String rawText;
    private String title;
    private String subject;
    private long deadline;
    private String deadlineStatus;
    private int reminderBeforeMinutes;
    private String sourceType;
    private String evidenceText;
    private String aiInference;
    private String submitEntry;
    private boolean deadlineTimeDefaulted;
    private boolean submitEntryMissing;
    private List<String> clarificationQuestions = new ArrayList<>();
    private List<String> suggestedSubtasks = new ArrayList<>();
    /** AI对各字段的置信度，JSON格式，如{"title":0.9,"deadline":0.8} */
    private String confidenceJson;
    private String fieldSourcesJson;
    /** 材料清单，如 ["实验报告","代码截图"] */
    private List<String> materials = new ArrayList<>();
    /** 紧急程度：normal / urgent / overdue */
    private String urgency;

    public String getRawText() {
        return rawText;
    }

    public void setRawText(String rawText) {
        this.rawText = rawText;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getSubject() {
        return subject;
    }

    public void setSubject(String subject) {
        this.subject = subject;
    }

    public long getDeadline() {
        return deadline;
    }

    public void setDeadline(long deadline) {
        this.deadline = deadline;
    }

    public String getDeadlineStatus() {
        return deadlineStatus;
    }

    public void setDeadlineStatus(String deadlineStatus) {
        this.deadlineStatus = deadlineStatus;
    }

    public int getReminderBeforeMinutes() {
        return reminderBeforeMinutes;
    }

    public void setReminderBeforeMinutes(int reminderBeforeMinutes) {
        this.reminderBeforeMinutes = reminderBeforeMinutes;
    }

    public String getSourceType() {
        return sourceType;
    }

    public void setSourceType(String sourceType) {
        this.sourceType = sourceType;
    }

    public String getEvidenceText() {
        return evidenceText;
    }

    public void setEvidenceText(String evidenceText) {
        this.evidenceText = evidenceText;
    }

    public String getAiInference() {
        return aiInference;
    }

    public void setAiInference(String aiInference) {
        this.aiInference = aiInference;
    }

    public String getSubmitEntry() {
        return submitEntry;
    }

    public void setSubmitEntry(String submitEntry) {
        this.submitEntry = submitEntry;
    }

    public boolean isDeadlineTimeDefaulted() {
        return deadlineTimeDefaulted;
    }

    public void setDeadlineTimeDefaulted(boolean deadlineTimeDefaulted) {
        this.deadlineTimeDefaulted = deadlineTimeDefaulted;
    }

    public boolean isSubmitEntryMissing() {
        return submitEntryMissing;
    }

    public void setSubmitEntryMissing(boolean submitEntryMissing) {
        this.submitEntryMissing = submitEntryMissing;
    }

    public List<String> getClarificationQuestions() {
        return clarificationQuestions;
    }

    public void setClarificationQuestions(List<String> clarificationQuestions) {
        this.clarificationQuestions = clarificationQuestions == null ? new ArrayList<>() : clarificationQuestions;
    }

    public List<String> getSuggestedSubtasks() {
        return suggestedSubtasks;
    }

    public void setSuggestedSubtasks(List<String> suggestedSubtasks) {
        this.suggestedSubtasks = suggestedSubtasks == null ? new ArrayList<>() : suggestedSubtasks;
    }

    public String getConfidenceJson() {
        return confidenceJson;
    }

    public void setConfidenceJson(String confidenceJson) {
        this.confidenceJson = confidenceJson;
    }

    public String getFieldSourcesJson() {
        return fieldSourcesJson;
    }

    public void setFieldSourcesJson(String fieldSourcesJson) {
        this.fieldSourcesJson = fieldSourcesJson;
    }

    public List<String> getMaterials() {
        return materials;
    }

    public void setMaterials(List<String> materials) {
        this.materials = materials == null ? new ArrayList<>() : materials;
    }

    public String getUrgency() {
        return urgency;
    }

    public void setUrgency(String urgency) {
        this.urgency = urgency;
    }
}
