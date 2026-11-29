package com.ccq.rules.logic;

import com.ccq.core.Config;
import com.ccq.core.Defect;
import com.ccq.core.Rule;
import com.ccq.core.RuleIds;
import com.ccq.core.SourceFile;
import com.ccq.core.SourceLoader;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LogicRulesTest {
    @TempDir
    Path tempDir;

    @Test
    void detectsExpectedLogicDefects() throws Exception {
        String source = """
                class Example {
                    int missing() {
                    }
                    void empty(boolean flag) {
                        if (flag) {
                        }
                    }
                    void infinite() {
                        while (true) {}
                    }
                    void incorrectLoop() {
                        for (int i = 0; i < 10; i--) {}
                    }
                    void division() {
                        int value = 1 / 0;
                    }
                    boolean compare(String a, String b) {
                        return a == b;
                    }
                    int dead() {
                        return 1;
                        int x = 2;
                    }
                }
                """;

        assertRuleDetected(new MissingReturnRule(), source, RuleIds.MISSING_RETURN);
        assertRuleDetected(new EmptyBranchRule(), source, RuleIds.EMPTY_BRANCH);
        assertRuleDetected(new InfiniteLoopRule(), source, RuleIds.INFINITE_LOOP);
        assertRuleDetected(new IncorrectLoopRule(), source, RuleIds.INCORRECT_LOOP);
        assertRuleDetected(new DivisionByZeroRule(), source, RuleIds.DIVISION_BY_ZERO);
        assertRuleDetected(new IncorrectConditionRule(), source, RuleIds.INCORRECT_CONDITION);
        assertRuleDetected(new DeadCodeRule(), source, RuleIds.DEAD_CODE);
    }

    @Test
    void doesNotThrowOrAddDefectsForUnparsedFiles() {
        SourceFile file = new SourceFile(
                Path.of("Broken.java"), "Broken.java", "class {",
                null, List.of("parse error"));
        List<Defect> defects = new ArrayList<>();

        for (Rule rule : List.of(
                new IncorrectConditionRule(),
                new DeadCodeRule(),
                new EmptyBranchRule(),
                new InfiniteLoopRule(),
                new MissingReturnRule(),
                new IncorrectLoopRule(),
                new DivisionByZeroRule())) {
            rule.check(file, Config.load(), defects);
        }

        assertTrue(defects.isEmpty());
    }

    @Test
    void doesNotReportConstantLoopWithUpdateAsIncorrect() throws Exception {
        assertRuleNotDetected(
                new IncorrectLoopRule(),
                "class Example { void run() { for (int i = 10; i >= 0; i--) {} } }",
                RuleIds.INCORRECT_LOOP);
    }

    private void assertRuleDetected(Rule rule, String source, String ruleId) throws Exception {
        List<Defect> defects = analyze(rule, source);
        assertTrue(defects.stream().anyMatch(defect -> ruleId.equals(defect.ruleId())));
    }

    private void assertRuleNotDetected(Rule rule, String source, String ruleId) throws Exception {
        List<Defect> defects = analyze(rule, source);
        assertFalse(defects.stream().anyMatch(defect -> ruleId.equals(defect.ruleId())));
    }

    private List<Defect> analyze(Rule rule, String source) throws Exception {
        Path path = Files.writeString(tempDir.resolve("TestSource.java"), source);
        SourceLoader loader = new SourceLoader(tempDir);
        SourceFile file = loader.load(path);
        List<Defect> defects = new ArrayList<>();
        rule.check(file, Config.load(), defects);
        return defects;
    }
}
