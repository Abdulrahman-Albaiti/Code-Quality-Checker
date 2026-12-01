package com.ccq.rules.logic;

import com.ccq.core.*;
import com.ccq.rules.quality.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class QualityRulesTest {

    @TempDir
    Path tempDir;

    private final Config config = Config.load();

    private List<Defect> analyze(Rule rule, String source) throws Exception {
        Path path = Files.writeString(tempDir.resolve("TestSource.java"), source);
        SourceFile file = new SourceLoader(tempDir).load(path);
        List<Defect> defects = new ArrayList<>();
        rule.check(file, config, defects);
        return defects;
    }


    @Test
    void testPoorNaming() throws Exception {
        String badCode = """
                class studentManager {
                    int StudentAge;
                    void CalculateTotal() {
                        int x = 1;
                    }
                }
                """;
        assertEquals(4, analyze(new PoorNamingRule(), badCode).size());

        String goodCode = """
                class StudentManager {
                    int studentAge;
                    void calculateTotal() {
                        int totalScore = 1;
                    }
                }
                """;
        assertTrue(analyze(new PoorNamingRule(), goodCode).isEmpty());
    }


    @Test
    void testLongMethod() throws Exception {
        String longMethod = "class T { void m() {\n" + "int x = 1;\n".repeat(31) + "} }";
        assertEquals(1, analyze(new LongMethodRule(), longMethod).size());

        String shortMethod = "class T { void m() {\n" + "int x = 1;\n".repeat(5) + "} }";
        assertTrue(analyze(new LongMethodRule(), shortMethod).isEmpty());
    }


    @Test
    void testTooManyParameters() throws Exception {
        String fiveParams = "class T { void m(int a, int b, int c, int d, int e) {} }";
        assertEquals(1, analyze(new TooManyParametersRule(), fiveParams).size());

        String twoParams = "class T { void m(int a, int b) {} }";
        assertTrue(analyze(new TooManyParametersRule(), twoParams).isEmpty());
    }


    @Test
    void testDeepNesting() throws Exception {
        String deepCode = """
                class T {
                    void m(boolean a) {
                        if (a) {
                            if (a) {
                                if (a) {
                                    if (a) { System.out.println(1); }
                                }
                            }
                        }
                    }
                }
                """;
        assertEquals(1, analyze(new DeepNestingRule(), deepCode).size());

        String normalCode = """
                class T {
                    void m(boolean a) {
                        if (a) {
                            if (a) { System.out.println(1); }
                        }
                    }
                }
                """;
        assertTrue(analyze(new DeepNestingRule(), normalCode).isEmpty());
    }


    @Test
    void testMissingComments() throws Exception {
        String noJavadoc = """
                public class UserManager {
                    public void createUser() {}
                }
                """;
        assertEquals(2, analyze(new MissingCommentsRule(), noJavadoc).size());

        String withJavadoc = """
                /** Manages users. */
                public class UserManager {
                    /** Creates a user. */
                    public void createUser() {}
                }
                """;
        assertTrue(analyze(new MissingCommentsRule(), withJavadoc).isEmpty());
    }


    @Test
    void testDuplicateCode() throws Exception {
        String block = """
                int total = 0;
                int count = 0;
                total += count;
                System.out.println(total);
                count++;
                """;
        String duplicated = "class T { void a() {\n" + block + "} void b() {\n" + block + "} }";
        assertEquals(1, analyze(new DuplicateCodeRule(), duplicated).size());

        String unique = "class T { void a() {\n" + block + "} void b() { int x = 1; } }";
        assertTrue(analyze(new DuplicateCodeRule(), unique).isEmpty());
    }


    @Test
    void testAllRulesRegistry() {
        List<Rule> rules = QualityRules.rules();
        assertEquals(6, rules.size());
        assertTrue(rules.stream().allMatch(r -> r.getCategory() == Category.QUALITY));
    }
}