package com.ccq.syntax;

import com.ccq.core.RuleIds;

/** Rule 2: detects unmatched curly braces { }. */
public class UnmatchedBraceRule extends AbstractBracketRule {

    public UnmatchedBraceRule() {
        super(BracketMatcher.Kind.BRACE, "brace");
    }

    @Override
    public String getId() {
        return RuleIds.UNMATCHED_BRACE;
    }
}