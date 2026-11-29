package com.ccq.report;

import com.ccq.core.AnalysisResult;
import com.ccq.core.Category;
import com.ccq.core.Defect;
import com.ccq.core.Severity;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;


public class TxtReport {

    public static final Path OUTPUT_DIR = Path.of("output");
    public static final Path REPORT_FILE = OUTPUT_DIR.resolve("report.txt");

    private static final String DOUBLE_LINE = "=".repeat(70);
    private static final String SINGLE_LINE = "-".repeat(70);


    public Path write(AnalysisResult result, String input) throws IOException {
        Files.createDirectories(OUTPUT_DIR);
        Files.writeString(REPORT_FILE, build(result, input), StandardCharsets.UTF_8);
        return REPORT_FILE;
    }


    public String build(AnalysisResult result, String input) {
        StringBuilder sb = new StringBuilder();
        String date = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"));

        // ---------- Header ----------
        sb.append(DOUBLE_LINE).append('\n');
        sb.append("                     CODE QUALITY REPORT\n");
        sb.append(DOUBLE_LINE).append('\n');
        sb.append(String.format("Date           : %s%n", date));
        sb.append(String.format("Input          : %s%n", input));
        sb.append(String.format("Files analyzed : %d%n", result.getFileCount()));
        sb.append(String.format("Total defects  : %d%n%n", result.getTotalDefects()));

        // ---------- Summary ----------
        sb.append("SUMMARY BY SEVERITY\n");
        for (Severity s : Severity.values()) {
            sb.append(String.format("  %-9s: %d%n", s, result.count(s)));
        }
        sb.append('\n');

        sb.append("SUMMARY BY CATEGORY\n");
        for (Category c : Category.values()) {
            sb.append(String.format("  %-42s: %d%n", c.getDisplayName(), result.count(c)));
        }
        sb.append('\n');

        // ---------- Notes ----------
        if (!result.getNotes().isEmpty()) {
            sb.append("NOTES\n");
            for (String note : result.getNotes()) {
                sb.append("  - ").append(note).append('\n');
            }
            sb.append('\n');
        }

        // ---------- Details ----------
        sb.append("DETAILS\n");
        for (Map.Entry<String, List<Defect>> entry : result.getDefectsByFile().entrySet()) {
            List<Defect> fileDefects = entry.getValue();
            sb.append(SINGLE_LINE).append('\n');
            sb.append(String.format("File: %s  (%d defect%s)%n",
                    entry.getKey(), fileDefects.size(), fileDefects.size() == 1 ? "" : "s"));
            sb.append(SINGLE_LINE).append('\n');

            if (fileDefects.isEmpty()) {
                sb.append("  No defects found.\n\n");
                continue;
            }
            for (Defect d : fileDefects) {
                sb.append(String.format("[%s] Line %d, Col %d | %s%n",
                        d.severity(), d.line(), d.column(), d.ruleId()));
                sb.append("  Problem   : ").append(d.message()).append('\n');
                sb.append("  Suggestion: ").append(d.suggestion()).append("\n\n");
            }
        }

        sb.append(DOUBLE_LINE).append('\n');
        sb.append("End of report\n");
        return sb.toString();
    }
}
