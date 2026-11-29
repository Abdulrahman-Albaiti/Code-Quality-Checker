package com.ccq.syntax;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/**
 * Matches { } ( ) [ ] using ONE stack, so mixed mistakes like "foo(a[1)]"
 * are caught too. Shared by the three bracket rules: each rule only keeps
 * the problems of its own bracket kind.
 */
public final class BracketMatcher {

    public enum Kind {
        BRACE('{', '}'), PAREN('(', ')'), BRACKET('[', ']');

        public final char open;
        public final char close;

        Kind(char open, char close) {
            this.open = open;
            this.close = close;
        }

        static Kind ofOpen(String s) {
            for (Kind k : values()) if (s.length() == 1 && s.charAt(0) == k.open) return k;
            return null;
        }

        static Kind ofClose(String s) {
            for (Kind k : values()) if (s.length() == 1 && s.charAt(0) == k.close) return k;
            return null;
        }
    }

    /**
     * unclosed = true  : an opening bracket that was never closed.
     * unclosed = false : a closing bracket that has no opening bracket.
     */
    public record Problem(Kind kind, Token token, boolean unclosed) {
    }

    private BracketMatcher() {
    }

    public static List<Problem> match(List<Token> tokens) {
        Deque<Token> stack = new ArrayDeque<>();
        List<Problem> problems = new ArrayList<>();

        for (Token t : tokens) {
            if (t.type() != Token.Type.SYMBOL) continue;

            Kind open = Kind.ofOpen(t.text());
            if (open != null) {
                stack.push(t);
                continue;
            }

            Kind close = Kind.ofClose(t.text());
            if (close == null) continue;

            if (!stack.isEmpty() && Kind.ofOpen(stack.peek().text()) == close) {
                stack.pop();
            } else if (containsOpen(stack, close)) {
                // Something in between was never closed, e.g. "( [ )":
                // pop and report until we reach the matching opener.
                while (Kind.ofOpen(stack.peek().text()) != close) {
                    Token lost = stack.pop();
                    problems.add(new Problem(Kind.ofOpen(lost.text()), lost, true));
                }
                stack.pop();
            } else {
                problems.add(new Problem(close, t, false));
            }
        }

        // Whatever is left was opened and never closed.
        while (!stack.isEmpty()) {
            Token lost = stack.pop();
            problems.add(new Problem(Kind.ofOpen(lost.text()), lost, true));
        }
        return problems;
    }

    private static boolean containsOpen(Deque<Token> stack, Kind kind) {
        for (Token t : stack) {
            if (Kind.ofOpen(t.text()) == kind) return true;
        }
        return false;
    }
}