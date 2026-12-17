package com.stageflow.dto;

import com.stageflow.entity.Offre;
import com.stageflow.entity.StatutOffre;
import java.time.LocalDate;

public record AdminOffreResponse(Long id, String titre, String secteur, int duree, LocalDate dateLimite,
                                 StatutOffre statut, boolean visible, String nomEntreprise,
                                 long nombreCandidatures, int places, String lieu, String competences,
                                 LocalDate dateDebut, LocalDate dateFin,
                                 long placesAttribuees, int placesRestantes) {
    public static AdminOffreResponse from(Offre offre, long nombreCandidatures) {
        return from(offre, nombreCandidatures, 0);
    }

    public static AdminOffreResponse from(Offre offre, long nombreCandidatures, long placesAttribuees) {
        int places = offre.getPlacesEffectives();
        return new AdminOffreResponse(offre.getId(), offre.getTitre(), offre.getSecteur(), offre.getDuree(),
                offre.getDateLimite(), offre.getStatutEffectif(), offre.isVisibleEffectivement(),
                offre.getEntreprise().getNomEntreprise(), nombreCandidatures, places,
                offre.getLieu(), offre.getCompetences(), offre.getDateDebut(), offre.getDateFin(),
                placesAttribuees, (int) Math.max(0L, places - placesAttribuees));
    }
}
