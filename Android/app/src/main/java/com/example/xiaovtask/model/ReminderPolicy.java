package com.example.xiaovtask.model;

import java.util.ArrayList;
import java.util.List;

public class ReminderPolicy {
    private List<Integer> beforeHours = new ArrayList<>();
    private boolean sameDayVoice;

    public ReminderPolicy(List<Integer> beforeHours, boolean sameDayVoice) {
        if (beforeHours != null) {
            this.beforeHours = beforeHours;
        }
        this.sameDayVoice = sameDayVoice;
    }

    public List<Integer> getBeforeHours() {
        return beforeHours;
    }

    public boolean isSameDayVoice() {
        return sameDayVoice;
    }
}
