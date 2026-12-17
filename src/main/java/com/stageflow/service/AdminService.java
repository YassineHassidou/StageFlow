package com.stageflow.service;

import com.stageflow.security.UtilisateurDetails;
import com.stageflow.dto.AdminIdentifiantsRequest;
import com.stageflow.exception.ApiFieldException;
import java.util.Comparator;
import java.util.Locale;
import org.springframework.security.crypto.password.PasswordEncoder;
import com.stageflow.dto.AdminEntrepriseResponse;
import com.stageflow.dto.AdminEtudiantResponse;
import com.stageflow.dto.AdminCandidatureResponse;
import com.stageflow.dto.EvaluationResponse;
import com.stageflow.dto.AdminUtilisateurResponse;
import com.stageflow.config.ConventionMailConfig;
import com.stageflow.entity.StatutEnvoiConvention;
import com.stageflow.entity.Administrateur;
import com.stageflow.entity.Entreprise;
import com.stageflow.entity.Etudiant;
import com.stageflow.entity.Offre;
import com.stageflow.entity.Role;
import com.stageflow.entity.Candidature;
import com.stageflow.entity.StatutCandidature;
import com.stageflow.entity.Utilisateur;
import com.stageflow.repository.CandidatureRepository;
import com.stageflow.repository.EntrepriseRepository;
import com.stageflow.repository.EtudiantRepository;
import com.stageflow.repository.OffreRepository;
import com.stageflow.repository.UtilisateurRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Map;
import java.util.HashMap;
import java.time.LocalDateTime;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class AdminService {
    private static final List<StatutCandidature> STATUTS_CONSOMMANT_PLACE =
            List.of(StatutCandidature.ACCEPTEE, StatutCandidature.EN_COURS, StatutCandidature.TERMINEE);
    private final EtudiantRepository etudiantRepository;
    private final EntrepriseRepository entrepriseRepository;
    private final UtilisateurRepository utilisateurRepository;
    private final OffreRepository offreRepository;
    private final CandidatureRepository candidatureRepository;
    private final EvaluationService evaluationService;
    private final CvStorageService cvStorageService;
    private final EntityManager entityManager;
    private final PasswordEncoder passwordEncoder;
    private final ConventionService conventionService;
    private final ConventionMailConfig mail;

    @Transactional(readOnly = true)
    public List<AdminUtilisateurResponse> listerUtilisateurs(String recherche) {
        String terme = recherche == null ? "" : recherche.strip().toLowerCase(Locale.ROOT);
        return utilisateurRepository.findAll().stream()
                .map(AdminUtilisateurResponse::from)
                .filter(u -> terme.isEmpty() || (u.nomAffiche() + " " + u.email() + " " + u.role())
                        .toLowerCase(Locale.ROOT).contains(terme))
                .sorted(Comparator.comparing((AdminUtilisateurResponse u) -> u.role().name())
                        .thenComparing(AdminUtilisateurResponse::nomAffiche, String.CASE_INSENSITIVE_ORDER)
                        .thenComparing(AdminUtilisateurResponse::id))
                .toList();
    }

    @Transactional
    public AdminUtilisateurResponse modifierIdentifiants(Long id, AdminIdentifiantsRequest demande) {
        Utilisateur compte = trouverUtilisateur(id);
        protegerAdmin(compte);
        String secret = demande.nouveauMotDePasse();
        entityManager.refresh(compte, LockModeType.PESSIMISTIC_WRITE);
        String email = demande.email();
        boolean changerEmail = !email.equals(Utilisateur.normaliserEmail(compte.getEmail()));
        if (changerEmail) verifierAbsenceEnvoi(id);
        if (changerEmail && utilisateurRepository.existsByEmail(email)) {
            throw ApiFieldException.emailIndisponible();
        }
        boolean changerSecret = secret != null && !passwordEncoder.matches(secret, compte.getMotDePasse());
        if (changerEmail || changerSecret) {
            if (changerEmail) compte.setEmail(email);
            if (changerSecret) compte.setMotDePasse(passwordEncoder.encode(secret));
            compte.invaliderSessions();
            utilisateurRepository.flush();
        }
        return AdminUtilisateurResponse.from(compte);
    }

    private static void protegerAdmin(Utilisateur compte) {
        if (compte.getRole() == Role.ADMIN) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Ce compte administrateur est protégé.");
        }
    }

    @Transactional(readOnly = true)
    public List<AdminEtudiantResponse> listerEtudiants() {
        return etudiantRepository.findAll().stream().map(AdminEtudiantResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public List<AdminEntrepriseResponse> listerEntreprises() {
        return entrepriseRepository.findAll().stream().map(AdminEntrepriseResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public List<AdminCandidatureResponse> listerCandidatures(String email, String filtreStatut) {
        administrateurActif(email);
        StatutCandidature statut = parserStatut(filtreStatut);
        List<Candidature> candidatures = candidatureRepository.findAllWithDetailsAndOptionalStatus(statut);
        if (candidatures.isEmpty()) return List.of();
        List<Long> offreIds = candidatures.stream().map(c -> c.getOffre().getId()).distinct().toList();
        Map<Long, Long> placesParOffre = new HashMap<>();
        candidatureRepository.statistiquesParOffre(offreIds, STATUTS_CONSOMMANT_PLACE)
                .forEach(stat -> placesParOffre.put(stat.getOffreId(),
                        stat.getPlacesAttribuees() == null ? 0L : stat.getPlacesAttribuees()));
        Map<Long, EvaluationResponse> evaluations = evaluationService.pourCandidatures(candidatures);
        return candidatures.stream().map(c -> AdminCandidatureResponse.from(c,
                placesParOffre.getOrDefault(c.getOffre().getId(), 0L), evaluations.get(c.getId()))).toList();
    }

    @Transactional
    public AdminCandidatureResponse confirmerStage(Long candidatureId, String email) {
        administrateurActif(email);
        Candidature prelecture = candidatureRepository.findByIdWithDetails(candidatureId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Candidature introuvable."));
        Offre offre = offreRepository.findByIdForUpdate(prelecture.getOffre().getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Offre introuvable."));
        entityManager.refresh(offre, LockModeType.PESSIMISTIC_WRITE);
        Candidature candidature = candidatureRepository.findByIdForUpdate(candidatureId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Candidature introuvable."));
        entityManager.refresh(candidature, LockModeType.PESSIMISTIC_WRITE);
        if (candidature.getStatut() != StatutCandidature.ACCEPTEE) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Seule une candidature acceptée peut être confirmée.");
        }
        candidature.setConventionDocument(conventionService.pourConfirmation());
        candidature.setStatut(StatutCandidature.EN_COURS);
        candidature.setDateConfirmation(LocalDateTime.now());
        candidature.demanderEnvoi(mail.simulation());
        candidatureRepository.saveAndFlush(candidature);
        long placesAttribuees = candidatureRepository.countByOffreIdAndStatutIn(offre.getId(),
                STATUTS_CONSOMMANT_PLACE);
        return AdminCandidatureResponse.from(candidature, placesAttribuees);
    }

    @Transactional
    public AdminCandidatureResponse relancerConvention(Long id, String email) {
        administrateurActif(email);
        Candidature dossier = candidatureRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Candidature introuvable."));
        if (!dossier.stageConfirme()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Le stage doit être en cours ou terminé.");
        }
        if (dossier.isEnvoiReserve() || dossier.getStatutEnvoiConvention() == StatutEnvoiConvention.EN_ATTENTE) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Une tentative d’envoi est déjà en cours.");
        }
        if (dossier.getStatutEnvoiConvention() == StatutEnvoiConvention.ENVOYE) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "La convention a déjà été envoyée.");
        }
        if (dossier.getStatutEnvoiConvention() != StatutEnvoiConvention.ECHEC) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Aucun échec d’envoi à relancer.");
        }
        if (mail.simulation() && !dossier.isEnvoiSimule()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Réactivez le mode SMTP avant de relancer cet envoi.");
        }
        conventionService.verifierConventionAssociee(dossier);
        dossier.demanderEnvoi(mail.simulation());
        long places = candidatureRepository.countByOffreIdAndStatutIn(dossier.getOffre().getId(), STATUTS_CONSOMMANT_PLACE);
        return AdminCandidatureResponse.from(dossier, places, evaluationService.pourCandidatures(List.of(dossier)).get(id));
    }

    private void verifierAbsenceEnvoi(Long id) {
        if (candidatureRepository.envoiActifPour(id)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Une convention est en cours d’envoi. Réessayez plus tard.");
        }
    }

    @Transactional
    public AdminUtilisateurResponse bloquer(Long id) {
        Utilisateur utilisateur = trouverUtilisateur(id);
        if (utilisateur.getRole() == Role.ADMIN) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Un administrateur ne peut pas être bloqué.");
        }
        entityManager.refresh(utilisateur, LockModeType.PESSIMISTIC_WRITE);
        verifierAbsenceEnvoi(id);
        if (utilisateur.isActif()) utilisateur.invaliderSessions();
        utilisateur.setActif(false);
        return AdminUtilisateurResponse.from(utilisateurRepository.save(utilisateur));
    }

    @Transactional
    public AdminUtilisateurResponse debloquer(Long id) {
        Utilisateur utilisateur = trouverUtilisateur(id);
        protegerAdmin(utilisateur);
        entityManager.refresh(utilisateur, LockModeType.PESSIMISTIC_WRITE);
        utilisateur.setActif(true);
        return AdminUtilisateurResponse.from(utilisateurRepository.save(utilisateur));
    }

    @Transactional
    public void supprimer(Long id) {
        Utilisateur utilisateur = etudiantRepository.findByIdForUpdate(id)
                .map(Utilisateur.class::cast)
                .orElseGet(() -> trouverUtilisateur(id));
        if (utilisateur.getRole() == Role.ADMIN) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Un compte administrateur ne peut pas être supprimé.");
        }

        entityManager.refresh(utilisateur, LockModeType.PESSIMISTIC_WRITE);
        verifierAbsenceEnvoi(id);
        if (utilisateur instanceof Etudiant etudiant) {
            cvStorageService.deleteProfileAfterCommit(etudiant.getCvProfilFichier());
            candidatureRepository.findCvFichiersByEtudiantId(etudiant.getId())
                    .forEach(cvStorageService::deleteAfterCommit);
            candidatureRepository.deleteByEtudiantId(etudiant.getId());
        } else if (utilisateur instanceof Entreprise entreprise) {
            List<Offre> offres = offreRepository.trouverParEntreprise(entreprise.getId());
            List<Long> offreIds = offres.stream().map(Offre::getId).toList();
            if (!offreIds.isEmpty()) {
                candidatureRepository.findCvFichiersByOffreIdIn(offreIds)
                        .forEach(cvStorageService::deleteAfterCommit);
                candidatureRepository.deleteByOffreIdIn(offreIds);
                // Supprimer les offres individuellement garde le contexte JPA cohérent avant
                // la suppression de l'entreprise référencée par ces offres.
                offreRepository.deleteAll(offres);
            }
        }
        utilisateurRepository.delete(utilisateur);
    }

    private Utilisateur trouverUtilisateur(Long id) {
        return utilisateurRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Utilisateur introuvable."));
    }

    private void administrateurActif(String email) {
        Utilisateur utilisateur = utilisateurRepository.findByEmail(email)
                .filter(UtilisateurDetails::memeSession)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Administrateur introuvable."));
        if (utilisateur.getRole() != Role.ADMIN) {
            throw new org.springframework.security.access.AccessDeniedException(
                    "Cette action est réservée aux administrateurs.");
        }
        if (!utilisateur.isActif()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Ce compte est bloqué.");
        }
    }

    private static StatutCandidature parserStatut(String valeur) {
        if (valeur == null || valeur.isBlank()) return null;
        try {
            return StatutCandidature.valueOf(valeur.trim().toUpperCase(java.util.Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Le filtre statut est invalide.");
        }
    }

}
