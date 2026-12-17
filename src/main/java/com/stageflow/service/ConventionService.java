package com.stageflow.service;

import com.stageflow.dto.ConventionDocumentResponse;
import com.stageflow.entity.*;
import com.stageflow.repository.CandidatureRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class ConventionService {
    private final EntityManager entityManager;
    private final ConventionStorageService stockage;
    private final CandidatureRepository candidatures;

    public record Telechargement(String nom, byte[] contenu) {}

    private ConventionCourante courante(LockModeType verrou) {
        return entityManager.find(ConventionCourante.class, 1L, verrou);
    }

    @Transactional(readOnly = true)
    public ConventionDocumentResponse etat() {
        ConventionDocument pdf = courante(LockModeType.NONE).getDocument();
        return ConventionDocumentResponse.from(stockage.lire(pdf).isPresent() ? pdf : null);
    }

    @Transactional
    public ConventionDocumentResponse deposer(MultipartFile fichier) {
        ConventionDocument version = stockage.enregistrer(fichier);
        ConventionCourante selection = courante(LockModeType.PESSIMISTIC_WRITE);
        entityManager.persist(version);
        selection.setDocument(version);
        entityManager.flush();
        return ConventionDocumentResponse.from(version);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public ConventionDocument pourConfirmation() {
        ConventionDocument pdf = courante(LockModeType.PESSIMISTIC_WRITE).getDocument();
        if (stockage.lire(pdf).isEmpty()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Déposez une convention officielle valide avant de confirmer le stage.");
        }
        return pdf;
    }

    @Transactional(readOnly = true)
    public Telechargement officielle() {
        return telecharger(courante(LockModeType.NONE).getDocument());
    }

    @Transactional(readOnly = true)
    public Telechargement pourStage(Long id, Utilisateur lecteur) {
        Candidature dossier = candidatures.findByIdWithDetails(id).orElseThrow(ConventionService::introuvable);
        boolean autorise = switch (lecteur.getRole()) {
            case ETUDIANT -> lecteur.getId().equals(dossier.getEtudiant().getId());
            case ENTREPRISE -> lecteur.getId().equals(dossier.getOffre().getEntreprise().getId());
            default -> false;
        };
        if (!autorise || !lecteur.isActif()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Accès interdit à cette convention.");
        }
        if (dossier.getStatut() != StatutCandidature.EN_COURS
                && dossier.getStatut() != StatutCandidature.TERMINEE) throw introuvable();
        return telecharger(dossier.getConventionDocument());
    }

    public Telechargement verifierConventionAssociee(Candidature dossier) {
        ConventionDocument pdf = dossier.getConventionDocument();
        if (pdf == null) throw new ResponseStatusException(HttpStatus.CONFLICT, "Aucune convention associée.");
        byte[] contenu = stockage.lire(pdf).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.CONFLICT, "La convention associée est indisponible ou altérée."));
        return new Telechargement(pdf.getNomOriginal(), contenu);
    }

    private Telechargement telecharger(ConventionDocument pdf) {
        byte[] contenu = stockage.lire(pdf).orElseThrow(ConventionService::introuvable);
        return new Telechargement(pdf.getNomOriginal(), contenu);
    }

    private static ResponseStatusException introuvable() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Convention introuvable.");
    }
}
