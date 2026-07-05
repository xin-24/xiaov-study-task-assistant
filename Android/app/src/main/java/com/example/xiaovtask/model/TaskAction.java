package com.example.xiaovtask.model;

import java.util.ArrayList;
import java.util.List;

/**
 * 小V从用户自然语言中解析出的任务操作意图。
 * 对应后端 /api/v1/ai/task/parse-action 的响应。
 */
public class TaskAction {
    private String responseType;
    private String errorCode;
    private String matchType;
    private boolean hasAction;
    private String action;
    private String targetTask;
    private String field;
    private String value;
    private String previousValue;
    private double confidence;
    private String reply;
    private final List<String> subtasks = new ArrayList<>();
    private long plannedStart;
    private int focusMinutes;
    private int reminderBeforeMinutes;
    private String course;
    private long deadline;
    private int estimatedDurationMinutes;
    private long expectedUpdatedAt;
    private long targetTaskId;
    private final List<Long> candidateTaskIds = new ArrayList<>();
    private String operationId;
    private final List<StudyPlanItem> studyPlanItems = new ArrayList<>();
    private String coverageStatus;
    private final List<Long> unplannedTaskIds = new ArrayList<>();

    public String getResponseType() {
        return responseType;
    }

    public void setResponseType(String responseType) {
        this.responseType = responseType;
    }

    public String getErrorCode() {
        return errorCode;
    }

    public void setErrorCode(String errorCode) {
        this.errorCode = errorCode;
    }

    public String getMatchType() {
        return matchType;
    }

    public void setMatchType(String matchType) {
        this.matchType = matchType;
    }

    public boolean isHasAction() {
        return hasAction;
    }

    public void setHasAction(boolean hasAction) {
        this.hasAction = hasAction;
    }

    public String getAction() {
        return action;
    }

    public void setAction(String action) {
        this.action = action;
    }

    public String getTargetTask() {
        return targetTask;
    }

    public void setTargetTask(String targetTask) {
        this.targetTask = targetTask;
    }

    public String getField() {
        return field;
    }

    public void setField(String field) {
        this.field = field;
    }

    public String getValue() {
        return value;
    }

    public void setValue(String value) {
        this.value = value;
    }

    public String getPreviousValue() {
        return previousValue;
    }

    public void setPreviousValue(String previousValue) {
        this.previousValue = previousValue;
    }

    public double getConfidence() {
        return confidence;
    }

    public void setConfidence(double confidence) {
        this.confidence = confidence;
    }

    public String getReply() {
        return reply;
    }

    public void setReply(String reply) {
        this.reply = reply;
    }

    public List<String> getSubtasks() {
        return subtasks;
    }

    public long getPlannedStart() {
        return plannedStart;
    }

    public void setPlannedStart(long plannedStart) {
        this.plannedStart = plannedStart;
    }

    public int getFocusMinutes() {
        return focusMinutes;
    }

    public void setFocusMinutes(int focusMinutes) {
        this.focusMinutes = focusMinutes;
    }

    public int getReminderBeforeMinutes() {
        return reminderBeforeMinutes;
    }

    public void setReminderBeforeMinutes(int reminderBeforeMinutes) {
        this.reminderBeforeMinutes = reminderBeforeMinutes;
    }

    public String getCourse() {
        return course;
    }

    public void setCourse(String course) {
        this.course = course;
    }

    public long getDeadline() {
        return deadline;
    }

    public void setDeadline(long deadline) {
        this.deadline = deadline;
    }

    public int getEstimatedDurationMinutes() {
        return estimatedDurationMinutes;
    }

    public void setEstimatedDurationMinutes(int estimatedDurationMinutes) {
        this.estimatedDurationMinutes = estimatedDurationMinutes;
    }

    public long getExpectedUpdatedAt() {
        return expectedUpdatedAt;
    }

    public void setExpectedUpdatedAt(long expectedUpdatedAt) {
        this.expectedUpdatedAt = expectedUpdatedAt;
    }

    public long getTargetTaskId() { return targetTaskId; }

    public void setTargetTaskId(long targetTaskId) { this.targetTaskId = targetTaskId; }

    public List<Long> getCandidateTaskIds() { return candidateTaskIds; }

    public String getOperationId() { return operationId; }

    public void setOperationId(String operationId) { this.operationId = operationId; }

    public List<StudyPlanItem> getStudyPlanItems() { return studyPlanItems; }

    public String getCoverageStatus() { return coverageStatus; }

    public void setCoverageStatus(String coverageStatus) { this.coverageStatus = coverageStatus; }

    public List<Long> getUnplannedTaskIds() { return unplannedTaskIds; }
}
