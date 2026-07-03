package com.example.xiaovtask.constant;

/** AI抽取字段的事实来源，用于确认页解释而不是伪装成统计置信度。 */
public final class FieldEvidenceSource {
    public static final String EXPLICIT_TEXT = "explicit_text";
    public static final String RULE_DERIVED = "rule_derived";
    public static final String AI_INFERRED = "ai_inferred";
    public static final String USER_CONFIRMED = "user_confirmed";
    public static final String MISSING = "missing";

    private FieldEvidenceSource() {
    }
}
