package com.stageflow.controller;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.stageflow.entity.*;
import com.stageflow.repository.*;
import com.stageflow.service.*;
import java.time.*;
import org.junit.jupiter.api.*;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/** Deux démarrages Spring sur la même base H2 en mémoire et les mêmes fichiers temporaires. */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:r10restart;MODE=MySQL;DB_CLOSE_DELAY=-1",
        "stageflow.mail.demarrage-ms=3600000"
})
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
@DirtiesContext
class StageFlowR10RepriseTest extends DossierR10 {
    static final SmtpLocal smtp = new SmtpLocal();
    static long enFile, interrompu;
    static byte[] original;
    static String destinataire;

    @DynamicPropertySource
    static void transport(DynamicPropertyRegistry p) {
        smtpLocal(p, smtp, false);
    }

    @AfterAll static void arreter() throws Exception { smtp.close(); }

    @Test @Order(1) @DirtiesContext
    void arretAvecDeuxDemandesPersistantes() throws Exception {
        enFile = accepter(etudiant);
        destinataire = etudiant.getEmail();
        interrompu = accepter(compte(new Etudiant(),Role.ETUDIANT));
        original = deposer("A.pdf");
        confirmer(enFile).andExpect(status().isOk());
        confirmer(interrompu).andExpect(status().isOk());
        suivi.reserver(interrompu).orElseThrow();
        assertThat(suivi.prochaines()).containsExactly(enFile);
        deposer("B.pdf");
        assertThat(smtp.captures).isEmpty();
    }

    @Test @Order(2)
    void redemarrageEtExpirationSansSecondeSoumission() throws Exception {
        assertThat(suivi.prochaines()).containsExactly(enFile);
        jdbc.update("update candidatures set date_derniere_tentative_convention=? where id=?",
                LocalDateTime.now().minusMinutes(16),interrompu);
        traitement.traiter();
        traitement.traiter();
        assertThat(dossier(enFile).getStatutEnvoiConvention()).isEqualTo(StatutEnvoiConvention.ENVOYE);
        var capture = smtp.captures.remove();
        assertThat(capture.enveloppe()).containsExactly("<"+destinataire+">");
        assertThat(capture.message().getRecipients(jakarta.mail.Message.RecipientType.CC)).isNull();
        var corps = (jakarta.mail.Multipart)capture.message().getContent();
        assertThat(corps.getBodyPart(1).getInputStream().readAllBytes()).isEqualTo(original);
        assertThat(dossier(interrompu).getStatutEnvoiConvention()).isEqualTo(StatutEnvoiConvention.ECHEC);
        assertThat(dossier(interrompu).isResultatIncertain()).isTrue();
        assertThat(dossier(interrompu).getNombreTentativesConvention()).isOne();
        assertThat(smtp.captures).isEmpty();
    }
}
