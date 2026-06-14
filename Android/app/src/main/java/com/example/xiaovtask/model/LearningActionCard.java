package com.example.xiaovtask.model;

import com.example.xiaovtask.constant.TaskStatus;

import java.util.ArrayList;
import java.util.List;

public class LearningActionCard {
    private long id;
    private String sourceEvidenceId;
    private String course;
    private String title;
    private long deadline;
    private List<SubTask> subtasks = new ArrayList<>();
    private List<String> materials = new ArrayList<>();
    private String entryUrl;
    private ConfidenceScore confidenceScore;
    private ReminderPolicy reminderPolicy;
    private String status = TaskStatus.TODO;
    private long createdAt;
    private long updatedAt;

    public LearningActionCard() {
    }

    public long getId() {
        return id;
    }

    public void setId(long id) {
        this.id = id;
    }

    public String getSourceEvidenceId() {
        return sourceEvidenceId;
    }

    public void setSourceEvidenceId(String sourceEvidenceId) {
        this.sourceEvidenceId = sourceEvidenceId;
    }

    public String getCourse() {
        return course;
    }

    public void setCourse(String course) {
        this.course = course;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public long getDeadline() {
        return deadline;
    }

    public void setDeadline(long deadline) {
        this.deadline = deadline;
    }

    public List<SubTask> getSubtasks() {
        return subtasks;
    }

    public void setSubtasks(List<SubTask> subtasks) {
        this.subtasks = subtasks == null ? new ArrayList<>() : subtasks;
    }

    public List<String> getMaterials() {
        return materials;
    }

    public void setMaterials(List<String> materials) {
        this.materials = materials == null ? new ArrayList<>() : materials;
    }

    public String getEntryUrl() {
        return entryUrl;
    }

    public void setEntryUrl(String entryUrl) {
        this.entryUrl = entryUrl;
    }

    public ConfidenceScore getConfidenceScore() {
        return confidenceScore;
    }

    public void setConfidenceScore(ConfidenceScore confidenceScore) {
        this.confidenceScore = confidenceScore;
    }

    public ReminderPolicy getReminderPolicy() {
        return reminderPolicy;
    }

    public void setReminderPolicy(ReminderPolicy reminderPolicy) {
        this.reminderPolicy = reminderPolicy;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public long getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(long createdAt) {
        this.createdAt = createdAt;
    }

    public long getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(long updatedAt) {
        this.updatedAt = updatedAt;
    }
}
