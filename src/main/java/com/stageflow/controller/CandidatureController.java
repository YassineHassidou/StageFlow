package com.stageflow.controller;

import com.stageflow.dto.CandidatureEntrepriseResponse;
import com.stageflow.dto.CandidatureEtudiantResponse;
import com.stageflow.dto.CandidatureRequest;
import com.stageflow.dto.CandidatureResponse;
import com.stageflow.entity.StatutCandidature;
import com.stageflow.service.CandidatureService;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class CandidatureController {
    private final CandidatureService candidatureService;

    @PostMapping("/offres/{offreId}/candidatures")
    @ResponseStatus(HttpStatus.CREATED)
    public CandidatureResponse postuler(@PathVariable Long offreId,
                                        @RequestBody(required = false) CandidatureRequest request,
                                        Authentication authentication) {
        return candidatureService.postuler(offreId, authentication.getName(), request);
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
}
