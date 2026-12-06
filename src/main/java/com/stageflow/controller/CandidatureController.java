package com.stageflow.controller;

import com.stageflow.dto.CandidatureEntrepriseResponse;
import com.stageflow.dto.CandidatureEtudiantResponse;
import com.stageflow.dto.CandidatureResponse;
import com.stageflow.service.CvDownload;
import com.stageflow.entity.StatutCandidature;
import com.stageflow.service.CandidatureService;
import java.nio.charset.StandardCharsets;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class CandidatureController {
    private final CandidatureService candidatureService;

    @PostMapping("/offres/{offreId}/candidatures")
    @ResponseStatus(HttpStatus.CREATED)
    public CandidatureResponse postuler(@PathVariable Long offreId,
                                        @RequestPart("cv") MultipartFile cv,
                                        @RequestParam(value = "diplome", required = false) String diplome,
                                        Authentication authentication) {
        return candidatureService.postuler(offreId, authentication.getName(), cv, diplome);
    }

    @GetMapping("/etudiant/candidatures")
    public List<CandidatureEtudiantResponse> candidaturesEtudiant(Authentication authentication) {
        return candidatureService.candidaturesEtudiant(authentication.getName());
    }

    @GetMapping("/entreprise/candidatures")
    public List<CandidatureEntrepriseResponse> candidaturesEntreprise(
            Authentication authentication, @RequestParam(required = false) Long offreId) {
        return candidatureService.candidaturesEntreprise(authentication.getName(), offreId);
    }

    @PutMapping("/candidatures/{id}/accepter")
    public CandidatureResponse accepter(@PathVariable Long id, Authentication authentication) {
        return candidatureService.changerStatut(id, authentication.getName(), StatutCandidature.ACCEPTEE);
    }

    @PutMapping("/candidatures/{id}/refuser")
    public CandidatureResponse refuser(@PathVariable Long id, Authentication authentication) {
        return candidatureService.changerStatut(id, authentication.getName(), StatutCandidature.REFUSEE);
    }

    @GetMapping("/candidatures/{id}/cv")
    public ResponseEntity<Resource> telechargerCv(@PathVariable Long id, Authentication authentication) {
        CvDownload cv = candidatureService.telechargerCv(id, authentication.getName());
        ContentDisposition disposition = ContentDisposition.attachment()
                .filename(cv.originalFileName(), StandardCharsets.UTF_8).build();
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(cv.contentType()))
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .body(new FileSystemResource(cv.path()));
    }
}
