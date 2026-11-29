package com.ccq.syntax;

import com.ccq.core.Category;
import com.ccq.core.Config;
import com.ccq.core.Defect;
import com.ccq.core.Rule;
import com.ccq.core.RuleIds;
import com.ccq.core.SourceFile;

import java.util.List;
import java.util.Set;

/**
 * Rule 1: a statement that ends without ';'.
 *
 * Idea: look at the last token of a line (T) and the first token of the next
 * line (N). If T can end a statement (x, 5, "s", ), ], ++) and N starts a
 * new statement (a name, a keyword, or '}'), then a ';' is missing between them.
 * Code inside ( ) or [ ], array initializers and enum constant lists is skipped.
 */
public class MissingSemicolonRule implements Rule {

    /** Keywords that can be the last word of a statement: return null; x = true; */
    private static final Set<String> ENDING_KEYWORDS = Set.of("true", "false", "null", "this", "super");

    /** If the next line starts with one of these, the statement simply continues. */
    private static final Set<String> CONTINUING_KEYWORDS = Set.of(
            "instanceof", "extends", "implements", "throws", "permits");

    /** if (x) \n doSomething();  -> the ')' of these does not need ';' */
    private static final Set<String> CONTROL_KEYWORDS = Set.of(
            "if", "for", "while", "switch", "catch", "synchronized", "try");

    @Override
    public String getId() {
        return RuleIds.MISSING_SEMICOLON;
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
            Token last = tokens.get(i);
            Token next = tokens.get(i + 1);

            boolean newLine = next.line() > last.line();
            boolean closesBlock = next.is("}");
            if (!newLine && !closesBlock) continue;

            BlockContext.Kind kind = ctx.kindAt(i);
            if (kind == BlockContext.Kind.INITIALIZER || kind == BlockContext.Kind.ENUM_CONSTANTS) continue;
            if (ctx.nestingAt(i) > 0) continue;

            if (!canEndStatement(tokens, i)) continue;
            if (!startsNewStatement(next)) continue;
            if (isAnnotationLine(tokens, i)) continue;
            if (closesControlHeader(tokens, i)) continue;
            if (looksLikeSplitDeclaration(tokens, i)) continue;

            defects.add(defect(file, config, last.line(), last.endColumn(),
                    "Missing semicolon after '" + last.text() + "'.",
                    "Add ';' at the end of this statement."));
        }
    }

    private static boolean canEndStatement(List<Token> tokens, int i) {
        Token t = tokens.get(i);
        switch (t.type()) {
            case IDENTIFIER, NUMBER, STRING, CHAR:
                return true;
            case KEYWORD:
                return ENDING_KEYWORDS.contains(t.text());
            default:
                if (t.is(")") || t.is("]")) return true;
                if (t.is("++") || t.is("--")) {
                    // x++ ends a statement, but "++x" at line end does not exist
                    return i > 0 && (tokens.get(i - 1).isIdentifier() || tokens.get(i - 1).is("]"));
                }
                return false;
        }
    }

    private static boolean startsNewStatement(Token n) {
        if (n.is("}")) return true;
        if (n.isIdentifier()) return true;
        if (n.isKeyword()) return !CONTINUING_KEYWORDS.contains(n.text());
        return n.is("@") || n.is("++") || n.is("--");
    }

    /** @Override  /  @SuppressWarnings("x")  on its own line. */
    private static boolean isAnnotationLine(List<Token> tokens, int i) {
        return tokens.get(firstOnLine(tokens, i)).is("@");
    }

    /**
     * True if tokens[i] is a ')' that never needs ';' after it:
     *   if (...) / while (...) / for (...)     -> control header
     *   @CsvSource({ ... })                    -> annotation spread over many lines
     *   (String)                               -> cast, the value is on the next line
     */
    private static boolean closesControlHeader(List<Token> tokens, int i) {
        if (!tokens.get(i).is(")")) return false;
        int open = -1, depth = 0;
        for (int j = i; j >= 0; j--) {
            Token t = tokens.get(j);
            if (t.is(")")) depth++;
            else if (t.is("(") && --depth == 0) {
                open = j;
                break;
            }
        }
        if (open <= 0) return false;

        Token before = tokens.get(open - 1);
        if (before.isKeyword() && CONTROL_KEYWORDS.contains(before.text())) return true;
        if (before.isIdentifier() && open >= 2 && tokens.get(open - 2).is("@")) return true;
        return isCast(tokens, open, i);
    }

    /** (String), (int), (List<String>), (java.util.Map) -- only a type between the parentheses. */
    private static boolean isCast(List<Token> tokens, int open, int close) {
        Token before = tokens.get(open - 1);
        if (before.isIdentifier() || before.is(">")) return false;   // method call: foo(x)
        if (close - open < 2) return false;                           // "()"
        Token first = tokens.get(open + 1);
        boolean typeStart = (first.isIdentifier() && Character.isUpperCase(first.text().charAt(0)))
                || (first.isKeyword() && JavaLexer.PRIMITIVE_TYPES.contains(first.text()));
        if (!typeStart) return false;
        for (int j = open + 2; j < close; j++) {
            Token t = tokens.get(j);
            if (!(t.isIdentifier() || t.is(".") || t.is("<") || t.is(">") || t.is(",")
                    || t.is("?") || t.is("[") || t.is("]") || t.is("&"))) {
                return false;
            }
        }
        return true;
    }

    /**
     * "private String\n name;" is legal (type on one line, name on the next).
     * Treat "Name Name" across lines as a declaration when the first line has
     * no '=', '(' and no return/throw/break/continue.
     */
    private static boolean looksLikeSplitDeclaration(List<Token> tokens, int i) {
        Token t = tokens.get(i);
        if (!t.isIdentifier() || !tokens.get(i + 1).isIdentifier()) return false;
        for (int j = firstOnLine(tokens, i); j <= i; j++) {
            Token x = tokens.get(j);
            if (x.is("=") || x.is("(") || x.is("return") || x.is("throw")
                    || x.is("break") || x.is("continue") || x.is("yield")) {
                return false;
            }
        }
        return true;
    }

    private static int firstOnLine(List<Token> tokens, int i) {
        int line = tokens.get(i).line();
        int j = i;
        while (j > 0 && tokens.get(j - 1).line() == line) j--;
        return j;
    }
}