package com.ccq.syntax;

import com.ccq.core.RuleIds;

/** Rule 3: detects unclosed parentheses ( ). */
public class UnclosedParenRule extends AbstractBracketRule {

    public UnclosedParenRule() {
        super(BracketMatcher.Kind.PAREN, "parenthesis");
    }

    @Override
    public String getId() {
        return RuleIds.UNCLOSED_PAREN;
    }
}