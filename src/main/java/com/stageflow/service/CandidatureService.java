package com.stageflow.service;

import com.stageflow.security.UtilisateurDetails;
import com.stageflow.dto.CandidatureEntrepriseResponse;
import com.stageflow.dto.CandidatureEtudiantResponse;
import com.stageflow.dto.CandidatureResponse;
import com.stageflow.dto.EvaluationRequest;
import com.stageflow.dto.EvaluationResponse;
import com.stageflow.dto.IdentiteEtudiantRequest;
import com.stageflow.entity.Candidature;
import com.stageflow.entity.Entreprise;
import com.stageflow.entity.Evaluation;
import com.stageflow.entity.Etudiant;
import com.stageflow.entity.Offre;
import com.stageflow.entity.Role;
import com.stageflow.entity.SourceCv;
import com.stageflow.entity.StatutCandidature;
import com.stageflow.entity.StatutOffre;
import com.stageflow.entity.Utilisateur;
import com.stageflow.exception.ApiFieldException;
import com.stageflow.repository.CandidatureRepository;
import com.stageflow.repository.EvaluationRepository;
import com.stageflow.repository.OffreRepository;
import com.stageflow.repository.OffreStatistiquesProjection;
import com.stageflow.repository.UtilisateurRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityNotFoundException;
import jakarta.persistence.LockModeType;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.HashMap;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class CandidatureService {
    private static final List<StatutCandidature> STATUTS_CONSOMMANT_PLACE =
            List.of(StatutCandidature.ACCEPTEE, StatutCandidature.EN_COURS, StatutCandidature.TERMINEE);
    private final CandidatureRepository candidatureRepository;
    private final EvaluationRepository evaluationRepository;
    private final EvaluationService evaluationService;
    private final OffreRepository offreRepository;
    private final UtilisateurRepository utilisateurRepository;
    private final CvStorageService cvStorageService;
    private final EtudiantProfilService etudiantProfilService;
    private final EntityManager entityManager;

    @Transactional
    public CandidatureResponse postuler(Long offreId, String email, MultipartFile cv, String diplome,
                                       String motivation, IdentiteEtudiantRequest identite) {
        Etudiant etudiant = etudiantProfilService.etudiantPourModification(email);
        if (!etudiant.isActif()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Ce compte est bloqué.");
        }
        Offre offre = trouverOffre(offreId);
        if (offre.getStatutEffectif() != StatutOffre.OUVERTE || !offre.isVisibleEffectivement()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Cette offre n'accepte plus de candidatures");
        }
        if (cv != null) {
            try {
                cvStorageService.validate(cv);
            } catch (ResponseStatusException exception) {
                throw erreurDepotCv(exception);
            }
        }

        if (candidatureRepository.existsByEtudiantIdAndOffreId(etudiant.getId(), offre.getId())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Vous avez déjà candidaté à cette offre.");
        }
        if (offre.getDateLimite() != null && offre.getDateLimite().isBefore(LocalDate.now())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "La date limite de cette offre est dépassée.");
        }
        if (cv == null && cvDuProfil(etudiant) == null) {
            String message = etudiant.hasCvProfil()
                    ? "Le CV de votre profil est indisponible. Veuillez joindre un CV ou remplacer votre CV de profil."
                    : "Veuillez joindre un CV ou ajouter un CV à votre profil.";
            throw cvInvalide(message);
        }

        if (diplome != null && diplome.length() > 255) {
            throw new ApiFieldException(HttpStatus.BAD_REQUEST, "Les données sont invalides.",
                    Map.of("diplome", "Le diplôme ne doit pas dépasser 255 caractères."));
        }
        String motivationNormalisee = EtudiantProfilService.normaliserTexte(motivation);
        if (motivationNormalisee.length() < 20 || motivationNormalisee.length() > 3000) {
            throw new ApiFieldException(HttpStatus.BAD_REQUEST, "Les données sont invalides.",
                    Map.of("motivation", "La motivation doit contenir entre 20 et 3 000 caractères."));
        }
        etudiantProfilService.appliquerIdentite(etudiant, identite, true);

        Candidature candidature = new Candidature();
        candidature.setEtudiant(etudiant);
        candidature.setOffre(offre);
        if (cv == null) {
            candidature.setSourceCv(SourceCv.PROFIL);
        } else {
            StoredCv fichier;
            try {
                fichier = cvStorageService.store(cv);
            } catch (ResponseStatusException exception) {
                throw erreurDepotCv(exception);
            }
            candidature.setSourceCv(SourceCv.CANDIDATURE);
            candidature.setCvFichier(fichier.fileName());
            candidature.setCvNomOriginal(fichier.originalFileName());
        }
        candidature.setDiplome(diplome);
        candidature.setMotivation(motivationNormalisee);
        candidature.setStatut(StatutCandidature.EN_ATTENTE);
        candidature.setDateCandidature(LocalDateTime.now());
        return reponse(candidatureRepository.saveAndFlush(candidature));
    }

    @Transactional
    public CvCandidatureBinaire telechargerCv(Long candidatureId, String email) {
        Utilisateur utilisateur = utilisateurConnecte(email);
        if (!utilisateur.isActif()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Ce compte est bloqué.");
        }
        Candidature candidature = candidatureRepository.findByIdWithDetails(candidatureId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Candidature introuvable."));
        boolean autorise = utilisateur.getRole() == Role.ADMIN
                || utilisateur instanceof Etudiant etudiant
                && etudiant.getId().equals(candidature.getEtudiant().getId())
                || utilisateur instanceof Entreprise entreprise
                && entreprise.getId().equals(candidature.getOffre().getEntreprise().getId());
        if (!autorise) {
            throw new AccessDeniedException("Vous ne pouvez pas télécharger ce CV.");
        }
        if (candidature.getSourceCv() == SourceCv.PROFIL) {
            try {
                // Le remplacement et la suppression du profil verrouillent la même ligne en écriture.
                entityManager.refresh(candidature.getEtudiant(), LockModeType.PESSIMISTIC_READ);
            } catch (EntityNotFoundException exception) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Candidature introuvable.", exception);
            }
        }
        CvDownload cv = cvDisponible(candidature);
        if (cv == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Le CV de cette candidature est introuvable.");
        }
        return cvStorageService.lireCvCandidature(cv);
    }

    @Transactional(readOnly = true)
    public List<CandidatureEtudiantResponse> candidaturesEtudiant(String email) {
        return candidaturesEtudiant(email, null);
    }

    @Transactional(readOnly = true)
    public List<CandidatureEtudiantResponse> candidaturesEtudiant(String email, String statutFiltre) {
        Etudiant etudiant = etudiantConnecte(email);
        StatutCandidature statut = parserStatut(statutFiltre);
        List<Candidature> resultats = candidatureRepository
                .findByEtudiantIdWithDetailsAndOptionalStatus(etudiant.getId(), statut);
        Map<Long, EvaluationResponse> evaluations = evaluationService.pourCandidatures(resultats);
        return resultats.stream()
                .map(candidature -> CandidatureEtudiantResponse.from(candidature,
                        nomCvDisponible(candidature), evaluations.get(candidature.getId())))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<CandidatureEntrepriseResponse> candidaturesEntreprise(String email, Long offreId) {
        return candidaturesEntreprise(email, offreId, null);
    }

    @Transactional(readOnly = true)
    public List<CandidatureEntrepriseResponse> candidaturesEntreprise(String email, Long offreId,
                                                                       String statutFiltre) {
        Entreprise entreprise = entrepriseConnectee(email);
        StatutCandidature statut = parserStatut(statutFiltre);
        if (offreId != null) {
            Offre offre = trouverOffre(offreId);
            verifierProprietaire(offre, entreprise);
        }
        List<Candidature> resultats = candidatureRepository.findByEntrepriseIdWithDetails(
                entreprise.getId(), offreId, statut);
        Map<Long, Long> placesAttribuees = compterPlacesParOffre(resultats.stream()
                .map(c -> c.getOffre().getId()).distinct().toList());
        Map<Long, EvaluationResponse> evaluations = evaluationService.pourCandidatures(resultats);
        return resultats.stream()
                .map(candidature -> CandidatureEntrepriseResponse.from(candidature,
                        nomCvDisponible(candidature), placesAttribuees.getOrDefault(candidature.getOffre().getId(), 0L),
                        evaluations.get(candidature.getId())))
                .toList();
    }

    @Transactional
    public CandidatureResponse terminerStage(Long candidatureId, String email, EvaluationRequest request) {
        Entreprise entreprise = entrepriseConnectee(email);
        Candidature prelecture = candidatureRepository.findByIdWithDetails(candidatureId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Candidature introuvable."));
        verifierProprietaire(prelecture.getOffre(), entreprise);

        // Même ordre de verrous que les transitions R6 : offre puis candidature.
        Offre offre = offreRepository.findByIdForUpdate(prelecture.getOffre().getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Offre introuvable."));
        entityManager.refresh(offre, LockModeType.PESSIMISTIC_WRITE);
        Candidature candidature = candidatureRepository.findByIdForUpdate(candidatureId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Candidature introuvable."));
        entityManager.refresh(candidature, LockModeType.PESSIMISTIC_WRITE);
        verifierProprietaire(offre, entreprise);

        if (evaluationRepository.existsByCandidatureId(candidatureId)) {
            throw conflitTransition("Ce stage a déjà été évalué.");
        }
        if (candidature.getStatut() != StatutCandidature.EN_COURS) {
            throw conflitTransition(candidature.getStatut() == StatutCandidature.TERMINEE
                    ? "Ce stage est déjà terminé." : "Seul un stage en cours peut être évalué.");
        }

        LocalDateTime maintenant = LocalDateTime.now().truncatedTo(ChronoUnit.MICROS);
        Evaluation evaluation = new Evaluation();
        evaluation.setCandidature(candidature);
        evaluation.setNote(request.noteEntiere());
        evaluation.setCommentaire(request.commentaireNormalise());
        evaluation.setDateEvaluation(maintenant);
        evaluation = evaluationRepository.saveAndFlush(evaluation);

        candidature.setStatut(StatutCandidature.TERMINEE);
        candidature.setDateFinReelle(maintenant.toLocalDate());
        candidatureRepository.saveAndFlush(candidature);
        long places = candidatureRepository.countByOffreIdAndStatutIn(offre.getId(), STATUTS_CONSOMMANT_PLACE);
        return CandidatureResponse.from(candidature, nomCvDisponible(candidature), places,
                EvaluationResponse.from(evaluation));
    }

    @Transactional
    public CandidatureResponse changerStatut(Long candidatureId, String email, StatutCandidature nouveauStatut) {
        Entreprise entreprise = entrepriseConnectee(email);
        Candidature prelecture = candidatureRepository.findByIdWithDetails(candidatureId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Candidature introuvable."));
        verifierProprietaire(prelecture.getOffre(), entreprise);
        Offre offre = offreRepository.findByIdForUpdate(prelecture.getOffre().getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Offre introuvable."));
        entityManager.refresh(offre, LockModeType.PESSIMISTIC_WRITE);
        Candidature candidature = candidatureRepository.findByIdForUpdate(candidatureId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Candidature introuvable."));
        entityManager.refresh(candidature, LockModeType.PESSIMISTIC_WRITE);
        verifierProprietaire(offre, entreprise);
        if (candidature.getStatut() != StatutCandidature.EN_ATTENTE) {
            throw conflitTransition("Seule une candidature en attente peut être acceptée ou refusée.");
        }
        if (nouveauStatut == StatutCandidature.ACCEPTEE) {
            if (offre.getStatutEffectif() != StatutOffre.OUVERTE) {
                throw conflitTransition("Cette offre est clôturée et ne peut plus accepter de candidature.");
            }
            long attribuees = candidatureRepository.countByOffreIdAndStatutIn(offre.getId(),
                    STATUTS_CONSOMMANT_PLACE);
            if (attribuees >= offre.getPlacesEffectives()) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "Toutes les places de cette offre sont déjà attribuées.");
            }
        } else if (nouveauStatut != StatutCandidature.REFUSEE) {
            throw conflitTransition("Cette transition de candidature n'est pas autorisée.");
        }
        candidature.setStatut(nouveauStatut);
        candidatureRepository.saveAndFlush(candidature);
        return reponse(candidature);
    }

    private CandidatureResponse reponse(Candidature candidature) {
        long places = candidatureRepository.countByOffreIdAndStatutIn(candidature.getOffre().getId(),
                STATUTS_CONSOMMANT_PLACE);
        return CandidatureResponse.from(candidature, nomCvDisponible(candidature), places);
    }

    private Map<Long, Long> compterPlacesParOffre(List<Long> offreIds) {
        if (offreIds.isEmpty()) return Map.of();
        Map<Long, Long> resultats = new HashMap<>();
        for (OffreStatistiquesProjection statistique : candidatureRepository.statistiquesParOffre(
                offreIds, STATUTS_CONSOMMANT_PLACE)) {
            resultats.put(statistique.getOffreId(), statistique.getPlacesAttribuees() == null
                    ? 0L : statistique.getPlacesAttribuees());
        }
        return resultats;
    }

    private static StatutCandidature parserStatut(String valeur) {
        if (valeur == null || valeur.isBlank()) return null;
        try {
            return StatutCandidature.valueOf(valeur.trim().toUpperCase(java.util.Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Le filtre statut est invalide.");
        }
    }

    private static ResponseStatusException conflitTransition(String message) {
        return new ResponseStatusException(HttpStatus.CONFLICT, message);
    }

    private String nomCvDisponible(Candidature candidature) {
        CvDownload cv = cvDisponible(candidature);
        return cv == null ? null : cv.originalFileName();
    }

    private CvDownload cvDisponible(Candidature candidature) {
        SourceCv source = candidature.getSourceCvEffective();
        if (source == SourceCv.PROFIL) {
            return cvDuProfil(candidature.getEtudiant());
        }
        return source == SourceCv.CANDIDATURE
                ? rechercherCv(candidature.getCvFichier(), candidature.getCvNomOriginal(), source)
                : null;
    }

    private CvDownload cvDuProfil(Etudiant etudiant) {
        return rechercherCv(etudiant.getCvProfilFichier(), etudiant.getCvProfilNomOriginal(), SourceCv.PROFIL);
    }

    private CvDownload rechercherCv(String reference, String nomOriginal, SourceCv source) {
        if (reference == null || reference.isBlank() || nomOriginal == null || nomOriginal.isBlank()) {
            return null;
        }
        try {
            Path chemin = source == SourceCv.PROFIL
                    ? cvStorageService.findProfileFile(reference) : cvStorageService.findStoredFile(reference);
            return Files.isReadable(chemin)
                    ? new CvDownload(chemin, nomOriginal, cvStorageService.contentType(reference)) : null;
        } catch (ResponseStatusException exception) {
            if (exception.getStatusCode() == HttpStatus.NOT_FOUND) {
                return null;
            }
            throw exception;
        }
    }

    private static ResponseStatusException erreurDepotCv(ResponseStatusException exception) {
        return exception.getStatusCode() == HttpStatus.BAD_REQUEST ? cvInvalide(exception.getReason()) : exception;
    }

    private static ApiFieldException cvInvalide(String message) {
        return new ApiFieldException(HttpStatus.BAD_REQUEST, "Les données sont invalides.", Map.of("cv", message));
    }

    private Etudiant etudiantConnecte(String email) {
        Utilisateur utilisateur = utilisateurConnecte(email);
        if (utilisateur instanceof Etudiant etudiant) {
            return etudiant;
        }
        throw new AccessDeniedException("Cette action est réservée aux étudiants.");
    }

    private Entreprise entrepriseConnectee(String email) {
        Utilisateur utilisateur = utilisateurConnecte(email);
        if (utilisateur instanceof Entreprise entreprise) {
            if (!entreprise.isActif()) {
                throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Ce compte est bloqué.");
            }
            return entreprise;
        }
        throw new AccessDeniedException("Cette action est réservée aux entreprises.");
    }

    private Utilisateur utilisateurConnecte(String email) {
        return utilisateurRepository.findByEmail(email)
                .filter(UtilisateurDetails::memeSession)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Utilisateur introuvable."));
    }

    private Offre trouverOffre(Long offreId) {
        return offreRepository.findByIdWithEntreprise(offreId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Offre introuvable."));
    }

    private void verifierProprietaire(Offre offre, Entreprise entreprise) {
        if (!offre.getEntreprise().getId().equals(entreprise.getId())) {
            throw new AccessDeniedException("Cette offre appartient à une autre entreprise.");
        }
    }
}
