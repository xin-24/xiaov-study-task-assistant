package com.example.xiaovtask.util;

import com.example.xiaovtask.model.StudyPlanItem;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** 多时间块计划的纯约束校验，不访问数据库或系统服务。 */
public final class StudyPlanValidator {
    private StudyPlanValidator() {
    }

    public static boolean hasOverlap(List<StudyPlanItem> items) {
        for (int i = 0; i < items.size(); i++) {
            for (int j = i + 1; j < items.size(); j++) {
                if (overlaps(items.get(i), items.get(j))) {
                    return true;
                }
            }
        }
        return false;
    }

    public static boolean fitsRemainingWorkload(
            List<StudyPlanItem> items,
            Map<Long, Integer> remainingMinutes
    ) {
        Map<Long, Integer> allocated = new HashMap<>();
        for (StudyPlanItem item : items) {
            allocated.put(
                    item.getTaskId(),
                    allocated.getOrDefault(item.getTaskId(), 0) + item.getFocusMinutes()
            );
        }
        for (Map.Entry<Long, Integer> entry : allocated.entrySet()) {
            Integer remaining = remainingMinutes.get(entry.getKey());
            if (remaining != null && entry.getValue() > remaining) {
                return false;
            }
        }
        return true;
    }

    private static boolean overlaps(StudyPlanItem left, StudyPlanItem right) {
        return Math.max(left.getPlannedStart(), right.getPlannedStart())
                < Math.min(left.getPlannedEnd(), right.getPlannedEnd());
    }
}
