package com.ccq.syntax;

import com.ccq.core.Rule;

import java.util.List;

/** Groups all rules of the "Syntax and Compilation" category (Member 2). */
public final class SyntaxRules {

    private SyntaxRules() {
    }

    public static List<Rule> rules() {
        return List.of(
                new MissingSemicolonRule(),
                new UnmatchedBraceRule(),
                new UnclosedParenRule(),
                new UnclosedBracketRule(),
                new UnclosedStringRule(),
                new UnclosedCommentRule(),
                new InvalidVariableDeclRule(),
                new InvalidMethodDeclRule());
    }
}