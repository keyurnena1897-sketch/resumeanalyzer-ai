package com.prepline.service;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.poi.xwpf.extractor.XWPFWordExtractor;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Locale;

@Service
public class ResumeTextExtractor {
    private static final long MAX_BYTES = 10L * 1024 * 1024;

    public String extract(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("Choose a non-empty PDF or DOCX resume.");
        }
        if (file.getSize() > MAX_BYTES) {
            throw new IllegalArgumentException("The resume must be 10 MB or smaller.");
        }
        String filename = file.getOriginalFilename() == null ? "" : file.getOriginalFilename().toLowerCase(Locale.ROOT);
        try {
            String extracted;
            if (filename.endsWith(".pdf")) {
                extracted = extractPdf(file.getBytes());
            } else if (filename.endsWith(".docx")) {
                extracted = extractDocx(file.getBytes());
            } else {
                throw new IllegalArgumentException("Only .pdf and .docx resumes are supported.");
            }
            extracted = extracted == null ? "" : extracted.replace('\u0000', ' ').trim();
            if (extracted.length() < 30) {
                throw new IllegalArgumentException("We could not read enough text from this file. Please upload a text-based PDF or DOCX.");
            }
            return extracted;
        } catch (IOException ex) {
            throw new IllegalArgumentException("The uploaded resume could not be parsed. Verify that the file is a valid PDF or DOCX.");
        }
    }

    private String extractPdf(byte[] bytes) throws IOException {
        try (PDDocument document = Loader.loadPDF(bytes)) {
            return new PDFTextStripper().getText(document);
        }
    }

    private String extractDocx(byte[] bytes) throws IOException {
        try (XWPFDocument document = new XWPFDocument(new ByteArrayInputStream(bytes));
             XWPFWordExtractor extractor = new XWPFWordExtractor(document)) {
            return extractor.getText();
        }
    }
}
