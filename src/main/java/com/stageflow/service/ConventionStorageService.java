package com.stageflow.service;

import com.stageflow.entity.ConventionDocument;
import com.stageflow.exception.ApiFieldException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import lombok.extern.slf4j.Slf4j;
import org.apache.pdfbox.io.RandomAccessReadBuffer;
import org.apache.pdfbox.pdfparser.PDFParser;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@Service
@Slf4j
public class ConventionStorageService {
    public static final int MAX_PDF = 10 * 1024 * 1024;
    public static final String TROP_LOURD = "La convention ne doit pas dépasser 10 Mio.";
    private final Path dossier;

    public ConventionStorageService(@Value("${app.upload-dir:./uploads}") String racine) {
        dossier = Path.of(racine).toAbsolutePath().normalize().resolve("conventions");
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public ConventionDocument enregistrer(MultipartFile fichier) {
        if (fichier == null || fichier.isEmpty()) throw invalide("Le fichier PDF est obligatoire.");
        if (fichier.getSize() > MAX_PDF) throw invalide(TROP_LOURD);
        String nom = nomSecurise(fichier.getOriginalFilename());
        String type = fichier.getContentType();
        if (type != null && !type.equalsIgnoreCase("application/pdf")
                && !type.equalsIgnoreCase("application/octet-stream")) {
            throw invalide("Le fichier doit être un PDF.");
        }
        try (var flux = fichier.getInputStream()) {
            byte[] contenu = flux.readNBytes(MAX_PDF + 1);
            if (contenu.length > MAX_PDF) throw invalide(TROP_LOURD);
            verifierPdf(contenu);
            if (Files.isSymbolicLink(dossier.getParent())) throw new IOException();
            Files.createDirectories(dossier);
            verifierDossier();
            Path destination = dossier.resolve(UUID.randomUUID() + ".pdf");
            try (var sortie = Files.newOutputStream(destination, StandardOpenOption.CREATE_NEW)) {
                TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                    @Override
                    public void afterCompletion(int statut) {
                        if (statut == STATUS_ROLLED_BACK) {
                            try {
                                verifierDossier();
                                Files.deleteIfExists(destination);
                            } catch (IOException e) {
                                log.warn("Nettoyage du dépôt de convention annulé impossible.");
                            }
                        }
                    }
                });
                sortie.write(contenu);
            }
            return new ConventionDocument(nom, destination.getFileName().toString(),
                    empreinte(contenu), contenu.length);
        } catch (IOException e) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
                    "Impossible d’enregistrer la convention.");
        }
    }

    // L’empreinte garantit que les octets relus sont exactement ceux analysés au dépôt.
    public Optional<byte[]> lire(ConventionDocument pdf) {
        if (pdf == null || pdf.getTaille() <= 0 || pdf.getTaille() > MAX_PDF
                || !pdf.getReferenceStockage().matches("[a-f0-9-]{36}\\.pdf")) return Optional.empty();
        Path chemin = dossier.resolve(pdf.getReferenceStockage());
        try {
            verifierDossier();
            if (!Files.isRegularFile(chemin, LinkOption.NOFOLLOW_LINKS)) return Optional.empty();
            try (var flux = Files.newInputStream(chemin, LinkOption.NOFOLLOW_LINKS)) {
                byte[] contenu = flux.readNBytes((int) pdf.getTaille() + 1);
                if (contenu.length == pdf.getTaille() && empreinte(contenu).equals(pdf.getEmpreinte())) {
                    return Optional.of(contenu);
                }
            }
        } catch (IOException e) {
            return Optional.empty();
        }
        return Optional.empty();
    }

    private void verifierDossier() throws IOException {
        if (Files.isSymbolicLink(dossier.getParent()) || !Files.isDirectory(dossier, LinkOption.NOFOLLOW_LINKS)
                || !dossier.toRealPath().equals(dossier.getParent().toRealPath().resolve("conventions"))) {
            throw new IOException();
        }
    }

    private static String empreinte(byte[] contenu) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(contenu));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String nomSecurise(String nom) {
        String chemin = nom == null ? "" : nom.replace('\\', '/');
        String base = chemin.substring(chemin.lastIndexOf('/') + 1).strip()
                .replaceAll("[^\\p{L}\\p{M}\\p{N} ._()-]", "_");
        if (base.length() <= 4 || base.length() > 255 || !base.toLowerCase(Locale.ROOT).endsWith(".pdf")) {
            throw invalide("Le nom du fichier doit se terminer par .pdf et ne pas dépasser 255 caractères.");
        }
        return base;
    }

    private static void verifierPdf(byte[] contenu) {
        if (contenu.length < 8 || contenu[0] != '%' || contenu[1] != 'P' || contenu[2] != 'D'
                || contenu[3] != 'F' || contenu[4] != '-') {
            throw invalide("Le fichier doit être un PDF.");
        }
        try (var source = new RandomAccessReadBuffer(contenu);
             var document = new PDFParser(source).parse(false)) {
            if (document.isEncrypted() || document.getNumberOfPages() < 1) throw new IOException();
            int pages = 0;
            for (var page : document.getPages()) {
                page.getMediaBox();
                pages++;
            }
            if (pages != document.getNumberOfPages()) throw new IOException();
        } catch (IOException | RuntimeException e) {
            throw invalide("Le PDF est invalide, illisible ou chiffré.");
        }
    }

    private static ApiFieldException invalide(String message) {
        return new ApiFieldException(HttpStatus.BAD_REQUEST, message, Map.of("fichier", message));
    }
}
