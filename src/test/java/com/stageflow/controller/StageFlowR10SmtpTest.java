package com.stageflow.controller;

import static com.stageflow.controller.ConventionTestPdf.pdf;
import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.stageflow.entity.*;
import com.stageflow.repository.*;
import com.stageflow.service.*;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.*;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import jakarta.mail.Multipart;
import jakarta.mail.Message.RecipientType;
import static com.stageflow.controller.SmtpLocal.Reponse.*;
import static com.stageflow.entity.StatutEnvoiConvention.*;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:r10smtp;MODE=MySQL;DB_CLOSE_DELAY=-1",
        "stageflow.mail.intervalle-ms=100", "stageflow.mail.demarrage-ms=100",
        "stageflow.mail.lecture-ms=20000"
})
@DirtiesContext
class StageFlowR10SmtpTest extends DossierR10 {
    static final SmtpLocal smtp = new SmtpLocal();

    @DynamicPropertySource
    static void transport(DynamicPropertyRegistry p) {
        smtpLocal(p, smtp, true);
    }

    @AfterAll static void arreter() throws Exception { smtp.close(); }

    Candidature attendre(long id, StatutEnvoiConvention attendu) throws Exception {
        long fin = System.nanoTime() + TimeUnit.SECONDS.toNanos(12);
        while (dossier(id).getStatutEnvoiConvention() == EN_ATTENTE && System.nanoTime() < fin) {
            Thread.sleep(50);
        }
        var c = dossier(id);
        assertThat(c.getStatutEnvoiConvention()).as(c.getErreurEnvoiConvention()).isEqualTo(attendu);
        return c;
    }

    void verifier(String email, String nom, byte[] original, long id) throws Exception {
        var capture = smtp.captures.poll(30,TimeUnit.SECONDS);
        assertThat(capture).isNotNull();
        assertThat(capture.enveloppe()).containsExactlyInAnyOrder("<"+email+">","<"+entreprise.getEmail()+">");
        var message = capture.message();
        assertThat(message.getSubject()).isEqualTo("StageFlow | Confirmation de votre stage et convention");
        assertThat(message.getFrom()[0].toString()).isEqualTo("stageflow@example.test");
        assertThat(message.getRecipients(RecipientType.TO)[0].toString()).isEqualTo(email);
        assertThat(message.getRecipients(RecipientType.CC)[0].toString()).isEqualTo(entreprise.getEmail());
        assertThat(message.getAllRecipients()).hasSize(2);
        var corps = (Multipart) message.getContent();
        assertThat(corps.getCount()).isEqualTo(2);
        var textes = (Multipart) corps.getBodyPart(0).getContent();
        var date = dossier(id).getDateConfirmation().format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy"));
        assertThat(textes.getBodyPart(0).getContent().toString()).contains("Léa Noël","Études & Associés",
                "Qualité <test>", "01/02/2030","30/04/2030",date,"Mes candidatures")
                .doesNotContain("CNE-", "CNI-", "Bearer", "Privé", "null", "undefined");
        var html = textes.getBodyPart(1).getContent().toString();
        assertThat(org.springframework.web.util.HtmlUtils.htmlUnescape(html)).contains("Léa Noël");
        assertThat(html).contains("&amp;", "&lt;test&gt;","#3A8DFF")
                .doesNotContain("<test>","CNE-","CNI-","Bearer","Privé","<script","null");
        var piece = corps.getBodyPart(1);
        assertThat(piece.getFileName()).isEqualTo(nom);
        assertThat(piece.isMimeType("application/pdf")).isTrue();
        assertThat(piece.getInputStream().readAllBytes()).isEqualTo(original);
    }

    @Test
    void parcoursCompletDeuxPlacesEtTroisVersions() throws Exception {
        long a = accepter(etudiant);
        var second = compte(new Etudiant(),Role.ETUDIANT);
        long b = accepter(second);
        assertThat(dossier(a).getStatutEnvoiConvention()).isNull();
        byte[] versionA = deposer("Convention_A.pdf");
        smtp.reponse = ATTENDRE;
        try {
            confirmer(a).andExpect(status().isOk()).andExpect(jsonPath("$.statut").value("EN_COURS"))
                    .andExpect(jsonPath("$.statutEnvoiConvention").value("EN_ATTENTE"))
                    .andExpect(jsonPath("$.nombreTentativesConvention").value(0))
                    .andExpect(jsonPath("$.envoiSimule").value(false));
            verifier(etudiant.getEmail(),"Convention_A.pdf",versionA,a);
            assertThat(dossier(a).isEnvoiReserve()).isTrue();
            confirmer(a).andExpect(status().isConflict());
            relancer(a).andExpect(status().isConflict());
            changerAdresse(etudiant,"interdite@example.test",409);
            // Un autre traitement concurrent ne doit pas réserver la même ligne.
            assertThat(suivi.reserver(a)).isEmpty();
        } finally {
            smtp.autoriser.countDown();
        }
        assertThat(attendre(a,ENVOYE).getDateEnvoiConvention()).isNotNull();
        var versionB = deposer("Convention_B.pdf");
        smtp.reponse = INDISPONIBLE;
        confirmer(b).andExpect(status().isOk()).andExpect(jsonPath("$.placesAttribuees").value(2))
                .andExpect(jsonPath("$.placesRestantes").value(0));
        var echec = attendre(b,ECHEC);
        assertThat(echec.getStatut()).isEqualTo(StatutCandidature.EN_COURS);
        assertThat(echec.getDateConfirmation()).isNotNull();
        assertThat(echec.getDateEnvoiConvention()).isNull();
        assertThat(echec.getDateDerniereTentativeConvention()).isNotNull();
        assertThat(echec.getErreurEnvoiConvention()).isNotBlank().doesNotContain("127.0.0.1", "421");
        mvc.perform(get(PDF,b).header("Authorization",jeton(second))).andExpect(content().bytes(versionB));
        deposer("Convention_C.pdf");
        changerAdresse(second,"nouvelle@example.test",200);
        changerAdresse(compte(new Etudiant(), Role.ETUDIANT),second.getEmail(),200);
        smtp.reponse = ACCEPTER;
        relancer(b).andExpect(status().isAccepted()).andExpect(jsonPath("$.statut").value("EN_COURS"))
                .andExpect(jsonPath("$.placesAttribuees").value(2))
                .andExpect(jsonPath("$.statutEnvoiConvention").value("EN_ATTENTE"))
                .andExpect(jsonPath("$.erreurEnvoiConvention").isEmpty());
        verifier("nouvelle@example.test","Convention_B.pdf",versionB,b);
        var succes = attendre(b,ENVOYE);
        assertThat(succes.getNombreTentativesConvention()).isEqualTo(2);
        assertThat(succes.getErreurEnvoiConvention()).isNull();
        assertThat(succes.getDateEnvoiConvention()).isNotNull();
        relancer(b).andExpect(status().isConflict());
        mvc.perform(get(PDF,a).header("Authorization",jeton(etudiant))).andExpect(content().bytes(versionA));
        terminer(a);
        terminer(b);
        mvc.perform(get(LISTE).param("statut","TERMINEE").header("Authorization",admin))
                .andExpect(jsonPath("$[?(@.id == "+b+")].statutEnvoiConvention").value(org.hamcrest.Matchers.hasItem("ENVOYE")));
        assertThat(smtp.captures).isEmpty();
    }

    private void changerAdresse(Etudiant e, String email, int code) throws Exception {
        mvc.perform(put("/api/admin/utilisateurs/{id}",e.getId()).header("Authorization",admin)
                .contentType("application/json").content(json.writeValueAsBytes(Map.of("email",email))))
                .andExpect(status().is(code));
    }

    @Test void pdfAsciiConserveSesFinsDeLigneSurSmtp() throws Exception {
        long id = accepter(etudiant);
        byte[] contenu;
        try (var flux = getClass().getResourceAsStream("/convention-r11-ascii.pdf")) {
            contenu = flux.readAllBytes();
        }
        mvc.perform(multipart("/api/admin/convention-document")
                .file(new MockMultipartFile("fichier","ascii.pdf","application/pdf",contenu))
                .header("Authorization",admin)).andExpect(status().isOk());
        smtp.reponse = ACCEPTER;
        confirmer(id).andExpect(status().isOk());
        verifier(etudiant.getEmail(),"ascii.pdf",contenu,id);
        attendre(id,ENVOYE);
    }

    @Test void limiteR9EnSmtpLocal() throws Exception {
        long id = accepter(etudiant);
        byte[] source = pdf("limite");
        byte[] limite = new byte[ConventionStorageService.MAX_PDF];
        int debut = new String(source,java.nio.charset.StandardCharsets.ISO_8859_1).lastIndexOf("startxref");
        int fin = limite.length - (source.length - debut);
        System.arraycopy(source,0,limite,0,debut);
        Arrays.fill(limite,debut,fin,(byte)' ');
        System.arraycopy(source,debut,limite,fin,source.length-debut);
        mvc.perform(multipart("/api/admin/convention-document")
                .file(new MockMultipartFile("fichier","limite.pdf","application/pdf",limite))
                .header("Authorization",admin)).andExpect(status().isOk());
        smtp.reponse = ACCEPTER;
        confirmer(id).andExpect(status().isOk());
        verifier(etudiant.getEmail(),"limite.pdf",limite,id);
        attendre(id,ENVOYE);
    }

    @Test void relanceApresEvaluationIgnoreLesDestinatairesDuClient() throws Exception {
        long id = accepter(etudiant);
        byte[] a = deposer("A.pdf");
        smtp.reponse = INDISPONIBLE;
        confirmer(id).andExpect(status().isOk());
        attendre(id,ECHEC);
        terminer(id);
        smtp.reponse = ACCEPTER;
        mvc.perform(post(RELANCE,id).header("Authorization",admin).contentType("application/json")
                .content("{\"email\":\"tiers@example.test\"}"))
                .andExpect(status().isAccepted()).andExpect(jsonPath("$.statut").value("TERMINEE"))
                .andExpect(jsonPath("$.evaluation.note").value(18));
        verifier(etudiant.getEmail(),"A.pdf",a,id);
        attendre(id,ENVOYE);
    }

    @ParameterizedTest
    @EnumSource(value=SmtpLocal.Reponse.class, names={"TROP_LOURD","COUPER_APRES_DATA"})
    void erreurApresTransmission(SmtpLocal.Reponse reponse) throws Exception {
        long id = accepter(etudiant);
        var a = deposer("Convention_été.pdf");
        smtp.reponse = reponse;
        confirmer(id).andExpect(status().isOk());
        var echec = attendre(id,ECHEC);
        verifier(etudiant.getEmail(),"Convention_été.pdf",a,id);
        assertThat(echec.isResultatIncertain()).isEqualTo(reponse == COUPER_APRES_DATA);
        assertThat(echec.getErreurEnvoiConvention()).doesNotContain("SECRET_FOURNISSEUR");
        traitement.traiter();
        assertThat(dossier(id).getNombreTentativesConvention()).isOne();
        assertThat(smtp.captures).isEmpty();
    }
}
