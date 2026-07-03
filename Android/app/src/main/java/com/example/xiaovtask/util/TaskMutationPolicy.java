package com.example.xiaovtask.util;

import com.example.xiaovtask.constant.TaskStatus;

/** 任务副作用执行前的纯状态规则，Repository在事务中使用当前数据调用。 */
public final class TaskMutationPolicy {
    private TaskMutationPolicy() {
    }

    public static boolean canStart(String status, long deadline, long now) {
        return TaskStatus.TODO.equals(status) && deadline > now;
    }

    public static boolean canComplete(String status) {
        return TaskStatus.TODO.equals(status) || TaskStatus.DOING.equals(status);
    }

    public static boolean canCancel(String status) {
        return TaskStatus.TODO.equals(status) || TaskStatus.DOING.equals(status);
    }

    public static boolean versionMatches(long actualUpdatedAt, long expectedUpdatedAt) {
        return expectedUpdatedAt <= 0L || actualUpdatedAt == expectedUpdatedAt;
    }
}
