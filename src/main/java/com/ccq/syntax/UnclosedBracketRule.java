package com.ccq.syntax;

import com.ccq.core.RuleIds;

/** Rule 4: detects unclosed square brackets [ ]. */
public class UnclosedBracketRule extends AbstractBracketRule {

    public UnclosedBracketRule() {
        super(BracketMatcher.Kind.BRACKET, "bracket");
    }

    @Override
    public String getId() {
        return RuleIds.UNCLOSED_BRACKET;
    }
}