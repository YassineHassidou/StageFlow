package com.stageflow.dto;

import com.stageflow.entity.Entreprise;

public record AdminEntrepriseResponse(Long id, String nomEntreprise, String secteur,
                                      String email, String siteWeb, boolean actif) {
    public static AdminEntrepriseResponse from(Entreprise entreprise) {
        return new AdminEntrepriseResponse(entreprise.getId(), entreprise.getNomEntreprise(),
                entreprise.getSecteur(), entreprise.getEmail(), entreprise.getSiteWeb(), entreprise.isActif());
    }
}
