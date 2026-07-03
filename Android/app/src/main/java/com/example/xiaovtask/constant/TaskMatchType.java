package com.example.xiaovtask.constant;

/** FC目标任务的确定性匹配依据。 */
public final class TaskMatchType {
    public static final String STABLE_ID = "stable_id";
    public static final String UNIQUE_TITLE = "unique_title";
    public static final String MULTIPLE_CANDIDATES = "multiple_candidates";
    public static final String NOT_FOUND = "not_found";
    public static final String NOT_APPLICABLE = "not_applicable";

    private TaskMatchType() {
    }
}
