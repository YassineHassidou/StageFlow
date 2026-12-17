package com.stageflow.service;

import com.stageflow.security.UtilisateurDetails;
import com.stageflow.dto.AdminOffreResponse;
import com.stageflow.dto.EntrepriseOffreResponse;
import com.stageflow.dto.OffreResponse;
import com.stageflow.dto.OffreRequest;
import com.stageflow.entity.Entreprise;
import com.stageflow.entity.Offre;
import com.stageflow.entity.Role;
import com.stageflow.entity.StatutOffre;
import com.stageflow.entity.Utilisateur;
import com.stageflow.repository.CandidatureRepository;
import com.stageflow.repository.OffreRepository;
import com.stageflow.repository.OffreStatistiquesProjection;
import com.stageflow.repository.UtilisateurRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Map;
import java.util.HashMap;
import java.time.LocalDate;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class OffreService {
    private static final List<com.stageflow.entity.StatutCandidature> STATUTS_CONSOMMANT_PLACE =
            List.of(com.stageflow.entity.StatutCandidature.ACCEPTEE,
                    com.stageflow.entity.StatutCandidature.EN_COURS,
                    com.stageflow.entity.StatutCandidature.TERMINEE);
    private final OffreRepository offreRepository;
    private final UtilisateurRepository utilisateurRepository;
    private final CandidatureRepository candidatureRepository;
    private final EntityManager entityManager;

    public void appliquerDetailsStage(Offre offre, OffreRequest request, boolean creation) {
        if (request.places() != null && request.places() < 1) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Le nombre de places doit être au moins égal à 1.");
        }
        LocalDate dateDebut = request.dateDebut() != null ? request.dateDebut() : offre.getDateDebut();
        LocalDate dateFin = request.dateFin() != null ? request.dateFin() : offre.getDateFin();
        if (dateDebut != null && dateFin != null && dateFin.isBefore(dateDebut)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "La date de fin du stage doit être égale ou postérieure à sa date de début.");
        }
        if (request.places() != null) {
            offre.setPlaces(request.places());
        } else if (creation && offre.getPlaces() == null) {
            offre.setPlaces(1);
        }
        if (request.lieu() != null) {
            offre.setLieu(request.lieu().isBlank() ? null : request.lieu().trim());
        }
        if (request.competences() != null) {
            offre.setCompetences(request.competences().isBlank() ? null : request.competences().trim());
        }
        if (request.dateDebut() != null) {
            offre.setDateDebut(request.dateDebut());
        }
        if (request.dateFin() != null) {
            offre.setDateFin(request.dateFin());
        }
    }

    @Transactional(readOnly = true)
    public List<OffreResponse> catalogue(String keyword, String secteur) {
        List<Offre> offres = offreRepository.rechercherCatalogue(normaliser(keyword), normaliser(secteur),
                        StatutOffre.OUVERTE).stream()
                .filter(offre -> offre.getStatutEffectif() == StatutOffre.OUVERTE
                        && offre.isVisibleEffectivement()).toList();
        Map<Long, OffreStatistiquesProjection> statistiques = statistiques(offres);
        return offres.stream().map(offre -> OffreResponse.from(offre,
                placesAttribuees(statistiques.get(offre.getId())))).toList();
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
        return OffreResponse.from(offre, candidatureRepository.countByOffreIdAndStatutIn(
                offre.getId(), STATUTS_CONSOMMANT_PLACE));
    }

    @Transactional
    public OffreResponse modifier(Long id, String email, OffreRequest request) {
        Entreprise entreprise = entrepriseConnectee(email);
        Offre offre = offreRepository.findByIdForUpdate(id).orElseThrow(this::introuvable);
        entityManager.refresh(offre, LockModeType.PESSIMISTIC_WRITE);
        verifierProprietaire(offre, entreprise);
        if (request.places() != null) {
            long attribuees = candidatureRepository.countByOffreIdAndStatutIn(id, STATUTS_CONSOMMANT_PLACE);
            if (request.places() < attribuees) {
                throw new com.stageflow.exception.ApiFieldException(HttpStatus.CONFLICT,
                        "Le nombre de places est insuffisant.",
                        Map.of("places", "Cette offre possède déjà " + attribuees + " places attribuées."));
            }
        }
        offre.setTitre(request.titre().trim());
        offre.setDescription(request.description().trim());
        offre.setDuree(request.duree());
        offre.setSecteur(request.secteur().trim());
        offre.setDateLimite(request.dateLimite());
        appliquerDetailsStage(offre, request, false);
        offreRepository.saveAndFlush(offre);
        return OffreResponse.from(offre, candidatureRepository.countByOffreIdAndStatutIn(
                id, STATUTS_CONSOMMANT_PLACE));
    }

    @Transactional
    public OffreResponse cloturer(Long id, String email) {
        Entreprise entreprise = entrepriseConnectee(email);
        Offre offre = offreRepository.findByIdForUpdate(id).orElseThrow(this::introuvable);
        entityManager.refresh(offre, LockModeType.PESSIMISTIC_WRITE);
        verifierProprietaire(offre, entreprise);
        if (offre.getStatutEffectif() == StatutOffre.FERMEE) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Cette offre est déjà clôturée.");
        }
        offre.setStatut(StatutOffre.FERMEE);
        return OffreResponse.from(offreRepository.save(offre),
                candidatureRepository.countByOffreIdAndStatutIn(id, STATUTS_CONSOMMANT_PLACE));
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
        List<Offre> offres = offreRepository.findAllWithEntreprise();
        Map<Long, OffreStatistiquesProjection> statistiques = statistiques(offres);
        return offres.stream().map(offre -> {
            OffreStatistiquesProjection stat = statistiques.get(offre.getId());
            return AdminOffreResponse.from(offre, totalCandidatures(stat), placesAttribuees(stat));
        }).toList();
    }

    @Transactional(readOnly = true)
    public List<EntrepriseOffreResponse> offresEntreprise(String email) {
        Entreprise entreprise = entrepriseConnectee(email);
        List<Offre> offres = offreRepository.trouverParEntreprise(entreprise.getId());
        Map<Long, OffreStatistiquesProjection> statistiques = statistiques(offres);
        return offres.stream().map(offre -> {
            OffreStatistiquesProjection stat = statistiques.get(offre.getId());
            return EntrepriseOffreResponse.from(OffreResponse.from(offre, placesAttribuees(stat)),
                    totalCandidatures(stat));
        }).toList();
    }

    @Transactional
    public AdminOffreResponse basculerVisibilite(Long id, String email) {
        administrateurConnecte(email);
        Offre offre = trouverOffre(id);
        offre.setVisible(!offre.isVisibleEffectivement());
        offre = offreRepository.save(offre);
        OffreStatistiquesProjection stat = statistiques(List.of(offre)).get(offre.getId());
        return AdminOffreResponse.from(offre, totalCandidatures(stat), placesAttribuees(stat));
    }

    private Map<Long, OffreStatistiquesProjection> statistiques(List<Offre> offres) {
        if (offres.isEmpty()) return Map.of();
        List<Long> ids = offres.stream().map(Offre::getId).toList();
        Map<Long, OffreStatistiquesProjection> resultat = new HashMap<>();
        candidatureRepository.statistiquesParOffre(ids, STATUTS_CONSOMMANT_PLACE)
                .forEach(stat -> resultat.put(stat.getOffreId(), stat));
        return resultat;
    }

    private static long placesAttribuees(OffreStatistiquesProjection statistique) {
        return statistique == null || statistique.getPlacesAttribuees() == null
                ? 0L : statistique.getPlacesAttribuees();
    }

    private static long totalCandidatures(OffreStatistiquesProjection statistique) {
        return statistique == null ? 0L : statistique.getNombreCandidatures();
    }

    private Offre trouverOffre(Long id) {
        return offreRepository.findByIdWithEntreprise(id).orElseThrow(this::introuvable);
    }

    private Utilisateur utilisateurConnecte(String email) {
        return utilisateurRepository.findByEmail(email)
                .filter(UtilisateurDetails::memeSession)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Utilisateur introuvable."));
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

    private void administrateurConnecte(String email) {
        Utilisateur utilisateur = utilisateurConnecte(email);
        if (utilisateur.getRole() != Role.ADMIN) {
            throw new AccessDeniedException("Cette action est réservée aux administrateurs.");
        }
        if (!utilisateur.isActif()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Ce compte est bloqué.");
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
