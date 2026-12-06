package com.stageflow.dto;

import com.stageflow.entity.Candidature;
import com.stageflow.entity.StatutCandidature;
import java.time.LocalDateTime;

public record CandidatureEtudiantResponse(Long id, LocalDateTime dateCandidature, StatutCandidature statut,
                                          Long offreId, String offreTitre, String nomEntreprise,
                                          String cvNomOriginal, boolean aCv) {
    public static CandidatureEtudiantResponse from(Candidature candidature) {
        return new CandidatureEtudiantResponse(candidature.getId(), candidature.getDateCandidature(),
                candidature.getStatut(), candidature.getOffre().getId(), candidature.getOffre().getTitre(),
                candidature.getOffre().getEntreprise().getNomEntreprise(), candidature.getCvNomOriginal(),
                candidature.getCvFichier() != null && !candidature.getCvFichier().isBlank());
    }
}
