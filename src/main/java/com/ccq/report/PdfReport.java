package com.ccq.report;

import com.ccq.core.AnalysisResult;
import com.ccq.core.Category;
import com.ccq.core.Defect;
import com.ccq.core.Severity;
import com.lowagie.text.Chunk;
import com.lowagie.text.Document;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.Rectangle;
import com.lowagie.text.pdf.ColumnText;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfPageEventHelper;
import com.lowagie.text.pdf.PdfWriter;
import com.lowagie.text.pdf.draw.LineSeparator;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Writes the analysis result as an organized PDF report (output/report.pdf).
 *
 * Layout:
 *   1. Title + general information
 *   2. Summary by severity and by category
 *   3. Overview table: defects per file and severity
 *   4. Notes (files that could not be fully analyzed)
 *   5. Details: one section per file with a table of its defects
 */
public class PdfReport {

    public static final Path OUTPUT_DIR = Path.of("output");
    public static final Path REPORT_FILE = OUTPUT_DIR.resolve("report.pdf");

    // ---------- Colors ----------
    private static final Color PRIMARY      = new Color(0x1F, 0x3A, 0x5F);
    private static final Color HEADER_BG    = new Color(0x2E, 0x4C, 0x75);
    private static final Color ZEBRA_BG     = new Color(0xF3, 0xF6, 0xFA);
    private static final Color BORDER       = new Color(0xC8, 0xD0, 0xDA);
    private static final Color MUTED        = new Color(0x66, 0x66, 0x66);
    private static final Color CLEAN_GREEN  = new Color(0x2E, 0x7D, 0x32);

    // ---------- Fonts ----------
    private static final Font TITLE      = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 22, PRIMARY);
    private static final Font H1         = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 14, PRIMARY);
    private static final Font H2         = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 11, PRIMARY);
    private static final Font BODY       = FontFactory.getFont(FontFactory.HELVETICA, 9, Color.BLACK);
    private static final Font BODY_BOLD  = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 9, Color.BLACK);
    private static final Font SMALL      = FontFactory.getFont(FontFactory.HELVETICA, 8, MUTED);
    private static final Font TH         = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 9, Color.WHITE);
    private static final Font BADGE      = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 8, Color.WHITE);
    private static final Font MONO       = FontFactory.getFont(FontFactory.COURIER, 8, Color.BLACK);
    private static final Font MONO_SMALL = FontFactory.getFont(FontFactory.COURIER, 7, Color.BLACK);
    private static final Font CLEAN      = FontFactory.getFont(FontFactory.HELVETICA_OBLIQUE, 9, CLEAN_GREEN);

    // ---------- Spacing (points) ----------
    /** Space above a numbered section title ("1. Summary"). */
    private static final float SECTION_GAP = 22;
    /** Space between any title and the table/text right under it. */
    private static final float TITLE_TO_CONTENT = 8;
    /** Space after every table. */
    private static final float TABLE_GAP = 16;
    /** A title is moved to the next page if less than this space is left under it. */
    private static final float MIN_SPACE_UNDER_TITLE = 110;

    private Document doc;
    private PdfWriter writer;

    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    /** Writes output/report.pdf and returns its path. */
    public Path write(AnalysisResult result, String input) throws IOException {
        Files.createDirectories(OUTPUT_DIR);
        try (OutputStream out = Files.newOutputStream(REPORT_FILE)) {
            write(result, input, out);
        }
        return REPORT_FILE;
    }

    /** Builds the PDF in memory (useful for tests). */
    public byte[] build(AnalysisResult result, String input) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        write(result, input, out);
        return out.toByteArray();
    }

    private void write(AnalysisResult result, String input, OutputStream out) throws IOException {
        Document doc = new Document(PageSize.A4, 40, 40, 50, 50);
        this.doc = doc;
        try {
            PdfWriter writer = PdfWriter.getInstance(doc, out);
            this.writer = writer;
            writer.setPageEvent(new Footer());
            doc.addTitle("Code Quality Report");
            doc.addCreator("Code Quality Checker");
            doc.open();

            addHeader(doc, result, input);
            addSummary(doc, result);
            addFileOverview(doc, result);
            addNotes(doc, result);
            addDetails(doc, result);
        } catch (DocumentException e) {
            throw new IOException("Could not create PDF report: " + e.getMessage(), e);
        } finally {
            if (doc.isOpen()) {
                doc.close();
            }
        }
    }

    // ======================================================================
    //  Sections
    // ======================================================================

    private void addHeader(Document doc, AnalysisResult result, String input) throws DocumentException {
        Paragraph title = new Paragraph("Code Quality Report", TITLE);
        title.setAlignment(Element.ALIGN_CENTER);
        title.setSpacingAfter(4);
        doc.add(title);

        Paragraph sub = new Paragraph("Static analysis of Java source code", SMALL);
        sub.setAlignment(Element.ALIGN_CENTER);
        sub.setSpacingAfter(16);
        doc.add(sub);

        PdfPTable info = new PdfPTable(new float[]{1.2f, 3f});
        info.setWidthPercentage(70);
        info.setHorizontalAlignment(Element.ALIGN_CENTER);
        info.setSpacingAfter(TABLE_GAP);
        infoRow(info, "Date", LocalDateTime.now().format(DATE_FORMAT));
        infoRow(info, "Input", input);
        infoRow(info, "Files analyzed", String.valueOf(result.getFileCount()));
        infoRow(info, "Total defects", String.valueOf(result.getTotalDefects()));
        doc.add(info);
    }

    private void addSummary(Document doc, AnalysisResult result) throws DocumentException {
        addSectionTitle("1. Summary");

        // Severity cards: one colored box per severity with its count.
        PdfPTable cards = new PdfPTable(Severity.values().length);
        cards.setWidthPercentage(100);
        cards.setSpacingBefore(TITLE_TO_CONTENT);
        cards.setSpacingAfter(TABLE_GAP);
        for (Severity s : Severity.values()) {
            PdfPCell card = new PdfPCell();
            card.setBackgroundColor(severityColor(s));
            card.setBorderColor(Color.WHITE);
            card.setBorderWidth(3);
            card.setPaddingTop(8);
            card.setPaddingBottom(10);
            Paragraph count = new Paragraph(String.valueOf(result.count(s)),
                    FontFactory.getFont(FontFactory.HELVETICA_BOLD, 20, Color.WHITE));
            count.setAlignment(Element.ALIGN_CENTER);
            Paragraph label = new Paragraph(s.name(), BADGE);
            label.setAlignment(Element.ALIGN_CENTER);
            card.addElement(count);
            card.addElement(label);
            cards.addCell(card);
        }
        doc.add(cards);

        // Severity table with descriptions.
        addSubTitle("Defects by severity");
        PdfPTable bySeverity = new PdfPTable(new float[]{1.2f, 4.5f, 1f});
        bySeverity.setWidthPercentage(100);
        bySeverity.setHeaderRows(1);
        bySeverity.setSpacingBefore(TITLE_TO_CONTENT);
        bySeverity.setSpacingAfter(TABLE_GAP);
        headerCells(bySeverity, "Severity", "Meaning", "Defects");
        int row = 0;
        for (Severity s : Severity.values()) {
            Color bg = zebra(row++);
            bySeverity.addCell(badgeCell(s, bg));
            bySeverity.addCell(textCell(s.getDescription(), BODY, bg));
            bySeverity.addCell(numberCell(result.count(s), bg));
        }
        doc.add(bySeverity);

        // Category table.
        addSubTitle("Defects by category");
        PdfPTable byCategory = new PdfPTable(new float[]{5.7f, 1f});
        byCategory.setWidthPercentage(100);
        byCategory.setHeaderRows(1);
        byCategory.setSpacingBefore(TITLE_TO_CONTENT);
        byCategory.setSpacingAfter(TABLE_GAP);
        headerCells(byCategory, "Category", "Defects");
        row = 0;
        for (Category c : Category.values()) {
            Color bg = zebra(row++);
            byCategory.addCell(textCell(c.getDisplayName(), BODY, bg));
            byCategory.addCell(numberCell(result.count(c), bg));
        }
        doc.add(byCategory);
    }

    private void addFileOverview(Document doc, AnalysisResult result) throws DocumentException {
        addSectionTitle("2. Defects per File");

        Severity[] severities = Severity.values();
        float[] widths = new float[severities.length + 2];
        widths[0] = 5f;
        for (int i = 1; i <= severities.length; i++) widths[i] = 1.1f;
        widths[widths.length - 1] = 1f;

        PdfPTable table = new PdfPTable(widths);
        table.setWidthPercentage(100);
        table.setHeaderRows(1);
        table.setSpacingBefore(TITLE_TO_CONTENT);
        table.setSpacingAfter(TABLE_GAP);

        table.addCell(headerCell("File"));
        for (Severity s : severities) {
            PdfPCell c = headerCell(s.name());
            c.setBackgroundColor(severityColor(s));
            c.setHorizontalAlignment(Element.ALIGN_CENTER);
            table.addCell(c);
        }
        PdfPCell totalHeader = headerCell("Total");
        totalHeader.setHorizontalAlignment(Element.ALIGN_CENTER);
        table.addCell(totalHeader);

        int row = 0;
        for (Map.Entry<String, List<Defect>> entry : result.getDefectsByFile().entrySet()) {
            Color bg = zebra(row++);
            Map<Severity, Integer> counts = countBySeverity(entry.getValue());
            table.addCell(textCell(entry.getKey(), MONO, bg));
            for (Severity s : severities) {
                int n = counts.get(s);
                table.addCell(n == 0 ? textCell("-", SMALL, bg, Element.ALIGN_CENTER) : numberCell(n, bg));
            }
            PdfPCell total = textCell(String.valueOf(entry.getValue().size()), BODY_BOLD, bg, Element.ALIGN_CENTER);
            table.addCell(total);
        }
        doc.add(table);
    }

    private void addNotes(Document doc, AnalysisResult result) throws DocumentException {
        if (result.getNotes().isEmpty()) {
            return;
        }
        addSectionTitle("3. Notes");
        Paragraph intro = new Paragraph(
                "The following files could not be fully analyzed. Only syntax checks were run on files "
                        + "with syntax errors; fix them to get the full analysis.", BODY);
        intro.setSpacingBefore(TITLE_TO_CONTENT);
        intro.setSpacingAfter(6);
        doc.add(intro);

        for (String note : result.getNotes()) {
            Paragraph p = new Paragraph();
            p.add(new Chunk("-  ", BODY_BOLD));
            p.add(new Chunk(cleanNote(note), BODY));
            p.setIndentationLeft(10);
            p.setSpacingAfter(3);
            doc.add(p);
        }
        doc.add(spacer(TABLE_GAP));
    }

    private void addDetails(Document doc, AnalysisResult result) throws DocumentException {
        doc.newPage();
        addSectionTitle((result.getNotes().isEmpty() ? "3" : "4") + ". Detailed Findings");

        for (Map.Entry<String, List<Defect>> entry : result.getDefectsByFile().entrySet()) {
            List<Defect> defects = entry.getValue();

            ensureSpace(MIN_SPACE_UNDER_TITLE);
            Paragraph fileTitle = new Paragraph();
            fileTitle.add(new Chunk(entry.getKey(), H2));
            fileTitle.add(new Chunk(String.format("   (%d defect%s)",
                    defects.size(), defects.size() == 1 ? "" : "s"), SMALL));
            fileTitle.setSpacingBefore(6);
            fileTitle.setKeepTogether(true);
            doc.add(fileTitle);

            if (defects.isEmpty()) {
                Paragraph clean = new Paragraph("No defects found.", CLEAN);
                clean.setIndentationLeft(10);
                clean.setSpacingBefore(4);
                doc.add(clean);
                doc.add(spacer(TABLE_GAP));
                continue;
            }

            PdfPTable table = new PdfPTable(new float[]{1.25f, 1.05f, 3.1f, 3.7f, 3.7f});
            table.setWidthPercentage(100);
            table.setHeaderRows(1);
            table.setSplitLate(true);   // never cut a row in half across pages
            table.setSpacingBefore(TITLE_TO_CONTENT);
            table.setSpacingAfter(TABLE_GAP);
            headerCells(table, "Severity", "Line", "Rule", "Problem", "Suggestion");

            int row = 0;
            for (Defect d : defects) {
                Color bg = zebra(row++);
                table.addCell(badgeCell(d.severity(), bg));
                table.addCell(textCell(d.line() + ":" + d.column(), MONO, bg, Element.ALIGN_CENTER));
                table.addCell(textCell(d.ruleId(), MONO_SMALL, bg));
                table.addCell(textCell(d.message(), BODY, bg));
                table.addCell(textCell(d.suggestion(), BODY, bg));
            }
            doc.add(table);
        }
    }

    // ======================================================================
    //  Helpers
    // ======================================================================

    /** Numbered section title with a colored line under it. */
    private void addSectionTitle(String text) throws DocumentException {
        ensureSpace(MIN_SPACE_UNDER_TITLE + SECTION_GAP);
        if (!isAtTopOfPage()) {
            doc.add(spacer(SECTION_GAP - TABLE_GAP > 0 ? SECTION_GAP - TABLE_GAP : 0));
        }
        Paragraph p = new Paragraph(text, H1);
        p.add(Chunk.NEWLINE);
        p.add(new Chunk(new LineSeparator(1.2f, 100, PRIMARY, Element.ALIGN_LEFT, 4)));
        p.setLeading(0, 1.1f);
        doc.add(p);
    }

    /** Smaller title used for a table inside a section. */
    private void addSubTitle(String text) throws DocumentException {
        ensureSpace(MIN_SPACE_UNDER_TITLE);
        doc.add(new Paragraph(text, H2));
    }

    /** Starts a new page if less than {@code needed} points are left on the current one. */
    private void ensureSpace(float needed) {
        float left = writer.getVerticalPosition(true) - doc.bottom();
        if (left < needed) {
            doc.newPage();
        }
    }

    private boolean isAtTopOfPage() {
        return writer.getVerticalPosition(true) >= doc.top() - 1;
    }

    /** Empty vertical space of the given height. */
    private static Paragraph spacer(float height) {
        Paragraph p = new Paragraph(" ", FontFactory.getFont(FontFactory.HELVETICA, 1));
        p.setLeading(0);
        p.setSpacingAfter(height);
        return p;
    }

    private static void infoRow(PdfPTable table, String label, String value) {
        PdfPCell l = textCell(label, BODY_BOLD, ZEBRA_BG);
        PdfPCell v = textCell(value, BODY, Color.WHITE);
        table.addCell(l);
        table.addCell(v);
    }

    private static void headerCells(PdfPTable table, String... titles) {
        for (String t : titles) {
            table.addCell(headerCell(t));
        }
    }

    private static PdfPCell headerCell(String text) {
        PdfPCell c = new PdfPCell(new Phrase(text, TH));
        c.setBackgroundColor(HEADER_BG);
        c.setBorderColor(BORDER);
        c.setPadding(5);
        c.setVerticalAlignment(Element.ALIGN_MIDDLE);
        return c;
    }

    private static PdfPCell textCell(String text, Font font, Color bg) {
        return textCell(text, font, bg, Element.ALIGN_LEFT);
    }

    private static PdfPCell textCell(String text, Font font, Color bg, int align) {
        PdfPCell c = new PdfPCell(new Phrase(text == null ? "" : text, font));
        c.setBackgroundColor(bg);
        c.setBorderColor(BORDER);
        c.setPadding(4);
        c.setHorizontalAlignment(align);
        c.setVerticalAlignment(Element.ALIGN_MIDDLE);
        return c;
    }

    private static PdfPCell numberCell(int n, Color bg) {
        return textCell(String.valueOf(n), BODY, bg, Element.ALIGN_CENTER);
    }

    /** A colored "badge" showing the severity name. */
    private static PdfPCell badgeCell(Severity s, Color rowBg) {
        PdfPTable inner = new PdfPTable(1);
        inner.setWidthPercentage(100);
        PdfPCell badge = new PdfPCell(new Phrase(s.name(), BADGE));
        badge.setBackgroundColor(severityColor(s));
        badge.setBorder(Rectangle.NO_BORDER);
        badge.setHorizontalAlignment(Element.ALIGN_CENTER);
        badge.setPaddingTop(2);
        badge.setPaddingBottom(4);
        inner.addCell(badge);

        PdfPCell outer = new PdfPCell(inner);
        outer.setBackgroundColor(rowBg);
        outer.setBorderColor(BORDER);
        outer.setPadding(4);
        outer.setVerticalAlignment(Element.ALIGN_MIDDLE);
        return outer;
    }

    private static Color zebra(int row) {
        return row % 2 == 0 ? Color.WHITE : ZEBRA_BG;
    }

    static Color severityColor(Severity s) {
        return switch (s) {
            case CRITICAL -> new Color(0xB7, 0x1C, 0x1C);
            case HIGH     -> new Color(0xE6, 0x51, 0x00);
            case MEDIUM   -> new Color(0xC7, 0x93, 0x00);
            case LOW      -> new Color(0x15, 0x65, 0xC0);
        };
    }

    private static Map<Severity, Integer> countBySeverity(List<Defect> defects) {
        Map<Severity, Integer> counts = new EnumMap<>(Severity.class);
        for (Severity s : Severity.values()) counts.put(s, 0);
        for (Defect d : defects) counts.merge(d.severity(), 1, Integer::sum);
        return counts;
    }

    /** Removes the long "expected one of ..." token list the parser adds, and caps the length. */
    private static String cleanNote(String note) {
        int cut = note.indexOf("expected one of");
        if (cut >= 0) {
            note = note.substring(0, cut).trim();
            if (note.endsWith(",")) note = note.substring(0, note.length() - 1);
        }
        return note.length() <= 220 ? note : note.substring(0, 217) + "...";
    }

    /** Draws "Code Quality Report" and the page number at the bottom of every page. */
    private static final class Footer extends PdfPageEventHelper {
        @Override
        public void onEndPage(PdfWriter writer, Document document) {
            float y = document.bottom() - 20;
            ColumnText.showTextAligned(writer.getDirectContent(), Element.ALIGN_LEFT,
                    new Phrase("Code Quality Checker - Report", SMALL), document.left(), y, 0);
            ColumnText.showTextAligned(writer.getDirectContent(), Element.ALIGN_RIGHT,
                    new Phrase("Page " + writer.getPageNumber(), SMALL), document.right(), y, 0);
        }
    }
}
