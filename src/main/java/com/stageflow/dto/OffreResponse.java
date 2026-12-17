package com.stageflow.dto;

import com.stageflow.entity.Offre;
import com.stageflow.entity.StatutOffre;
import java.time.LocalDate;

public record OffreResponse(Long id, String titre, String description, int duree, String secteur,
                            LocalDate datePublication, LocalDate dateLimite, String nomEntreprise,
                            StatutOffre statut, boolean visible, int places, String lieu, String competences,
                            LocalDate dateDebut, LocalDate dateFin, long placesAttribuees, int placesRestantes) {
    public static OffreResponse from(Offre offre) {
        return from(offre, 0);
    }

    public static OffreResponse from(Offre offre, long placesAttribuees) {
        int places = offre.getPlacesEffectives();
        return new OffreResponse(offre.getId(), offre.getTitre(), offre.getDescription(), offre.getDuree(),
                offre.getSecteur(), offre.getDatePublication(), offre.getDateLimite(),
                offre.getEntreprise().getNomEntreprise(), offre.getStatutEffectif(),
                offre.isVisibleEffectivement(), places, offre.getLieu(), offre.getCompetences(),
                offre.getDateDebut(), offre.getDateFin(), placesAttribuees,
                (int) Math.max(0L, places - placesAttribuees));
    }
}
