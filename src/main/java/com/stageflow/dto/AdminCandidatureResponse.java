package com.stageflow.dto;

import com.stageflow.entity.Candidature;
import com.stageflow.entity.StatutEnvoiConvention;
import com.stageflow.entity.StatutCandidature;
import java.time.LocalDate;
import java.time.LocalDateTime;

public record AdminCandidatureResponse(
        Long id,
        LocalDateTime dateCandidature,
        StatutCandidature statut,
        Long offreId,
        String offreTitre,
        String nomEntreprise,
        Long etudiantId,
        String etudiantNom,
        String etudiantPrenom,
        String etudiantEmail,
        String etudiantFiliere,
        LocalDate dateDebut,
        LocalDate dateFin,
        LocalDateTime dateConfirmation,
        LocalDate dateFinReelle, boolean conventionAssociee,
        int places,
        long placesAttribuees,
        int placesRestantes,
        EvaluationResponse evaluation,
        StatutEnvoiConvention statutEnvoiConvention,
        LocalDateTime dateEnvoiConvention,
        LocalDateTime dateDerniereTentativeConvention,
        int nombreTentativesConvention,
        String erreurEnvoiConvention,
        boolean envoiSimule,
        boolean resultatIncertain) {

    public static AdminCandidatureResponse from(Candidature candidature, long placesAttribuees) {
        return from(candidature, placesAttribuees, null);
    }

    public static AdminCandidatureResponse from(Candidature candidature, long placesAttribuees,
                                                EvaluationResponse evaluation) {
        int places = candidature.getOffre().getPlacesEffectives();
        return new AdminCandidatureResponse(candidature.getId(), candidature.getDateCandidature(),
                candidature.getStatut(), candidature.getOffre().getId(), candidature.getOffre().getTitre(),
                candidature.getOffre().getEntreprise().getNomEntreprise(), candidature.getEtudiant().getId(),
                candidature.getEtudiant().getNom(), candidature.getEtudiant().getPrenom(),
                candidature.getEtudiant().getEmail(), candidature.getEtudiant().getFiliere(),
                candidature.getOffre().getDateDebut(), candidature.getOffre().getDateFin(),
                candidature.getDateConfirmation(), candidature.getDateFinReelle(),
                candidature.getConventionDocument() != null, places, placesAttribuees,
                (int) Math.max(0L, places - placesAttribuees), evaluation,
                candidature.getStatutEnvoiConvention(), candidature.getDateEnvoiConvention(),
                candidature.getDateDerniereTentativeConvention(), candidature.getNombreTentativesConvention(),
                candidature.getErreurEnvoiConvention(), candidature.isEnvoiSimule(), candidature.isResultatIncertain());
    }
}
