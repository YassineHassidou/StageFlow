package com.stageflow.controller;

import static com.stageflow.controller.ConventionTestPdf.pdf;
import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.stageflow.entity.*;
import com.stageflow.repository.*;
import com.stageflow.service.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.*;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.DirtiesContext;

import static com.stageflow.entity.StatutEnvoiConvention.*;
import com.stageflow.service.ConventionEmailService.Resultat;

@SpringBootTest(properties = {
    "spring.datasource.url=jdbc:h2:mem:r10;MODE=MySQL;DB_CLOSE_DELAY=-1",
    "spring.sql.init.schema-locations=classpath:r3-schema-avant-migration.sql,classpath:r6-schema-avant-evaluation.sql,classpath:r9-avant-envoi.sql,classpath:schema.sql",
    "spring.sql.init.encoding=UTF-8", "stageflow.mail.mode=LOG", "stageflow.mail.demarrage-ms=3600000"
})
@DirtiesContext
class StageFlowR10IntegrationTest extends DossierR10 {
    long id;

    @BeforeEach void preparer() throws Exception {
        id = accepter(etudiant);
        deposer("A.pdf");
    }

    @AfterEach void viderFile() { traitement.traiter(); }

    private void echouer() throws Exception {
        confirmer(id).andExpect(status().isOk());
        suivi.terminer(suivi.reserver(id).orElseThrow(),Resultat.DOCUMENT);
    }

    @Test void migrationSansEnvoiRetroactif() throws Exception {
        traitement.traiter();
        var anciens = administration.listerCandidatures(administrateur.getEmail(),null)
                .stream().filter(c -> c.id()<0).toList();
        assertThat(anciens).hasSize(6).allSatisfy(c -> {
            assertThat(c.statutEnvoiConvention()).isNull();
            assertThat(c.nombreTentativesConvention()).isZero();
            assertThat(c.envoiSimule()).isFalse();
            assertThat(c.dateEnvoiConvention()).isNull();
            relancer(c.id()).andExpect(status().isConflict());
        });
        assertThat(dossier(-6).getConventionDocument().getId()).isEqualTo(-1);
        assertThat(dossier(-4).getConventionDocument()).isNull();
        assertThat(dossier(-2).getCvFichier()).isEqualTo("r6-stage.pdf");
        assertThat(dossier(-1).getMotivation()).isEqualTo("Motivation historique R6.");
        var fin = anciens.stream().filter(c -> c.id()==-5).findFirst().orElseThrow();
        assertThat(fin.dateFinReelle()).isEqualTo("2026-04-01");
        assertThat(fin.evaluation().note()).isEqualTo(16);
        assertThat(fin.evaluation().commentaire()).isEqualTo("Très bien");
        var bloque = comptes.findById(-1L).orElseThrow();
        assertThat(bloque.getVersionJeton()).isEqualTo(7);
        assertThat(bloque.isActif()).isFalse();
        assertThat(comptes.findById(-3L).orElseThrow().getVersionJeton()).isEqualTo(4);
        assertThat(jdbc.queryForObject("select count(*) from convention_documents where id<0",Integer.class)).isEqualTo(2);
    }

    @Test void rollbackInvisibleEtAucuneDemandeConservee() {
        transactions.executeWithoutResult(tx -> {
            var dto = administration.confirmerStage(id,administrateur.getEmail());
            assertThat(dto.statutEnvoiConvention()).isEqualTo(EN_ATTENTE);
            assertThat(suivi.prochaines()).doesNotContain(id);
            tx.setRollbackOnly();
        });
        traitement.traiter();
        var c = dossier(id);
        assertThat(c.getStatut()).isEqualTo(StatutCandidature.ACCEPTEE);
        assertThat(c.getConventionDocument()).isNull();
        assertThat(c.getDateConfirmation()).isNull();
        assertThat(c.getStatutEnvoiConvention()).isNull();
        assertThat(c.getNombreTentativesConvention()).isZero();
    }

    @Test void erreurDecritureNeCreePasDeDemande() throws Exception {
        jdbc.execute("alter table candidatures add constraint test_r10 check (id <> " + id
                + " or statut_envoi_convention is null)");
        try {
            confirmer(id).andExpect(status().isInternalServerError())
                    .andExpect(jsonPath("$.error").value("Erreur interne"))
                    .andExpect(jsonPath("$.message").value("Impossible de traiter la demande."));
            assertThat(dossier(id).getStatut()).isEqualTo(StatutCandidature.ACCEPTEE);
            assertThat(suivi.prochaines()).doesNotContain(id);
        } finally {
            jdbc.execute("alter table candidatures drop constraint test_r10");
        }
    }

    @Test void absenceDeConvention() throws Exception {
        jdbc.update("update convention_courante set document_id=null");
        confirmer(id).andExpect(status().isConflict());
        assertThat(suivi.prochaines()).doesNotContain(id);
        assertThat(dossier(id).getStatutEnvoiConvention()).isNull();
    }

    @Test void simulationEtConfirmerDeuxFois() throws Exception {
        confirmer(id).andExpect(status().isOk()).andExpect(jsonPath("$.envoiSimule").value(true));
        confirmer(id).andExpect(status().isConflict());
        relancer(id).andExpect(status().isConflict()).andExpect(jsonPath("$.fieldErrors").isMap());
        traitement.traiter();
        traitement.traiter();
        var c = dossier(id);
        assertThat(c.isEnvoiSimule()).isTrue();
        assertThat(c.getStatutEnvoiConvention()).isNull();
        assertThat(c.getDateEnvoiConvention()).isNull();
        assertThat(c.getNombreTentativesConvention()).isOne();
        relancer(id).andExpect(status().isConflict());
    }

    @ParameterizedTest
    @ValueSource(strings={"absent","taille","corrompu","empreinte","association"})
    void documentIndisponible(String probleme) throws Exception {
        confirmer(id).andExpect(status().isOk());
        long document = dossier(id).getConventionDocument().getId();
        Path fichier = uploads.resolve("conventions").resolve(jdbc.queryForObject(
                "select reference_stockage from convention_documents where id=?",String.class,document));
        switch (probleme) {
            case "absent" -> Files.delete(fichier);
            case "taille" -> Files.write(fichier,new byte[]{1});
            case "corrompu" -> Files.write(fichier,new byte[(int)Files.size(fichier)]);
            case "empreinte" -> jdbc.update("update convention_documents set empreinte='incorrecte' where id=?",document);
            case "association" -> jdbc.update("update candidatures set convention_document_id=null where id=?",id);
        }
        deposer("B.pdf");
        traitement.traiter();
        assertThat(dossier(id).getStatutEnvoiConvention()).isEqualTo(ECHEC);
        assertThat(dossier(id).getErreurEnvoiConvention()).contains("Convention").doesNotContain("uploads");
        relancer(id).andExpect(status().isConflict());
        assertThat(dossier(id).getNombreTentativesConvention()).isOne();
    }

    @Test void suppressionAvantExecution() throws Exception {
        confirmer(id).andExpect(status().isOk());
        mvc.perform(delete("/api/admin/utilisateurs/{id}",etudiant.getId()).header("Authorization",admin))
                .andExpect(status().is2xxSuccessful());
        assertThat(suivi.reserver(id)).isEmpty();
        assertThat(dossiers.existsById(id)).isFalse();
    }

    @Test void compteBloqueAvantExecution() throws Exception {
        confirmer(id).andExpect(status().isOk());
        administration.bloquer(etudiant.getId());
        traitement.traiter();
        assertThat(dossier(id).getStatutEnvoiConvention()).isEqualTo(ECHEC);
        assertThat(dossier(id).getErreurEnvoiConvention()).contains("Compte");
        administration.debloquer(etudiant.getId());
        relancer(id).andExpect(status().isAccepted());
        traitement.traiter();
        assertThat(dossier(id).getNombreTentativesConvention()).isEqualTo(2);
    }

    @Test void deuxAdministrateursEtDeuxTraitements() throws Exception {
        echouer();
        var second = jeton(compte(new Administrateur(),Role.ADMIN));
        var pool = Executors.newFixedThreadPool(2);
        try {
            var depart = new CyclicBarrier(2);
            List<Callable<Integer>> actions = new ArrayList<>();
            for (String token : List.of(admin,second)) actions.add(() -> {
                depart.await(10,TimeUnit.SECONDS);
                return mvc.perform(post(RELANCE,id).header("Authorization",token)).andReturn().getResponse().getStatus();
            });
            var codes = pool.invokeAll(actions);
            assertThat(List.of(codes.get(0).get(),codes.get(1).get())).containsExactlyInAnyOrder(202,409);
            Callable<Boolean> reserver = () -> {
                depart.await(10,TimeUnit.SECONDS);
                return suivi.reserver(id).isPresent();
            };
            var resultats = pool.invokeAll(List.of(reserver,reserver));
            assertThat(List.of(resultats.get(0).get(),resultats.get(1).get())).containsExactlyInAnyOrder(true,false);
            var t = new ConventionEnvoiService.Tentative(id,2);
            suivi.terminer(new ConventionEnvoiService.Tentative(id,1),Resultat.ACCEPTE);
            assertThat(dossier(id).isEnvoiReserve()).isTrue();
            suivi.terminer(t,Resultat.SIMULE);
        } finally {
            pool.shutdownNow();
        }
    }

    @Test void permissionsEtFormatDesErreurs() throws Exception {
        echouer();
        for (var u : List.of(etudiant,entreprise)) {
            mvc.perform(post(RELANCE,id).header("Authorization",jeton(u))).andExpect(status().isForbidden());
        }
        for (String url : List.of("/api/etudiant/candidatures","/api/entreprise/candidatures")) {
            mvc.perform(get(url).header("Authorization",jeton(url.contains("etudiant")?etudiant:entreprise)))
                    .andExpect(status().isOk()).andExpect(jsonPath("$[0].erreurEnvoiConvention").doesNotExist())
                    .andExpect(jsonPath("$[0].statutEnvoiConvention").doesNotExist());
        }
        relancer(999999).andExpect(status().isNotFound()).andExpect(jsonPath("$.status").value(404));
        mvc.perform(post(RELANCE,"invalide").header("Authorization",admin)).andExpect(status().isBadRequest());
        mvc.perform(post(RELANCE,id)).andExpect(status().isUnauthorized());
        mvc.perform(post(RELANCE,id).header("Authorization","Bearer invalide")).andExpect(status().isUnauthorized());
        jdbc.update("update utilisateurs set version_jeton=version_jeton+1 where id=?",administrateur.getId());
        relancer(id).andExpect(status().isUnauthorized());
        var autre = compte(new Administrateur(),Role.ADMIN);
        admin = jeton(autre);
        jdbc.update("update utilisateurs set actif=false where id=?",autre.getId());
        relancer(id).andExpect(status().isUnauthorized());
        assertThat(dossier(id).getStatutEnvoiConvention()).isEqualTo(ECHEC);
    }

    @Test void nePasEffacerUnEchecSmtpParUneSimulation() throws Exception {
        echouer();
        jdbc.update("update candidatures set envoi_simule=false where id=?",id);
        relancer(id).andExpect(status().isConflict());
        assertThat(dossier(id).getStatutEnvoiConvention()).isEqualTo(ECHEC);
    }

    @Test void changementDuDocumentAvantPreparation() throws Exception {
        var a = deposer("Historique.pdf");
        confirmer(id).andExpect(status().isOk());
        deposer("Nouvelle.pdf");
        var t = suivi.reserver(id).orElseThrow();
        assertThat(suivi.preparer(t).orElseThrow().pdf().contenu()).isEqualTo(a);
        suivi.terminer(t,Resultat.SIMULE);
    }
}
