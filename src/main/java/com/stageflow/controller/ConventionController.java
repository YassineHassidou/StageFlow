package com.stageflow.controller;

import com.stageflow.dto.ConventionDocumentResponse;
import com.stageflow.security.UtilisateurDetails;
import com.stageflow.service.ConventionService;
import java.nio.charset.StandardCharsets;
import lombok.RequiredArgsConstructor;
import org.springframework.http.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class ConventionController {
    private final ConventionService conventions;

    @GetMapping("/admin/convention-document")
    public ConventionDocumentResponse etat() {
        return conventions.etat();
    }

    @PostMapping(value = "/admin/convention-document", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ConventionDocumentResponse deposer(@RequestPart(value = "fichier", required = false) MultipartFile fichier) {
        return conventions.deposer(fichier);
    }

    @GetMapping("/admin/convention-document/telecharger")
    public ResponseEntity<byte[]> officielle() {
        return reponse(conventions.officielle());
    }

    @GetMapping("/candidatures/{id}/convention")
    public ResponseEntity<byte[]> pourStage(@PathVariable Long id, @AuthenticationPrincipal UtilisateurDetails lecteur) {
        return reponse(conventions.pourStage(id, lecteur.getUtilisateur()));
    }

    private ResponseEntity<byte[]> reponse(ConventionService.Telechargement pdf) {
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_PDF)
                .contentLength(pdf.contenu().length)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename(pdf.nom(), StandardCharsets.UTF_8).build().toString())
                .cacheControl(CacheControl.noStore()).body(pdf.contenu());
    }
}
