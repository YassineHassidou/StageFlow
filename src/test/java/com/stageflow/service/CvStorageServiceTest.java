package com.stageflow.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.server.ResponseStatusException;
import java.nio.file.Path;
import java.util.UUID;

class CvStorageServiceTest {
    @TempDir
    Path tempDir;

    private CvStorageService cvStorageService;

    @BeforeEach
    void setUp() {
        cvStorageService = new CvStorageService(tempDir.toString());
    }

    @Test
    void rejectsInvalidFileType() {
        MockMultipartFile file = new MockMultipartFile("cv", "cv.txt", "text/plain", "cv".getBytes());

        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> cvStorageService.store(file));

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
        assertEquals("Format de CV invalide. Formats acceptés : PDF, DOC ou DOCX.", exception.getReason());
    }

    @Test
    void rejectsFilesLargerThanFiveMegabytes() {
        MockMultipartFile file = new MockMultipartFile("cv", "cv.pdf", "application/pdf",
                new byte[5 * 1024 * 1024 + 1]);

        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> cvStorageService.store(file));

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
        assertEquals("Le fichier CV ne doit pas dépasser 5 Mo.", exception.getReason());
    }

    @Test
    void storesWithRandomNameAndKeepsOnlySafeOriginalBasename() throws java.io.IOException {
        MockMultipartFile file = new MockMultipartFile("cv", "..\\..\\resume.PDF", "application/pdf",
                "%PDF-1.7\npdf".getBytes());

        StoredCv stored = cvStorageService.store(file);

        UUID.fromString(stored.fileName().substring(0, stored.fileName().lastIndexOf('.')));
        assertEquals(".pdf", stored.fileName().substring(stored.fileName().lastIndexOf('.')));
        assertEquals("resume.PDF", stored.originalFileName());
        assertEquals("%PDF-1.7\npdf", cvStorageService.findStoredFile(stored.fileName()).toFile().exists()
                ? java.nio.file.Files.readString(cvStorageService.findStoredFile(stored.fileName())) : "");
    }
}
