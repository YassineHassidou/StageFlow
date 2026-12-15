package com.stageflow.service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.io.InputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@Service
public class CvStorageService {
    private static final long MAX_CV_SIZE = 5L * 1024 * 1024;
    private static final Set<String> ALLOWED_EXTENSIONS = Set.of(".pdf", ".doc", ".docx");
    private final Path uploadDirectory;

    public CvStorageService(@Value("${app.upload-dir:./uploads}") String uploadDir) {
        this.uploadDirectory = Path.of(uploadDir).toAbsolutePath().normalize().resolve("cv").normalize();
    }

    public StoredCv store(MultipartFile file) {
        String originalName = validateAndGetOriginalName(file);
        String extension = originalName.substring(originalName.lastIndexOf('.')).toLowerCase(Locale.ROOT);
        validateContent(file, extension);
        String storedName = UUID.randomUUID() + extension;
        try {
            Files.createDirectories(uploadDirectory);
            try (var input = file.getInputStream()) {
                Files.copy(input, uploadDirectory.resolve(storedName));
            }
        } catch (IOException exception) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
                    "Le fichier CV n\u2019a pas pu \u00eatre enregistr\u00e9.", exception);
        }
        return new StoredCv(storedName, originalName);
    }

    public void validate(MultipartFile file) {
        validateAndGetOriginalName(file);
    }

    public void deleteAfterCommit(String storedName) {
        if (storedName == null || storedName.isBlank()) return;
        Runnable deletion = () -> {
            try {
                Files.deleteIfExists(findStoredFile(storedName));
            } catch (ResponseStatusException | IOException ignored) {
                // Missing files do not prevent database cleanup.
            }
        };
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() { deletion.run(); }
            });
        } else {
            deletion.run();
        }
    }

    public Path findStoredFile(String storedName) {
        if (storedName == null || storedName.isBlank()) {
            throw fichierIntrouvable();
        }
        int extensionIndex = storedName.lastIndexOf('.');
        if (extensionIndex < 0 || !ALLOWED_EXTENSIONS.contains(
                storedName.substring(extensionIndex).toLowerCase(Locale.ROOT))) {
            throw fichierIntrouvable();
        }
        try {
            UUID.fromString(storedName.substring(0, extensionIndex));
        } catch (IllegalArgumentException exception) {
            throw fichierIntrouvable();
        }
        Path path = uploadDirectory.resolve(storedName).normalize();
        if (!path.getParent().equals(uploadDirectory) || !Files.isRegularFile(path)) {
            throw fichierIntrouvable();
        }
        return path;
    }

    public String contentType(String storedName) {
        String extension = storedName.substring(storedName.lastIndexOf('.')).toLowerCase(Locale.ROOT);
        return switch (extension) {
            case ".pdf" -> "application/pdf";
            case ".doc" -> "application/msword";
            case ".docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document";
            default -> "application/octet-stream";
        };
    }

    private String validateAndGetOriginalName(MultipartFile file) {
        if (file == null || file.isEmpty() || file.getSize() == 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Le fichier CV ne doit pas \u00eatre vide.");
        }
        if (file.getSize() > MAX_CV_SIZE) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Le fichier CV ne doit pas d\u00e9passer 5 Mo.");
        }
        String suppliedName = file.getOriginalFilename();
        if (suppliedName == null || suppliedName.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Le nom du fichier CV est manquant.");
        }
        String normalizedName = suppliedName.replace('\\', '/');
        String originalName = normalizedName.substring(normalizedName.lastIndexOf('/') + 1);
        originalName = originalName.replaceAll("[\\p{Cntrl}]", "_");
        int extensionIndex = originalName.lastIndexOf('.');
        if (originalName.isBlank() || extensionIndex <= 0
                || !ALLOWED_EXTENSIONS.contains(originalName.substring(extensionIndex).toLowerCase(Locale.ROOT))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Format de CV invalide. Formats accept\u00e9s : PDF, DOC ou DOCX.");
        }
        return originalName;
    }

    private void validateContent(MultipartFile file, String extension) {
        try (InputStream input = file.getInputStream()) {
            byte[] header = input.readNBytes(8);
            boolean valid = switch (extension) {
                case ".pdf" -> header.length >= 5 && header[0] == '%' && header[1] == 'P'
                        && header[2] == 'D' && header[3] == 'F' && header[4] == '-';
                case ".doc" -> header.length >= 8 && (header[0] & 0xff) == 0xd0
                        && (header[1] & 0xff) == 0xcf && (header[2] & 0xff) == 0x11
                        && (header[3] & 0xff) == 0xe0 && (header[4] & 0xff) == 0xa1
                        && (header[5] & 0xff) == 0xb1 && (header[6] & 0xff) == 0x1a
                        && (header[7] & 0xff) == 0xe1;
                case ".docx" -> header.length >= 4 && header[0] == 'P' && header[1] == 'K'
                        && header[2] == 3 && header[3] == 4 && containsWordDocument(file);
                default -> false;
            };
            if (!valid) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Le contenu du fichier ne correspond pas à son extension.");
            }
        } catch (IOException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Le fichier CV est illisible.", exception);
        }
    }

    private boolean containsWordDocument(MultipartFile file) throws IOException {
        try (ZipInputStream zip = new ZipInputStream(file.getInputStream())) {
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                if ("word/document.xml".equals(entry.getName())) return true;
            }
            return false;
        }
    }

    private ResponseStatusException fichierIntrouvable() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Fichier CV introuvable.");
    }
}
