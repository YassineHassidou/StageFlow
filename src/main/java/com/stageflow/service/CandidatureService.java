package com.stageflow.service;

import com.stageflow.dto.CandidatureEntrepriseResponse;
import com.stageflow.dto.CandidatureEtudiantResponse;
import com.stageflow.dto.CandidatureResponse;
import com.stageflow.entity.Candidature;
import com.stageflow.entity.Entreprise;
import com.stageflow.entity.Etudiant;
import com.stageflow.entity.Offre;
import com.stageflow.entity.Role;
import com.stageflow.entity.StatutCandidature;
import com.stageflow.entity.StatutOffre;
import com.stageflow.entity.Utilisateur;
import com.stageflow.repository.CandidatureRepository;
import com.stageflow.repository.OffreRepository;
import com.stageflow.repository.UtilisateurRepository;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import java.nio.file.Path;
import java.nio.file.Files;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class CandidatureService {
    private final CandidatureRepository candidatureRepository;
    private final OffreRepository offreRepository;
    private final UtilisateurRepository utilisateurRepository;
    private final CvStorageService cvStorageService;

    @Transactional
    public CandidatureResponse postuler(Long offreId, String email, MultipartFile cv, String diplome) {
        Etudiant etudiant = etudiantConnecte(email);
        Offre offre = trouverOffre(offreId);
        if (offre.getStatutEffectif() != StatutOffre.OUVERTE || !offre.isVisibleEffectivement()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Cette offre n'accepte plus de candidatures");
        }
        cvStorageService.validate(cv);

        if (candidatureRepository.existsByEtudiantIdAndOffreId(etudiant.getId(), offre.getId())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Vous avez déjà candidaté à cette offre.");
        }
        if (offre.getDateLimite() != null && offre.getDateLimite().isBefore(LocalDate.now())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "La date limite de cette offre est dépassée.");
        }

        StoredCv storedCv = cvStorageService.store(cv);
        Candidature candidature = new Candidature();
        candidature.setEtudiant(etudiant);
        candidature.setOffre(offre);
        candidature.setCvFichier(storedCv.fileName());
        candidature.setCvNomOriginal(storedCv.originalFileName());
        candidature.setDiplome(diplome);
        candidature.setStatut(StatutCandidature.EN_ATTENTE);
        candidature.setDateCandidature(LocalDateTime.now());
        return CandidatureResponse.from(candidatureRepository.save(candidature));
    }

    @Transactional(readOnly = true)
    public CvDownload telechargerCv(Long candidatureId, String email) {
        Utilisateur utilisateur = utilisateurConnecte(email);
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
        if (candidature.getCvFichier() == null || candidature.getCvNomOriginal() == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Aucun fichier CV pour cette candidature.");
        }
        Path path = cvStorageService.findStoredFile(candidature.getCvFichier());
        if (!Files.isRegularFile(path)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Fichier CV introuvable.");
        }
        return new CvDownload(path, candidature.getCvNomOriginal(),
                cvStorageService.contentType(candidature.getCvFichier()));
    }

    @Transactional(readOnly = true)
    public List<CandidatureEtudiantResponse> candidaturesEtudiant(String email) {
        Etudiant etudiant = etudiantConnecte(email);
        return candidatureRepository.findByEtudiantIdWithDetails(etudiant.getId()).stream()
                .map(CandidatureEtudiantResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public List<CandidatureEntrepriseResponse> candidaturesEntreprise(String email, Long offreId) {
        Entreprise entreprise = entrepriseConnectee(email);
        if (offreId != null) {
            Offre offre = trouverOffre(offreId);
            verifierProprietaire(offre, entreprise);
        }
        return candidatureRepository.findByEntrepriseIdWithDetails(entreprise.getId(), offreId).stream()
                .map(CandidatureEntrepriseResponse::from).toList();
    }

    @Transactional
    public CandidatureResponse changerStatut(Long candidatureId, String email, StatutCandidature nouveauStatut) {
        Entreprise entreprise = entrepriseConnectee(email);
        Candidature candidature = candidatureRepository.findByIdWithDetails(candidatureId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Candidature introuvable."));
        verifierProprietaire(candidature.getOffre(), entreprise);
        if (candidature.getStatut() != StatutCandidature.EN_ATTENTE) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Seule une candidature en attente peut être acceptée ou refusée.");
        }
        candidature.setStatut(nouveauStatut);
        return CandidatureResponse.from(candidatureRepository.save(candidature));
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
            return entreprise;
        }
        throw new AccessDeniedException("Cette action est réservée aux entreprises.");
    }

    private Utilisateur utilisateurConnecte(String email) {
        return utilisateurRepository.findByEmail(email)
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
