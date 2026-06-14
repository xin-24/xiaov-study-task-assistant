package com.example.xiaovtask.model;

public class ConfidenceScore {
    private double course;
    private double task;
    private double deadline;
    private double materials;
    private double entry;

    public ConfidenceScore(double course, double task, double deadline, double materials, double entry) {
        this.course = course;
        this.task = task;
        this.deadline = deadline;
        this.materials = materials;
        this.entry = entry;
    }

    public double getCourse() {
        return course;
    }

    public double getTask() {
        return task;
    }

    public double getDeadline() {
        return deadline;
    }

    public double getMaterials() {
        return materials;
    }

    public double getEntry() {
        return entry;
    }
}
