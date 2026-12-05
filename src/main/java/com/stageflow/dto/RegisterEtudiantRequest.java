package com.stageflow.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RegisterEtudiantRequest(
        @NotBlank @Email String email,
        @NotBlank @Size(min = 8) String motDePasse,
        @NotBlank String nom,
        @NotBlank String prenom,
        String telephone,
        String filiere,
        String cv,
        String niveau
) { }