package com.fintrex.deviceportal.service;

import com.itextpdf.io.font.constants.StandardFonts;
import com.itextpdf.kernel.colors.ColorConstants;
import com.itextpdf.kernel.font.PdfFont;
import com.itextpdf.kernel.font.PdfFontFactory;
import com.itextpdf.kernel.geom.PageSize;
import com.itextpdf.kernel.geom.Rectangle;
import com.itextpdf.kernel.pdf.*;
import com.itextpdf.kernel.pdf.annot.PdfAnnotation;
import com.itextpdf.kernel.pdf.canvas.PdfCanvas;
import com.itextpdf.kernel.pdf.canvas.parser.EventType;
import com.itextpdf.kernel.pdf.canvas.parser.PdfCanvasProcessor;
import com.itextpdf.kernel.pdf.canvas.parser.data.IEventData;
import com.itextpdf.kernel.pdf.canvas.parser.data.TextRenderInfo;
import com.itextpdf.kernel.pdf.canvas.parser.listener.IEventListener;
import com.itextpdf.layout.Canvas;
import com.itextpdf.layout.element.Paragraph;
import com.itextpdf.layout.properties.TextAlignment;
import com.itextpdf.layout.properties.VerticalAlignment;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Path;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Pixel-perfect PDF template renderer for CBS PDF templates that mark dynamic fields
 * using PDF FreeText annotations.
 *
 * - FULL_DOCUMENT: keeps original PDF content, strips red FreeText annotations,
 *   and stamps database values in crisp black text at each annotation's exact bounding box.
 * - DOC_FORMAT: strips red FreeText annotations and outputs the clean blank PDF template.
 * - PRE_PRINTED: creates blank pages matching the template dimensions and stamps ONLY
 *   the database values at each annotation's exact coordinates.
 */
@Component
public class PdfTemplateOverlayEngine {

    private static final Logger log = LoggerFactory.getLogger(PdfTemplateOverlayEngine.class);
    private static final Pattern DA_FONT_SIZE = Pattern.compile("(\\d+(?:\\.\\d+)?)\\s+Tf");

    /**
     * Normalized (lowercase, single-spaced) CBS PDF FreeText annotation label -> placeholder key.
     * Covers all 165 unique labels across the 354 CBS PDF templates.
     */
    private static final Map<String, String> LABEL_TO_KEY = buildLabelMap();

    private static Map<String, String> buildLabelMap() {
        Map<String, String> m = new HashMap<>();

        // Agreement / Facility Core
        putAll(m, "agreementNo",
                "agreement no", "agreement no.", "agreement number", "facility no",
                "new agreement no.", "new agreement number", "new facility agreement no",
                "new facility agreement number", "new facility number",
                "existing agreement no.", "existing agreement number", "old agreement no.");
        putAll(m, "facilityActivateDate",
                "activation date", "agreement date", "loan approved date", "facility approved date",
                "new agreement date", "new facility agreement date");
        putAll(m, "ignoreComment", "(activation date)");
        putAll(m, "actDayOrdinal", "date");
        putAll(m, "actMonthName", "month");
        putAll(m, "actYearShort", "year");
        putAll(m, "leaseAmount",
                "facility amount", "facility amount - numbering", "facility amount in numbers",
                "facility amount in numeric", "new facility amount");
        putAll(m, "amountInWord",
                "facility amount in words", "facility amount - in words", "facility amount - inwords");
        putAll(m, "lRate", "rate", "rate (numbering)", "interest rate", "facility rate");
        putAll(m, "ratePercent", "rate%", "rate %");
        putAll(m, "leaseRate",
                "rate in words", "rate (in words)", "interest rate in words", "facility rate in words");
        putAll(m, "tenorMonth", "tenor", "tenor in numbers", "lease period", "leas period", "loan tenor");
        putAll(m, "monthRange", "month range");
        putAll(m, "tenorFromTo", "tenor from - to", "tenor structure from to");
        putAll(m, "rentalStartDate", "1st installment date", "1st rental date", "start rental schedule date");
        putAll(m, "rentalEndDate", "last installment date", "last rental date", "last rental schedule date");
        putAll(m, "dueDate", "due date");
        putAll(m, "rentalAmount", "rental amount", "installement amount", "installment amount", "monthly installment");
        putAll(m, "cvgfh",
                "upfront total charges", "total of upfront chargers", "total of final chargers amount",
                "total amount of final chargers amount", "total of final amount in chargers breakdown");

        // Main Client / Corporate Client / Client 1
        putAll(m, "cFullName",
                "client's full name", "client full name", "client name in full", "client 1 full name",
                "main applicant full name", "main client full name",
                "corporate client full name", "corporate client name", "company name",
                "new facility client full name", "new facility client name");
        putAll(m, "cShortName",
                "client's initial name", "client's name",
                "client name", "client name with initials", "client name with intials",
                "client 1 name with initials", "client 1 name with intials",
                "main applicant name with initials", "main applicant name with intials",
                "main client name", "main client name in initials",
                "main client name with initials", "main client name with intials",
                "new facility client name with initials");
        putAll(m, "nicNo",
                "client's id", "client's id no", "client's id no.", "client id no.",
                "company id", "company id no.", "nic no.",
                "client nic", "client nic no", "client 1 nic", "client 1 nic no",
                "main applicant nic", "main client nic", "main client nic no",
                "nic no", "br no");
        putAll(m, "clientNameWithNic", "client name with nic");
        putAll(m, "cAddress",
                "client's address", "company address",
                "client address", "client 1 address", "main applicant address",
                "main client address", "corporate client address", "new facility client address");
        putAll(m, "clientFullNameAndAddress",
                "client's full name & address", "company name & company address");
        putAll(m, "clientAddressLines123", "client address as lines 1,2,3");
        putAll(m, "jansm", "client address line 1", "client 1 address line 1", "corporate client address line 1");
        putAll(m, "Dgadr2", "client address line 2", "client 1 address line 2", "corporate client address line 2");
        putAll(m, "Ghafg3", "client address line 3", "client 1 address line 3", "corporate client address line 3");

        // Co-Applicant / Joint Client / Client 2
        putAll(m, "JcNm", "joint client's full name", "co applicant full name", "client 2 full name");
        putAll(m, "ApNm",
                "joint client's initial name", "joint client's name",
                "co applicant name in initials", "co applicant name with initials",
                "co applicant name with intials", "joint client name with intials",
                "client 2 name with initials");
        putAll(m, "nnia",
                "joint client's id no", "joint client's id no.", "joint id no",
                "co applicant nic", "joint client nic no", "client 2 nic", "client 2 nic no");
        putAll(m, "colpadrs", "joint client's address", "co applicant address", "client 2 address");
        putAll(m, "coAdrs", "client 2 address line 1");
        putAll(m, "vbhyu", "client 2 address line 2");
        putAll(m, "tyhjk", "client 2 address line 3");

        // Combined Client 1 & Client 2
        putAll(m, "client1And2ShortNames", "client & joint client names with initials");
        putAll(m, "client1And2FullNames",
                "client 1 & client 2 full names", "client's full name & joint client's full name");
        putAll(m, "client1And2Nic",
                "client 1 & client 2 nic", "client's & joint client's id no.");
        putAll(m, "client1And2Addresses",
                "client 1 & client 2 addresses", "client's & joint client's address");
        putAll(m, "client1And2FullNameAndAddress",
                "client's & joint client full name & address");

        // Guarantors 1, 2, 3 (explicit + sequential occurrence-indexed generic labels)
        putAll(m, "guarantorNameSeq", "guarantor's full name");
        putAll(m, "guarantorNicSeq", "guarantor's id", "guarantor's id no", "guarantor's id no.");
        putAll(m, "guarantorAddrSeq", "guarantor's address");
        putAll(m, "ghname", "1st guarantor full name", "1st guarantor name in full", "guarantor 1 full name");
        putAll(m, "ghnic", "1st guarantor nic no", "guarantor 1 nic", "guarantor 1 nic no", "guarantor nic no");
        putAll(m, "adrsth", "1st guarantor address", "guarantor 1 address");
        putAll(m, "ghnames", "2nd guarantor full name", "2nd guarantor name in full", "guarantor 2 full name");
        putAll(m, "g2Nic", "2nd guarantor nic no", "guarantor 2 nic", "guarantor 2 nic no");
        putAll(m, "g2Address", "2nd guarantor address", "guarantor 2 address");
        putAll(m, "gcnm", "3rd guarantor full name", "guarantor 3 full name");
        putAll(m, "ganc", "3rd guarantor nic no", "guarantor 3 nic", "guarantor 3 nic no");
        putAll(m, "gdars", "3rd guarantor address", "guarantor 3 address");
        putAll(m, "guarantorsNumbered",
                "guarantors full names as 1, 2, ....",
                "guarantors full names as no. 1 , no. 2, etc....",
                "guarantors full names as numbered as 1, 2, etc...");

        // Vehicle / Asset
        putAll(m, "regNo",
                "vehicle no", "vehicle no.", "vehicle number",
                "registration no", "registration no.", "register no.",
                "vehicle no./ chassis no.", "vehicle no/ chassis no", "vehicle registration/ chassis no.");
        putAll(m, "chassisNo", "chassis no", "chassis no.", "chassis number", "vehicle chassis no");
        putAll(m, "engineNo", "engine no", "engine no.", "engine number", "vehicle engine no", "vehicle engine number");
        putAll(m, "astMake", "make", "vehicle make");
        putAll(m, "mdel", "model", "vehicle model");
        putAll(m, "makeModel",
                "make & model", "make & model of vehicle", "vehicle make & model",
                "vehicle make/model", "vehicle make & model/ equipment");
        putAll(m, "makeYear", "year of make", "vehicle year", "yom");

        // Vendor / Supplier
        putAll(m, "vendorName",
                "supplier's full name", "supplier's initial name", "supplier's name",
                "vendor full name", "vendor name with initials");
        putAll(m, "vendorNic", "supplier's id", "supplier's id no.", "vendor nic", "vendor nic no");
        putAll(m, "vendorAddress", "supplier's address", "vendor address");

        // Insurance
        putAll(m, "comn", "insurance company name");
        putAll(m, "polno", "policy no.", "insurance policy no", "insurance policy number");
        putAll(m, "insAddress", "insurance company address");

        // Static literal annotations present in CBS templates
        putAll(m, "literalColombo", "colombo");
        putAll(m, "literalPlc", "plc");

        return Collections.unmodifiableMap(m);
    }

    private static void putAll(Map<String, String> map, String key, String... labels) {
        for (String label : labels) {
            map.put(normalize(label), key);
        }
    }

    private record StampField(Rectangle rect, String value, float fontSize) {}

    private record TextToken(float xLeft, float xRight, float baselineY, float fontSize, String text) {
        boolean isUnderline() {
            String t = text.trim();
            if (t.isEmpty()) return false;
            boolean allRuleChars = t.chars().allMatch(c ->
                    c == '_' || c == '.' || c == '-' || c == ' '
                    || c == '\u2026' || c == '\u00B7' || c == '\u2022' || c == '\u2500');
            return allRuleChars && (t.length() >= 3 || t.indexOf('\u2026') >= 0);
        }
        boolean endsWithColon() {
            String t = text.trim();
            return t.endsWith(":");
        }
    }

    private List<TextToken> extractPageTextTokens(PdfPage page) {
        List<TextToken> raw = new ArrayList<>();
        try {
            PdfCanvasProcessor processor = new PdfCanvasProcessor(new IEventListener() {
                @Override
                public void eventOccurred(IEventData data, EventType type) {
                    if (type != EventType.RENDER_TEXT) return;
                    TextRenderInfo info = (TextRenderInfo) data;
                    String txt = info.getText();
                    if (txt == null || txt.isBlank()) return;
                    var bl = info.getBaseline();
                    float x1 = bl.getStartPoint().get(0);
                    float y = bl.getStartPoint().get(1);
                    float x2 = bl.getEndPoint().get(0);
                    if (x2 < x1) {
                        float tmp = x1; x1 = x2; x2 = tmp;
                    }
                    float fs = Math.abs(info.getAscentLine().getStartPoint().get(1) - y);
                    if (fs < 4f || fs > 24f) fs = 9.5f;
                    raw.add(new TextToken(x1, x2, y, fs, txt));
                }

                @Override
                public Set<EventType> getSupportedEvents() {
                    return Set.of(EventType.RENDER_TEXT);
                }
            });
            processor.processPageContent(page);
        } catch (Exception e) {
            log.debug("Text token extraction skipped on page: {}", e.getMessage());
            return List.of();
        }
        if (raw.isEmpty()) return List.of();

        // Merge adjacent glyphs on the same baseline into contiguous tokens (e.g. "CHASSIS NO", ":", "_______")
        raw.sort(Comparator.comparingDouble((TextToken t) -> -Math.round(t.baselineY * 2.0) / 2.0)
                .thenComparingDouble(TextToken::xLeft));
        List<TextToken> merged = new ArrayList<>();
        for (TextToken cur : raw) {
            if (!merged.isEmpty()) {
                TextToken prev = merged.get(merged.size() - 1);
                boolean sameLine = Math.abs(prev.baselineY - cur.baselineY) <= 1.5f;
                float gap = cur.xLeft - prev.xRight;
                // Keep colons and underscores separate from preceding text if there's a gap > 3pt
                boolean keepSeparate = (cur.text.trim().equals(":") && gap > 3f)
                        || (prev.endsWithColon() && !cur.text.trim().equals(":"))
                        || (prev.isUnderline() != cur.isUnderline() && gap > 1.5f);
                if (sameLine && !keepSeparate && gap >= -1.5f && gap <= 4.5f) {
                    merged.set(merged.size() - 1, new TextToken(
                            prev.xLeft,
                            Math.max(prev.xRight, cur.xRight),
                            prev.baselineY,
                            Math.max(prev.fontSize, cur.fontSize),
                            prev.text + cur.text));
                    continue;
                }
            }
            merged.add(cur);
        }
        return merged;
    }

    public byte[] generatePdf(
            Path pdfTemplatePath,
            Map<String, String> placeholders,
            LetterDocumentEngine.RenderMode mode) {

        if (mode == LetterDocumentEngine.RenderMode.PRE_PRINTED) {
            return generatePrePrintedPdf(pdfTemplatePath, placeholders);
        }

        try (ByteArrayOutputStream baos = new ByteArrayOutputStream();
             PdfReader reader = new PdfReader(pdfTemplatePath.toFile());
             PdfWriter writer = new PdfWriter(baos);
             PdfDocument pdfDoc = new PdfDocument(reader, writer)) {

            PdfFont font = PdfFontFactory.createFont(StandardFonts.HELVETICA);
            Map<String, Integer> seqCounters = new HashMap<>();

            int pageCount = pdfDoc.getNumberOfPages();
            for (int i = 1; i <= pageCount; i++) {
                PdfPage page = pdfDoc.getPage(i);
                List<PdfAnnotation> annotations = sortAnnotationsReadingOrder(new ArrayList<>(page.getAnnotations()));
                List<StampField> toStamp = new ArrayList<>();

                for (PdfAnnotation annot : annotations) {
                    if (!PdfName.FreeText.equals(annot.getSubtype())) {
                        continue;
                    }
                    String rawLabel = annot.getContents() != null ? annot.getContents().toUnicodeString() : "";
                    Rectangle rect = annot.getRectangle().toRectangle();
                    float fontSize = extractFontSize(annot, rect);

                    // Always remove the red placeholder FreeText annotation
                    page.removeAnnotation(annot);

                    if (mode == LetterDocumentEngine.RenderMode.FULL_DOCUMENT) {
                        String resolved = resolveValue(rawLabel, placeholders, seqCounters);
                        if (!resolved.isBlank()) {
                            toStamp.add(new StampField(rect, resolved, fontSize));
                        }
                    }
                }

                if (!toStamp.isEmpty()) {
                    List<TextToken> pageTokens = extractPageTextTokens(page);
                    PdfCanvas pdfCanvas = new PdfCanvas(page);
                    for (StampField field : toStamp) {
                        stampText(pdfCanvas, page, font, field, toStamp, pageTokens);
                    }
                }
            }

            pdfDoc.close();
            return baos.toByteArray();
        } catch (IOException e) {
            throw new RuntimeException("Failed to render PDF template " + pdfTemplatePath.getFileName() + ": " + e.getMessage(), e);
        }
    }

    private byte[] generatePrePrintedPdf(Path pdfTemplatePath, Map<String, String> placeholders) {
        try (ByteArrayOutputStream baos = new ByteArrayOutputStream();
             PdfReader reader = new PdfReader(pdfTemplatePath.toFile());
             PdfDocument srcDoc = new PdfDocument(reader);
             PdfWriter writer = new PdfWriter(baos);
             PdfDocument outDoc = new PdfDocument(writer)) {

            PdfFont font = PdfFontFactory.createFont(StandardFonts.HELVETICA);
            Map<String, Integer> seqCounters = new HashMap<>();

            int pageCount = srcDoc.getNumberOfPages();
            for (int i = 1; i <= pageCount; i++) {
                PdfPage srcPage = srcDoc.getPage(i);
                Rectangle pageBox = srcPage.getPageSize();
                PdfPage outPage = outDoc.addNewPage(new PageSize(pageBox));
                PdfCanvas pdfCanvas = new PdfCanvas(outPage);

                List<StampField> toStamp = new ArrayList<>();
                for (PdfAnnotation annot : sortAnnotationsReadingOrder(new ArrayList<>(srcPage.getAnnotations()))) {
                    if (!PdfName.FreeText.equals(annot.getSubtype())) {
                        continue;
                    }
                    String rawLabel = annot.getContents() != null ? annot.getContents().toUnicodeString() : "";
                    String resolved = resolveValue(rawLabel, placeholders, seqCounters);
                    if (!resolved.isBlank()) {
                        Rectangle rect = annot.getRectangle().toRectangle();
                        float fontSize = extractFontSize(annot, rect);
                        toStamp.add(new StampField(rect, resolved, fontSize));
                    }
                }
                if (!toStamp.isEmpty()) {
                    List<TextToken> pageTokens = extractPageTextTokens(srcPage);
                    for (StampField field : toStamp) {
                        stampText(pdfCanvas, outPage, font, field, toStamp, pageTokens);
                    }
                }
            }

            outDoc.close();
            return baos.toByteArray();
        } catch (IOException e) {
            throw new RuntimeException("Failed to render pre-printed PDF template " + pdfTemplatePath.getFileName() + ": " + e.getMessage(), e);
        }
    }

    private void stampText(
            PdfCanvas pdfCanvas,
            PdfPage page,
            PdfFont font,
            StampField field,
            List<StampField> pageFields,
            List<TextToken> pageTokens) {

        Rectangle rect = field.rect();
        float x = rect.getX();
        float y = rect.getY();
        float rectCenterY = rect.getBottom() + rect.getHeight() * 0.5f;
        float pageRightLimit = page.getPageSize().getWidth() - 36f;

        // Auto-align to connecting colon (:), underline (____), or inline paragraph text on the PDF page
        Float snappedBaselineY = null;
        if (pageTokens != null && !pageTokens.isEmpty()) {
            // 1. Check for a connecting colon (":") immediately to the left of the annotation box
            TextToken bestColon = null;
            float bestColonScore = Float.MAX_VALUE;
            for (TextToken tok : pageTokens) {
                if (!tok.endsWithColon()) continue;
                float dy = Math.abs((tok.baselineY + tok.fontSize * 0.35f) - rectCenterY);
                if (dy > 14f) continue;
                float dx = x - tok.xRight; // positive = box is right of colon; small negative = slightly overlapping colon
                if (dx >= -14f && dx <= 42f) {
                    float score = dy * 2.5f + Math.abs(dx);
                    if (score < bestColonScore) {
                        bestColonScore = score;
                        bestColon = tok;
                    }
                }
            }

            if (bestColon != null) {
                snappedBaselineY = bestColon.baselineY;
                // Check if there is a short prefix token (e.g. "Rs." or "LKR") between ':' and the annotation box
                TextToken betweenTok = null;
                for (TextToken tok : pageTokens) {
                    if (tok == bestColon || tok.isUnderline()) continue;
                    float tokWidth = tok.xRight - tok.xLeft;
                    if (tokWidth > 38f) continue;
                    if (Math.abs(tok.baselineY - bestColon.baselineY) <= 5f
                            && tok.xLeft >= bestColon.xRight - 2f
                            && tok.xRight <= rect.getX() + 12f) {
                        if (betweenTok == null || tok.xRight > betweenTok.xRight) {
                            betweenTok = tok;
                        }
                    }
                }
                x = (betweenTok != null ? betweenTok.xRight : bestColon.xRight) + 6f;
            } else {
                // 2. Check for an underline (____) directly beneath/behind the annotation box
                TextToken bestUnderline = null;
                float bestUlDist = Float.MAX_VALUE;
                for (TextToken tok : pageTokens) {
                    if (!tok.isUnderline()) continue;
                    boolean horizOverlap = tok.xRight > x - 8f && tok.xLeft < rect.getRight() + 8f;
                    if (!horizOverlap) continue;
                    float dy = Math.abs(tok.baselineY - rect.getBottom());
                    if (dy <= 10f && dy < bestUlDist) {
                        bestUlDist = dy;
                        bestUnderline = tok;
                    }
                }
                if (bestUnderline != null) {
                    snappedBaselineY = bestUnderline.baselineY + 2.2f;
                    if (x < bestUnderline.xLeft) {
                        x = bestUnderline.xLeft + 2f;
                    }
                } else {
                    // 3. Check for connecting paragraph text immediately to the left on the same horizontal band
                    TextToken bestLeft = null;
                    float bestLeftScore = Float.MAX_VALUE;
                    for (TextToken tok : pageTokens) {
                        if (tok.isUnderline()) continue;
                        float dy = Math.abs((tok.baselineY + tok.fontSize * 0.35f) - rectCenterY);
                        if (dy > 10f) continue;
                        float dx = x - tok.xRight;
                        if (dx >= -8f && dx <= 30f) {
                            float score = dy * 2.5f + Math.abs(dx);
                            if (score < bestLeftScore) {
                                bestLeftScore = score;
                                bestLeft = tok;
                            }
                        }
                    }
                    if (bestLeft != null) {
                        snappedBaselineY = bestLeft.baselineY;
                        if (x < bestLeft.xRight + 3.5f) {
                            x = bestLeft.xRight + 4f;
                        }
                    }
                }
            }
        }

        // Expand width rightwards up to the nearest sibling field on the same line (or page margin),
        // because CBS red annotation boxes are often sized only to the short label text.
        float maxRight = pageRightLimit;
        for (StampField other : pageFields) {
            if (other == field) continue;
            Rectangle o = other.rect();
            boolean sameBand = o.getBottom() < rect.getTop() + 4f && o.getTop() > rect.getBottom() - 4f;
            if (sameBand && o.getX() > x + 4f) {
                maxRight = Math.min(maxRight, o.getX() - 8f);
            }
        }
        // Also avoid colliding with non-underline static text tokens to the right on the same baseline
        if (snappedBaselineY != null && pageTokens != null) {
            for (TextToken tok : pageTokens) {
                if (tok.isUnderline()) continue;
                if (Math.abs(tok.baselineY - snappedBaselineY) <= 5f && tok.xLeft > x + 12f) {
                    maxRight = Math.min(maxRight, tok.xLeft - 5f);
                }
            }
        }

        float w = Math.max(rect.getWidth(), Math.min(maxRight - x, Math.max(rect.getWidth(), 180f)));
        float drawFontSize = field.fontSize();
        float textWidth = font.getWidth(field.value(), drawFontSize);
        if (textWidth > w && maxRight - x > w) {
            w = maxRight - x;
        }
        w = Math.max(36f, Math.min(w, pageRightLimit - x));

        boolean isMultiLine = field.value().contains("\n");
        if (!isMultiLine) {
            if (textWidth > w && textWidth <= w * 1.45f) {
                drawFontSize = Math.max(7.2f, drawFontSize * (w / textWidth) * 0.96f);
            } else if (textWidth > w * 1.45f) {
                isMultiLine = true;
                drawFontSize = Math.min(drawFontSize, 8.2f);
            }
        } else {
            drawFontSize = Math.min(drawFontSize, 8.5f);
        }

        // Exact baseline rendering for single-line snapped fields (0.0pt precision with ':' and paragraphs)
        if (!isMultiLine && snappedBaselineY != null) {
            pdfCanvas.saveState();
            pdfCanvas.beginText();
            pdfCanvas.setFontAndSize(font, drawFontSize);
            pdfCanvas.setFillColor(ColorConstants.BLACK);
            pdfCanvas.moveText(x, snappedBaselineY);
            pdfCanvas.showText(field.value());
            pdfCanvas.endText();
            pdfCanvas.restoreState();
            return;
        }

        float h = Math.max(rect.getHeight(), 14f);
        boolean isSingleLineBox = !isMultiLine && h <= 26f;

        if (isMultiLine) {
            int estLines = field.value().contains("\n")
                    ? field.value().split("\n").length
                    : Math.min(4, (int) Math.ceil(font.getWidth(field.value(), drawFontSize) / w));
            float neededH = estLines * (drawFontSize * 1.2f) + 4f;
            float topAnchor = snappedBaselineY != null ? (snappedBaselineY + drawFontSize * 0.95f) : rect.getTop();
            if (neededH > h || snappedBaselineY != null) {
                h = Math.max(h, neededH);
                y = Math.max(12f, topAnchor - h);
            }
        }

        Rectangle drawRect = new Rectangle(x, y, w, h);
        try (Canvas canvas = new Canvas(pdfCanvas, drawRect)) {
            Paragraph p = new Paragraph(field.value())
                    .setFont(font)
                    .setFontSize(drawFontSize)
                    .setFontColor(ColorConstants.BLACK)
                    .setMultipliedLeading(1.1f)
                    .setMargin(0)
                    .setPadding(0)
                    .setTextAlignment(TextAlignment.LEFT);
            if (isSingleLineBox) {
                p.setVerticalAlignment(VerticalAlignment.MIDDLE);
            }
            canvas.add(p);
        }
    }

    /**
     * Sorts annotations top-to-bottom (in 100pt row bands) then left-to-right so side-by-side
     * Guarantor 1 (left) and Guarantor 2 (right) followed by Guarantor 3 (below) resolve in exact order.
     */
    private List<PdfAnnotation> sortAnnotationsReadingOrder(List<PdfAnnotation> list) {
        list.sort(Comparator
                .comparingInt((PdfAnnotation a) -> {
                    Rectangle r = a.getRectangle() != null ? a.getRectangle().toRectangle() : new Rectangle(0, 0, 0, 0);
                    return -Math.round(r.getTop() / 100f);
                })
                .thenComparingDouble(a -> {
                    Rectangle r = a.getRectangle() != null ? a.getRectangle().toRectangle() : new Rectangle(0, 0, 0, 0);
                    return r.getX();
                }));
        return list;
    }

    private String resolveValue(String rawLabel, Map<String, String> placeholders, Map<String, Integer> seqCounters) {
        String norm = normalize(rawLabel);
        if (norm.isEmpty()) return "";

        String key = LABEL_TO_KEY.get(norm);
        if (key == null) {
            // Direct placeholder key match fallback
            if (placeholders.containsKey(rawLabel.trim())) {
                return safeTrim(placeholders.get(rawLabel.trim()));
            }
            log.debug("Unmapped CBS PDF FreeText label: '{}'", rawLabel);
            return "";
        }
        if ("ignoreComment".equals(key)) return "";
        if ("literalColombo".equals(key)) return "Colombo";
        if ("literalPlc".equals(key)) return "PLC";

        // Sequential occurrence-indexed guarantor slots (1st -> G1, 2nd -> G2, 3rd -> G3)
        if ("guarantorNameSeq".equals(key)) {
            int idx = seqCounters.merge("gName", 1, Integer::sum);
            return switch (idx) {
                case 1 -> safeTrim(placeholders.get("ghname"));
                case 2 -> safeTrim(placeholders.get("ghnames"));
                case 3 -> safeTrim(placeholders.get("gcnm"));
                default -> "";
            };
        }
        if ("guarantorNicSeq".equals(key)) {
            int idx = seqCounters.merge("gNic", 1, Integer::sum);
            return switch (idx) {
                case 1 -> safeTrim(placeholders.get("ghnic"));
                case 2 -> safeTrim(placeholders.get("g2Nic"));
                case 3 -> safeTrim(placeholders.get("ganc"));
                default -> "";
            };
        }
        if ("guarantorAddrSeq".equals(key)) {
            int idx = seqCounters.merge("gAddr", 1, Integer::sum);
            return switch (idx) {
                case 1 -> safeTrim(placeholders.get("adrsth"));
                case 2 -> safeTrim(placeholders.get("g2Address"));
                case 3 -> safeTrim(placeholders.get("gdars"));
                default -> "";
            };
        }

        return safeTrim(placeholders.get(key));
    }

    private float extractFontSize(PdfAnnotation annot, Rectangle rect) {
        try {
            PdfString da = annot.getPdfObject().getAsString(PdfName.DA);
            if (da != null) {
                Matcher matcher = DA_FONT_SIZE.matcher(da.toUnicodeString());
                if (matcher.find()) {
                    float sz = Float.parseFloat(matcher.group(1));
                    if (sz >= 6f && sz <= 14f) {
                        return Math.min(sz, 10.5f);
                    }
                }
            }
        } catch (Exception ignored) {
        }
        return rect.getHeight() < 15f ? 8.5f : 9.5f;
    }

    private static String normalize(String s) {
        if (s == null) return "";
        return s.replace("\r\n", " ")
                .replace("\n", " ")
                .replace("\r", " ")
                .replaceAll("\\s+", " ")
                .trim()
                .toLowerCase(Locale.ROOT);
    }

    private static String safeTrim(String s) {
        return s == null ? "" : s.trim();
    }
}
