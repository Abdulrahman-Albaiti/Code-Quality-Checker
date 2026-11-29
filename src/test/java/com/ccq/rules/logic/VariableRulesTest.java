package com.ccq.rules.logic;

import com.ccq.core.Config;
import com.ccq.core.Defect;
import com.ccq.core.Rule;
import com.ccq.core.RuleIds;
import com.ccq.core.SourceFile;
import com.ccq.core.SourceLoader;
import com.ccq.rules.variables.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VariableRulesTest {

    @TempDir
    Path tempDir;

    // ---------- VAR-UNUSED ----------

    @Test
    void unusedDetectsValueThatIsNeverRead() throws Exception {
        assertEquals(1, count(new UnusedVariableRule(), """
                class A { void f() { int x = 5; } }
                """));
    }

    @Test
    void unusedDetectsOnlyIncremented() throws Exception {
        assertEquals(1, count(new UnusedVariableRule(), """
                class A { void f() { int c = 0; c++; } }
                """));
    }

    @Test
    void unusedIgnoresVariableThatIsRead() throws Exception {
        assertEquals(0, count(new UnusedVariableRule(), """
                class A { void f() { int x = 5; System.out.println(x); } }
                """));
    }

    // ---------- VAR-NEVER-USED ----------

    @Test
    void neverUsedDetectsDeclarationOnly() throws Exception {
        assertEquals(1, count(new NeverUsedVariableRule(), """
                class A { void f() { int x; } }
                """));
    }

    @Test
    void neverUsedIgnoresAssignedVariable() throws Exception {
        assertEquals(0, count(new NeverUsedVariableRule(), """
                class A { void f() { int x = 1; } }
                """));
    }

    // ---------- VAR-UNDEFINED ----------

    @Test
    void undefinedDetectsUnknownName() throws Exception {
        assertEquals(1, count(new UndefinedVariableRule(), """
                class A { int f(int a) { return a + missing; } }
                """));
    }

    @Test
    void undefinedAcceptsFieldsParametersLocalsAndLambdas() throws Exception {
        assertEquals(0, count(new UndefinedVariableRule(), """
                import java.util.List;
                class A {
                    private int field = 1;
                    int f(int p, List<Integer> list) {
                        int local = 2;
                        list.forEach(item -> System.out.println(item + local));
                        for (int i = 0; i < p; i++) { local += i; }
                        try { local++; } catch (RuntimeException e) { local += e.hashCode(); }
                        return field + p + local + Math.max(1, 2) + java.util.List.of(1).size();
                    }
                }
                """));
    }

    @Test
    void undefinedStaysQuietForInheritedFromUnknownParent() throws Exception {
        assertEquals(0, count(new UndefinedVariableRule(), """
                class A extends Base { int f() { return inheritedField; } }
                """));
    }

    // ---------- VAR-UNINITIALIZED ----------

    @Test
    void uninitializedDetectsPlainRead() throws Exception {
        assertEquals(1, count(new UninitializedVariableRule(), """
                class A { int f() { int x; return x + 1; } }
                """));
    }

    @Test
    void uninitializedDetectsOneBranchOnly() throws Exception {
        assertEquals(1, count(new UninitializedVariableRule(), """
                class A { int f(boolean b) { int y; if (b) { y = 1; } return y; } }
                """));
    }

    @Test
    void uninitializedAcceptsAllBranchesAssigned() throws Exception {
        assertEquals(0, count(new UninitializedVariableRule(), """
                class A {
                    int f(boolean b) { int z; if (b) { z = 1; } else { z = 2; } return z; }
                    int g(int k) {
                        int w;
                        switch (k) { case 1: w = 1; break; default: w = 2; }
                        return w;
                    }
                    int h() {
                        int v;
                        while (true) { v = 3; break; }
                        return v;
                    }
                    int t() {
                        int u;
                        try { u = Integer.parseInt("1"); } catch (Exception e) { u = 0; }
                        return u;
                    }
                }
                """));
    }

    // ---------- VAR-INCORRECT-TYPE ----------

    @Test
    void incorrectTypeDetectsStringIntoInt() throws Exception {
        assertEquals(1, count(new IncorrectTypeRule(), """
                class A { void f() { int x = "abc"; } }
                """));
    }

    @Test
    void incorrectTypeDetectsIntIntoStringAndLossy() throws Exception {
        assertEquals(3, count(new IncorrectTypeRule(), """
                class A { void f() { String s = 5; int i = 3.5; boolean b = 1; } }
                """));
    }

    @Test
    void incorrectTypeDetectsBadAssignment() throws Exception {
        assertEquals(1, count(new IncorrectTypeRule(), """
                class A { void f() { int x = 1; x = "no"; } }
                """));
    }

    @Test
    void incorrectTypeAcceptsValidAssignments() throws Exception {
        assertEquals(0, count(new IncorrectTypeRule(), """
                class A { void f() { byte b = 10; long l = 5; double d = 1; char c = 65;
                    String s = null; Integer boxed = 7; String t = "a" + 1; float fl = 1.5f; } }
                """));
    }

    // ---------- VAR-UNSAFE-CONVERSION ----------

    @Test
    void unsafeConversionDetectsNarrowingCast() throws Exception {
        assertEquals(1, count(new UnsafeConversionRule(), """
                class A { int f(double price) { return (int) price; } }
                """));
    }

    @Test
    void unsafeConversionDetectsUncheckedObjectCast() throws Exception {
        assertEquals(1, count(new UnsafeConversionRule(), """
                class A { String f(Object o) { return (String) o; } }
                """));
    }

    @Test
    void unsafeConversionAcceptsGuardedAndWideningCasts() throws Exception {
        assertEquals(0, count(new UnsafeConversionRule(), """
                class A {
                    String f(Object o) { if (o instanceof String) { return (String) o; } return ""; }
                    long g(int a) { return (long) a; }
                }
                """));
    }

    // ---------- general ----------

    @Test
    void aggregatorReturnsAllSixRules() {
        assertEquals(6, VariableRules.rules().size());
        List<String> ids = VariableRules.rules().stream().map(Rule::getId).toList();
        assertTrue(ids.contains(RuleIds.UNUSED_VARIABLE));
        assertTrue(ids.contains(RuleIds.NEVER_USED_VARIABLE));
        assertTrue(ids.contains(RuleIds.UNDEFINED_VARIABLE));
        assertTrue(ids.contains(RuleIds.UNINITIALIZED_VARIABLE));
        assertTrue(ids.contains(RuleIds.INCORRECT_TYPE));
        assertTrue(ids.contains(RuleIds.UNSAFE_CONVERSION));
    }

    @Test
    void rulesDoNothingOnUnparsedFile() {
        SourceFile file = new SourceFile(Path.of("Broken.java"), "Broken.java", "class {",
                null, List.of("parse error"));
        List<Defect> defects = new ArrayList<>();
        for (Rule rule : VariableRules.rules()) {
            rule.check(file, Config.load(), defects);
        }
        assertTrue(defects.isEmpty());
    }

    private int count(Rule rule, String source) throws Exception {
        Path path = Files.writeString(tempDir.resolve("TestSource.java"), source);
        SourceFile file = new SourceLoader(tempDir).load(path);
        List<Defect> defects = new ArrayList<>();
        rule.check(file, Config.load(), defects);
        return (int) defects.stream().filter(d -> rule.getId().equals(d.ruleId())).count();
    }
}