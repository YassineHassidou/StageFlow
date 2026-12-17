package com.stageflow.dto;

import com.stageflow.entity.Candidature;
import com.stageflow.entity.SourceCv;
import com.stageflow.entity.StatutCandidature;
import java.time.LocalDate;
import java.time.LocalDateTime;

public record CandidatureEtudiantResponse(Long id, LocalDateTime dateCandidature, StatutCandidature statut,
                                          Long offreId, String offreTitre, String nomEntreprise,
                                          String cvNomOriginal, boolean aCv, String motivation, SourceCv sourceCv,
                                          LocalDate dateDebut, LocalDate dateFin,
                                          LocalDateTime dateConfirmation, LocalDate dateFinReelle, boolean conventionAssociee,
                                          EvaluationResponse evaluation) {
    public static CandidatureEtudiantResponse from(Candidature candidature, String cvNomOriginal,
                                                    EvaluationResponse evaluation) {
        return new CandidatureEtudiantResponse(candidature.getId(), candidature.getDateCandidature(),
                candidature.getStatut(), candidature.getOffre().getId(), candidature.getOffre().getTitre(),
                candidature.getOffre().getEntreprise().getNomEntreprise(), cvNomOriginal, cvNomOriginal != null,
                candidature.getMotivation(), candidature.getSourceCvEffective(), candidature.getOffre().getDateDebut(),
                candidature.getOffre().getDateFin(), candidature.getDateConfirmation(),
                candidature.getDateFinReelle(),
                candidature.getConventionDocument() != null, evaluation);
    }
}
