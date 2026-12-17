package com.stageflow.service;

import com.stageflow.service.ConventionEmailService.Resultat;
import com.stageflow.service.ConventionEnvoiService.Tentative;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Component
@RequiredArgsConstructor
@Slf4j
public class ConventionEnvoiProcessor {
    private final ConventionEnvoiService suivi;
    private final ConventionEmailService messagerie;

    // La base tient lieu de file. Une ligne non validée n’est jamais visible ici.
    @Scheduled(fixedDelayString = "${stageflow.mail.intervalle-ms:1000}",
            initialDelayString = "${stageflow.mail.demarrage-ms:1000}", scheduler = "planificateurConventions")
    @Transactional(propagation = Propagation.NEVER)
    public void traiter() {
        try {
            for (long id : suivi.prochaines()) {
                try {
                    suivi.reserver(id).ifPresent(this::executer);
                } catch (RuntimeException e) {
                    log.warn("Traitement de convention interrompu. Vérifiez la base de données.");
                }
            }
        } catch (RuntimeException e) {
            log.warn("Impossible de consulter les envois de conventions.");
        }
    }

    private void executer(Tentative tentative) {
        Resultat resultat;
        try {
            resultat = suivi.preparer(tentative).map(messagerie::envoyer).orElse(Resultat.DESTINATAIRE);
        } catch (ResponseStatusException e) {
            resultat = Resultat.DOCUMENT;
        } catch (RuntimeException e) {
            resultat = Resultat.INCERTAIN;
        }
        if (resultat.erreur != null) log.warn("Convention : {}", resultat.erreur);
        // Ne jamais rappeler le transport si l’écriture du résultat échoue.
        try {
            suivi.terminer(tentative, resultat);
        } catch (RuntimeException e) {
            log.warn("Résultat de convention non enregistré. Vérification administrative nécessaire.");
            suivi.terminer(tentative, resultat == Resultat.ACCEPTE ? Resultat.INCERTAIN : resultat);
        }
    }
}
