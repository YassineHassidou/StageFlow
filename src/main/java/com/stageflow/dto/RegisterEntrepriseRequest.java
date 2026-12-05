package com.stageflow.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RegisterEntrepriseRequest(
        @NotBlank @Email String email,
        @NotBlank @Size(min = 8) String motDePasse,
        @NotBlank String nomEntreprise,
        String secteur,
        String nomDirigeant,
        String adresse,
        String siteWeb
) { }