package com.stageflow.dto;

import com.stageflow.entity.Utilisateur;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RegisterEntrepriseRequest(
        @NotBlank @Email @Size(max = 255) String email,
        @NotBlank @Size(min = 8) String motDePasse,
        @NotBlank @Size(max = 255) String nomEntreprise,
        @Size(max = 255) String secteur,
        @Size(max = 255) String nomDirigeant,
        @Size(max = 255) String adresse,
        @Size(max = 255) String siteWeb
) {
    public RegisterEntrepriseRequest {
        email = Utilisateur.normaliserEmail(email);
    }

    @Override
    public String toString() {
        return "RegisterEntrepriseRequest[confidentiel]";
    }
}