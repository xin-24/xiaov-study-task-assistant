package com.example.xiaovtask.model;

import java.util.ArrayList;
import java.util.List;

public class LearningActionCard {
    private final long id;
    private final String title;
    private final String course;
    private final long deadline;
    private final String status;
    private final long createdAt;
    private final long updatedAt;
    private final List<SubTask> subtasks;
    private final List<Reminder> reminders;

    public LearningActionCard(long id, String title, String course, long deadline, String status) {
        this(id, title, course, deadline, status, System.currentTimeMillis(), System.currentTimeMillis());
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
        this.id = id;
        this.title = title;
        this.course = course;
        this.deadline = deadline;
        this.status = status;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
        this.subtasks = new ArrayList<>();
        this.reminders = new ArrayList<>();
    }

    public LearningActionCard copyWithId(long newId) {
        LearningActionCard card = new LearningActionCard(newId, title, course, deadline, status, createdAt, updatedAt);
        card.getSubtasks().addAll(subtasks);
        card.getReminders().addAll(reminders);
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

    public long getDeadline() {
        return deadline;
    }

    public String getStatus() {
        return status;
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
}
