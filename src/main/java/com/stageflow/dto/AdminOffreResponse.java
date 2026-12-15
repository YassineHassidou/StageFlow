package com.stageflow.dto;

import com.stageflow.entity.Offre;
import com.stageflow.entity.StatutOffre;
import java.time.LocalDate;

public record AdminOffreResponse(Long id, String titre, String secteur, int duree, LocalDate dateLimite,
                                 StatutOffre statut, boolean visible, String nomEntreprise,
                                 long nombreCandidatures) {
    public static AdminOffreResponse from(Offre offre, long nombreCandidatures) {
        return new AdminOffreResponse(offre.getId(), offre.getTitre(), offre.getSecteur(), offre.getDuree(),
                offre.getDateLimite(), offre.getStatutEffectif(), offre.isVisibleEffectivement(),
                offre.getEntreprise().getNomEntreprise(), nombreCandidatures);
    }
}
