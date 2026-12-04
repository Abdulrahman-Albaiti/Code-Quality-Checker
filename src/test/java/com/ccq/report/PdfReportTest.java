package com.ccq.report;

import com.ccq.core.AnalysisResult;
import com.ccq.core.Category;
import com.ccq.core.Defect;
import com.ccq.core.Severity;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;

class PdfReportTest {

    @Test
    void buildsValidPdfWithDefects() throws Exception {
        AnalysisResult result = new AnalysisResult(
                List.of("A.java", "Clean.java"),
                List.of(
                        new Defect("SYN-MISSING-SEMICOLON", Category.SYNTAX, Severity.CRITICAL,
                                "A.java", 3, 10, "Missing ';'.", "Add ';'."),
                        new Defect("QUA-POOR-NAMING", Category.QUALITY, Severity.LOW,
                                "A.java", 5, 9, "Name 'x' is too short.", "Use a descriptive name.")),
                List.of("A.java: has syntax errors, so only syntax checks were run."));

        byte[] pdf = new PdfReport().build(result, "samples");

        String header = new String(pdf, 0, 5, StandardCharsets.US_ASCII);
        assertTrue(header.startsWith("%PDF-"), "output should be a PDF file");
        assertTrue(pdf.length > 1000, "PDF should contain content");
    }

    @Test
    void buildsPdfWhenNoDefects() throws Exception {
        AnalysisResult result = new AnalysisResult(List.of("Clean.java"), List.of(), List.of());
        byte[] pdf = new PdfReport().build(result, "Clean.java");
        assertTrue(new String(pdf, 0, 5, StandardCharsets.US_ASCII).startsWith("%PDF-"));
    }
}
