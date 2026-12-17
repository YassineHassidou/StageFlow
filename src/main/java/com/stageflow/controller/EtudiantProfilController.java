package com.stageflow.controller;

import com.stageflow.dto.EtudiantProfilRequest;
import com.stageflow.dto.EtudiantProfilResponse;
import com.stageflow.service.CvDownload;
import com.stageflow.service.EtudiantProfilService;
import jakarta.validation.Valid;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.NoSuchFileException;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.InputStreamResource;
import org.springframework.dao.DataAccessException;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.TransactionException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/etudiant/profil")
@RequiredArgsConstructor
public class EtudiantProfilController {
    private final EtudiantProfilService etudiantProfilService;

    @GetMapping
    public EtudiantProfilResponse lire(Authentication authentication) {
        return etudiantProfilService.lire(authentication.getName());
    }

    @PutMapping
    public EtudiantProfilResponse modifier(@Valid @RequestBody EtudiantProfilRequest request,
                                           Authentication authentication) {
        return etudiantProfilService.modifier(authentication.getName(), request);
    }

    @PostMapping(value = "/cv", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public EtudiantProfilResponse deposerCv(@RequestPart("cv") MultipartFile fichier,
                                            Authentication authentication) {
        try {
            return etudiantProfilService.deposerCvProfil(authentication.getName(), fichier);
        } catch (DataAccessException | TransactionException exception) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
                    "Le CV du profil n'a pas pu être enregistré.", exception);
        }
    }

    @GetMapping("/cv")
    public ResponseEntity<InputStreamResource> telechargerCv(Authentication authentication) {
        CvDownload cv = etudiantProfilService.telechargerCvProfil(authentication.getName());
        ContentDisposition disposition = ContentDisposition.attachment()
                .filename(cv.originalFileName(), StandardCharsets.UTF_8).build();
        try {
            var fichier = new InputStreamResource(Files.newInputStream(cv.path(), LinkOption.NOFOLLOW_LINKS));
            return ResponseEntity.ok()
                    .contentType(MediaType.parseMediaType(cv.contentType()))
                    .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                    .cacheControl(CacheControl.noStore())
                    .body(fichier);
        } catch (NoSuchFileException exception) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Fichier CV introuvable.", exception);
        } catch (IOException exception) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
                    "Le fichier CV n'a pas pu être lu.", exception);
        }
    }
}
