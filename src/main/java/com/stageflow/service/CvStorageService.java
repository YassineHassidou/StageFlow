package com.stageflow.service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.io.InputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@Service
@Slf4j
public class CvStorageService {
    private static final long MAX_CV_SIZE = 5L * 1024 * 1024;
    private static final Set<String> ALLOWED_EXTENSIONS = Set.of(".pdf", ".doc", ".docx");
    private final Path uploadDirectory;
    private final Path profileDirectory;

    public CvStorageService(@Value("${app.upload-dir:./uploads}") String uploadDir) {
        Path privateDirectory = Path.of(uploadDir).toAbsolutePath().normalize();
        this.uploadDirectory = privateDirectory.resolve("cv");
        this.profileDirectory = privateDirectory.resolve("cv-profil");
    }

    public StoredCv store(MultipartFile file) {
        return store(file, validateAndGetOriginalName(file), uploadDirectory);
    }

    public StoredCv storeProfile(MultipartFile file) {
        String originalName = validateAndGetOriginalName(file);
        return store(file, originalName, profileDirectory);
    }

    private StoredCv store(MultipartFile file, String originalName, Path directory) {
        String extension = originalName.substring(originalName.lastIndexOf('.')).toLowerCase(Locale.ROOT);
        validateContent(file, extension);
        String storedName = UUID.randomUUID() + extension;
        Path destination = directory.resolve(storedName);
        boolean cree = false;
        try {
            Files.createDirectories(directory);
            try (var input = file.getInputStream();
                 var output = Files.newOutputStream(destination, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE)) {
                cree = true;
                input.transferTo(output);
            }
        } catch (IOException exception) {
            if (cree) {
                nettoyerNouveauCv(destination);
            }
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
                    "Le fichier CV n\u2019a pas pu \u00eatre enregistr\u00e9.", exception);
        }
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCompletion(int status) {
                    if (status == STATUS_ROLLED_BACK) {
                        nettoyerNouveauCv(destination);
                    }
                }
            });
        }
        return new StoredCv(storedName, originalName);
    }

    private void nettoyerNouveauCv(Path destination) {
        try {
            Files.deleteIfExists(destination);
        } catch (IOException exception) {
            log.warn("Échec du nettoyage du CV temporaire {}", destination.getFileName(), exception);
        }
    }

    public void validate(MultipartFile file) {
        validateAndGetOriginalName(file);
    }

    public void deleteAfterCommit(String storedName) {
        deleteAfterCommit(storedName, uploadDirectory);
    }

    public void deleteProfileAfterCommit(String storedName) {
        deleteAfterCommit(storedName, profileDirectory);
    }

    private void deleteAfterCommit(String storedName, Path directory) {
        if (storedName == null || storedName.isBlank()) return;
        Runnable deletion = () -> {
            try {
                Files.deleteIfExists(findStoredFile(storedName, directory));
            } catch (ResponseStatusException ignored) {
                // Missing files do not prevent database cleanup.
            } catch (IOException exception) {
                log.warn("Échec du nettoyage d’un CV après validation de la transaction", exception);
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
        return findStoredFile(storedName, uploadDirectory);
    }

    public Path findProfileFile(String storedName) {
        return findStoredFile(storedName, profileDirectory);
    }

    public CvCandidatureBinaire lireCvCandidature(CvDownload cv) {
        try (InputStream input = Files.newInputStream(cv.path(), LinkOption.NOFOLLOW_LINKS)) {
            byte[] contenu = input.readNBytes((int) MAX_CV_SIZE + 1);
            if (contenu.length > MAX_CV_SIZE) {
                throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
                        "Le fichier CV enregistré dépasse la taille autorisée.");
            }
            return new CvCandidatureBinaire(contenu, cv.originalFileName(), cv.contentType());
        } catch (NoSuchFileException exception) {
            throw fichierIntrouvable();
        } catch (IOException exception) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Le fichier CV n'a pas pu être lu.",
                    exception);
        }
    }

    private Path findStoredFile(String storedName, Path directory) {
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
        Path path = directory.resolve(storedName).normalize();
        if (!path.getParent().equals(directory) || !Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)) {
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
        if (originalName.length() > 255) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Le nom du fichier CV ne doit pas dépasser 255 caractères.");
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
