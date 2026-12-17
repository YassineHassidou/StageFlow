package com.stageflow.controller;

import com.stageflow.dto.CandidatureEntrepriseResponse;
import com.stageflow.dto.CandidatureEtudiantResponse;
import com.stageflow.dto.CandidatureResponse;
import com.stageflow.dto.EvaluationRequest;
import com.stageflow.dto.IdentiteEtudiantRequest;
import com.stageflow.entity.StatutCandidature;
import com.stageflow.exception.ApiFieldException;
import com.stageflow.service.CandidatureService;
import com.stageflow.service.CvCandidatureBinaire;
import jakarta.persistence.LockTimeoutException;
import jakarta.persistence.PessimisticLockException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class CandidatureController {
    private final CandidatureService candidatureService;

    @PostMapping(value = "/offres/{offreId}/candidatures", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public CandidatureResponse postuler(@PathVariable Long offreId,
                                        @RequestPart(value = "cv", required = false) MultipartFile cv,
                                        @RequestParam(required = false) String diplome,
                                        @RequestParam(required = false) String motivation,
                                        @ModelAttribute IdentiteEtudiantRequest identite,
                                        Authentication authentication, HttpServletRequest request) {
        if (cv == null && request.getParameter("cv") != null) {
            throw new ApiFieldException(HttpStatus.BAD_REQUEST, "Les données sont invalides.",
                    Map.of("cv", "Le CV doit être transmis comme fichier."));
        }
        return candidatureService.postuler(offreId, authentication.getName(), cv, diplome, motivation, identite);
    }

    @GetMapping("/etudiant/candidatures")
    public List<CandidatureEtudiantResponse> candidaturesEtudiant(Authentication authentication,
            @RequestParam(required = false) String statut) {
        return candidatureService.candidaturesEtudiant(authentication.getName(), statut);
    }

    @GetMapping("/entreprise/candidatures")
    public List<CandidatureEntrepriseResponse> candidaturesEntreprise(
            Authentication authentication, @RequestParam(required = false) Long offreId,
            @RequestParam(required = false) String statut) {
        return candidatureService.candidaturesEntreprise(authentication.getName(), offreId, statut);
    }

    @PutMapping("/candidatures/{id}/accepter")
    public CandidatureResponse accepter(@PathVariable Long id, Authentication authentication) {
        return candidatureService.changerStatut(id, authentication.getName(), StatutCandidature.ACCEPTEE);
    }

    @PutMapping("/candidatures/{id}/refuser")
    public CandidatureResponse refuser(@PathVariable Long id, Authentication authentication) {
        return candidatureService.changerStatut(id, authentication.getName(), StatutCandidature.REFUSEE);
    }

    @PostMapping(value = "/entreprise/candidatures/{id}/terminer", consumes = MediaType.APPLICATION_JSON_VALUE)
    public CandidatureResponse terminerStage(@PathVariable Long id, @Valid @RequestBody EvaluationRequest evaluation,
                                             Authentication authentication) {
        try {
            return candidatureService.terminerStage(id, authentication.getName(), evaluation);
        } catch (PessimisticLockingFailureException | PessimisticLockException | LockTimeoutException exception) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Ce stage est en cours de modification. Actualisez le dossier avant de réessayer.", exception);
        }
    }

    @GetMapping("/candidatures/{id}/cv")
    public ResponseEntity<byte[]> telechargerCv(@PathVariable Long id, Authentication authentication) {
        CvCandidatureBinaire cv = candidatureService.telechargerCv(id, authentication.getName());
        ContentDisposition disposition = ContentDisposition.attachment()
                .filename(cv.originalFileName(), StandardCharsets.UTF_8).build();
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(cv.contentType()))
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .cacheControl(CacheControl.noStore())
                .body(cv.contenu());
    }
}
