package com.stageflow.service;

import com.stageflow.dto.EtudiantProfilRequest;
import com.stageflow.dto.EtudiantProfilResponse;
import com.stageflow.entity.Etudiant;
import com.stageflow.entity.Utilisateur;
import com.stageflow.repository.EtudiantRepository;
import com.stageflow.repository.UtilisateurRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class EtudiantProfilService {
    private final UtilisateurRepository utilisateurRepository;
    private final EtudiantRepository etudiantRepository;

    @Transactional(readOnly = true)
    public EtudiantProfilResponse lire(String email) {
        return EtudiantProfilResponse.from(etudiantConnecte(email));
    }

    @Transactional
    public EtudiantProfilResponse modifier(String email, EtudiantProfilRequest request) {
        Etudiant etudiant = etudiantConnecte(email);
        etudiant.setNom(request.nom().trim());
        etudiant.setPrenom(request.prenom().trim());
        etudiant.setTelephone(request.telephone());
        etudiant.setFiliere(request.filiere());
        etudiant.setNiveau(request.niveau());
        return EtudiantProfilResponse.from(etudiantRepository.save(etudiant));
    }

    private Etudiant etudiantConnecte(String email) {
        Utilisateur utilisateur = utilisateurRepository.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Utilisateur introuvable."));
        if (utilisateur instanceof Etudiant etudiant) {
            return etudiant;
        }
        throw new AccessDeniedException("Cette action est réservée aux étudiants.");
    }
}
