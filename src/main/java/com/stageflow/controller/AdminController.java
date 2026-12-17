package com.stageflow.controller;

import com.stageflow.dto.AdminIdentifiantsRequest;
import com.stageflow.dto.AdminEntrepriseResponse;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import com.stageflow.dto.AdminEtudiantResponse;
import com.stageflow.dto.AdminUtilisateurResponse;
import com.stageflow.dto.AdminOffreResponse;
import com.stageflow.dto.AdminCandidatureResponse;
import com.stageflow.service.AdminService;
import com.stageflow.service.OffreService;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PatchMapping;

@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminController {
    private final AdminService adminService;
    private final OffreService offreService;

    @GetMapping("/offres")
    public List<AdminOffreResponse> offres(Authentication authentication) {
        return offreService.offresAdmin(authentication.getName());
    }

    @PatchMapping("/offres/{id}/visibilite")
    public AdminOffreResponse basculerVisibilite(@PathVariable Long id, Authentication authentication) {
        return offreService.basculerVisibilite(id, authentication.getName());
    }

    @GetMapping("/candidatures")
    public List<AdminCandidatureResponse> candidatures(Authentication authentication,
            @org.springframework.web.bind.annotation.RequestParam(required = false) String statut) {
        return adminService.listerCandidatures(authentication.getName(), statut);
    }

    @PutMapping("/candidatures/{id}/confirmer")
    public AdminCandidatureResponse confirmerStage(@PathVariable Long id, Authentication authentication) {
        return adminService.confirmerStage(id, authentication.getName());
    }

    @PostMapping("/conventions/{id}/relancer")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public AdminCandidatureResponse relancerConvention(@PathVariable Long id, Authentication authentication) {
        return adminService.relancerConvention(id, authentication.getName());
    }

    @GetMapping("/utilisateurs")
    public List<AdminUtilisateurResponse> utilisateurs(@RequestParam(required = false) String recherche) {
        return adminService.listerUtilisateurs(recherche);
    }

    @PutMapping("/utilisateurs/{id}")
    public AdminUtilisateurResponse modifier(@PathVariable Long id,
                                             @Valid @RequestBody AdminIdentifiantsRequest demande) {
        return adminService.modifierIdentifiants(id, demande);
    }

    @GetMapping("/etudiants")
    public List<AdminEtudiantResponse> etudiants() {
        return adminService.listerEtudiants();
    }

    @GetMapping("/entreprises")
    public List<AdminEntrepriseResponse> entreprises() {
        return adminService.listerEntreprises();
    }

    @PutMapping("/utilisateurs/{id}/bloquer")
    public AdminUtilisateurResponse bloquer(@PathVariable Long id) {
        return adminService.bloquer(id);
    }

    @PutMapping("/utilisateurs/{id}/debloquer")
    public AdminUtilisateurResponse debloquer(@PathVariable Long id) {
        return adminService.debloquer(id);
    }

    @DeleteMapping("/utilisateurs/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void supprimer(@PathVariable Long id) {
        adminService.supprimer(id);
    }
}
