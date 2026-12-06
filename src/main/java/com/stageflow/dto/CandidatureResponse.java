package com.stageflow.dto;

import com.stageflow.entity.Candidature;
import com.stageflow.entity.StatutCandidature;
import java.time.LocalDateTime;

public record CandidatureResponse(Long id, LocalDateTime dateCandidature, StatutCandidature statut,
                                  String cvNomOriginal, boolean aCv, String diplome, Long offreId, String offreTitre,
                                  String nomEntreprise, String etudiantNom, String etudiantPrenom,
                                  String etudiantFiliere, String etudiantEmail, String etudiantTelephone) {
    public static CandidatureResponse from(Candidature candidature) {
        return new CandidatureResponse(candidature.getId(), candidature.getDateCandidature(),
                candidature.getStatut(), candidature.getCvNomOriginal(),
                candidature.getCvFichier() != null && !candidature.getCvFichier().isBlank(), candidature.getDiplome(),
                candidature.getOffre().getId(), candidature.getOffre().getTitre(),
                candidature.getOffre().getEntreprise().getNomEntreprise(),
                candidature.getEtudiant().getNom(), candidature.getEtudiant().getPrenom(),
                candidature.getEtudiant().getFiliere(), candidature.getEtudiant().getEmail(),
                candidature.getEtudiant().getTelephone());
    }
}
