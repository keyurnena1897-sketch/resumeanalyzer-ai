package com.prepline.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.prepline.model.entity.AppUser;
import com.prepline.model.entity.Resume;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.springframework.stereotype.Service;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Produces a polished, ATS-readable PDF rewrite while strictly forbidding invented candidate facts. */
@Service
public class ResumeUpgradeService {
    private static final PDFont REGULAR = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
    private static final PDFont BOLD = new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);
    private static final Color INK = new Color(25, 33, 64);
    private static final Color MUTED = new Color(80, 90, 115);
    private static final Color ACCENT = new Color(72, 61, 152);

    private final ResumeService resumeService;
    private final CohereClient cohereClient;

    public ResumeUpgradeService(ResumeService resumeService, CohereClient cohereClient) {
        this.resumeService = resumeService;
        this.cohereClient = cohereClient;
    }

    public UpgradedResumeFile generate(AppUser user, Long resumeId) {
        Resume resume = resumeService.findOwned(user, resumeId);
        ResumeDraft draft = cohereClient.generateJson(buildPrompt(resume.getRawText()))
                .map(this::parseDraft)
                .filter(ResumeDraft::isUseful)
                .orElseGet(() -> fallbackDraft(resume));
        try (PDDocument document = new PDDocument(); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            writeDocument(document, draft);
            document.save(output);
            return new UpgradedResumeFile(optimizedFilename(resume.getOriginalFilename()), output.toByteArray());
        } catch (IOException ex) {
            throw new IllegalStateException("The upgraded resume PDF could not be generated.");
        }
    }

    private ResumeDraft parseDraft(JsonNode node) {
        String name = clean(node.path("name").asText(""), 150);
        String contact = clean(node.path("contactLine").asText(""), 350);
        String headline = clean(node.path("headline").asText(""), 180);
        List<String> summary = strings(node.path("summary"), 4, 600);
        List<String> skills = strings(node.path("skills"), 30, 100);
        LinkedHashMap<String, List<String>> sections = new LinkedHashMap<>();
        addSection(sections, "Experience", strings(node.path("experience"), 18, 800));
        addSection(sections, "Projects", strings(node.path("projects"), 12, 800));
        addSection(sections, "Education", strings(node.path("education"), 8, 600));
        addSection(sections, "Certifications", strings(node.path("certifications"), 8, 400));
        return new ResumeDraft(name, contact, headline, summary, skills, sections);
    }

    private ResumeDraft fallbackDraft(Resume resume) {
        List<String> sourceLines = new ArrayList<>();
        for (String line : resume.getRawText().split("\\R")) {
            String clean = clean(line, 800);
            if (!clean.isBlank()) sourceLines.add(clean);
            if (sourceLines.size() == 70) break;
        }
        String name = sourceLines.isEmpty() ? "Candidate" : sourceLines.remove(0);
        LinkedHashMap<String, List<String>> sections = new LinkedHashMap<>();
        addSection(sections, "Resume Content", sourceLines);
        return new ResumeDraft(name, "", "ATS-friendly resume format", List.of(
                "This PDF preserves the information supplied in the original resume in a clean, single-column, ATS-readable layout."),
                List.of(), sections);
    }

    private void writeDocument(PDDocument document, ResumeDraft draft) throws IOException {
        try (PdfWriter writer = new PdfWriter(document)) {
            writer.writeCentered(nonBlank(draft.name(), "Candidate"), BOLD, 20, Color.WHITE, 10);
            if (!draft.contact().isBlank()) writer.writeCentered(draft.contact(), REGULAR, 9, new Color(223, 227, 255), 6);
            if (!draft.headline().isBlank()) writer.writeCentered(draft.headline(), REGULAR, 10, new Color(206, 199, 255), 8);
            writer.beginBody();
            if (!draft.summary().isEmpty()) writer.writeSection("Professional Summary", draft.summary());
            if (!draft.skills().isEmpty()) {
                writer.writeHeading("Core Skills");
                writer.writeWrapped(String.join("  |  ", draft.skills()), REGULAR, 10, INK, 0, 5);
            }
            for (Map.Entry<String, List<String>> section : draft.sections().entrySet()) {
                if (!section.getValue().isEmpty()) writer.writeSection(section.getKey(), section.getValue());
            }
            writer.writeSpace(6);
            writer.writeCentered("Prepared with PrepLine - review every detail for accuracy before applying.", REGULAR, 8, MUTED, 0);
        }
    }

    private String buildPrompt(String rawText) {
        String source = rawText.length() > 12000 ? rawText.substring(0, 12000) : rawText;
        return "You are an expert ATS resume editor. Rewrite ONLY information explicitly supported by the source resume below. "
                + "Never invent employers, dates, education, certifications, skills, metrics, seniority, or contact details. Improve clarity with strong action-led wording only where faithful to source. "
                + "Return ONLY valid JSON with exactly: name (string), contactLine (string), headline (string), summary (array max 3), skills (array max 30), experience (array), projects (array), education (array), certifications (array). "
                + "Each array entry must be concise plain text and ATS-safe; omit unsupported sections.\nSOURCE RESUME:\n" + source;
    }

    private void addSection(Map<String, List<String>> sections, String name, List<String> entries) { if (!entries.isEmpty()) sections.put(name, entries); }
    private List<String> strings(JsonNode node, int limit, int maxLength) {
        if (!node.isArray()) return List.of();
        List<String> result = new ArrayList<>();
        for (JsonNode item : node) {
            String value = clean(item.asText(""), maxLength);
            if (!value.isBlank() && !result.contains(value)) result.add(value);
            if (result.size() == limit) break;
        }
        return List.copyOf(result);
    }
    private String clean(String value, int max) { String text = value == null ? "" : value.replaceAll("\\s+", " ").trim(); return text.length() > max ? text.substring(0, max) : text; }
    private String nonBlank(String value, String fallback) { return value == null || value.isBlank() ? fallback : value; }
    private String optimizedFilename(String original) {
        String base = original == null ? "resume" : original.replaceAll("(?i)\\.(pdf|docx)$", "").replaceAll("[^A-Za-z0-9._ -]", "_");
        if (base.isBlank()) base = "resume";
        return (base.length() > 180 ? base.substring(0, 180) : base) + "_PrepLine_Optimized.pdf";
    }

    private static final class PdfWriter implements AutoCloseable {
        private static final float LEFT = 54;
        private static final float RIGHT = 54;
        private static final float TOP = 55;
        private static final float BOTTOM = 52;
        private final PDDocument document;
        private PDPageContentStream content;
        private float y;
        private boolean firstPage = true;

        private PdfWriter(PDDocument document) throws IOException { this.document = document; newPage(); }

        private void newPage() throws IOException {
            if (content != null) content.close();
            PDPage page = new PDPage(PDRectangle.A4);
            document.addPage(page);
            content = new PDPageContentStream(document, page);
            float width = page.getMediaBox().getWidth();
            float height = page.getMediaBox().getHeight();
            content.setStrokingColor(new Color(111, 101, 205));
            content.setLineWidth(1.15f);
            content.addRect(28, 28, width - 56, height - 56);
            content.stroke();
            if (firstPage) {
                content.setNonStrokingColor(new Color(25, 35, 84));
                content.addRect(29, height - 160, width - 58, 131);
                content.fill();
                content.setNonStrokingColor(new Color(133, 115, 246));
                content.addRect(29, height - 160, 7, 131);
                content.fill();
                firstPage = false;
            }
            y = height - TOP;
        }

        void beginBody() { y = PDRectangle.A4.getHeight() - 182; }

        void writeSection(String heading, List<String> entries) throws IOException {
            writeHeading(heading);
            for (String entry : entries) writeBullet(entry);
        }

        void writeHeading(String text) throws IOException {
            writeSpace(9);
            ensureSpace(23);
            content.setNonStrokingColor(new Color(235, 233, 255));
            content.addRect(LEFT, y - 14, PDRectangle.A4.getWidth() - LEFT - RIGHT, 20);
            content.fill();
            content.setNonStrokingColor(new Color(133, 115, 246));
            content.addRect(LEFT, y - 14, 5, 20);
            content.fill();
            writeRaw(text.toUpperCase(Locale.ROOT), BOLD, 10.5f, ACCENT, LEFT + 12, y - 1);
            y -= 24;
        }

        void writeBullet(String text) throws IOException { writeWrapped("- " + text, REGULAR, 10, INK, 8, 4); }

        void writeCentered(String text, PDFont font, float size, Color color, float after) throws IOException {
            String safe = pdfSafe(text);
            float width = font.getStringWidth(safe) / 1000 * size;
            ensureSpace(size + after + 4);
            writeRaw(safe, font, size, color, Math.max(LEFT, (PDRectangle.A4.getWidth() - width) / 2), y);
            y -= size + after;
        }

        void writeWrapped(String text, PDFont font, float size, Color color, float indent, float after) throws IOException {
            float available = PDRectangle.A4.getWidth() - LEFT - RIGHT - indent;
            for (String line : wrap(pdfSafe(text), font, size, available)) {
                ensureSpace(size + 4);
                writeRaw(line, font, size, color, LEFT + indent, y);
                y -= size + 4;
            }
            y -= after;
        }

        void writeSpace(float points) throws IOException { ensureSpace(points); y -= points; }
        private void ensureSpace(float points) throws IOException { if (y - points < BOTTOM) newPage(); }
        private void writeRaw(String text, PDFont font, float size, Color color, float x, float baseline) throws IOException {
            content.beginText(); content.setFont(font, size); content.setNonStrokingColor(color); content.newLineAtOffset(x, baseline); content.showText(text); content.endText();
        }
        private List<String> wrap(String text, PDFont font, float size, float width) throws IOException {
            List<String> lines = new ArrayList<>(); StringBuilder line = new StringBuilder();
            for (String word : text.split("\\s+")) {
                String candidate = line.isEmpty() ? word : line + " " + word;
                if (font.getStringWidth(candidate) / 1000 * size > width && !line.isEmpty()) { lines.add(line.toString()); line = new StringBuilder(word); }
                else line = new StringBuilder(candidate);
            }
            if (!line.isEmpty()) lines.add(line.toString());
            return lines.isEmpty() ? List.of("") : lines;
        }
        private String pdfSafe(String value) { return value.replace('•', '-').replace('–', '-').replace('—', '-').replace('’', '\'').replace('“', '"').replace('”', '"').replaceAll("[^\\x20-\\x7E]", "?"); }
        @Override public void close() throws IOException { if (content != null) content.close(); }
    }

    private record ResumeDraft(String name, String contact, String headline, List<String> summary, List<String> skills,
                               Map<String, List<String>> sections) {
        boolean isUseful() { return !name.isBlank() || !summary.isEmpty() || !sections.isEmpty(); }
    }
    public record UpgradedResumeFile(String filename, byte[] content) { }
}
