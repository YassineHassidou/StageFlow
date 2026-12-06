package com.stageflow.controller;

import com.stageflow.dto.EtudiantProfilRequest;
import com.stageflow.dto.EtudiantProfilResponse;
import com.stageflow.service.EtudiantProfilService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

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
}
