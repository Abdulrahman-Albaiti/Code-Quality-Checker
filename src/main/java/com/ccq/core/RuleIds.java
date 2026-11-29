package com.ccq.core;

/**
 -Official id of every rule in the project.
 -Always use these constants instead of typing the id as a string,
 -so the ids in the code and in ccq.properties always match.
 */
public final class RuleIds {

    private RuleIds() {
    }

    // ===== Member 2: syntax =====
    public static final String MISSING_SEMICOLON     = "SYN-MISSING-SEMICOLON";
    public static final String UNMATCHED_BRACE       = "SYN-UNMATCHED-BRACE";
    public static final String UNCLOSED_PAREN        = "SYN-UNCLOSED-PAREN";
    public static final String UNCLOSED_BRACKET      = "SYN-UNCLOSED-BRACKET";
    public static final String UNCLOSED_STRING       = "SYN-UNCLOSED-STRING";
    public static final String UNCLOSED_COMMENT      = "SYN-UNCLOSED-COMMENT";
    public static final String INVALID_VARIABLE_DECL = "SYN-INVALID-VARIABLE-DECL";
    public static final String INVALID_METHOD_DECL   = "SYN-INVALID-METHOD-DECL";

    // ===== Member 3: rules.variables =====
    public static final String UNUSED_VARIABLE        = "VAR-UNUSED";
    public static final String NEVER_USED_VARIABLE    = "VAR-NEVER-USED";
    public static final String UNDEFINED_VARIABLE     = "VAR-UNDEFINED";
    public static final String UNINITIALIZED_VARIABLE = "VAR-UNINITIALIZED";
    public static final String INCORRECT_TYPE         = "VAR-INCORRECT-TYPE";
    public static final String UNSAFE_CONVERSION      = "VAR-UNSAFE-CONVERSION";

    // ===== Member 4: rules.logic =====
    public static final String INCORRECT_CONDITION = "LOG-INCORRECT-CONDITION";
    public static final String DEAD_CODE           = "LOG-DEAD-CODE";
    public static final String EMPTY_BRANCH        = "LOG-EMPTY-BRANCH";
    public static final String INFINITE_LOOP       = "LOG-INFINITE-LOOP";
    public static final String MISSING_RETURN      = "LOG-MISSING-RETURN";
    public static final String INCORRECT_LOOP      = "LOG-INCORRECT-LOOP";
    public static final String DIVISION_BY_ZERO    = "LOG-DIVISION-BY-ZERO";

    // ===== Member 5: rules.quality =====
    public static final String DUPLICATE_CODE      = "QUA-DUPLICATE-CODE";
    public static final String MISSING_COMMENTS    = "QUA-MISSING-COMMENTS";
    public static final String POOR_NAMING         = "QUA-POOR-NAMING";
    public static final String DEEP_NESTING        = "QUA-DEEP-NESTING";
    public static final String LONG_METHOD         = "QUA-LONG-METHOD";
    public static final String TOO_MANY_PARAMETERS = "QUA-TOO-MANY-PARAMETERS";
}
