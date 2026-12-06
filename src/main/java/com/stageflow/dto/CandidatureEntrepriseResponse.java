package com.stageflow.dto;

import com.stageflow.entity.Candidature;
import com.stageflow.entity.StatutCandidature;
import java.time.LocalDateTime;

public record CandidatureEntrepriseResponse(Long id, LocalDateTime dateCandidature, StatutCandidature statut,
                                            String cvNomOriginal, boolean aCv, String diplome,
                                            Long offreId, String offreTitre,
                                            String etudiantNom, String etudiantPrenom, String etudiantFiliere,
                                            String etudiantEmail, String etudiantTelephone) {
    public static CandidatureEntrepriseResponse from(Candidature candidature) {
        return new CandidatureEntrepriseResponse(candidature.getId(), candidature.getDateCandidature(),
                candidature.getStatut(), candidature.getCvNomOriginal(),
                candidature.getCvFichier() != null && !candidature.getCvFichier().isBlank(), candidature.getDiplome(),
                candidature.getOffre().getId(), candidature.getOffre().getTitre(),
                candidature.getEtudiant().getNom(), candidature.getEtudiant().getPrenom(),
                candidature.getEtudiant().getFiliere(), candidature.getEtudiant().getEmail(),
                candidature.getEtudiant().getTelephone());
    }
}
