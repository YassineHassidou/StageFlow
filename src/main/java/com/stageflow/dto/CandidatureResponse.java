package com.stageflow.dto;

import com.stageflow.entity.Candidature;
import com.stageflow.entity.SourceCv;
import com.stageflow.entity.StatutCandidature;
import java.time.LocalDate;
import java.time.LocalDateTime;

public record CandidatureResponse(Long id, LocalDateTime dateCandidature, StatutCandidature statut,
                                  String cvNomOriginal, boolean aCv, String diplome, Long offreId, String offreTitre,
                                  String nomEntreprise, String etudiantNom, String etudiantPrenom,
                                  String etudiantFiliere, String etudiantEmail, String etudiantTelephone,
                                  String motivation, SourceCv sourceCv, LocalDate dateDebut, LocalDate dateFin,
                                  LocalDateTime dateConfirmation, LocalDate dateFinReelle, boolean conventionAssociee, int places,
                                  long placesAttribuees, int placesRestantes, EvaluationResponse evaluation) {
    public static CandidatureResponse from(Candidature candidature, String cvNomOriginal) {
        return from(candidature, cvNomOriginal, 0);
    }

    public static CandidatureResponse from(Candidature candidature, String cvNomOriginal,
                                          long placesAttribuees) {
        return from(candidature, cvNomOriginal, placesAttribuees, null);
    }

    public static CandidatureResponse from(Candidature candidature, String cvNomOriginal,
                                           long placesAttribuees, EvaluationResponse evaluation) {
        int places = candidature.getOffre().getPlacesEffectives();
        return new CandidatureResponse(candidature.getId(), candidature.getDateCandidature(),
                candidature.getStatut(), cvNomOriginal, cvNomOriginal != null, candidature.getDiplome(),
                candidature.getOffre().getId(), candidature.getOffre().getTitre(),
                candidature.getOffre().getEntreprise().getNomEntreprise(),
                candidature.getEtudiant().getNom(), candidature.getEtudiant().getPrenom(),
                candidature.getEtudiant().getFiliere(), candidature.getEtudiant().getEmail(),
                candidature.getEtudiant().getTelephone(), candidature.getMotivation(), candidature.getSourceCvEffective(),
                candidature.getOffre().getDateDebut(), candidature.getOffre().getDateFin(),
                candidature.getDateConfirmation(), candidature.getDateFinReelle(),
                candidature.getConventionDocument() != null, places, placesAttribuees,
                (int) Math.max(0L, places - placesAttribuees), evaluation);
    }
}
