package com.ccq.syntax;

import com.ccq.core.Config;
import com.ccq.core.Defect;
import com.ccq.core.Rule;
import com.ccq.core.RuleIds;
import com.ccq.core.Severity;
import com.ccq.core.SourceFile;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SyntaxRulesTest {

    private final Config config = Config.load();

    // ---------------------------------------------------------------- helpers

    /** Syntax rules work on text only, so no parsing (AST = null) is needed. */
    private List<Defect> run(Rule rule, String code) {
        SourceFile file = new SourceFile(Path.of("Test.java"), "Test.java", code, null, List.of());
        List<Defect> defects = new ArrayList<>();
        rule.check(file, config, defects);
        return defects;
    }

    private void assertFound(Rule rule, String code, int expectedLine) {
        List<Defect> defects = run(rule, code);
        assertTrue(defects.stream().anyMatch(d -> d.line() == expectedLine),
                rule.getId() + " should report line " + expectedLine + " but got " + defects);
        assertEquals(rule.getId(), defects.get(0).ruleId());
        assertEquals(Severity.CRITICAL, defects.get(0).severity());
    }

    private void assertClean(Rule rule, String code) {
        List<Defect> defects = run(rule, code);
        assertTrue(defects.isEmpty(), rule.getId() + " should not report anything but got " + defects);
    }

    /** Valid Java with tricky parts. No syntax rule may report anything here. */
    private static final String VALID_CODE = """
            package demo;

            import java.util.*;

            @SuppressWarnings("unused")
            public class Valid<T extends Comparable<T>> {
                private static final int[] NUMBERS = {1, 2, 3};
                private final Map<String, List<Integer>> map = new HashMap<>();
                private String
                        splitDeclaration;
                enum Color { RED, GREEN, BLUE }

                public Valid() {
                }

                @Override
                public String toString() {
                    String braces = "{ ( [ not real brackets";
                    char quote = '"';
                    char brace = '{';
                    /* a { comment } with ( brackets */
                    // another { comment
                    String block = \"""
                        text { block
                        \""";
                    return braces + quote + brace + block;
                }

                public <R> R convert(Function<T, R> f, T value) {
                    if (value == null)
                        return null;
                    for (int i = 0; i < 10; i++)
                        System.out.println(i);
                    Runnable r = () -> {
                        System.out.println("lambda");
                    };
                    int total = NUMBERS.length
                            + map.size();
                    return list()
                            .stream()
                            .findFirst()
                            .orElse(null);
                }

                @CsvSource({
                    "a, 1",
                    "b, 2"
                })
                void annotated() {
                    Object o =
                        (String)
                            map.get("x");
                }

                abstract static class Shape {
                    abstract double area();
                }

                record Point(int x, int y) {
                    Point {
                        if (x < 0) throw new IllegalArgumentException();
                    }
                }
            }
            """;

    // ---------------------------------------------------------------- 1. missing semicolon

    @Test
    void missingSemicolon() {
        String code = """
                class A {
                    void run() {
                        int x = 5
                        System.out.println(x);
                    }
                }
                """;
        assertFound(new MissingSemicolonRule(), code, 3);
        assertClean(new MissingSemicolonRule(), VALID_CODE);
    }

    @Test
    void missingSemicolonAfterMethodCall() {
        String code = """
                class A {
                    void run() {
                        System.out.println("hi")
                        int[] v = new int[3];
                        v[0]
                    }
                }
                """;
        List<Defect> defects = run(new MissingSemicolonRule(), code);
        assertEquals(List.of(3, 5), defects.stream().map(Defect::line).toList());
    }

    @Test
    void missingSemicolonBeforeClosingBrace() {
        assertFound(new MissingSemicolonRule(), "class A {\n int get() { return 1 }\n}", 2);
    }

    // ---------------------------------------------------------------- 2. braces

    @Test
    void unmatchedBrace() {
        String code = """
                class A {
                    void run() {
                        if (true) {
                    }
                }
                """;
        assertFound(new UnmatchedBraceRule(), code, 1);
        assertFound(new UnmatchedBraceRule(), "class A {\n}\n}", 3);
        assertClean(new UnmatchedBraceRule(), VALID_CODE);
    }

    // ---------------------------------------------------------------- 3. parentheses

    @Test
    void unclosedParen() {
        String code = """
                class A {
                    int sum(int a, int b) {
                        return (a + b;
                    }
                }
                """;
        assertFound(new UnclosedParenRule(), code, 3);
        assertClean(new UnclosedParenRule(), VALID_CODE);
    }

    // ---------------------------------------------------------------- 4. brackets

    @Test
    void unclosedBracket() {
        String code = """
                class A {
                    int first(int[] v) {
                        return v[0;
                    }
                }
                """;
        assertFound(new UnclosedBracketRule(), code, 3);
        assertClean(new UnclosedBracketRule(), VALID_CODE);
    }

    // ---------------------------------------------------------------- 5. strings / chars

    @Test
    void unclosedString() {
        String code = """
                class A {
                    String s = "hello;
                    char c = 'x;
                }
                """;
        List<Defect> defects = run(new UnclosedStringRule(), code);
        assertEquals(2, defects.size(), defects.toString());
        assertEquals(2, defects.get(0).line());
        assertEquals(3, defects.get(1).line());
        assertClean(new UnclosedStringRule(), VALID_CODE);
    }

    // ---------------------------------------------------------------- 6. comments

    @Test
    void unclosedComment() {
        String code = """
                class A {
                    /* never closed
                    void run() {}
                }
                """;
        assertFound(new UnclosedCommentRule(), code, 2);
        assertClean(new UnclosedCommentRule(), VALID_CODE);
    }

    // ---------------------------------------------------------------- 7. variable declarations

    @Test
    void invalidVariableDeclaration() {
        String code = """
                class A {
                    void run() {
                        int 2x = 5;
                        int class = 3;
                        String null;
                    }
                }
                """;
        List<Defect> defects = run(new InvalidVariableDeclRule(), code);
        assertEquals(3, defects.size(), defects.toString());
        assertEquals(List.of(3, 4, 5), defects.stream().map(Defect::line).toList());
        assertClean(new InvalidVariableDeclRule(), VALID_CODE);
    }

    // ---------------------------------------------------------------- 8. method declarations

    @Test
    void invalidMethodDeclaration() {
        String code = """
                class A {
                    public A() { }
                    public calculate(int x) {
                        return x;
                    }
                }
                """;
        List<Defect> defects = run(new InvalidMethodDeclRule(), code);
        assertEquals(1, defects.size(), "constructor A() must not be reported: " + defects);
        assertEquals(3, defects.get(0).line());
        assertClean(new InvalidMethodDeclRule(), VALID_CODE);
    }

    // ---------------------------------------------------------------- lexer

    @Test
    void lexerIgnoresStringsAndComments() {
        JavaLexer.Result result = JavaLexer.tokenize("String s = \"{\"; // {\n/* { */ int x;");
        long braces = result.tokens().stream().filter(t -> t.is("{")).count();
        assertEquals(0, braces);
        assertTrue(result.problems().isEmpty());
    }

    @Test
    void allRulesRegistered() {
        List<String> ids = SyntaxRules.rules().stream().map(Rule::getId).toList();
        assertEquals(List.of(RuleIds.MISSING_SEMICOLON, RuleIds.UNMATCHED_BRACE, RuleIds.UNCLOSED_PAREN,
                RuleIds.UNCLOSED_BRACKET, RuleIds.UNCLOSED_STRING, RuleIds.UNCLOSED_COMMENT,
                RuleIds.INVALID_VARIABLE_DECL, RuleIds.INVALID_METHOD_DECL), ids);
    }
}