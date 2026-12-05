package com.stageflow.dto;

import com.stageflow.entity.Offre;
import java.time.LocalDate;

public record OffreResponse(Long id, String titre, String description, int duree, String secteur,
                            LocalDate datePublication, LocalDate dateLimite, String nomEntreprise) {
    public static OffreResponse from(Offre offre) {
        return new OffreResponse(offre.getId(), offre.getTitre(), offre.getDescription(), offre.getDuree(),
                offre.getSecteur(), offre.getDatePublication(), offre.getDateLimite(),
                offre.getEntreprise().getNomEntreprise());
    }
}
