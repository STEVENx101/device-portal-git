package com.fintrex.deviceportal.service;

import com.itextpdf.io.font.constants.StandardFonts;
import com.itextpdf.io.image.ImageDataFactory;
import com.itextpdf.kernel.colors.Color;
import com.itextpdf.kernel.colors.ColorConstants;
import com.itextpdf.kernel.colors.DeviceRgb;
import com.itextpdf.kernel.font.PdfFont;
import com.itextpdf.kernel.font.PdfFontFactory;
import com.itextpdf.kernel.geom.PageSize;
import com.itextpdf.kernel.pdf.PdfDocument;
import com.itextpdf.kernel.pdf.PdfWriter;
import com.itextpdf.layout.Document;
import com.itextpdf.layout.borders.Border;
import com.itextpdf.layout.borders.SolidBorder;
import com.itextpdf.layout.element.*;
import com.itextpdf.layout.properties.AreaBreakType;
import com.itextpdf.layout.properties.TabAlignment;
import com.itextpdf.layout.properties.TextAlignment;
import com.itextpdf.layout.properties.UnitValue;
import com.itextpdf.layout.properties.VerticalAlignment;
import org.apache.poi.xwpf.usermodel.*;
import org.apache.xmlbeans.XmlCursor;
import org.apache.xmlbeans.XmlObject;
import org.openxmlformats.schemas.drawingml.x2006.picture.CTPicture;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigInteger;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * High-fidelity DOCX-to-PDF and filled-DOCX generator supporting all three
 * print modes (FULL_DOCUMENT, DOC_FORMAT, PRE_PRINTED).
 *
 * Preserves exact DOCX page size, page margins, paragraph spacing/indents/alignment,
 * tab stops, line/page breaks, run font sizes/families, table grid column widths,
 * cell borders (respecting 'none'/'nil'), colspan (gridSpan), and empty spacer lines.
 */
@Component
public class LetterDocumentEngine {

    private static final Logger log = LoggerFactory.getLogger(LetterDocumentEngine.class);
    private static final float TWIPS_PER_PT = 20f;

    public enum RenderMode {
        FULL_DOCUMENT,
        DOC_FORMAT,
        PRE_PRINTED;

        public static RenderMode fromString(String raw) {
            if (raw == null) return FULL_DOCUMENT;
            return switch (raw.trim()) {
                case "Doc_Format", "DOC_FORMAT" -> DOC_FORMAT;
                case "Pre_Printed_Document", "PRE_PRINTED" -> PRE_PRINTED;
                default -> FULL_DOCUMENT;
            };
        }
    }

    public byte[] generatePdf(Path templatePath, Map<String, String> placeholders, RenderMode mode, int baseFontSize) {
        // 1. If LibreOffice (soffice) is available on the host, convert the filled DOCX directly for 100% pixel-identical Word layout
        byte[] loPdf = tryConvertViaLibreOffice(templatePath, placeholders, mode);
        if (loPdf != null) {
            return loPdf;
        }

        // 2. High-fidelity pure-Java iText 7 renderer reading exact DOCX geometry, margins, spacing, tabs & table grids
        List<Map.Entry<String, String>> sortedPlaceholders = sortByKeyLengthDesc(placeholders);

        try (InputStream fis = Files.newInputStream(templatePath);
             ByteArrayOutputStream baos = new ByteArrayOutputStream();
             XWPFDocument document = new XWPFDocument(fis);
             PdfWriter writer = new PdfWriter(baos);
             PdfDocument pdfDocument = new PdfDocument(writer)) {

            PageSize pageSize = extractPageSize(document);
            float[] margins = extractPageMargins(document); // top, right, bottom, left (pt)
            float printableWidth = pageSize.getWidth() - margins[1] - margins[3];

            Document pdfDoc = new Document(pdfDocument, pageSize);
            pdfDoc.setMargins(margins[0], margins[1], margins[2], margins[3]);

            PdfFont defaultFont = PdfFontFactory.createFont(StandardFonts.HELVETICA);
            pdfDoc.setFont(defaultFont);

            boolean hasContent = false;
            for (IBodyElement element : document.getBodyElements()) {
                if (element.getElementType() == BodyElementType.PARAGRAPH) {
                    processParagraph((XWPFParagraph) element, sortedPlaceholders, mode, pdfDoc, baseFontSize, printableWidth);
                    hasContent = true;
                } else if (element.getElementType() == BodyElementType.TABLE) {
                    processTable((XWPFTable) element, sortedPlaceholders, mode, pdfDoc, baseFontSize, printableWidth);
                    hasContent = true;
                }
            }

            if (!hasContent) {
                pdfDoc.add(new Paragraph("Document template is empty."));
            }

            pdfDoc.close();
            return baos.toByteArray();
        } catch (IOException e) {
            throw new RuntimeException("Failed to generate PDF from template " + templatePath.getFileName() + ": " + e.getMessage(), e);
        }
    }

    /**
     * Attempts native DOCX->PDF conversion via LibreOffice if installed on the server.
     * Uses an isolated per-invocation UserInstallation profile and HOME directory so
     * concurrent Tomcat requests never collide and systemd service users work cleanly.
     * Returns null silently if LibreOffice is not installed, falling back to pure-Java iText 7.
     */
    private byte[] tryConvertViaLibreOffice(Path templatePath, Map<String, String> placeholders, RenderMode mode) {
        String soffice = findLibreOfficeExecutable();
        if (soffice == null) {
            return null;
        }
        Path tempDir = null;
        try {
            byte[] filledDocx = generateDocx(templatePath, placeholders, mode, true);
            tempDir = Files.createTempDirectory("letter_lo_");
            Path profileDir = Files.createDirectories(tempDir.resolve("lo_profile"));
            Path inDocx = tempDir.resolve("letter.docx");
            Files.write(inDocx, filledDocx);

            ProcessBuilder pb = new ProcessBuilder(
                    soffice,
                    "-env:UserInstallation=" + profileDir.toUri(),
                    "--headless", "--nologo", "--nodefault", "--norestore", "--nofirststartwizard",
                    "--convert-to", "pdf",
                    "--outdir", tempDir.toAbsolutePath().toString(),
                    inDocx.toAbsolutePath().toString()
            );
            pb.environment().put("HOME", tempDir.toAbsolutePath().toString());
            pb.redirectErrorStream(true);
            Process proc = pb.start();
            String output = new String(proc.getInputStream().readAllBytes());
            boolean finished = proc.waitFor(45, TimeUnit.SECONDS);
            if (!finished) {
                proc.destroyForcibly();
                log.warn("LibreOffice PDF conversion timed out for {}", templatePath.getFileName());
                return null;
            }
            Path outPdf = tempDir.resolve("letter.pdf");
            if (proc.exitValue() == 0 && Files.exists(outPdf)) {
                return Files.readAllBytes(outPdf);
            }
            log.warn("LibreOffice PDF conversion exited with code {} for {}: {}", proc.exitValue(), templatePath.getFileName(), output.trim());
        } catch (Exception e) {
            log.warn("LibreOffice conversion failed, using iText fallback: {}", e.getMessage());
        } finally {
            if (tempDir != null) {
                try (var walk = Files.walk(tempDir)) {
                    walk.sorted(Comparator.reverseOrder()).forEach(p -> {
                        try { Files.deleteIfExists(p); } catch (Exception ignored) {}
                    });
                } catch (Exception ignored) {}
            }
        }
        return null;
    }

    private String findLibreOfficeExecutable() {
        String[] candidates = {
                "C:\\Program Files\\LibreOffice\\program\\soffice.exe",
                "C:\\Program Files (x86)\\LibreOffice\\program\\soffice.exe",
                "/usr/bin/soffice",
                "/usr/bin/libreoffice",
                "/usr/local/bin/soffice",
                "/snap/bin/libreoffice"
        };
        for (String c : candidates) {
            if (Files.isExecutable(Path.of(c))) {
                return c;
            }
        }
        return null;
    }

    public byte[] generateDocx(Path templatePath, Map<String, String> placeholders, RenderMode mode) {
        return generateDocx(templatePath, placeholders, mode, false);
    }

    private byte[] generateDocx(Path templatePath, Map<String, String> placeholders, RenderMode mode, boolean hideDefaultGridBorders) {
        List<Map.Entry<String, String>> sortedPlaceholders = sortByKeyLengthDesc(placeholders);

        try (InputStream fis = Files.newInputStream(templatePath);
             ByteArrayOutputStream baos = new ByteArrayOutputStream();
             XWPFDocument document = new XWPFDocument(fis)) {

            for (XWPFParagraph p : document.getParagraphs()) {
                replacePlaceholdersInParagraphRuns(p, sortedPlaceholders, mode);
            }
            for (XWPFTable table : document.getTables()) {
                if (mode == RenderMode.PRE_PRINTED) {
                    applyNoBordersToDocxTable(table, true);
                } else if (hideDefaultGridBorders && hasNoExplicitTableBorders(table)) {
                    applyNoBordersToDocxTable(table, false);
                }
                for (XWPFTableRow row : table.getRows()) {
                    for (XWPFTableCell cell : row.getTableCells()) {
                        for (XWPFParagraph p : cell.getParagraphs()) {
                            replacePlaceholdersInParagraphRuns(p, sortedPlaceholders, mode);
                        }
                    }
                }
            }
            document.write(baos);
            return baos.toByteArray();
        } catch (IOException e) {
            throw new RuntimeException("Failed to generate DOCX from template " + templatePath.getFileName() + ": " + e.getMessage(), e);
        }
    }

    private boolean hasNoExplicitTableBorders(XWPFTable table) {
        try {
            CTTblPr pr = table.getCTTbl().getTblPr();
            return pr == null || pr.getTblBorders() == null;
        } catch (Exception ignored) {
            return false;
        }
    }

    private void applyNoBordersToDocxTable(XWPFTable table, boolean clearCellBorders) {
        try {
            CTTblPr pr = table.getCTTbl().getTblPr();
            if (pr == null) pr = table.getCTTbl().addNewTblPr();
            CTTblBorders borders = pr.isSetTblBorders() ? pr.getTblBorders() : pr.addNewTblBorders();
            setBorderNone(borders.isSetTop() ? borders.getTop() : borders.addNewTop());
            setBorderNone(borders.isSetBottom() ? borders.getBottom() : borders.addNewBottom());
            setBorderNone(borders.isSetLeft() ? borders.getLeft() : borders.addNewLeft());
            setBorderNone(borders.isSetRight() ? borders.getRight() : borders.addNewRight());
            setBorderNone(borders.isSetInsideH() ? borders.getInsideH() : borders.addNewInsideH());
            setBorderNone(borders.isSetInsideV() ? borders.getInsideV() : borders.addNewInsideV());

            if (clearCellBorders) {
                for (XWPFTableRow row : table.getRows()) {
                    for (XWPFTableCell cell : row.getTableCells()) {
                        CTTcPr tcPr = cell.getCTTc().getTcPr();
                        if (tcPr != null) {
                            if (tcPr.isSetTcBorders()) {
                                CTTcBorders cb = tcPr.getTcBorders();
                                setBorderNone(cb.isSetTop() ? cb.getTop() : cb.addNewTop());
                                setBorderNone(cb.isSetBottom() ? cb.getBottom() : cb.addNewBottom());
                                setBorderNone(cb.isSetLeft() ? cb.getLeft() : cb.addNewLeft());
                                setBorderNone(cb.isSetRight() ? cb.getRight() : cb.addNewRight());
                            }
                            if (tcPr.isSetShd()) {
                                tcPr.unsetShd();
                            }
                        }
                    }
                }
            }
        } catch (Exception ignored) {
        }
    }

    private void setBorderNone(CTBorder border) {
        border.setVal(STBorder.NONE);
        border.setSz(BigInteger.ZERO);
    }

    private void processParagraph(
            XWPFParagraph paragraph,
            List<Map.Entry<String, String>> sortedPlaceholders,
            RenderMode mode,
            Document pdfDoc,
            int baseFontSize,
            float printableWidth) {

        if (paragraph.isPageBreak()) {
            pdfDoc.add(new AreaBreak(AreaBreakType.NEXT_PAGE));
        }

        Paragraph pdfParagraph = createStyledParagraph(paragraph, baseFontSize, false);
        applyTabStops(pdfParagraph, paragraph, printableWidth);

        consolidateSplitPlaceholderRuns(paragraph, sortedPlaceholders);

        boolean hasVisibleElement = false;
        boolean triggerPageBreakAfter = false;

        for (XWPFRun run : paragraph.getRuns()) {
            // Embedded images
            for (XWPFPicture picture : run.getEmbeddedPictures()) {
                try {
                    byte[] imageBytes = picture.getPictureData().getData();
                    CTPicture ctPicture = picture.getCTPicture();
                    long widthEMU = ctPicture.getSpPr().getXfrm().getExt().getCx();
                    long heightEMU = ctPicture.getSpPr().getXfrm().getExt().getCy();

                    Image img = new Image(ImageDataFactory.create(imageBytes));
                    img.setWidth(widthEMU / 12700f);
                    img.setHeight(heightEMU / 12700f);
                    if (mode == RenderMode.PRE_PRINTED) {
                        img.setOpacity(0f);
                    }
                    pdfParagraph.add(img);
                    hasVisibleElement = true;
                } catch (Exception e) {
                    log.debug("Skipping embedded image sizing: {}", e.getMessage());
                }
            }

            List<RunPiece> pieces = extractRunPieces(run);
            for (RunPiece piece : pieces) {
                switch (piece.type) {
                    case PAGE_BREAK -> triggerPageBreakAfter = true;
                    case LINE_BREAK -> {
                        pdfParagraph.add(new Text("\n"));
                        hasVisibleElement = true;
                    }
                    case TAB -> {
                        pdfParagraph.add(new Tab());
                        hasVisibleElement = true;
                    }
                    case TEXT -> {
                        if (piece.text != null && !piece.text.isEmpty()) {
                            List<TextSegment> segments = splitAndReplace(piece.text, sortedPlaceholders);
                            for (TextSegment seg : segments) {
                                Text pdfText = buildPdfText(seg.text, seg.isPlaceholder, run, mode, baseFontSize, false);
                                pdfParagraph.add(pdfText);
                                hasVisibleElement = true;
                            }
                        }
                    }
                }
            }
        }

        // Preserve blank spacer paragraphs so vertical alignment matches Word
        if (!hasVisibleElement) {
            Text spacer = new Text("\u00A0").setFontSize((float) baseFontSize);
            pdfParagraph.add(spacer);
        }

        pdfDoc.add(pdfParagraph);

        if (triggerPageBreakAfter) {
            pdfDoc.add(new AreaBreak(AreaBreakType.NEXT_PAGE));
        }
    }

    private void processTable(
            XWPFTable table,
            List<Map.Entry<String, String>> sortedPlaceholders,
            RenderMode mode,
            Document pdfDoc,
            int baseFontSize,
            float printableWidth) {

        List<XWPFTableRow> rows = table.getRows();
        if (rows == null || rows.isEmpty()) {
            return;
        }

        // 1. Determine exact column widths from <w:tblGrid><w:gridCol>, fallback to first row cell widths
        float[] colWidthsPt = extractTableGridWidthsPt(table);
        if (colWidthsPt.length == 0) {
            return;
        }

        // Scale down proportionally only if table exceeds printable page width
        float totalPt = 0f;
        for (float w : colWidthsPt) totalPt += w;
        if (totalPt > printableWidth && totalPt > 0) {
            float scale = printableWidth / totalPt;
            for (int i = 0; i < colWidthsPt.length; i++) {
                colWidthsPt[i] *= scale;
            }
            totalPt = printableWidth;
        }

        Table pdfTable = new Table(UnitValue.createPointArray(colWidthsPt));
        pdfTable.setWidth(UnitValue.createPointValue(totalPt));
        pdfTable.setFixedLayout();
        pdfTable.setMarginTop(0f);
        pdfTable.setMarginBottom(0f);

        // Table horizontal alignment (center / right / left)
        try {
            if (table.getCTTbl().getTblPr() != null && table.getCTTbl().getTblPr().getJc() != null) {
                STJcTable.Enum jc = table.getCTTbl().getTblPr().getJc().getVal();
                if (jc == STJcTable.CENTER) {
                    pdfTable.setHorizontalAlignment(com.itextpdf.layout.properties.HorizontalAlignment.CENTER);
                } else if (jc == STJcTable.RIGHT) {
                    pdfTable.setHorizontalAlignment(com.itextpdf.layout.properties.HorizontalAlignment.RIGHT);
                }
            }
        } catch (Exception ignored) {
        }

        // Determine actual visible table-level borders (ignoring 'none' and 'nil')
        Border[] tblBorders = extractTableDefaultBorders(table); // top, right, bottom, left, insideH, insideV
        float[] tblMargins = extractTableCellMargins(table);     // top, right, bottom, left (pt)

        int numRows = rows.size();
        for (int rIdx = 0; rIdx < numRows; rIdx++) {
            XWPFTableRow row = rows.get(rIdx);
            float rowHeightPoints = extractRowHeightPoints(row);
            List<XWPFTableCell> cells = row.getTableCells();

            int colCursor = 0;
            for (int cIdx = 0; cIdx < cells.size(); cIdx++) {
                XWPFTableCell cell = cells.get(cIdx);
                int colSpan = extractGridSpan(cell);
                if (colSpan < 1) colSpan = 1;

                // Skip continuation cells of vertical merges (vMerge without restart)
                if (isVerticalMergeContinuation(cell)) {
                    colCursor += colSpan;
                    continue;
                }
                int rowSpan = computeRowSpan(rows, rIdx, colCursor);

                Cell pdfCell = new Cell(rowSpan, colSpan);
                pdfCell.setPaddingTop(tblMargins[0]);
                pdfCell.setPaddingRight(tblMargins[1]);
                pdfCell.setPaddingBottom(tblMargins[2]);
                pdfCell.setPaddingLeft(tblMargins[3]);

                List<XWPFParagraph> cellParagraphs = cell.getParagraphs();
                for (int pIdx = 0; pIdx < cellParagraphs.size(); pIdx++) {
                    XWPFParagraph paragraph = cellParagraphs.get(pIdx);
                    Paragraph cellP = createStyledParagraph(paragraph, baseFontSize, true);
                    consolidateSplitPlaceholderRuns(paragraph, sortedPlaceholders);

                    boolean hasText = false;
                    for (XWPFRun run : paragraph.getRuns()) {
                        for (XWPFPicture picture : run.getEmbeddedPictures()) {
                            try {
                                byte[] imageBytes = picture.getPictureData().getData();
                                CTPicture ctPicture = picture.getCTPicture();
                                long widthEMU = ctPicture.getSpPr().getXfrm().getExt().getCx();
                                long heightEMU = ctPicture.getSpPr().getXfrm().getExt().getCy();
                                Image img = new Image(ImageDataFactory.create(imageBytes));
                                img.setWidth(widthEMU / 12700f);
                                img.setHeight(heightEMU / 12700f);
                                if (mode == RenderMode.PRE_PRINTED) img.setOpacity(0f);
                                cellP.add(img);
                                hasText = true;
                            } catch (Exception ignored) {
                            }
                        }

                        for (RunPiece piece : extractRunPieces(run)) {
                            if (piece.type == PieceType.LINE_BREAK) {
                                cellP.add(new Text("\n"));
                                hasText = true;
                            } else if (piece.type == PieceType.TAB) {
                                cellP.add(new Text("    "));
                                hasText = true;
                            } else if (piece.type == PieceType.TEXT && piece.text != null && !piece.text.isEmpty()) {
                                List<TextSegment> segments = splitAndReplace(piece.text, sortedPlaceholders);
                                for (TextSegment seg : segments) {
                                    cellP.add(buildPdfText(seg.text, seg.isPlaceholder, run, mode, baseFontSize, true));
                                    hasText = true;
                                }
                            }
                        }
                    }

                    if (!hasText && cellParagraphs.size() > 1) {
                        cellP.add(new Text("\u00A0").setFontSize((float) baseFontSize));
                    }
                    pdfCell.add(cellP);
                }

                if (rowHeightPoints > 0) {
                    pdfCell.setMinHeight(rowHeightPoints);
                }

                // Vertical alignment
                try {
                    XWPFTableCell.XWPFVertAlign vert = cell.getVerticalAlignment();
                    if (vert != null) {
                        switch (vert) {
                            case CENTER -> pdfCell.setVerticalAlignment(VerticalAlignment.MIDDLE);
                            case TOP -> pdfCell.setVerticalAlignment(VerticalAlignment.TOP);
                            case BOTTOM -> pdfCell.setVerticalAlignment(VerticalAlignment.BOTTOM);
                        }
                    }
                } catch (Exception ignored) {
                }

                // Exact per-edge borders (honoring none/nil + PRE_PRINTED mode)
                if (mode == RenderMode.PRE_PRINTED) {
                    pdfCell.setBorder(Border.NO_BORDER);
                } else {
                    applyCellBorders(pdfCell, cell, tblBorders, rIdx == 0, rIdx + rowSpan >= numRows, cIdx == 0, cIdx == cells.size() - 1);
                    applyCellShading(pdfCell, cell);
                }

                pdfTable.addCell(pdfCell);
                colCursor += colSpan;
            }
        }

        pdfDoc.add(pdfTable);
    }

    private Paragraph createStyledParagraph(XWPFParagraph paragraph, int baseFontSize, boolean inTable) {
        Paragraph p = new Paragraph();
        // Word default alignment is LEFT (not JUSTIFIED!)
        p.setTextAlignment(mapAlignment(paragraph.getAlignment(), TextAlignment.LEFT));

        // Spacing before/after in twips (1pt = 20 twips)
        float spaceBefore = 0f;
        float spaceAfter = 0f;
        if (paragraph.getSpacingBefore() >= 0) {
            spaceBefore = paragraph.getSpacingBefore() / TWIPS_PER_PT;
        }
        if (paragraph.getSpacingAfter() >= 0) {
            spaceAfter = paragraph.getSpacingAfter() / TWIPS_PER_PT;
        }
        p.setMarginTop(spaceBefore);
        p.setMarginBottom(spaceAfter);

        // Line spacing
        try {
            if (paragraph.getCTP() != null && paragraph.getCTP().getPPr() != null
                    && paragraph.getCTP().getPPr().getSpacing() != null) {
                CTSpacing sp = paragraph.getCTP().getPPr().getSpacing();
                if (sp.getLine() != null) {
                    float lineVal = Float.parseFloat(sp.getLine().toString());
                    STLineSpacingRule.Enum rule = sp.getLineRule();
                    if (rule == STLineSpacingRule.EXACT || rule == STLineSpacingRule.AT_LEAST) {
                        p.setFixedLeading(lineVal / TWIPS_PER_PT);
                    } else {
                        // Auto rule: 240 = single spacing (1.0), 276 = 1.15, 360 = 1.5
                        float mult = Math.max(0.9f, lineVal / 240f);
                        p.setMultipliedLeading(mult);
                    }
                } else {
                    p.setMultipliedLeading(inTable ? 1.05f : 1.08f);
                }
            } else {
                p.setMultipliedLeading(inTable ? 1.05f : 1.08f);
            }
        } catch (Exception e) {
            p.setMultipliedLeading(inTable ? 1.05f : 1.08f);
        }

        // Paragraph indentation (left, right, firstLine, hanging)
        try {
            int indLeft = paragraph.getIndentationLeft();
            if (indLeft > 0) p.setMarginLeft(indLeft / TWIPS_PER_PT);

            if (!inTable) {
                int indRight = paragraph.getIndentationRight();
                if (indRight > 0) p.setMarginRight(indRight / TWIPS_PER_PT);
            }

            int firstLine = paragraph.getIndentationFirstLine();
            if (firstLine > 0) {
                p.setFirstLineIndent(firstLine / TWIPS_PER_PT);
            } else {
                int hanging = paragraph.getIndentationHanging();
                if (hanging > 0) {
                    p.setFirstLineIndent(-(hanging / TWIPS_PER_PT));
                }
            }
        } catch (Exception ignored) {
        }

        return p;
    }

    private void applyTabStops(Paragraph pdfParagraph, XWPFParagraph paragraph, float printableWidth) {
        List<TabStop> stops = new ArrayList<>();
        try {
            if (paragraph.getCTP() != null && paragraph.getCTP().getPPr() != null
                    && paragraph.getCTP().getPPr().getTabs() != null) {
                for (CTTabStop ts : paragraph.getCTP().getPPr().getTabs().getTabList()) {
                    if (ts.getVal() == STTabJc.CLEAR) continue;
                    float posPt = Float.parseFloat(ts.getPos().toString()) / TWIPS_PER_PT;
                    TabAlignment align = TabAlignment.LEFT;
                    if (ts.getVal() == STTabJc.CENTER) align = TabAlignment.CENTER;
                    else if (ts.getVal() == STTabJc.RIGHT) align = TabAlignment.RIGHT;
                    stops.add(new TabStop(posPt, align));
                }
            }
        } catch (Exception ignored) {
        }
        // Add Word default 0.5 inch (36pt) tab stops across remaining width
        float lastPos = stops.isEmpty() ? 0f : stops.get(stops.size() - 1).getTabPosition();
        for (float pos = ((int) (lastPos / 36f) + 1) * 36f; pos <= printableWidth; pos += 36f) {
            stops.add(new TabStop(pos, TabAlignment.LEFT));
        }
        pdfParagraph.addTabStops(stops);
    }

    private enum PieceType { TEXT, TAB, LINE_BREAK, PAGE_BREAK }
    private record RunPiece(PieceType type, String text) {}

    private List<RunPiece> extractRunPieces(XWPFRun run) {
        List<RunPiece> pieces = new ArrayList<>();
        CTR ctr = run.getCTR();
        if (ctr == null) {
            String t = run.getText(0);
            if (t != null && !t.isEmpty()) pieces.add(new RunPiece(PieceType.TEXT, t));
            return pieces;
        }
        try (XmlCursor cursor = ctr.newCursor()) {
            if (cursor.toFirstChild()) {
                do {
                    XmlObject obj = cursor.getObject();
                    String localName = cursor.getName() != null ? cursor.getName().getLocalPart() : "";
                    if ("t".equals(localName)) {
                        String val = cursor.getTextValue();
                        if (val != null && !val.isEmpty()) {
                            pieces.add(new RunPiece(PieceType.TEXT, val));
                        }
                    } else if ("tab".equals(localName)) {
                        pieces.add(new RunPiece(PieceType.TAB, "\t"));
                    } else if ("cr".equals(localName)) {
                        pieces.add(new RunPiece(PieceType.LINE_BREAK, "\n"));
                    } else if ("br".equals(localName)) {
                        if (obj instanceof CTBr br && br.getType() == STBrType.PAGE) {
                            pieces.add(new RunPiece(PieceType.PAGE_BREAK, ""));
                        } else {
                            pieces.add(new RunPiece(PieceType.LINE_BREAK, "\n"));
                        }
                    }
                } while (cursor.toNextSibling());
            }
        } catch (Exception e) {
            String t = run.getText(0);
            if (t != null && !t.isEmpty()) pieces.add(new RunPiece(PieceType.TEXT, t));
        }
        return pieces;
    }

    private Text buildPdfText(
            String text,
            boolean isPlaceholder,
            XWPFRun run,
            RenderMode mode,
            int baseFontSize,
            boolean inTable) {

        Text pdfText = new Text(text);

        if (mode == RenderMode.PRE_PRINTED) {
            pdfText.setFontColor(isPlaceholder ? ColorConstants.BLACK : ColorConstants.WHITE);
        } else if (mode == RenderMode.DOC_FORMAT) {
            if (isPlaceholder) {
                pdfText.setFontColor(ColorConstants.WHITE);
            } else {
                applyRunColor(pdfText, run);
            }
        } else {
            applyRunColor(pdfText, run);
        }

        // Use actual run font size from DOCX when present; fallback to baseFontSize
        float resolvedFontSize = (float) baseFontSize;
        Double runFontSize = run.getFontSizeAsDouble();
        if (runFontSize != null && runFontSize > 0) {
            resolvedFontSize = runFontSize.floatValue();
        }
        pdfText.setFontSize(resolvedFontSize);

        // Match serif vs sans-serif family from DOCX; scale Helvetica slightly (0.92) to match Word's narrower Calibri metrics
        try {
            String family = run.getFontFamily();
            if (family != null) {
                String fl = family.toLowerCase(Locale.ROOT);
                if (fl.contains("times") || fl.contains("georgia") || fl.contains("cambria") || fl.contains("serif")) {
                    pdfText.setFont(PdfFontFactory.createFont(StandardFonts.TIMES_ROMAN));
                } else if (fl.contains("courier") || fl.contains("consolas") || fl.contains("mono")) {
                    pdfText.setFont(PdfFontFactory.createFont(StandardFonts.COURIER));
                } else {
                    pdfText.setHorizontalScaling(0.86f);
                }
            } else {
                pdfText.setHorizontalScaling(0.86f);
            }
        } catch (Exception ignored) {
        }

        if (run.isBold()) {
            pdfText.setBold();
        }
        if (run.isItalic()) {
            pdfText.setItalic();
        }
        if (run.getUnderline() != UnderlinePatterns.NONE) {
            pdfText.setUnderline();
        }
        return pdfText;
    }

    private void applyRunColor(Text pdfText, XWPFRun run) {
        String hex = run.getColor();
        if (hex != null && hex.length() == 6 && !"auto".equalsIgnoreCase(hex)) {
            try {
                Color color = new DeviceRgb(
                        Integer.parseInt(hex.substring(0, 2), 16),
                        Integer.parseInt(hex.substring(2, 4), 16),
                        Integer.parseInt(hex.substring(4, 6), 16));
                pdfText.setFontColor(color);
            } catch (NumberFormatException ignored) {
            }
        }
    }

    private PageSize extractPageSize(XWPFDocument doc) {
        try {
            CTSectPr sectPr = doc.getDocument().getBody().getSectPr();
            if (sectPr != null && sectPr.getPgSz() != null) {
                CTPageSz sz = sectPr.getPgSz();
                if (sz.getW() != null && sz.getH() != null) {
                    float w = Float.parseFloat(sz.getW().toString()) / TWIPS_PER_PT;
                    float h = Float.parseFloat(sz.getH().toString()) / TWIPS_PER_PT;
                    if (w > 100 && h > 100) {
                        return new PageSize(w, h);
                    }
                }
            }
        } catch (Exception ignored) {
        }
        return PageSize.A4;
    }

    private float[] extractPageMargins(XWPFDocument doc) {
        float[] m = {72f, 72f, 72f, 72f}; // top, right, bottom, left
        try {
            CTSectPr sectPr = doc.getDocument().getBody().getSectPr();
            if (sectPr != null && sectPr.getPgMar() != null) {
                CTPageMar mar = sectPr.getPgMar();
                if (mar.getTop() != null) m[0] = Float.parseFloat(mar.getTop().toString()) / TWIPS_PER_PT;
                if (mar.getRight() != null) m[1] = Float.parseFloat(mar.getRight().toString()) / TWIPS_PER_PT;
                if (mar.getBottom() != null) m[2] = Float.parseFloat(mar.getBottom().toString()) / TWIPS_PER_PT;
                if (mar.getLeft() != null) m[3] = Float.parseFloat(mar.getLeft().toString()) / TWIPS_PER_PT;
            }
        } catch (Exception ignored) {
        }
        return m;
    }

    private float[] extractTableGridWidthsPt(XWPFTable table) {
        try {
            CTTblGrid grid = table.getCTTbl().getTblGrid();
            if (grid != null && grid.sizeOfGridColArray() > 0) {
                float[] widths = new float[grid.sizeOfGridColArray()];
                for (int i = 0; i < widths.length; i++) {
                    Object wObj = grid.getGridColArray(i).getW();
                    float w = wObj != null ? Float.parseFloat(wObj.toString()) / TWIPS_PER_PT : 50f;
                    widths[i] = Math.max(8f, w);
                }
                return widths;
            }
        } catch (Exception ignored) {
        }
        XWPFTableRow firstRow = table.getRow(0);
        if (firstRow == null) return new float[0];
        List<XWPFTableCell> cells = firstRow.getTableCells();
        float[] widths = new float[cells.size()];
        for (int i = 0; i < cells.size(); i++) {
            long dxa = extractCellWidthDxa(cells.get(i));
            widths[i] = dxa > 0 ? Math.max(8f, dxa / TWIPS_PER_PT) : 60f;
        }
        return widths;
    }

    private float[] extractTableCellMargins(XWPFTable table) {
        float[] m = {0.5f, 2.5f, 0.5f, 2.5f}; // top, right, bottom, left
        try {
            CTTblPr pr = table.getCTTbl().getTblPr();
            if (pr != null && pr.getTblCellMar() != null) {
                CTTblCellMar cm = pr.getTblCellMar();
                if (cm.getTop() != null && cm.getTop().getW() != null)
                    m[0] = Float.parseFloat(cm.getTop().getW().toString()) / TWIPS_PER_PT;
                if (cm.getRight() != null && cm.getRight().getW() != null)
                    m[1] = Float.parseFloat(cm.getRight().getW().toString()) / TWIPS_PER_PT;
                if (cm.getBottom() != null && cm.getBottom().getW() != null)
                    m[2] = Float.parseFloat(cm.getBottom().getW().toString()) / TWIPS_PER_PT;
                if (cm.getLeft() != null && cm.getLeft().getW() != null)
                    m[3] = Float.parseFloat(cm.getLeft().getW().toString()) / TWIPS_PER_PT;
            }
        } catch (Exception ignored) {
        }
        return m;
    }

    private Border[] extractTableDefaultBorders(XWPFTable table) {
        // [0]=top, [1]=right, [2]=bottom, [3]=left, [4]=insideH, [5]=insideV
        // Keep TableGrid layout tables borderless in PDF unless explicit <w:tblBorders> are set
        Border[] b = new Border[6];
        Arrays.fill(b, Border.NO_BORDER);
        try {
            CTTblPr pr = table.getCTTbl().getTblPr();
            if (pr != null && pr.getTblBorders() != null) {
                CTTblBorders tb = pr.getTblBorders();
                if (tb.isSetTop()) b[0] = toPdfBorder(tb.getTop());
                if (tb.isSetRight()) b[1] = toPdfBorder(tb.getRight());
                if (tb.isSetBottom()) b[2] = toPdfBorder(tb.getBottom());
                if (tb.isSetLeft()) b[3] = toPdfBorder(tb.getLeft());
                if (tb.isSetInsideH()) b[4] = toPdfBorder(tb.getInsideH());
                if (tb.isSetInsideV()) b[5] = toPdfBorder(tb.getInsideV());
            }
        } catch (Exception ignored) {
        }
        return b;
    }

    private void applyCellBorders(
            Cell pdfCell, XWPFTableCell cell, Border[] tblBorders,
            boolean isFirstRow, boolean isLastRow, boolean isFirstCol, boolean isLastCol) {

        Border top = isFirstRow ? tblBorders[0] : tblBorders[4];
        Border bottom = isLastRow ? tblBorders[2] : tblBorders[4];
        Border left = isFirstCol ? tblBorders[3] : tblBorders[5];
        Border right = isLastCol ? tblBorders[1] : tblBorders[5];

        try {
            CTTcPr tcPr = cell.getCTTc().getTcPr();
            if (tcPr != null && tcPr.getTcBorders() != null) {
                CTTcBorders cb = tcPr.getTcBorders();
                if (cb.isSetTop()) top = toPdfBorder(cb.getTop());
                if (cb.isSetRight()) right = toPdfBorder(cb.getRight());
                if (cb.isSetBottom()) bottom = toPdfBorder(cb.getBottom());
                if (cb.isSetLeft()) left = toPdfBorder(cb.getLeft());
            }
        } catch (Exception ignored) {
        }

        pdfCell.setBorderTop(top);
        pdfCell.setBorderRight(right);
        pdfCell.setBorderBottom(bottom);
        pdfCell.setBorderLeft(left);
    }

    private Border toPdfBorder(CTBorder ctBorder) {
        if (ctBorder == null || ctBorder.getVal() == null
                || ctBorder.getVal() == STBorder.NONE
                || ctBorder.getVal() == STBorder.NIL) {
            return Border.NO_BORDER;
        }
        float widthPt = 0.5f;
        try {
            if (ctBorder.getSz() != null) {
                widthPt = Math.max(0.4f, ctBorder.getSz().floatValue() / 8f);
            }
        } catch (Exception ignored) {
        }
        Color color = ColorConstants.BLACK;
        try {
            Object colObj = ctBorder.getColor();
            if (colObj != null) {
                String hex = colObj.toString();
                if (hex.length() == 6 && !"auto".equalsIgnoreCase(hex)) {
                    color = new DeviceRgb(
                            Integer.parseInt(hex.substring(0, 2), 16),
                            Integer.parseInt(hex.substring(2, 4), 16),
                            Integer.parseInt(hex.substring(4, 6), 16));
                }
            }
        } catch (Exception ignored) {
        }
        return new SolidBorder(color, widthPt);
    }

    private void applyCellShading(Cell pdfCell, XWPFTableCell cell) {
        try {
            CTTcPr tcPr = cell.getCTTc().getTcPr();
            if (tcPr != null && tcPr.getShd() != null && tcPr.getShd().getFill() != null) {
                String hex = tcPr.getShd().getFill().toString();
                if (hex.length() == 6 && !"auto".equalsIgnoreCase(hex) && !"FFFFFF".equalsIgnoreCase(hex)) {
                    pdfCell.setBackgroundColor(new DeviceRgb(
                            Integer.parseInt(hex.substring(0, 2), 16),
                            Integer.parseInt(hex.substring(2, 4), 16),
                            Integer.parseInt(hex.substring(4, 6), 16)));
                }
            }
        } catch (Exception ignored) {
        }
    }

    private int extractGridSpan(XWPFTableCell cell) {
        try {
            if (cell.getCTTc().getTcPr() != null && cell.getCTTc().getTcPr().getGridSpan() != null) {
                return cell.getCTTc().getTcPr().getGridSpan().getVal().intValue();
            }
        } catch (Exception ignored) {
        }
        return 1;
    }

    private boolean isVerticalMergeContinuation(XWPFTableCell cell) {
        try {
            if (cell.getCTTc().getTcPr() != null && cell.getCTTc().getTcPr().isSetVMerge()) {
                STMerge.Enum val = cell.getCTTc().getTcPr().getVMerge().getVal();
                return val == null || val == STMerge.CONTINUE;
            }
        } catch (Exception ignored) {
        }
        return false;
    }

    private int computeRowSpan(List<XWPFTableRow> rows, int startRow, int targetCol) {
        int span = 1;
        for (int r = startRow + 1; r < rows.size(); r++) {
            int col = 0;
            boolean foundCont = false;
            for (XWPFTableCell c : rows.get(r).getTableCells()) {
                int gs = extractGridSpan(c);
                if (col == targetCol) {
                    if (isVerticalMergeContinuation(c)) {
                        foundCont = true;
                    }
                    break;
                }
                col += gs;
            }
            if (foundCont) span++;
            else break;
        }
        return span;
    }

    private void consolidateSplitPlaceholderRuns(XWPFParagraph paragraph, List<Map.Entry<String, String>> sortedPlaceholders) {
        List<XWPFRun> runs = paragraph.getRuns();
        if (runs == null || runs.size() <= 1) {
            return;
        }
        String fullText = paragraph.getText();
        if (fullText == null || fullText.isEmpty()) {
            return;
        }

        boolean needsMerge = false;
        for (Map.Entry<String, String> entry : sortedPlaceholders) {
            String key = entry.getKey();
            if (fullText.contains(key)) {
                boolean foundInSingleRun = false;
                for (XWPFRun r : runs) {
                    String rt = r.getText(0);
                    if (rt != null && rt.contains(key)) {
                        foundInSingleRun = true;
                        break;
                    }
                }
                if (!foundInSingleRun) {
                    needsMerge = true;
                    break;
                }
            }
        }

        if (!needsMerge) {
            return;
        }

        // Do not flatten runs if there are embedded pictures or tabs/breaks that would lose formatting
        boolean hasSpecial = runs.stream().anyMatch(r ->
                !r.getEmbeddedPictures().isEmpty()
                || (r.getCTR() != null && (r.getCTR().sizeOfTabArray() > 0 || r.getCTR().sizeOfBrArray() > 0)));
        if (hasSpecial) {
            return;
        }

        XWPFRun first = runs.get(0);
        first.setText(fullText, 0);
        for (int i = runs.size() - 1; i >= 1; i--) {
            paragraph.removeRun(i);
        }
    }

    private void replacePlaceholdersInParagraphRuns(
            XWPFParagraph paragraph,
            List<Map.Entry<String, String>> sortedPlaceholders,
            RenderMode mode) {

        consolidateSplitPlaceholderRuns(paragraph, sortedPlaceholders);
        for (XWPFRun run : paragraph.getRuns()) {
            String text = run.getText(0);
            if (text == null || text.isEmpty()) continue;

            boolean replaced = false;
            String updated = text;
            for (Map.Entry<String, String> entry : sortedPlaceholders) {
                if (updated.contains(entry.getKey())) {
                    String replacement = (mode == RenderMode.DOC_FORMAT)
                            ? " ".repeat(Math.max(4, entry.getKey().length()))
                            : entry.getValue();
                    updated = updated.replace(entry.getKey(), replacement);
                    replaced = true;
                }
            }
            if (replaced) {
                run.setText(updated, 0);
            } else if (mode == RenderMode.PRE_PRINTED) {
                run.setColor("FFFFFF");
            }
        }
    }

    private record TextSegment(String text, boolean isPlaceholder) {}

    private List<TextSegment> splitAndReplace(String text, List<Map.Entry<String, String>> sortedPlaceholders) {
        List<TextSegment> current = new ArrayList<>();
        current.add(new TextSegment(text, false));

        for (Map.Entry<String, String> entry : sortedPlaceholders) {
            String key = entry.getKey();
            String val = entry.getValue() != null ? entry.getValue() : "";
            List<TextSegment> next = new ArrayList<>();
            for (TextSegment seg : current) {
                if (seg.isPlaceholder || !seg.text.contains(key)) {
                    next.add(seg);
                    continue;
                }
                String remaining = seg.text;
                int idx;
                while ((idx = remaining.indexOf(key)) >= 0) {
                    if (idx > 0) {
                        next.add(new TextSegment(remaining.substring(0, idx), false));
                    }
                    next.add(new TextSegment(val, true));
                    remaining = remaining.substring(idx + key.length());
                }
                if (!remaining.isEmpty()) {
                    next.add(new TextSegment(remaining, false));
                }
            }
            current = next;
        }
        return current;
    }

    private List<Map.Entry<String, String>> sortByKeyLengthDesc(Map<String, String> placeholders) {
        List<Map.Entry<String, String>> list = new ArrayList<>(placeholders.entrySet());
        list.sort((a, b) -> Integer.compare(b.getKey().length(), a.getKey().length()));
        return list;
    }

    private TextAlignment mapAlignment(ParagraphAlignment pa, TextAlignment fallback) {
        if (pa == null) return fallback;
        return switch (pa) {
            case LEFT -> TextAlignment.LEFT;
            case CENTER -> TextAlignment.CENTER;
            case RIGHT -> TextAlignment.RIGHT;
            case BOTH -> TextAlignment.JUSTIFIED;
            default -> fallback;
        };
    }

    private long extractCellWidthDxa(XWPFTableCell cell) {
        try {
            if (cell != null && cell.getCTTc() != null
                    && cell.getCTTc().getTcPr() != null
                    && cell.getCTTc().getTcPr().getTcW() != null) {
                return Long.parseLong(cell.getCTTc().getTcPr().getTcW().getW().toString());
            }
        } catch (Exception ignored) {
        }
        return 0L;
    }

    private float extractRowHeightPoints(XWPFTableRow row) {
        try {
            if (row.getCtRow() != null && row.getCtRow().getTrPr() != null
                    && row.getCtRow().getTrPr().sizeOfTrHeightArray() > 0) {
                BigInteger val = (BigInteger) row.getCtRow().getTrPr().getTrHeightArray(0).getVal();
                if (val != null) {
                    return val.floatValue() / TWIPS_PER_PT;
                }
            }
        } catch (Exception ignored) {
        }
        return -1f;
    }
}
