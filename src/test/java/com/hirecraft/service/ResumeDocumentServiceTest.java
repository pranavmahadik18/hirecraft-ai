package com.hirecraft.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.ByteArrayInputStream;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.junit.jupiter.api.Test;

class ResumeDocumentServiceTest {
    private final ObjectMapper mapper = new ObjectMapper();
    private final ResumeDocumentService service = new ResumeDocumentService();

    @Test
    void wrapsLongLinesAndSanitizesSpecialCharactersInPdf() throws Exception {
        String longBullet = "Designed and implemented a resilient multi-module Spring Boot REST service "
                + "with smart quotes \u201Creliable\u201D, em\u2014dash, bullet \u2022 marker, "
                + "control\u0080char\u009Fhere, and trailing emoji \uD83D\uDE80 for end-to-end verification.";
        JsonNode content = mapper.readTree("""
                {
                  "personal": {
                    "name": "Alex Developer",
                    "email": "alex@example.test",
                    "phone": "555-0199",
                    "location": "Pune, India",
                    "role": "Java Full Stack Developer",
                    "summary": "Building scalable backend services using Java 21, Spring Boot, JPA, and MySQL with clean REST APIs and thoughtful automated test suites across multiple modules."
                  },
                  "skills": "Java 21, Spring Boot, Spring Security, Hibernate, MySQL, React, Vite, Maven, REST APIs",
                  "experience": [
                    {
                      "role": "Software Engineer",
                      "company": "HireCraft Labs",
                      "dates": "2024\u2013Present",
                      "bullets": ["%s"]
                    }
                  ],
                  "projects": [],
                  "education": [
                    {
                      "degree": "B.E. Computer Engineering",
                      "school": "Example Institute",
                      "dates": "2021-2025",
                      "details": "Coursework in algorithms, databases, and distributed systems."
                    }
                  ],
                  "certifications": "",
                  "achievements": ""
                }
                """.formatted(longBullet));

        byte[] pdfBytes = service.createPdf(content, "modern");
        assertThat(pdfBytes).startsWith((byte) '%', (byte) 'P', (byte) 'D', (byte) 'F');

        try (PDDocument doc = Loader.loadPDF(pdfBytes)) {
            String text = new PDFTextStripper().getText(doc);
            assertThat(text).contains("Alex Developer");
            assertThat(text).contains("PROFESSIONAL SUMMARY");
            assertThat(text).contains("end-to-end verification.");
            assertThat(text).contains("HireCraft Labs");
            assertThat(text).doesNotContain("\u0080");
        }
    }

    @Test
    void generatesValidClassicAndModernDocxDocuments() throws Exception {
        JsonNode content = mapper.readTree("""
                {
                  "personal": {
                    "name": "Priya Nair",
                    "email": "priya@example.test",
                    "role": "Backend Engineer",
                    "summary": "Focused on Java microservices and relational database performance."
                  },
                  "skills": "Java, Spring Boot, MySQL",
                  "experience": [],
                  "projects": [
                    {
                      "name": "HireCraft API",
                      "tech": "Java, Spring Boot, MySQL",
                      "bullets": ["Built JWT authentication and PDF/DOCX resume export."]
                    }
                  ],
                  "education": [],
                  "certifications": "",
                  "achievements": ""
                }
                """);

        for (String template : new String[] {"classic", "modern"}) {
            byte[] docxBytes = service.createDocx(content, template);
            assertThat(docxBytes).startsWith((byte) 'P', (byte) 'K');
            try (XWPFDocument doc = new XWPFDocument(new ByteArrayInputStream(docxBytes))) {
                String combined = doc.getParagraphs().stream()
                        .map(XWPFParagraph::getText)
                        .reduce("", (a, b) -> a + "\n" + b);
                assertThat(combined).contains("Priya Nair", "HireCraft API", "JWT authentication");
            }
        }
    }
}
