package com.example.xiaovtask.model;

/**
 * 用户档案模型，存储学生的基本信息和任务偏好。
 * 本地仅保存一条记录（id=1），通过 UserRepository 管理。
 */
public class UserProfile {
    /** 任务偏好：以一般学习任务为主 */
    public static final String PREF_GENERAL = "general";
    /** 任务偏好：以比赛/竞赛任务为主 */
    public static final String PREF_COMPETITION = "competition";
    /** 任务偏好：学习与比赛兼顾 */
    public static final String PREF_MIXED = "mixed";

    private long id;
    private String name;
    private String major;
    private String grade;
    private String taskPreference;
    private String notes;
    private long createdAt;
    private long updatedAt;

    public UserProfile() {
    }

    public UserProfile(long id, String name, String major, String grade,
                       String taskPreference, String notes,
                       long createdAt, long updatedAt) {
        this.id = id;
        this.name = name;
        this.major = major;
        this.grade = grade;
        this.taskPreference = taskPreference;
        this.notes = notes;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public long getId() {
        return id;
    }

    public void setId(long id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getMajor() {
        return major;
    }

    public void setMajor(String major) {
        this.major = major;
    }

    public String getGrade() {
        return grade;
    }

    public void setGrade(String grade) {
        this.grade = grade;
    }

    public String getTaskPreference() {
        return taskPreference;
    }

    public void setTaskPreference(String taskPreference) {
        this.taskPreference = taskPreference;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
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
