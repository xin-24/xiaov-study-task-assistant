package com.example.xiaovtask.model;

import java.util.ArrayList;
import java.util.List;

public class LearningActionCard {
    private final long id;
    private final String title;
    private final String course;
    private final long latestStartTime;
    private final long deadline;
    private final String status;
    private final String sourceType;
    private final String evidenceText;
    private final String aiInference;
    private final String submitEntry;
    private final String clarificationNotes;
    private final long createdAt;
    private final long updatedAt;
    /** AI对各字段的置信度JSON，如{"title":0.9,"deadline":0.8} */
    private final String confidenceJson;
    /** 材料清单JSON，如["实验报告","代码截图"] */
    private final String materialsJson;
    /** 紧急程度：normal / urgent / overdue */
    private final String urgency;
    /** 用户确认的预计用时；历史任务为空。 */
    private final Integer estimatedDurationMinutes;
    /** 用户确认的计划执行时段；未规划任务为空。 */
    private final Long plannedStartTime;
    private final Long plannedEndTime;
    /** 最近一次有真实进展的时间，供后续专注和回顾功能使用。 */
    private final Long lastProgressAt;
    /** 任务实际完成时间；只在状态进入 DONE 时写入。 */
    private final Long completedAt;
    private final List<SubTask> subtasks;
    private final List<Reminder> reminders;
    private final List<StudyPlanBlock> planBlocks;
    /** Derived for AI planning snapshots; not persisted in learning_card. */
    private int actualFocusMinutes;

    public LearningActionCard(long id, String title, String course, long deadline, String status) {
        this(id, title, course, deadline, deadline, status, System.currentTimeMillis(), System.currentTimeMillis());
    }

    public LearningActionCard(
            long id,
            String title,
            String course,
            long deadline,
            String status,
            long createdAt,
            long updatedAt
    ) {
        this(id, title, course, deadline, deadline, status, createdAt, updatedAt);
    }

    public LearningActionCard(
            long id,
            String title,
            String course,
            long latestStartTime,
            long deadline,
            String status,
            long createdAt,
            long updatedAt
    ) {
        this(id, title, course, latestStartTime, deadline, status, "", "", "", "", "", createdAt, updatedAt);
    }

    public LearningActionCard(
            long id,
            String title,
            String course,
            long latestStartTime,
            long deadline,
            String status,
            String sourceType,
            String evidenceText,
            String aiInference,
            String submitEntry,
            String clarificationNotes,
            long createdAt,
            long updatedAt
    ) {
        this(id, title, course, latestStartTime, deadline, status, sourceType, evidenceText,
                aiInference, submitEntry, clarificationNotes, "", "", "normal", createdAt, updatedAt);
    }

    /**
     * 全字段构造函数，包含置信度、材料清单、紧急程度。
     */
    public LearningActionCard(
            long id,
            String title,
            String course,
            long latestStartTime,
            long deadline,
            String status,
            String sourceType,
            String evidenceText,
            String aiInference,
            String submitEntry,
            String clarificationNotes,
            String confidenceJson,
            String materialsJson,
            String urgency,
            long createdAt,
            long updatedAt
    ) {
        this(id, title, course, latestStartTime, deadline, status, sourceType, evidenceText,
                aiInference, submitEntry, clarificationNotes, confidenceJson, materialsJson, urgency,
                createdAt, updatedAt, null, null, null, null);
    }

    /** 全字段构造函数，包含用户确认的执行计划字段。 */
    public LearningActionCard(
            long id,
            String title,
            String course,
            long latestStartTime,
            long deadline,
            String status,
            String sourceType,
            String evidenceText,
            String aiInference,
            String submitEntry,
            String clarificationNotes,
            String confidenceJson,
            String materialsJson,
            String urgency,
            long createdAt,
            long updatedAt,
            Integer estimatedDurationMinutes,
            Long plannedStartTime,
            Long plannedEndTime,
            Long lastProgressAt
    ) {
        this(id, title, course, latestStartTime, deadline, status, sourceType, evidenceText,
                aiInference, submitEntry, clarificationNotes, confidenceJson, materialsJson, urgency,
                createdAt, updatedAt, estimatedDurationMinutes, plannedStartTime, plannedEndTime,
                lastProgressAt, null);
    }

    /** 全字段构造函数，包含执行计划和真实完成时间。 */
    public LearningActionCard(
            long id,
            String title,
            String course,
            long latestStartTime,
            long deadline,
            String status,
            String sourceType,
            String evidenceText,
            String aiInference,
            String submitEntry,
            String clarificationNotes,
            String confidenceJson,
            String materialsJson,
            String urgency,
            long createdAt,
            long updatedAt,
            Integer estimatedDurationMinutes,
            Long plannedStartTime,
            Long plannedEndTime,
            Long lastProgressAt,
            Long completedAt
    ) {
        this.id = id;
        this.title = title;
        this.course = course;
        this.latestStartTime = latestStartTime;
        this.deadline = deadline;
        this.status = status;
        this.sourceType = sourceType;
        this.evidenceText = evidenceText;
        this.aiInference = aiInference;
        this.submitEntry = submitEntry;
        this.clarificationNotes = clarificationNotes;
        this.confidenceJson = confidenceJson;
        this.materialsJson = materialsJson;
        this.urgency = urgency;
        this.estimatedDurationMinutes = estimatedDurationMinutes;
        this.plannedStartTime = plannedStartTime;
        this.plannedEndTime = plannedEndTime;
        this.lastProgressAt = lastProgressAt;
        this.completedAt = completedAt;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
        this.subtasks = new ArrayList<>();
        this.reminders = new ArrayList<>();
        this.planBlocks = new ArrayList<>();
    }

    public LearningActionCard copyWithId(long newId) {
        LearningActionCard card = new LearningActionCard(
                newId,
                title,
                course,
                latestStartTime,
                deadline,
                status,
                sourceType,
                evidenceText,
                aiInference,
                submitEntry,
                clarificationNotes,
                confidenceJson,
                materialsJson,
                urgency,
                createdAt,
                updatedAt,
                estimatedDurationMinutes,
                plannedStartTime,
                plannedEndTime,
                lastProgressAt,
                completedAt
        );
        card.getSubtasks().addAll(subtasks);
        card.getReminders().addAll(reminders);
        card.getPlanBlocks().addAll(planBlocks);
        card.setActualFocusMinutes(actualFocusMinutes);
        return card;
    }

    public long getId() {
        return id;
    }

    public String getTitle() {
        return title;
    }

    public String getCourse() {
        return course;
    }

    public long getLatestStartTime() {
        return latestStartTime;
    }

    public long getDeadline() {
        return deadline;
    }

    public String getStatus() {
        return status;
    }

    public String getSourceType() {
        return sourceType;
    }

    public String getEvidenceText() {
        return evidenceText;
    }

    public String getAiInference() {
        return aiInference;
    }

    public String getSubmitEntry() {
        return submitEntry;
    }

    public String getClarificationNotes() {
        return clarificationNotes;
    }

    public long getCreatedAt() {
        return createdAt;
    }

    public long getUpdatedAt() {
        return updatedAt;
    }

    public List<SubTask> getSubtasks() {
        return subtasks;
    }

    public List<Reminder> getReminders() {
        return reminders;
    }

    public List<StudyPlanBlock> getPlanBlocks() {
        return planBlocks;
    }

    public String getConfidenceJson() {
        return confidenceJson;
    }

    public String getMaterialsJson() {
        return materialsJson;
    }

    public String getUrgency() {
        return urgency;
    }

    public Integer getEstimatedDurationMinutes() {
        return estimatedDurationMinutes;
    }

    public Long getPlannedStartTime() {
        return plannedStartTime;
    }

    public Long getPlannedEndTime() {
        return plannedEndTime;
    }

    public Long getLastProgressAt() {
        return lastProgressAt;
    }

    public Long getCompletedAt() {
        return completedAt;
    }

    public int getActualFocusMinutes() {
        return actualFocusMinutes;
    }

    public void setActualFocusMinutes(int actualFocusMinutes) {
        this.actualFocusMinutes = Math.max(0, actualFocusMinutes);
    }
}
