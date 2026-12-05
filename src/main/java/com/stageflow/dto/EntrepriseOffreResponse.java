package com.stageflow.dto;

import java.time.LocalDate;

public record EntrepriseOffreResponse(Long id, String titre, String description, int duree, String secteur,
                                      LocalDate datePublication, LocalDate dateLimite,
                                      String nomEntreprise, long nombreCandidatures) {
    public static EntrepriseOffreResponse from(OffreResponse offre, long nombreCandidatures) {
        return new EntrepriseOffreResponse(offre.id(), offre.titre(), offre.description(), offre.duree(),
                offre.secteur(), offre.datePublication(), offre.dateLimite(), offre.nomEntreprise(), nombreCandidatures);
    }
}
