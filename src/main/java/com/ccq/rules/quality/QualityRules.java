package com.ccq.rules.quality;

import com.ccq.core.Rule;

import java.util.List;

/** Groups all rules of the "Code Quality and Maintainability"  */
public final class QualityRules {

    private QualityRules() {
    }

    public static List<Rule> rules() {
        return List.of(
                new DuplicateCodeRule(),
                new MissingCommentsRule(),
                new PoorNamingRule(),
                new DeepNestingRule(),
                new LongMethodRule(),
                new TooManyParametersRule());
    }
}