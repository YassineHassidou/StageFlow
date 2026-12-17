package com.stageflow.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doReturn;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.stageflow.dto.EvaluationResponse;
import com.stageflow.entity.Administrateur;
import com.stageflow.entity.Candidature;
import com.stageflow.entity.Entreprise;
import com.stageflow.entity.Etudiant;
import com.stageflow.entity.Evaluation;
import com.stageflow.entity.Offre;
import com.stageflow.entity.Role;
import com.stageflow.entity.SourceCv;
import com.stageflow.entity.StatutCandidature;
import com.stageflow.entity.StatutOffre;
import com.stageflow.entity.Utilisateur;
import com.stageflow.repository.AdministrateurRepository;
import com.stageflow.repository.CandidatureRepository;
import com.stageflow.repository.EntrepriseRepository;
import com.stageflow.repository.EtudiantRepository;
import com.stageflow.repository.EvaluationRepository;
import com.stageflow.repository.OffreRepository;
import com.stageflow.security.JwtService;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:stageflow_r7_test;MODE=MySQL;DB_CLOSE_DELAY=-1",
        "spring.sql.init.mode=always",
        "spring.sql.init.encoding=UTF-8",
        "spring.sql.init.schema-locations=classpath:r3-schema-avant-migration.sql,"
                + "classpath:r6-schema-avant-evaluation.sql,classpath:schema.sql",
        "spring.jpa.hibernate.ddl-auto=update"
})
class StageFlowR7IntegrationTest {
    private static final String ENTREPRISE = "/api/entreprise/candidatures";
    private static final String ETUDIANT = "/api/etudiant/candidatures";
    private static final String ADMIN = "/api/admin/candidatures";
    private static final String TERMINER = ENTREPRISE + "/{id}/terminer";
    private static final String NOTE_17 = "{\"note\":17}";
    private static final String MOTIVATION = "Je souhaite approfondir mes compétences en Java.";
    private static final byte[] PDF = "%PDF-1.7\nCV synthétique R7".getBytes(StandardCharsets.UTF_8);

    @TempDir static Path uploads;

    @DynamicPropertySource
    static void repertoireFichiers(DynamicPropertyRegistry registry) {
        registry.add("app.upload-dir", uploads::toString);
    }

    @Autowired private WebApplicationContext context;
    @Autowired private ObjectMapper mapper;
    @Autowired private JwtService jwt;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private AdministrateurRepository administrateurs;
    @Autowired private EntrepriseRepository entreprises;
    @Autowired private EtudiantRepository etudiants;
    @Autowired private OffreRepository offres;
    @Autowired private CandidatureRepository candidatures;
    @MockitoSpyBean private EvaluationRepository evaluations;

    private MockMvc mvc;
    private Administrateur admin;
    private Entreprise entreprise;
    private Etudiant etudiant;

    @BeforeEach
    void preparer() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        admin = initialiser(new Administrateur(), Role.ADMIN);
        admin.setNom("Administration de test");
        admin = administrateurs.saveAndFlush(admin);
        entreprise = entreprise();
        etudiant = etudiant();
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 1, 10, 15, 17, 20})
    void accepteLesNotesEntieresDansLesBornesEtUnCommentaireAbsent(int note) throws Exception {
        long id = dossier(offre(entreprise), etudiant, StatutCandidature.EN_COURS).getId();
        terminer(id, entreprise, "{\"note\":" + note + "}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.evaluation.note").value(note));
        assertThat(evaluation(id).getCommentaire()).isNull();
    }

    static Stream<Arguments> notesInvalides() {
        String bornes = "La note doit être comprise entre 0 et 20.";
        String entier = "La note doit être un nombre entier.";
        String obligatoire = "La note est obligatoire.";
        return Stream.of(Arguments.of("{\"note\":-1}", bornes), Arguments.of("{\"note\":21}", bornes),
                Arguments.of("{\"note\":25}", bornes), Arguments.of("{\"note\":2147483648}", bornes),
                Arguments.of("{\"note\":15.5}", entier), Arguments.of("{\"note\":1e1}", entier),
                Arguments.of("{\"note\":[]}", entier), Arguments.of("{\"note\":{}}", entier),
                Arguments.of("{\"note\":15.0}", entier), Arguments.of("{\"note\":\"15\"}", entier),
                Arguments.of("{\"note\":\"\"}", entier), Arguments.of("{\"note\":\"abc\"}", entier),
                Arguments.of("{\"note\":true}", entier), Arguments.of("{}", obligatoire),
                Arguments.of("{\"note\":null}", obligatoire));
    }

    @ParameterizedTest
    @MethodSource("notesInvalides")
    void refuseUneNoteInvalideSansModifierLaCandidature(String corps, String message) throws Exception {
        long id = dossier(offre(entreprise), etudiant, StatutCandidature.EN_COURS).getId();
        terminer(id, entreprise, corps).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.note").value(message));
        verifierEnCoursSansEvaluation(id);
    }

    static Stream<Arguments> commentaires() {
        String longValide = "é".repeat(5000);
        return Stream.of(Arguments.of("null", null), Arguments.of("\"\"", null),
                Arguments.of("\"  \\t \\n \"", null), Arguments.of("\"Étudiant sérieux.\"", "Étudiant sérieux."),
                Arguments.of("\"Très bien\\nDeuxième ligne.\"", "Très bien\nDeuxième ligne."),
                Arguments.of("\"" + longValide + "\"", longValide));
    }

    @ParameterizedTest
    @MethodSource("commentaires")
    void normaliseOuConserveLesCommentairesValides(String commentaireJson, String attendu) throws Exception {
        long id = dossier(offre(entreprise), etudiant, StatutCandidature.EN_COURS).getId();
        terminer(id, entreprise, "{\"note\":17,\"commentaire\":" + commentaireJson + "}")
                .andExpect(status().isOk());
        assertThat(evaluation(id).getCommentaire()).isEqualTo(attendu);
    }

    @Test
    void signaleLesDeuxChampsInvalidesEtRefuseUnCommentaireNonTextuel() throws Exception {
        long id = dossier(offre(entreprise), etudiant, StatutCandidature.EN_COURS).getId();
        terminer(id, entreprise, "{\"commentaire\":\"" + "a".repeat(5001) + "\"}")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.fieldErrors.note").exists())
                .andExpect(jsonPath("$.fieldErrors.commentaire")
                        .value("Le commentaire ne doit pas dépasser 5 000 caractères."));
        terminer(id, entreprise, "{\"note\":17,\"commentaire\":123}").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.commentaire").value("Le commentaire doit être un texte."));
        verifierEnCoursSansEvaluation(id);
    }

    @ParameterizedTest
    @EnumSource(value = StatutCandidature.class, names = "EN_COURS", mode = EnumSource.Mode.EXCLUDE)
    void refuseChaqueStatutIncompatible(StatutCandidature statutInitial) throws Exception {
        long id = dossier(offre(entreprise), etudiant, statutInitial).getId();
        terminer(id, entreprise, NOTE_17).andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(statutInitial == StatutCandidature.TERMINEE
                        ? "Ce stage est déjà terminé." : "Seul un stage en cours peut être évalué."));
        assertThat(candidatures.findById(id).orElseThrow().getStatut()).isEqualTo(statutInitial);
        assertThat(evaluations.existsByCandidatureId(id)).isFalse();
    }

    @Test
    void controleIdentiteRoleProprieteCompteActifEtExistence() throws Exception {
        long id = dossier(offre(entreprise), etudiant, StatutCandidature.EN_COURS).getId();
        terminer(id, entreprise(), NOTE_17).andExpect(status().isForbidden());
        terminer(id, etudiant, NOTE_17).andExpect(status().isForbidden());
        terminer(id, admin, NOTE_17).andExpect(status().isForbidden());
        terminer(id, null, NOTE_17).andExpect(status().isUnauthorized());
        mvc.perform(post(TERMINER, id).header(HttpHeaders.AUTHORIZATION, "Bearer invalide")
                        .contentType(MediaType.APPLICATION_JSON).content(NOTE_17))
                .andExpect(status().isUnauthorized());
        terminer(-999L, entreprise, NOTE_17).andExpect(status().isNotFound());
        String ancienJeton = bearer(entreprise);
        mvc.perform(put("/api/admin/utilisateurs/{id}/bloquer", entreprise.getId())
                .header(HttpHeaders.AUTHORIZATION, bearer(admin))).andExpect(status().isOk());
        mvc.perform(post(TERMINER, id).header(HttpHeaders.AUTHORIZATION, ancienJeton)
                .contentType(MediaType.APPLICATION_JSON).content(NOTE_17)).andExpect(status().isUnauthorized());
        mvc.perform(get(ENTREPRISE).header(HttpHeaders.AUTHORIZATION, ancienJeton))
                .andExpect(status().isUnauthorized());
        verifierEnCoursSansEvaluation(id);
    }

    @ParameterizedTest
    @EnumSource(SourceCv.class)
    void parcoursCompletConserveLeDossierLesFichiersLaCapaciteEtLaConfidentialite(SourceCv source) throws Exception {
        ConventionTestPdf.deposer(mvc, bearer(admin));
        Offre offre = offre(entreprise);
        Etudiant tiers = etudiant();
        Entreprise autreEntreprise = entreprise();
        mvc.perform(multipart("/api/etudiant/profil/cv").file(cv("profil.pdf"))
                .header(HttpHeaders.AUTHORIZATION, bearer(etudiant))).andExpect(status().is2xxSuccessful());

        var depot = multipart("/api/offres/{id}/candidatures", offre.getId());
        if (source == SourceCv.CANDIDATURE) {
            depot.file(cv("stage.pdf"));
        }
        String corps = mvc.perform(depot.header(HttpHeaders.AUTHORIZATION, bearer(etudiant))
                        .param("motivation", MOTIVATION).param("prenom", "Camille").param("nom", "Dupont")
                        .param("cne", "CNE-R7-" + etudiant.getId()).param("cni", "CNI-R7-" + etudiant.getId())
                        .param("diplomes", "Licence").param("province", "Rabat").param("ville", "Rabat")
                        .param("dateNaissance", "2000-01-01").param("lieuNaissance", "Rabat"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        long id = mapper.readTree(corps).get("id").longValue();
        mvc.perform(put("/api/candidatures/{id}/accepter", id).header(HttpHeaders.AUTHORIZATION, bearer(entreprise)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.statut").value("ACCEPTEE"));
        mvc.perform(put(ADMIN + "/{id}/confirmer", id).header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.statut").value("EN_COURS"));
        Candidature avant = candidatures.findById(id).orElseThrow();
        Etudiant profilAvant = etudiants.findById(etudiant.getId()).orElseThrow();
        long attente = dossier(offre, tiers, StatutCandidature.EN_ATTENTE).getId();
        mvc.perform(get(ENTREPRISE).param("statut", "EN_COURS").header(HttpHeaders.AUTHORIZATION, bearer(entreprise)))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].id").value((int) id));

        terminer(id, entreprise, """
                {"note":17,"commentaire":"Très bonne implication.","dateEvaluation":"1900-01-01T00:00:00",
                 "dateFinReelle":"1900-01-01","statut":"REFUSEE","entrepriseId":999,"etudiantId":999}
                """).andExpect(status().isOk()).andExpect(jsonPath("$.statut").value("TERMINEE"))
                .andExpect(jsonPath("$.evaluation.note").value(17))
                .andExpect(jsonPath("$.evaluation.commentaire").value("Très bonne implication."))
                .andExpect(jsonPath("$.placesAttribuees").value(1)).andExpect(jsonPath("$.placesRestantes").value(0))
                .andExpect(jsonPath("$.dateFin").value(offre.getDateFin().toString()))
                .andExpect(jsonPath("$.sourceCv").value(source.name())).andExpect(jsonPath("$.motivation").value(MOTIVATION));
        Evaluation evaluation = evaluation(id);
        assertThat(evaluation.getDateEvaluation()).isAfterOrEqualTo(avant.getDateConfirmation())
                .isBeforeOrEqualTo(LocalDateTime.now());
        Candidature apres = candidatures.findById(id).orElseThrow();
        assertThat(apres.getDateConfirmation()).isEqualTo(avant.getDateConfirmation());
        assertThat(apres.getDateFinReelle()).isEqualTo(evaluation.getDateEvaluation().toLocalDate())
                .isBefore(offre.getDateFin());
        assertThat(apres.getCvFichier()).isEqualTo(avant.getCvFichier());
        assertThat(etudiants.findById(etudiant.getId()).orElseThrow().getCvProfilFichier())
                .isEqualTo(profilAvant.getCvProfilFichier());
        assertThat(nombreEvaluations(id)).isEqualTo(1);
        // Lire les deux arbres depuis du JSON pour comparer les mêmes types numériques (id Long).
        var attendu = mapper.readTree(mapper.writeValueAsBytes(EvaluationResponse.from(evaluation)));
        for (String route : List.of(ETUDIANT, ENTREPRISE, ADMIN)) {
            Utilisateur lecteur = route.equals(ETUDIANT) ? etudiant : route.equals(ENTREPRISE) ? entreprise : admin;
            String liste = mvc.perform(get(route).param("statut", "TERMINEE")
                            .header(HttpHeaders.AUTHORIZATION, bearer(lecteur))).andExpect(status().isOk())
                    .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
            var dossier = mapper.readTree(liste).valueStream().filter(item -> item.get("id").longValue() == id)
                    .findFirst().orElseThrow();
            assertThat(dossier.path("dateFinReelle").asString()).isEqualTo(apres.getDateFinReelle().toString());
            assertThat(dossier.path("evaluation")).isEqualTo(attendu);
        }
        mvc.perform(get(ENTREPRISE).param("statut", "TERMINEE").param("offreId", offre.getId().toString())
                        .header(HttpHeaders.AUTHORIZATION, bearer(entreprise)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].evaluation.note").value(17))
                .andExpect(jsonPath("$[0].cne").doesNotHaveJsonPath()).andExpect(jsonPath("$[0].cni").doesNotHaveJsonPath());
        mvc.perform(get(ETUDIANT).param("statut", "TERMINEE").header(HttpHeaders.AUTHORIZATION, bearer(tiers)))
                .andExpect(status().isOk()).andExpect(content().json("[]"));
        mvc.perform(get(ENTREPRISE).param("statut", "TERMINEE").header(HttpHeaders.AUTHORIZATION, bearer(autreEntreprise)))
                .andExpect(status().isOk()).andExpect(content().json("[]"));
        mvc.perform(get(ENTREPRISE).param("offreId", offre.getId().toString())
                .header(HttpHeaders.AUTHORIZATION, bearer(autreEntreprise))).andExpect(status().isForbidden());
        mvc.perform(get("/api/offres/{id}", offre.getId()).header(HttpHeaders.AUTHORIZATION, bearer(etudiant)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.evaluation").doesNotHaveJsonPath())
                .andExpect(jsonPath("$.placesRestantes").value(0));
        mvc.perform(get("/api/candidatures/{id}/cv", id).header(HttpHeaders.AUTHORIZATION, bearer(entreprise)))
                .andExpect(status().isOk()).andExpect(content().bytes(PDF));
        mvc.perform(get("/api/etudiant/profil/cv").header(HttpHeaders.AUTHORIZATION, bearer(etudiant)))
                .andExpect(status().isOk()).andExpect(content().bytes(PDF));
        mvc.perform(put("/api/candidatures/{id}/accepter", attente)
                .header(HttpHeaders.AUTHORIZATION, bearer(entreprise))).andExpect(status().isConflict());
        mvc.perform(put(ADMIN + "/{id}/confirmer", id)
                .header(HttpHeaders.AUTHORIZATION, bearer(admin))).andExpect(status().isConflict());
        terminer(id, entreprise, "{\"note\":1}").andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Ce stage a déjà été évalué."));
        assertThat(evaluation(id).getNote()).isEqualTo(17);
    }

    @Test
    void termineUneOffreClotureeMasqueeEtHorsDelai() throws Exception {
        Offre offre = offre(entreprise);
        long id = dossier(offre, etudiant, StatutCandidature.EN_COURS).getId();
        offre.setDateLimite(LocalDate.now().minusDays(1));
        offres.saveAndFlush(offre);
        mvc.perform(patch("/api/entreprise/offres/{id}/cloturer", offre.getId())
                .header(HttpHeaders.AUTHORIZATION, bearer(entreprise))).andExpect(status().isOk());
        mvc.perform(patch("/api/admin/offres/{id}/visibilite", offre.getId())
                .header(HttpHeaders.AUTHORIZATION, bearer(admin))).andExpect(status().isOk());
        terminer(id, entreprise, NOTE_17).andExpect(status().isOk())
                .andExpect(jsonPath("$.statut").value("TERMINEE"));
    }

    @Test
    void conserveLesPlacesAvecDesDossiersAcceptesEnCoursEtTermines() throws Exception {
        Offre offre = offre(entreprise);
        offre.setPlaces(3);
        offres.saveAndFlush(offre);
        dossier(offre, etudiant(), StatutCandidature.ACCEPTEE);
        long termine = dossier(offre, etudiant, StatutCandidature.EN_COURS).getId();
        long enCours = dossier(offre, etudiant(), StatutCandidature.EN_COURS).getId();
        mvc.perform(get(ENTREPRISE).param("offreId", offre.getId().toString()).param("statut", "EN_COURS")
                        .header(HttpHeaders.AUTHORIZATION, bearer(entreprise)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].placesAttribuees").value(3));
        terminer(termine, entreprise, NOTE_17).andExpect(status().isOk())
                .andExpect(jsonPath("$.placesAttribuees").value(3)).andExpect(jsonPath("$.placesRestantes").value(0));
        mvc.perform(get(ENTREPRISE).param("offreId", offre.getId().toString()).param("statut", "EN_COURS")
                        .header(HttpHeaders.AUTHORIZATION, bearer(entreprise)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value((int) enCours))
                .andExpect(jsonPath("$[0].placesAttribuees").value(3));
    }

    @Test
    void exigeUnCorpsJsonLisible() throws Exception {
        long id = dossier(offre(entreprise), etudiant, StatutCandidature.EN_COURS).getId();
        terminer(id, entreprise, "").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Le corps JSON est absent ou mal formé."));
        terminer(id, entreprise, "{").andExpect(status().isBadRequest());
        mvc.perform(post(TERMINER, id).header(HttpHeaders.AUTHORIZATION, bearer(entreprise))
                        .contentType(MediaType.TEXT_PLAIN).content(NOTE_17))
                .andExpect(status().isUnsupportedMediaType()).andExpect(jsonPath("$.message")
                        .value("L’évaluation doit être envoyée dans une requête application/json."));
        verifierEnCoursSansEvaluation(id);
    }

    @Test
    void deuxSoumissionsConcurrentesGardentUniquementLaReponseGagnante() throws Exception {
        long id = dossier(offre(entreprise), etudiant, StatutCandidature.EN_COURS).getId();
        var pool = Executors.newFixedThreadPool(2);
        var depart = new CyclicBarrier(2);
        try {
            var premiere = pool.submit(() -> terminerEnParallele(depart, id, 17));
            var seconde = pool.submit(() -> terminerEnParallele(depart, id, 11));
            int resultatA = premiere.get(20, TimeUnit.SECONDS);
            int resultatB = seconde.get(20, TimeUnit.SECONDS);
            assertThat(List.of(resultatA, resultatB)).containsExactlyInAnyOrder(200, 409);
            assertThat(evaluation(id).getNote()).isEqualTo(resultatA == 200 ? 17 : 11);
            assertThat(nombreEvaluations(id)).isEqualTo(1);
            assertThat(candidatures.findById(id).orElseThrow().getStatut()).isEqualTo(StatutCandidature.TERMINEE);
        } finally {
            pool.shutdownNow();
        }
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void annuleLesDeuxEcrituresSiLaBaseRefuseUneEcriture(boolean refuserEvaluation) {
        long id = dossier(offre(entreprise), etudiant, StatutCandidature.EN_COURS).getId();
        String table = refuserEvaluation ? "evaluations" : "candidatures";
        String condition = refuserEvaluation ? "candidature_id <> " + id
                : "id <> " + id + " OR statut <> 'TERMINEE'";
        jdbc.execute("ALTER TABLE " + table + " ADD CONSTRAINT test_r7_ecriture CHECK (" + condition + ")");
        try {
            assertThatThrownBy(() -> terminer(id, entreprise, NOTE_17))
                    .hasRootCauseInstanceOf(java.sql.SQLException.class);
            verifierEnCoursSansEvaluation(id);
        } finally {
            jdbc.execute("ALTER TABLE " + table + " DROP CONSTRAINT test_r7_ecriture");
        }
    }

    @Test
    void uniciteEnBaseRenvoie409MemeSiLeControleApplicatifNeVoitPasLeDoublon() throws Exception {
        Candidature candidature = dossier(offre(entreprise), etudiant, StatutCandidature.EN_COURS);
        long id = candidature.getId();
        Evaluation preexistante = new Evaluation();
        preexistante.setCandidature(candidature);
        preexistante.setNote(10);
        preexistante.setDateEvaluation(LocalDateTime.now());
        evaluations.saveAndFlush(preexistante);

        terminer(id, entreprise, NOTE_17).andExpect(status().isConflict());
        doReturn(false).when(evaluations).existsByCandidatureId(id);
        terminer(id, entreprise, NOTE_17).andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Ce stage a déjà été évalué."));
        assertThat(nombreEvaluations(id)).isEqualTo(1);
        assertThat(evaluation(id).getNote()).isEqualTo(10);
        assertThat(candidatures.findById(id).orElseThrow().getStatut()).isEqualTo(StatutCandidature.EN_COURS);
        assertThatThrownBy(() -> jdbc.update("UPDATE evaluations SET candidature_id = -999 WHERE id = ?",
                preexistante.getId())).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void conserveLesDossiersDuSchemaR6EtPermetDeTerminerUnStageSansDatesPrevues() throws Exception {
        long[] ids = {-1, -2, -3, -4, -5};
        StatutCandidature[] statuts = {StatutCandidature.EN_ATTENTE, StatutCandidature.ACCEPTEE,
                StatutCandidature.REFUSEE, StatutCandidature.EN_COURS, StatutCandidature.TERMINEE};
        for (int index = 0; index < ids.length; index++) {
            assertThat(candidatures.findById(ids[index]).orElseThrow().getStatut()).isEqualTo(statuts[index]);
            assertThat(nombreEvaluations(ids[index])).isZero();
        }
        Etudiant historique = etudiants.findById(-1L).orElseThrow();
        assertThat(historique.getCvProfilFichier()).isEqualTo("r6-profil.pdf");
        assertThat(candidatures.findById(-2L).orElseThrow().getCvFichier()).isEqualTo("r6-stage.pdf");
        assertThat(candidatures.findById(-1L).orElseThrow().getSourceCv()).isEqualTo(SourceCv.PROFIL);
        mvc.perform(get(ETUDIANT).param("statut", "TERMINEE").header(HttpHeaders.AUTHORIZATION, bearer(historique)))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].id").value(-5))
                .andExpect(jsonPath("$[0].evaluation").hasJsonPath()).andExpect(jsonPath("$[0].evaluation").isEmpty())
                .andExpect(jsonPath("$[0].dateFinReelle").isEmpty());
        terminer(-4, entreprises.findById(-2L).orElseThrow(), NOTE_17).andExpect(status().isOk())
                .andExpect(jsonPath("$.dateDebut").isEmpty()).andExpect(jsonPath("$.dateFin").isEmpty())
                .andExpect(jsonPath("$.dateConfirmation").value("2026-01-03T10:00:00"));
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void suppressionAutoriseeRetireUniquementLesEvaluationsConcernees(boolean supprimerEtudiant) throws Exception {
        long concerne = dossier(offre(entreprise), etudiant, StatutCandidature.EN_COURS).getId();
        Entreprise entrepriseTierce = entreprise();
        long tiers = dossier(offre(entrepriseTierce), etudiant(), StatutCandidature.EN_COURS).getId();
        terminer(concerne, entreprise, NOTE_17).andExpect(status().isOk());
        terminer(tiers, entrepriseTierce, NOTE_17).andExpect(status().isOk());
        mvc.perform(delete("/api/admin/utilisateurs/{id}", supprimerEtudiant ? etudiant.getId() : entreprise.getId())
                .header(HttpHeaders.AUTHORIZATION, bearer(admin))).andExpect(status().isNoContent());
        assertThat(candidatures.findById(concerne)).isEmpty();
        assertThat(nombreEvaluations(concerne)).isZero();
        assertThat(nombreEvaluations(tiers)).isEqualTo(1);
    }

    private int terminerEnParallele(CyclicBarrier depart, long id, int note) throws Exception {
        depart.await(10, TimeUnit.SECONDS);
        return terminer(id, entreprise, "{\"note\":" + note + "}").andReturn().getResponse().getStatus();
    }

    private ResultActions terminer(long id, Utilisateur auteur, String corps) throws Exception {
        var requete = post(TERMINER, id).contentType(MediaType.APPLICATION_JSON).content(corps);
        if (auteur != null) {
            requete.header(HttpHeaders.AUTHORIZATION, bearer(auteur));
        }
        return mvc.perform(requete);
    }

    private void verifierEnCoursSansEvaluation(long id) {
        Candidature candidature = candidatures.findById(id).orElseThrow();
        assertThat(candidature.getStatut()).isEqualTo(StatutCandidature.EN_COURS);
        assertThat(candidature.getDateFinReelle()).isNull();
        assertThat(nombreEvaluations(id)).isZero();
    }

    private int nombreEvaluations(long id) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM evaluations WHERE candidature_id = ?", Integer.class, id);
    }

    private Evaluation evaluation(long id) {
        return evaluations.findByCandidatureId(id).orElseThrow();
    }

    private Offre offre(Entreprise proprietaire) {
        Offre offre = new Offre();
        offre.setTitre("Offre R7");
        offre.setDescription("Offre synthétique pour les tests.");
        offre.setDuree(3);
        offre.setSecteur("Java");
        offre.setPlaces(1);
        offre.setStatut(StatutOffre.OUVERTE);
        offre.setVisible(true);
        offre.setDateLimite(LocalDate.now().plusDays(3));
        offre.setDateDebut(LocalDate.now().plusDays(5));
        offre.setDateFin(LocalDate.now().plusMonths(3));
        offre.setEntreprise(proprietaire);
        return offres.saveAndFlush(offre);
    }

    private Candidature dossier(Offre offre, Etudiant candidat, StatutCandidature statut) {
        Candidature candidature = new Candidature();
        candidature.setEtudiant(candidat);
        candidature.setOffre(offre);
        candidature.setStatut(statut);
        return candidatures.saveAndFlush(candidature);
    }

    private Etudiant etudiant() {
        Etudiant candidat = initialiser(new Etudiant(), Role.ETUDIANT);
        candidat.setNom("Dupont");
        candidat.setPrenom("Camille");
        return etudiants.saveAndFlush(candidat);
    }

    private Entreprise entreprise() {
        Entreprise proprietaire = initialiser(new Entreprise(), Role.ENTREPRISE);
        proprietaire.setNomEntreprise("Entreprise de test");
        return entreprises.saveAndFlush(proprietaire);
    }

    private static <T extends Utilisateur> T initialiser(T utilisateur, Role role) {
        utilisateur.setEmail(UUID.randomUUID() + "@example.test");
        utilisateur.setRole(role);
        utilisateur.setMotDePasse("inutilise-par-le-test");
        utilisateur.setActif(true);
        return utilisateur;
    }

    private String bearer(Utilisateur utilisateur) {
        return "Bearer " + jwt.generateToken(utilisateur);
    }

    private static MockMultipartFile cv(String nom) {
        return new MockMultipartFile("cv", nom, "application/pdf", PDF);
    }
}
