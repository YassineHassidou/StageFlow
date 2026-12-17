package com.stageflow.dto;

import java.time.LocalDate;
import com.stageflow.entity.StatutOffre;

public record EntrepriseOffreResponse(Long id, String titre, String description, int duree, String secteur,
                                      LocalDate datePublication, LocalDate dateLimite,
                                      String nomEntreprise, long nombreCandidatures, StatutOffre statut,
                                      boolean visible, int places, String lieu, String competences,
                                      LocalDate dateDebut, LocalDate dateFin,
                                      long placesAttribuees, int placesRestantes) {
    public static EntrepriseOffreResponse from(OffreResponse offre, long nombreCandidatures) {
        return new EntrepriseOffreResponse(offre.id(), offre.titre(), offre.description(), offre.duree(),
                offre.secteur(), offre.datePublication(), offre.dateLimite(), offre.nomEntreprise(), nombreCandidatures,
                offre.statut(), offre.visible(), offre.places(), offre.lieu(), offre.competences(),
                offre.dateDebut(), offre.dateFin(), offre.placesAttribuees(), offre.placesRestantes());
    }
}
