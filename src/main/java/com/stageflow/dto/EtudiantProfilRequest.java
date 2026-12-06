package com.stageflow.dto;

import jakarta.validation.constraints.NotBlank;

public record EtudiantProfilRequest(
        @NotBlank String nom,
        @NotBlank String prenom,
        String telephone,
        String filiere,
        String niveau
) { }
