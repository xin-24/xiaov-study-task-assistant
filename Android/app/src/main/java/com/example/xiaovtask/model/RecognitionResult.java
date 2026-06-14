package com.example.xiaovtask.model;

import java.util.ArrayList;
import java.util.List;

public class RecognitionResult {
    private String evidenceId;
    private String course;
    private String task;
    private long deadline;
    private List<String> materials = new ArrayList<>();
    private String entry;
    private ConfidenceScore confidenceScore;
    private List<String> suggestedSubtasks = new ArrayList<>();
    private ReminderPolicy suggestedReminderPolicy;
    private String sourceText;

    public String getEvidenceId() {
        return evidenceId;
    }

    public void setEvidenceId(String evidenceId) {
        this.evidenceId = evidenceId;
    }

    public String getCourse() {
        return course;
    }

    public void setCourse(String course) {
        this.course = course;
    }

    public String getTask() {
        return task;
    }

    public void setTask(String task) {
        this.task = task;
    }

    public long getDeadline() {
        return deadline;
    }

    public void setDeadline(long deadline) {
        this.deadline = deadline;
    }

    public List<String> getMaterials() {
        return materials;
    }

    public void setMaterials(List<String> materials) {
        this.materials = materials == null ? new ArrayList<>() : materials;
    }

    public String getEntry() {
        return entry;
    }

    public void setEntry(String entry) {
        this.entry = entry;
    }

    public ConfidenceScore getConfidenceScore() {
        return confidenceScore;
    }

    public void setConfidenceScore(ConfidenceScore confidenceScore) {
        this.confidenceScore = confidenceScore;
    }

    public List<String> getSuggestedSubtasks() {
        return suggestedSubtasks;
    }

    public void setSuggestedSubtasks(List<String> suggestedSubtasks) {
        this.suggestedSubtasks = suggestedSubtasks == null ? new ArrayList<>() : suggestedSubtasks;
    }

    public ReminderPolicy getSuggestedReminderPolicy() {
        return suggestedReminderPolicy;
    }

    public void setSuggestedReminderPolicy(ReminderPolicy suggestedReminderPolicy) {
        this.suggestedReminderPolicy = suggestedReminderPolicy;
    }

    public String getSourceText() {
        return sourceText;
    }

    public void setSourceText(String sourceText) {
        this.sourceText = sourceText;
    }
}
