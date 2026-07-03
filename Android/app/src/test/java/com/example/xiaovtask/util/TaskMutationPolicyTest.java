package com.example.xiaovtask.util;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.example.xiaovtask.constant.TaskStatus;

import org.junit.Test;

public class TaskMutationPolicyTest {
    @Test
    public void startRequiresTodoAndFutureDeadline() {
        assertTrue(TaskMutationPolicy.canStart(TaskStatus.TODO, 2_000L, 1_000L));
        assertFalse(TaskMutationPolicy.canStart(TaskStatus.DOING, 2_000L, 1_000L));
        assertFalse(TaskMutationPolicy.canStart(TaskStatus.TODO, 1_000L, 1_000L));
    }

    @Test
    public void terminalTasksCannotCompleteOrCancel() {
        assertTrue(TaskMutationPolicy.canComplete(TaskStatus.DOING));
        assertTrue(TaskMutationPolicy.canCancel(TaskStatus.TODO));
        assertFalse(TaskMutationPolicy.canComplete(TaskStatus.CANCELED));
        assertFalse(TaskMutationPolicy.canCancel(TaskStatus.DONE));
    }

    @Test
    public void expectedVersionRejectsStaleProposal() {
        assertTrue(TaskMutationPolicy.versionMatches(2_000L, 0L));
        assertTrue(TaskMutationPolicy.versionMatches(2_000L, 2_000L));
        assertFalse(TaskMutationPolicy.versionMatches(2_001L, 2_000L));
    }
}
