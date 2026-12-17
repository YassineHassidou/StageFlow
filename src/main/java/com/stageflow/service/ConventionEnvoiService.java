package com.stageflow.service;

import com.stageflow.config.ConventionMailConfig;
import com.stageflow.entity.Candidature;
import com.stageflow.entity.StatutEnvoiConvention;
import com.stageflow.repository.CandidatureRepository;
import com.stageflow.service.ConventionEmailService.Message;
import com.stageflow.service.ConventionEmailService.Resultat;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(propagation = Propagation.REQUIRES_NEW)
public class ConventionEnvoiService {
    private final CandidatureRepository candidatures;
    private final ConventionService conventions;
    private final ConventionMailConfig config;
    private final EntityManager em;

    public record Tentative(long id, int numero) {}

    private LocalDateTime seuil() {
        return LocalDateTime.now().minusMinutes(15);
    }

    public List<Long> prochaines() {
        return candidatures.envoisATraiter(seuil(), PageRequest.of(0, 10));
    }

    public Optional<Tentative> reserver(long id) {
        Candidature c = candidatures.findByIdForUpdate(id).orElse(null);
        if (c == null || c.getStatutEnvoiConvention() != StatutEnvoiConvention.EN_ATTENTE) {
            return Optional.empty();
        }
        if (c.isEnvoiReserve()) {
            // Une réservation abandonnée peut déjà avoir soumis le PDF au serveur.
            if (c.getDateDerniereTentativeConvention().isBefore(seuil())) {
                appliquer(c, c.isEnvoiSimule() ? Resultat.PREPARATION : Resultat.INCERTAIN);
            }
            return Optional.empty();
        }
        c.setEnvoiReserve(true);
        c.setNombreTentativesConvention(c.getNombreTentativesConvention() + 1);
        c.setDateDerniereTentativeConvention(LocalDateTime.now());
        return Optional.of(new Tentative(id, c.getNombreTentativesConvention()));
    }

    private boolean correspond(Candidature c, Tentative t) {
        return c.isEnvoiReserve() && c.getStatutEnvoiConvention() == StatutEnvoiConvention.EN_ATTENTE
                && c.getNombreTentativesConvention() == t.numero();
    }

    public Optional<Message> preparer(Tentative t) {
        var c = candidatures.findByIdWithDetails(t.id()).orElse(null);
        if (c == null || !correspond(c, t) || !c.stageConfirme()) return Optional.empty();
        var etudiant = c.getEtudiant();
        var offre = c.getOffre();
        var entreprise = offre.getEntreprise();
        // Attendre une modification R8 commencée avant la réservation. Aucun verrou pendant SMTP.
        em.refresh(etudiant, LockModeType.PESSIMISTIC_READ);
        em.refresh(entreprise, LockModeType.PESSIMISTIC_READ);
        // Une suppression R8 peut avoir abouti pendant l’attente des verrous des comptes.
        em.refresh(c);
        if (!correspond(c, t) || !c.stageConfirme()) return Optional.empty();
        if (!etudiant.isActif() || (config.isCcEntreprise() && !entreprise.isActif())) return Optional.empty();
        var pdf = conventions.verifierConventionAssociee(c);
        String nom = Stream.of(etudiant.getPrenom(), etudiant.getNom())
                .filter(v -> v != null && !v.isBlank()).collect(Collectors.joining(" "));
        return Optional.of(new Message(etudiant.getEmail(), entreprise.getEmail(), nom,
                entreprise.getNomEntreprise(), offre.getTitre(), offre.getDateDebut(), offre.getDateFin(),
                c.getDateConfirmation() == null ? null : c.getDateConfirmation().toLocalDate(),
                pdf, c.isEnvoiSimule()));
    }

    public void terminer(Tentative t, Resultat resultat) {
        candidatures.findByIdForUpdate(t.id()).filter(c -> correspond(c,t)).ifPresent(c -> appliquer(c, resultat));
    }

    private void appliquer(Candidature c, Resultat resultat) {
        c.setEnvoiReserve(false);
        c.setErreurEnvoiConvention(resultat.erreur);
        c.setResultatIncertain(resultat == Resultat.INCERTAIN);
        c.setStatutEnvoiConvention(switch (resultat) {
            case ACCEPTE -> StatutEnvoiConvention.ENVOYE;
            case SIMULE -> null;
            default -> StatutEnvoiConvention.ECHEC;
        });
        if (resultat == Resultat.ACCEPTE) c.setDateEnvoiConvention(LocalDateTime.now());
    }
}
