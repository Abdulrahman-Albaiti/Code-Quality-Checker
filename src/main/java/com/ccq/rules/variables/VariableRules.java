package com.ccq.rules.variables;

import com.ccq.core.Rule;

import java.util.List;

/** Groups all rules of the "Variable and Data Handling" category (Member 3). */
public final class VariableRules {

    private VariableRules() {
    }

    public static List<Rule> rules() {
        return List.of(
                new UnusedVariableRule(),
                new NeverUsedVariableRule(),
                new UndefinedVariableRule(),
                new UninitializedVariableRule(),
                new IncorrectTypeRule(),
                new UnsafeConversionRule());
    }
}