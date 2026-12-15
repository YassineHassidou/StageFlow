package com.stageflow.service;

import com.stageflow.dto.AdminEntrepriseResponse;
import com.stageflow.dto.AdminEtudiantResponse;
import com.stageflow.dto.AdminUtilisateurResponse;
import com.stageflow.entity.Administrateur;
import com.stageflow.entity.Entreprise;
import com.stageflow.entity.Etudiant;
import com.stageflow.entity.Offre;
import com.stageflow.entity.Role;
import com.stageflow.entity.Utilisateur;
import com.stageflow.repository.CandidatureRepository;
import com.stageflow.repository.EntrepriseRepository;
import com.stageflow.repository.EtudiantRepository;
import com.stageflow.repository.OffreRepository;
import com.stageflow.repository.UtilisateurRepository;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class AdminService {
    private final EtudiantRepository etudiantRepository;
    private final EntrepriseRepository entrepriseRepository;
    private final UtilisateurRepository utilisateurRepository;
    private final OffreRepository offreRepository;
    private final CandidatureRepository candidatureRepository;
    private final CvStorageService cvStorageService;

    @Transactional(readOnly = true)
    public List<AdminEtudiantResponse> listerEtudiants() {
        return etudiantRepository.findAll().stream().map(AdminEtudiantResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public List<AdminEntrepriseResponse> listerEntreprises() {
        return entrepriseRepository.findAll().stream().map(AdminEntrepriseResponse::from).toList();
    }

    @Transactional
    public AdminUtilisateurResponse bloquer(Long id) {
        Utilisateur utilisateur = trouverUtilisateur(id);
        if (utilisateur.getRole() == Role.ADMIN) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Un administrateur ne peut pas être bloqué.");
        }
        utilisateur.setActif(false);
        return AdminUtilisateurResponse.from(utilisateurRepository.save(utilisateur));
    }

    @Transactional
    public AdminUtilisateurResponse debloquer(Long id) {
        Utilisateur utilisateur = trouverUtilisateur(id);
        utilisateur.setActif(true);
        return AdminUtilisateurResponse.from(utilisateurRepository.save(utilisateur));
    }

    @Transactional
    public void supprimer(Long id) {
        Utilisateur utilisateur = trouverUtilisateur(id);
        if (utilisateur.getRole() == Role.ADMIN) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Un compte administrateur ne peut pas être supprimé.");
        }

        if (utilisateur instanceof Etudiant etudiant) {
            candidatureRepository.findByEtudiantIdWithDetails(etudiant.getId()).stream()
                    .map(candidature -> candidature.getCvFichier())
                    .forEach(cvStorageService::deleteAfterCommit);
            candidatureRepository.deleteByEtudiantId(etudiant.getId());
        } else if (utilisateur instanceof Entreprise entreprise) {
            List<Offre> offres = offreRepository.trouverParEntreprise(entreprise.getId());
            List<Long> offreIds = offres.stream().map(Offre::getId).toList();
            if (!offreIds.isEmpty()) {
                offres.forEach(offre -> candidatureRepository.findByOffreId(offre.getId()).stream()
                        .map(candidature -> candidature.getCvFichier())
                        .forEach(cvStorageService::deleteAfterCommit));
                candidatureRepository.deleteByOffreIdIn(offreIds);
                offreRepository.deleteAllInBatch(offres);
            }
        }
        utilisateurRepository.delete(utilisateur);
    }

    private Utilisateur trouverUtilisateur(Long id) {
        return utilisateurRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Utilisateur introuvable."));
    }
}
