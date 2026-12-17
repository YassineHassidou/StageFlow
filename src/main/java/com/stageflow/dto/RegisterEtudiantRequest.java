package com.stageflow.dto;

import com.stageflow.entity.Utilisateur;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RegisterEtudiantRequest(
        @NotBlank @Email @Size(max = 255) String email,
        @NotBlank @Size(min = 8) String motDePasse,
        @NotBlank @Size(max = 255) String nom,
        @NotBlank @Size(max = 255) String prenom,
        @Size(max = 255) String telephone,
        @Size(max = 255) String filiere,
        @Size(max = 255) String niveau
) {
    public RegisterEtudiantRequest {
        email = Utilisateur.normaliserEmail(email);
    }

    @Override
    public String toString() {
        return "RegisterEtudiantRequest[confidentiel]";
    }
}
