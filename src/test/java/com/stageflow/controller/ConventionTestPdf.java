package com.stageflow.controller;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

final class ConventionTestPdf {
    static byte[] pdf(String titre) throws IOException {
        try (var doc = new PDDocument(); var sortie = new ByteArrayOutputStream()) {
            doc.addPage(new PDPage());
            doc.getDocumentInformation().setTitle(titre);
            doc.save(sortie);
            return sortie.toByteArray();
        }
    }

    static void deposer(MockMvc mvc, String jeton) throws Exception {
        mvc.perform(multipart("/api/admin/convention-document")
                .file(new MockMultipartFile("fichier", "stage.pdf", "application/pdf", pdf("Stage")))
                .header("Authorization", jeton)).andExpect(status().isOk());
    }
}
