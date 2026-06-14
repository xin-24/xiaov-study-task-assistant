package com.example.xiaovtask.model;

import com.example.xiaovtask.constant.TaskStatus;

public class SubTask {
    private long id;
    private long cardId;
    private String title;
    private String status = TaskStatus.TODO;
    private int sortOrder;

    public SubTask(long id, long cardId, String title, String status, int sortOrder) {
        this.id = id;
        this.cardId = cardId;
        this.title = title;
        this.status = status;
        this.sortOrder = sortOrder;
    }

    public long getId() {
        return id;
    }

    public long getCardId() {
        return cardId;
    }

    public String getTitle() {
        return title;
    }

    public String getStatus() {
        return status;
    }

    public int getSortOrder() {
        return sortOrder;
    }
}
