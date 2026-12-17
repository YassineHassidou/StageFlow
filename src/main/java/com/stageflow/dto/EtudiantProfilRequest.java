package com.stageflow.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record EtudiantProfilRequest(
        @NotBlank String nom,
        @NotBlank String prenom,
        @Size(max = 255) String telephone,
        @Size(max = 255) String filiere,
        @Size(max = 255) String niveau,
        String cne,
        String cni,
        String diplomes,
        String province,
        String ville,
        String dateNaissance,
        String lieuNaissance
) {
    public IdentiteEtudiantRequest identite() {
        return new IdentiteEtudiantRequest(nom, prenom, cne, cni, diplomes, province, ville,
                dateNaissance, lieuNaissance);
    }
}
