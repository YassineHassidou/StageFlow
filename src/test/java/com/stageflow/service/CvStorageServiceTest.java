package com.stageflow.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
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

    @Test
    void removesAPartialNewFileWhenCopyFails() throws IOException {
        byte[] pdf = "%PDF-1.7\ncv".getBytes(StandardCharsets.UTF_8);
        StoredCv original = cvStorageService.store(new MockMultipartFile("cv", "original.pdf", "application/pdf", pdf));
        MockMultipartFile fichier = new MockMultipartFile("cv", "nouveau.pdf", "application/pdf", pdf) {
            private boolean inspection = true;

            @Override
            public InputStream getInputStream() {
                if (inspection) {
                    inspection = false;
                    return new ByteArrayInputStream(pdf);
                }
                return new InputStream() {
                    private boolean premierOctet = true;

                    @Override
                    public int read() throws IOException {
                        if (premierOctet) {
                            premierOctet = false;
                            return '%';
                        }
                        throw new IOException("Interruption simulée de la lecture");
                    }
                };
            }
        };
        var erreur = assertThrows(ResponseStatusException.class, () -> cvStorageService.store(fichier));

        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, erreur.getStatusCode());
        try (var fichiers = Files.list(tempDir.resolve("cv"))) {
            assertEquals(java.util.List.of(original.fileName()),
                    fichiers.map(path -> path.getFileName().toString()).toList());
        }
    }

    @Test
    void profileCleanupNeverDeletesAnIdenticalReferenceInTheApplicationDirectory() throws IOException {
        MockMultipartFile file = new MockMultipartFile("cv", "cv.pdf", "application/pdf",
                "%PDF-1.7\ncv".getBytes(StandardCharsets.UTF_8));
        StoredCv profil = cvStorageService.storeProfile(file);
        Path original = cvStorageService.findProfileFile(profil.fileName());
        Path dossierCandidature = Files.createDirectory(tempDir.resolve("cv"));
        Path candidature = Files.copy(original, dossierCandidature.resolve(profil.fileName()));

        cvStorageService.deleteProfileAfterCommit(profil.fileName());

        assertFalse(Files.exists(original));
        assertTrue(Files.isRegularFile(candidature));
        assertEquals(candidature, cvStorageService.findStoredFile(profil.fileName()));
    }

    @Test
    void failsCleanlyWhenTheProfileDirectoryIsUnavailable() throws IOException {
        Path obstacle = Files.writeString(tempDir.resolve("cv-profil"), "obstacle");
        MockMultipartFile file = new MockMultipartFile("cv", "cv.pdf", "application/pdf",
                "%PDF-1.7\ncv".getBytes(StandardCharsets.UTF_8));

        var erreur = assertThrows(ResponseStatusException.class, () -> cvStorageService.storeProfile(file));

        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, erreur.getStatusCode());
        assertEquals("Le fichier CV n’a pas pu être enregistré.", erreur.getReason());
        assertEquals("obstacle", Files.readString(obstacle));
    }
}
