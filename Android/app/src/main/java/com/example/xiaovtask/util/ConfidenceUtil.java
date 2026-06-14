package com.example.xiaovtask.util;

import com.example.xiaovtask.constant.ConfidenceLevel;

public final class ConfidenceUtil {
    private ConfidenceUtil() {
    }

    public static String toLevel(double confidence) {
        if (confidence >= 0.85d) {
            return ConfidenceLevel.HIGH;
        }
        if (confidence >= 0.65d) {
            return ConfidenceLevel.MEDIUM;
        }
        return ConfidenceLevel.LOW;
    }
}
