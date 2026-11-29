package com.ccq.syntax;

import com.ccq.core.Category;
import com.ccq.core.Config;
import com.ccq.core.Defect;
import com.ccq.core.Rule;
import com.ccq.core.RuleIds;
import com.ccq.core.SourceFile;

import java.util.List;

/**
 * Rule 8: a method declared without a return type.
 *   public calculate(int x) { ... }   -> missing "int" / "void" ...
 *
 * Only declarations directly inside a class body are checked.
 * A method whose name equals the class name is a constructor, so it is allowed.
 */
public class InvalidMethodDeclRule implements Rule {

    @Override
    public String getId() {
        return RuleIds.INVALID_METHOD_DECL;
    }

    @Override
    public Category getCategory() {
        return Category.SYNTAX;
    }

    @Override
    public void check(SourceFile file, Config config, List<Defect> defects) {
        List<Token> tokens = JavaLexer.tokenize(file.getContent()).tokens();
        BlockContext ctx = BlockContext.of(tokens);

        for (int i = 0; i + 1 < tokens.size(); i++) {
            Token name = tokens.get(i);
            if (!name.isIdentifier() || !tokens.get(i + 1).is("(")) continue;
            if (ctx.kindAt(i) != BlockContext.Kind.CLASS_BODY || ctx.nestingAt(i) != 0) continue;
            if (name.text().equals(ctx.typeNameAt(i))) continue; // constructor

            int close = matchingParen(tokens, i + 1);
            if (close < 0 || close + 1 >= tokens.size()) continue;
            Token afterParams = tokens.get(close + 1);
            if (!(afterParams.is("{") || afterParams.is("throws") || afterParams.is(";"))) continue;

            if (!startsDeclaration(tokens, previousSkippingAnnotations(tokens, i - 1))) continue;

            defects.add(defect(file, config, name.line(), name.column(),
                    "Method '" + name.text() + "' is declared without a return type.",
                    "Add a return type before the name (e.g. 'void " + name.text() + "(...)' or 'int "
                            + name.text() + "(...)'). If it is meant to be a constructor, it must have "
                            + "the same name as the class."));
        }
    }

    /** True if the token at index p is a place where a member declaration can begin. */
    private static boolean startsDeclaration(List<Token> tokens, int p) {
        if (p < 0) return true;
        Token prev = tokens.get(p);
        if (prev.is(";") || prev.is("{") || prev.is("}")) return true;
        if (prev.isKeyword() && JavaLexer.MODIFIERS.contains(prev.text())) return true;
        if (prev.is(">")) {
            // public <T> foo()  -> type parameters but still no return type
            int depth = 0;
            for (int j = p; j >= 0; j--) {
                if (tokens.get(j).is(">")) depth++;
                else if (tokens.get(j).is("<") && --depth == 0) {
                    return startsDeclaration(tokens, previousSkippingAnnotations(tokens, j - 1));
                }
            }
        }
        return false;
    }

    /** Steps backwards over annotations such as @Override or @SuppressWarnings("x"). */
    private static int previousSkippingAnnotations(List<Token> tokens, int p) {
        while (p >= 0) {
            Token t = tokens.get(p);
            if (t.isIdentifier() && p >= 1 && tokens.get(p - 1).is("@")) {
                p -= 2;                                   // @Override
            } else if (t.is(")")) {
                int open = matchingParenBackward(tokens, p);
                if (open >= 2 && tokens.get(open - 1).isIdentifier() && tokens.get(open - 2).is("@")) {
                    p = open - 3;                         // @SuppressWarnings("x")
                } else {
                    return p;
                }
            } else {
                return p;
            }
        }
        return p;
    }

    private static int matchingParen(List<Token> tokens, int open) {
        int depth = 0;
        for (int j = open; j < tokens.size(); j++) {
            if (tokens.get(j).is("(")) depth++;
            else if (tokens.get(j).is(")") && --depth == 0) return j;
        }
        return -1;
    }

    private static int matchingParenBackward(List<Token> tokens, int close) {
        int depth = 0;
        for (int j = close; j >= 0; j--) {
            if (tokens.get(j).is(")")) depth++;
            else if (tokens.get(j).is("(") && --depth == 0) return j;
        }
        return -1;
    }
}