package com.stageflow.service;

import com.stageflow.dto.AdminOffreResponse;
import com.stageflow.dto.OffreResponse;
import com.stageflow.entity.Entreprise;
import com.stageflow.entity.Offre;
import com.stageflow.entity.Role;
import com.stageflow.entity.StatutOffre;
import com.stageflow.entity.Utilisateur;
import com.stageflow.repository.CandidatureRepository;
import com.stageflow.repository.OffreRepository;
import com.stageflow.repository.UtilisateurRepository;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class OffreService {
    private final OffreRepository offreRepository;
    private final UtilisateurRepository utilisateurRepository;
    private final CandidatureRepository candidatureRepository;

    @Transactional(readOnly = true)
    public List<OffreResponse> catalogue(String keyword, String secteur) {
        return offreRepository.rechercherCatalogue(normaliser(keyword), normaliser(secteur), StatutOffre.OUVERTE)
                .stream().filter(offre -> offre.getStatutEffectif() == StatutOffre.OUVERTE
                        && offre.isVisibleEffectivement())
                .map(OffreResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public OffreResponse detail(Long id, String email) {
        Offre offre = trouverOffre(id);
        Utilisateur utilisateur = utilisateurConnecte(email);
        boolean privilegie = utilisateur.getRole() == Role.ADMIN
                || utilisateur instanceof Entreprise entreprise
                && offre.getEntreprise().getId().equals(entreprise.getId());
        if (!privilegie && (offre.getStatutEffectif() != StatutOffre.OUVERTE
                || !offre.isVisibleEffectivement())) {
            throw introuvable();
        }
        return OffreResponse.from(offre);
    }

    @Transactional
    public OffreResponse cloturer(Long id, String email) {
        Offre offre = trouverOffre(id);
        Entreprise entreprise = entrepriseConnectee(email);
        verifierProprietaire(offre, entreprise);
        if (offre.getStatutEffectif() == StatutOffre.FERMEE) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Cette offre est déjà clôturée.");
        }
        offre.setStatut(StatutOffre.FERMEE);
        return OffreResponse.from(offreRepository.save(offre));
    }

    @Transactional
    public void supprimer(Long id, String email) {
        Offre offre = trouverOffre(id);
        verifierProprietaire(offre, entrepriseConnectee(email));
        if (candidatureRepository.countByOffreId(id) > 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Cette offre a des candidatures : clôturez-la plutôt que de la supprimer");
        }
        offreRepository.delete(offre);
    }

    @Transactional(readOnly = true)
    public List<AdminOffreResponse> offresAdmin(String email) {
        administrateurConnecte(email);
        return offreRepository.findAllWithEntreprise().stream()
                .map(offre -> AdminOffreResponse.from(offre, candidatureRepository.countByOffreId(offre.getId())))
                .toList();
    }

    @Transactional
    public AdminOffreResponse basculerVisibilite(Long id, String email) {
        administrateurConnecte(email);
        Offre offre = trouverOffre(id);
        offre.setVisible(!offre.isVisibleEffectivement());
        offre = offreRepository.save(offre);
        return AdminOffreResponse.from(offre, candidatureRepository.countByOffreId(offre.getId()));
    }

    private Offre trouverOffre(Long id) {
        return offreRepository.findByIdWithEntreprise(id).orElseThrow(this::introuvable);
    }

    private Utilisateur utilisateurConnecte(String email) {
        return utilisateurRepository.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Utilisateur introuvable."));
    }

    private Entreprise entrepriseConnectee(String email) {
        Utilisateur utilisateur = utilisateurConnecte(email);
        if (utilisateur instanceof Entreprise entreprise) {
            return entreprise;
        }
        throw new AccessDeniedException("Cette action est réservée aux entreprises.");
    }

    private void administrateurConnecte(String email) {
        if (utilisateurConnecte(email).getRole() != Role.ADMIN) {
            throw new AccessDeniedException("Cette action est réservée aux administrateurs.");
        }
    }

    private void verifierProprietaire(Offre offre, Entreprise entreprise) {
        if (!offre.getEntreprise().getId().equals(entreprise.getId())) {
            throw new AccessDeniedException("Cette offre appartient à une autre entreprise.");
        }
    }

    private ResponseStatusException introuvable() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Offre introuvable.");
    }

    private String normaliser(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
