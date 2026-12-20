package com.hirecraft.service;

import com.fasterxml.jackson.databind.JsonNode;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.poi.xwpf.usermodel.ParagraphAlignment;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.poi.xwpf.usermodel.XWPFRun;
import org.springframework.stereotype.Service;

@Service
public class ResumeDocumentService {
    private static final float PAGE_MARGIN = 45f;
    private static final float TOP_Y = 747f;
    private static final float BOTTOM_Y = 50f;
    private static final float CONTENT_WIDTH = PDRectangle.LETTER.getWidth() - (PAGE_MARGIN * 2);
    private static final String MODERN_ACCENT_HEX = "4F46E5";
    private static final float[] MODERN_ACCENT_RGB = {0.31f, 0.27f, 0.90f};
    private static final float[] DARK_TEXT_RGB = {0.10f, 0.13f, 0.20f};
    private static final float[] MUTED_TEXT_RGB = {0.34f, 0.39f, 0.48f};

    private enum LineKind { TITLE, CONTACT, SUBTITLE, HEADING, ENTRY_HEAD, TEXT, BULLET }
    private record DocLine(LineKind kind, String text) {}

    public byte[] createPdf(JsonNode content) {
        return createPdf(content, "classic");
    }

    public byte[] createPdf(JsonNode content, String template) {
        boolean modern = "modern".equalsIgnoreCase(template);
        List<DocLine> lines = buildLines(content);
        try (PDDocument document = new PDDocument(); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            PDType1Font regular = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
            PDType1Font bold = new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);
            PDPage page = new PDPage(PDRectangle.LETTER);
            document.addPage(page);
            PDPageContentStream stream = new PDPageContentStream(document, page);
            float y = TOP_Y;
            try {
                for (DocLine item : lines) {
                    PDType1Font font = switch (item.kind()) {
                        case TITLE, HEADING, ENTRY_HEAD, SUBTITLE -> bold;
                        case CONTACT, TEXT, BULLET -> regular;
                    };
                    float fontSize = switch (item.kind()) {
                        case TITLE -> 18f;
                        case SUBTITLE -> 10.5f;
                        case HEADING -> 10.5f;
                        case ENTRY_HEAD -> 9.5f;
                        case CONTACT -> 8.5f;
                        case TEXT, BULLET -> 9.5f;
                    };
                    float lineHeight = switch (item.kind()) {
                        case TITLE -> 23f;
                        case HEADING -> 15f;
                        case SUBTITLE -> 16f;
                        case CONTACT -> 13f;
                        case ENTRY_HEAD -> 13.5f;
                        case TEXT, BULLET -> 13f;
                    };
                    float indent = item.kind() == LineKind.BULLET ? 12f : 0f;
                    float gapBefore = item.kind() == LineKind.HEADING ? 8f : 0f;
                    String prefix = item.kind() == LineKind.BULLET ? "- " : "";
                    String safeText = pdfSafe(font, item.text());
                    List<String> wrapped = wrapText(font, fontSize, prefix + safeText, CONTENT_WIDTH - indent);

                    if (y - gapBefore - lineHeight < BOTTOM_Y) {
                        stream.close();
                        page = new PDPage(PDRectangle.LETTER);
                        document.addPage(page);
                        stream = new PDPageContentStream(document, page);
                        y = TOP_Y;
                    } else {
                        y -= gapBefore;
                    }

                    for (String wrappedLine : wrapped) {
                        if (y < BOTTOM_Y) {
                            stream.close();
                            page = new PDPage(PDRectangle.LETTER);
                            document.addPage(page);
                            stream = new PDPageContentStream(document, page);
                            y = TOP_Y;
                        }
                        if (modern && (item.kind() == LineKind.TITLE || item.kind() == LineKind.HEADING)) {
                            stream.setNonStrokingColor(MODERN_ACCENT_RGB[0], MODERN_ACCENT_RGB[1], MODERN_ACCENT_RGB[2]);
                        } else if (item.kind() == LineKind.CONTACT) {
                            stream.setNonStrokingColor(MUTED_TEXT_RGB[0], MUTED_TEXT_RGB[1], MUTED_TEXT_RGB[2]);
                        } else {
                            stream.setNonStrokingColor(DARK_TEXT_RGB[0], DARK_TEXT_RGB[1], DARK_TEXT_RGB[2]);
                        }
                        float textX = PAGE_MARGIN + indent;
                        if (!modern && (item.kind() == LineKind.TITLE || item.kind() == LineKind.CONTACT || item.kind() == LineKind.SUBTITLE)) {
                            float width = font.getStringWidth(wrappedLine) / 1000f * fontSize;
                            textX = Math.max(PAGE_MARGIN, (PDRectangle.LETTER.getWidth() - width) / 2f);
                        }
                        stream.beginText();
                        stream.setFont(font, fontSize);
                        stream.newLineAtOffset(textX, y);
                        stream.showText(wrappedLine);
                        stream.endText();
                        y -= lineHeight;
                    }

                    if (item.kind() == LineKind.HEADING) {
                        float lineY = y + 9f;
                        if (modern) {
                            stream.setStrokingColor(MODERN_ACCENT_RGB[0], MODERN_ACCENT_RGB[1], MODERN_ACCENT_RGB[2]);
                        } else {
                            stream.setStrokingColor(0.75f, 0.78f, 0.84f);
                        }
                        stream.setLineWidth(0.6f);
                        stream.moveTo(PAGE_MARGIN, lineY);
                        stream.lineTo(PAGE_MARGIN + CONTENT_WIDTH, lineY);
                        stream.stroke();
                        y -= 3f;
                    }
                }
            } finally {
                stream.close();
            }
            document.save(output);
            return output.toByteArray();
        } catch (IOException exception) {
            throw new IllegalStateException("Could not generate the resume PDF.", exception);
        }
    }

    public byte[] createDocx(JsonNode content) {
        return createDocx(content, "classic");
    }

    public byte[] createDocx(JsonNode content, String template) {
        boolean modern = "modern".equalsIgnoreCase(template);
        try (XWPFDocument document = new XWPFDocument(); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            List<DocLine> lines = buildLines(content);
            for (DocLine item : lines) {
                XWPFParagraph paragraph = document.createParagraph();
                boolean centeredHeader = !modern
                        && (item.kind() == LineKind.TITLE || item.kind() == LineKind.CONTACT || item.kind() == LineKind.SUBTITLE);
                if (centeredHeader) {
                    paragraph.setAlignment(ParagraphAlignment.CENTER);
                }
                if (item.kind() == LineKind.HEADING) {
                    paragraph.setSpacingBefore(160);
                    paragraph.setSpacingAfter(60);
                } else if (item.kind() == LineKind.BULLET) {
                    paragraph.setIndentationLeft(280);
                    paragraph.setSpacingAfter(40);
                } else {
                    paragraph.setSpacingAfter(50);
                }
                XWPFRun run = paragraph.createRun();
                String text = item.kind() == LineKind.BULLET ? "\u2022 " + item.text() : item.text();
                run.setText(text);
                run.setBold(item.kind() == LineKind.TITLE || item.kind() == LineKind.HEADING
                        || item.kind() == LineKind.ENTRY_HEAD || item.kind() == LineKind.SUBTITLE);
                int size = switch (item.kind()) {
                    case TITLE -> 18;
                    case HEADING -> 11;
                    case SUBTITLE -> 10;
                    case CONTACT -> 9;
                    case ENTRY_HEAD, TEXT, BULLET -> 9;
                };
                run.setFontSize(size);
                run.setFontFamily(modern ? "Calibri" : "Arial");
                if (modern && (item.kind() == LineKind.TITLE || item.kind() == LineKind.HEADING)) {
                    run.setColor(MODERN_ACCENT_HEX);
                } else if (item.kind() == LineKind.CONTACT) {
                    run.setColor("57637A");
                }
            }
            document.write(output);
            return output.toByteArray();
        } catch (IOException exception) {
            throw new IllegalStateException("Could not generate the resume DOCX.", exception);
        }
    }

    private List<DocLine> buildLines(JsonNode content) {
        List<DocLine> lines = new ArrayList<>();
        JsonNode personal = content.path("personal");
        addIfPresent(lines, LineKind.TITLE, personal.path("name").asText(""));
        List<String> contact = new ArrayList<>();
        for (String field : List.of("email", "phone", "location", "linkedin", "website")) {
            String val = personal.path(field).asText("").trim();
            if (!val.isBlank()) contact.add(val);
        }
        if (!contact.isEmpty()) {
            lines.add(new DocLine(LineKind.CONTACT, String.join(" | ", contact)));
        }
        addIfPresent(lines, LineKind.SUBTITLE, personal.path("role").asText(""));
        addSection(lines, "Professional Summary", personal.path("summary").asText(""));
        addSection(lines, "Skills", content.path("skills").asText(""));
        addEntries(lines, "Experience", content.path("experience"), List.of("role", "company", "dates"), true);
        addEntries(lines, "Projects", content.path("projects"), List.of("name", "tech"), true);
        addEntries(lines, "Education", content.path("education"), List.of("degree", "school", "dates", "details"), false);
        addSection(lines, "Certifications", content.path("certifications").asText(""));
        addSection(lines, "Achievements", content.path("achievements").asText(""));
        return lines;
    }

    private void addEntries(List<DocLine> lines, String title, JsonNode entries, List<String> fields, boolean withBullets) {
        if (!entries.isArray() || entries.isEmpty()) return;
        lines.add(new DocLine(LineKind.HEADING, title.toUpperCase()));
        for (JsonNode entry : entries) {
            if (!entry.isObject()) continue;
            List<String> headerParts = new ArrayList<>();
            for (int i = 0; i < fields.size(); i++) {
                String value = entry.path(fields.get(i)).asText("").trim();
                if (value.isBlank()) continue;
                if (i == 0 || (fields.size() >= 2 && i == 1 && !fields.get(i).equals("details"))) {
                    headerParts.add(value);
                } else if (fields.get(i).equals("dates")) {
                    headerParts.add(value);
                } else {
                    if (!headerParts.isEmpty()) {
                        lines.add(new DocLine(LineKind.ENTRY_HEAD, String.join("  |  ", headerParts)));
                        headerParts.clear();
                    }
                    lines.add(new DocLine(LineKind.TEXT, value));
                }
            }
            if (!headerParts.isEmpty()) {
                lines.add(new DocLine(LineKind.ENTRY_HEAD, String.join("  |  ", headerParts)));
            }
            JsonNode bullets = entry.path("bullets");
            if (withBullets && bullets.isArray()) {
                for (JsonNode bullet : bullets) {
                    addIfPresent(lines, LineKind.BULLET, bullet.asText(""));
                }
            }
        }
    }

    private void addSection(List<DocLine> lines, String title, String value) {
        if (value == null || value.isBlank()) return;
        lines.add(new DocLine(LineKind.HEADING, title.toUpperCase()));
        for (String line : value.split("\\R")) {
            addIfPresent(lines, LineKind.TEXT, line);
        }
    }

    private void addIfPresent(List<DocLine> lines, LineKind kind, String value) {
        if (value != null && !value.isBlank()) {
            String singleLine = value.replaceAll("[\\r\\n]+", " ").trim();
            if (!singleLine.isEmpty()) {
                lines.add(new DocLine(kind, singleLine));
            }
        }
    }

    private List<String> wrapText(PDType1Font font, float fontSize, String text, float maxWidth) throws IOException {
        if (text == null || text.isEmpty()) return List.of("");
        List<String> result = new ArrayList<>();
        String[] words = text.split(" +");
        StringBuilder current = new StringBuilder();
        for (String word : words) {
            if (word.isEmpty()) continue;
            String candidate = current.isEmpty() ? word : current + " " + word;
            if (measureWidth(font, fontSize, candidate) <= maxWidth) {
                current = new StringBuilder(candidate);
            } else {
                if (!current.isEmpty()) {
                    result.add(current.toString());
                    current = new StringBuilder();
                }
                if (measureWidth(font, fontSize, word) <= maxWidth) {
                    current.append(word);
                } else {
                    StringBuilder chunk = new StringBuilder();
                    for (int i = 0; i < word.length(); i++) {
                        String next = chunk.toString() + word.charAt(i);
                        if (!chunk.isEmpty() && measureWidth(font, fontSize, next) > maxWidth) {
                            result.add(chunk.toString());
                            chunk = new StringBuilder().append(word.charAt(i));
                        } else {
                            chunk.append(word.charAt(i));
                        }
                    }
                    if (!chunk.isEmpty()) {
                        current = chunk;
                    }
                }
            }
        }
        if (!current.isEmpty()) {
            result.add(current.toString());
        }
        return result.isEmpty() ? List.of("") : result;
    }

    private float measureWidth(PDType1Font font, float fontSize, String text) throws IOException {
        return font.getStringWidth(text) / 1000f * fontSize;
    }

    private String pdfSafe(PDType1Font font, String text) {
        if (text == null || text.isEmpty()) return "";
        String normalized = Normalizer.normalize(text, Normalizer.Form.NFKD)
                .replaceAll("\\p{M}", "")
                .replace('\u2022', '-')
                .replace('\u2023', '-')
                .replace('\u25E6', '-')
                .replace('\u2018', '\'')
                .replace('\u2019', '\'')
                .replace('\u201C', '"')
                .replace('\u201D', '"')
                .replace('\u2013', '-')
                .replace('\u2014', '-')
                .replace("\u2026", "...")
                .replace('\u00A0', ' ');
        StringBuilder safe = new StringBuilder(normalized.length());
        for (int i = 0; i < normalized.length(); i++) {
            char ch = normalized.charAt(i);
            if (ch < 0x20 || (ch >= 0x7F && ch <= 0x9F)) {
                safe.append(' ');
                continue;
            }
            String s = String.valueOf(ch);
            try {
                font.encode(s);
                safe.append(ch);
            } catch (IllegalArgumentException | IOException ignored) {
                safe.append('?');
            }
        }
        return safe.toString().replaceAll(" +", " ").trim();
    }
}
