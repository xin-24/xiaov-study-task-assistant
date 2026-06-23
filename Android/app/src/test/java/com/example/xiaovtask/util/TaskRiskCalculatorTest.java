package com.example.xiaovtask.util;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.example.xiaovtask.constant.ReasonCode;
import com.example.xiaovtask.constant.RiskLevel;
import com.example.xiaovtask.constant.TaskStatus;
import com.example.xiaovtask.model.LearningActionCard;
import com.example.xiaovtask.model.SubTask;
import com.example.xiaovtask.model.TaskRisk;

import org.junit.Test;

import java.util.Arrays;
import java.util.List;

public class TaskRiskCalculatorTest {
    private static final long NOW = 1_800_000_000_000L;
    private final TaskRiskCalculator calculator = new TaskRiskCalculator();

    @Test
    public void endedOverdueTaskIsCritical() {
        LearningActionCard task = createTask(1L, NOW - 1L, NOW - 2L, TaskStatus.ENDED, "normal");

        TaskRisk risk = calculator.calculate(task, NOW);

        assertEquals(100, risk.getScore());
        assertEquals(RiskLevel.CRITICAL, risk.getLevel());
        assertTrue(risk.getReasonCodes().contains(ReasonCode.PAST_DEADLINE));
    }

    @Test
    public void deadlineWindowsProduceExpectedRiskLevels() {
        LearningActionCard dueIn24Hours = createTask(
                1L, NOW + 23L * 60L * 60L * 1000L, NOW + 24L * 60L * 60L * 1000L,
                TaskStatus.TODO, "normal"
        );
        LearningActionCard dueIn72Hours = createTask(
                2L, NOW + 48L * 60L * 60L * 1000L, NOW + 49L * 60L * 60L * 1000L,
                TaskStatus.TODO, "normal"
        );
        LearningActionCard normalTask = createTask(
                3L, NOW + 96L * 60L * 60L * 1000L, NOW + 97L * 60L * 60L * 1000L,
                TaskStatus.TODO, "normal"
        );

        assertEquals(40, calculator.calculate(dueIn24Hours, NOW).getScore());
        assertEquals(RiskLevel.ATTENTION, calculator.calculate(dueIn24Hours, NOW).getLevel());
        assertEquals(25, calculator.calculate(dueIn72Hours, NOW).getScore());
        assertEquals(RiskLevel.ATTENTION, calculator.calculate(dueIn72Hours, NOW).getLevel());
        assertEquals(RiskLevel.NORMAL, calculator.calculate(normalTask, NOW).getLevel());
    }

    @Test
    public void riskModifiersAreCombinedAndCapped() {
        LearningActionCard task = createTask(
                1L, NOW + 10L * 60L * 60L * 1000L, NOW - 1L,
                TaskStatus.DOING, "urgent"
        );
        task.getSubtasks().add(new SubTask(1L, task.getId(), "第一步", TaskStatus.TODO, 0));
        task.getSubtasks().add(new SubTask(2L, task.getId(), "第二步", TaskStatus.TODO, 1));
        task.getSubtasks().add(new SubTask(3L, task.getId(), "第三步", TaskStatus.DONE, 2));

        TaskRisk risk = calculator.calculate(task, NOW);

        assertEquals(80, risk.getScore());
        assertEquals(RiskLevel.CRITICAL, risk.getLevel());
        assertTrue(risk.getReasonCodes().contains(ReasonCode.PAST_LATEST_START_TIME));
        assertTrue(risk.getReasonCodes().contains(ReasonCode.SUBTASKS_INCOMPLETE));
        assertTrue(risk.getReasonCodes().contains(ReasonCode.URGENT_NOTICE));
        assertTrue(risk.getReasonCodes().contains(ReasonCode.ALREADY_DOING));
    }

    @Test
    public void doneAndCanceledTasksDoNotGenerateSuggestions() {
        LearningActionCard doneTask = createTask(
                1L, NOW - 1L, NOW - 2L, TaskStatus.DONE, "urgent"
        );
        LearningActionCard canceledTask = createTask(
                2L, NOW - 1L, NOW - 2L, TaskStatus.CANCELED, "urgent"
        );

        List<TaskRisk> risks = calculator.calculateRiskTasks(
                Arrays.asList(doneTask, canceledTask),
                NOW
        );

        assertTrue(risks.isEmpty());
    }

    @Test
    public void sameScoreUsesDeadlineThenTaskIdForStableOrdering() {
        long deadline = NOW + 20L * 60L * 60L * 1000L;
        LearningActionCard higherId = createTask(
                2L, deadline, deadline + 1L, TaskStatus.TODO, "normal"
        );
        LearningActionCard lowerId = createTask(
                1L, deadline, deadline + 1L, TaskStatus.TODO, "normal"
        );

        List<TaskRisk> risks = calculator.calculateRiskTasks(
                Arrays.asList(higherId, lowerId),
                NOW
        );

        assertEquals(1L, risks.get(0).getTask().getId());
        assertEquals(2L, risks.get(1).getTask().getId());
    }

    private LearningActionCard createTask(
            long id,
            long deadline,
            long latestStartTime,
            String status,
            String urgency
    ) {
        return new LearningActionCard(
                id,
                "任务" + id,
                "课程",
                latestStartTime,
                deadline,
                status,
                "",
                "",
                "",
                "",
                "",
                "",
                "",
                urgency,
                NOW,
                NOW
        );
    }
}
