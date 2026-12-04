package com.ccq;

import com.ccq.core.AnalysisResult;
import com.ccq.core.Analyzer;
import com.ccq.core.Config;
import com.ccq.core.FileScanner;
import com.ccq.core.Severity;
import com.ccq.core.SourceLoader;
import com.ccq.report.PdfReport;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * Entry point.
 *
 * Usage:
 *   java -jar ccq.jar <file-or-folder>
 *   e.g. java -jar ccq.jar samples
 */
public class Main {

    public static void main(String[] args) {
        if (args.length != 1) {
            System.out.println("Usage: java -jar ccq.jar <file-or-folder>");
            System.out.println("Example: java -jar ccq.jar samples");
            System.exit(1);
        }

        Path input = Path.of(args[0]);

        try {
            Config config = Config.load();
            List<Path> files = FileScanner.scan(input);
            if (files.isEmpty()) {
                System.out.println("No .java files found in " + input);
                return;
            }

            Path sourceRoot = Files.isDirectory(input) ? input : input.toAbsolutePath().getParent();
            Analyzer analyzer = new Analyzer(config, new SourceLoader(sourceRoot));
            registerRules(analyzer);
            if (analyzer.getRules().isEmpty()) {
                System.out.println("Warning: no rules are registered yet, the report will be empty.");
            }

            AnalysisResult result = analyzer.analyze(files);
            Path pdfReport = new PdfReport().write(result, args[0]);

            System.out.printf("Analyzed %d file(s): %d defect(s) found "
                            + "(CRITICAL %d, HIGH %d, MEDIUM %d, LOW %d)%n",
                    result.getFileCount(), result.getTotalDefects(),
                    result.count(Severity.CRITICAL), result.count(Severity.HIGH),
                    result.count(Severity.MEDIUM), result.count(Severity.LOW));
            System.out.println("PDF report saved to " + pdfReport);

        } catch (IllegalArgumentException e) {
            System.err.println("Error: " + e.getMessage());
            System.exit(1);
        } catch (Exception e) {
            System.err.println("Unexpected error: " + e);
            System.exit(2);
        }
    }

    /**
     * Every member adds their rules here (one line per rule).
     * Order does not matter.
     */
    private static void registerRules(Analyzer analyzer) {
        // ===== Member 2: syntax =====
        com.ccq.syntax.SyntaxRules.rules().forEach(analyzer::register);

        // ===== Member 3: rules.variables =====
        com.ccq.rules.variables.VariableRules.rules().forEach(analyzer::register);

        // ===== Member 4: rules.logic =====
        analyzer.register(new com.ccq.rules.logic.IncorrectConditionRule());
        analyzer.register(new com.ccq.rules.logic.DeadCodeRule());
        analyzer.register(new com.ccq.rules.logic.EmptyBranchRule());
        analyzer.register(new com.ccq.rules.logic.InfiniteLoopRule());
        analyzer.register(new com.ccq.rules.logic.MissingReturnRule());
        analyzer.register(new com.ccq.rules.logic.IncorrectLoopRule());
        analyzer.register(new com.ccq.rules.logic.DivisionByZeroRule());

        // ===== Member 5: rules.quality =====
        com.ccq.rules.quality.QualityRules.rules()
                .forEach(analyzer::register);
    }
}