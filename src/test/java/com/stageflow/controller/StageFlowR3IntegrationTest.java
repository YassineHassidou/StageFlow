package com.stageflow.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.stageflow.dto.IdentiteEtudiantRequest;
import com.stageflow.entity.Administrateur;
import com.stageflow.entity.Entreprise;
import com.stageflow.entity.Etudiant;
import com.stageflow.entity.Offre;
import com.stageflow.entity.Role;
import com.stageflow.entity.StatutOffre;
import com.stageflow.entity.Utilisateur;
import com.stageflow.repository.AdministrateurRepository;
import com.stageflow.repository.CandidatureRepository;
import com.stageflow.repository.EntrepriseRepository;
import com.stageflow.repository.EtudiantRepository;
import com.stageflow.repository.OffreRepository;
import com.stageflow.security.JwtService;
import com.stageflow.service.CandidatureService;
import com.stageflow.service.CvStorageService;
import com.stageflow.service.EtudiantProfilService;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ContentDisposition;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.context.WebApplicationContext;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:stageflow_r3_test;MODE=MySQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.sql.init.mode=always",
        "spring.sql.init.encoding=UTF-8",
        "spring.sql.init.schema-locations=classpath:r3-schema-avant-migration.sql,classpath:schema.sql",
        "spring.jpa.hibernate.ddl-auto=update"
})
class StageFlowR3IntegrationTest {
    private static final String PROFIL = "/api/etudiant/profil";
    private static final String MOTIVATION = "Je souhaite approfondir mes compétences Java.";
    private static final IdentiteEtudiantRequest IDENTITE_VIDE =
            new IdentiteEtudiantRequest(null, null, null, null, null, null, null, null, null);

    @TempDir
    static Path uploads;

    @DynamicPropertySource
    static void configurerFichiersDeTest(DynamicPropertyRegistry registry) {
        registry.add("app.upload-dir", () -> uploads.toString());
    }

    @Autowired private WebApplicationContext context;
    @MockitoSpyBean private EtudiantRepository etudiants;
    @Autowired private EntrepriseRepository entreprises;
    @Autowired private AdministrateurRepository administrateurs;
    @Autowired private OffreRepository offres;
    @Autowired private CandidatureRepository candidatures;
    @Autowired private CandidatureService candidatureService;
    @Autowired private EtudiantProfilService profilService;
    @Autowired private CvStorageService stockageCv;
    @Autowired private PlatformTransactionManager transactionManager;
    @Autowired private JwtService jwtService;

    private MockMvc mvc;
    private Etudiant etudiant;
    private Entreprise entreprise;
    private Offre offre;

    @BeforeEach
    void initialiser() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        etudiant = creerEtudiant();
        entreprise = creerEntreprise();
        offre = creerOffre(entreprise);
    }

    @Test
    void litAncienProfilEtAppliqueLesDroits() throws Exception {
        Etudiant ancien = etudiants.findById(-1L).orElseThrow();
        mvc.perform(get(PROFIL).header(HttpHeaders.AUTHORIZATION, bearer(ancien)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nom").value("Profil historique"))
                .andExpect(jsonPath("$.cne").isEmpty())
                .andExpect(jsonPath("$.dateNaissance").isEmpty());
        mvc.perform(get(PROFIL)).andExpect(status().isUnauthorized());
        mvc.perform(get(PROFIL).header(HttpHeaders.AUTHORIZATION, bearer(entreprise)))
                .andExpect(status().isForbidden());
    }

    @Test
    void modifieProgressivementEtConserveLesValeursOmisesNullesOuVides() throws Exception {
        modifierProfil(etudiant, """
                {"nom":" Étudiant ","prenom":"Test","cne":" ab12 ","cni":" xy9 ",
                 "diplomes":" Licence ","province":" Province ","dateNaissance":"2002-03-04"}
                """)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cne").value("AB12"))
                .andExpect(jsonPath("$.cni").value("XY9"))
                .andExpect(jsonPath("$.dateNaissance").value("2002-03-04"));
        modifierProfil(etudiant, """
                {"nom":"Étudiant","prenom":"Test","cne":"ab12","cni":"xy9","ville":" Rabat ",
                 "province":null,"diplomes":"   "}
                """)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cne").value("AB12"))
                .andExpect(jsonPath("$.cni").value("XY9"))
                .andExpect(jsonPath("$.province").value("Province"))
                .andExpect(jsonPath("$.diplomes").value("Licence"))
                .andExpect(jsonPath("$.ville").value("Rabat"))
                .andExpect(jsonPath("$.dateNaissance").value("2002-03-04"));
    }

    @Test
    void identifieLesDeuxConflitsDeProfil() throws Exception {
        Etudiant autre = creerEtudiant();
        autre.setCne("CNE-PRIS");
        autre.setCni("CNI-PRISE");
        etudiants.saveAndFlush(autre);

        modifierProfil(etudiant, """
                {"nom":"Nouveau nom","prenom":"Test","cne":" cne-pris ","cni":"cni-prise"}
                """)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.fieldErrors.cne").value("Ce CNE est déjà utilisé."))
                .andExpect(jsonPath("$.fieldErrors.cni").value("Cette CNI est déjà utilisée."));
        assertEquals("Étudiant", etudiants.findById(etudiant.getId()).orElseThrow().getNom());
    }

    @ParameterizedTest
    @ValueSource(strings = {"cne", "cni"})
    void traduitLeConflitDeBaseLorsqueDeuxRequetesOntPasseLeControleService(String champ) throws Exception {
        Etudiant autre = creerEtudiant();
        String valeur = "COURSE-" + champ;
        CyclicBarrier barriere = new CyclicBarrier(2);
        var controleConcurrent = doAnswer(invocation -> {
            barriere.await(15, TimeUnit.SECONDS);
            return false;
        }).when(etudiants);
        if ("cne".equals(champ)) {
            controleConcurrent.existsByCneAndIdNot(eq(valeur.toUpperCase(java.util.Locale.ROOT)), anyLong());
        } else {
            controleConcurrent.existsByCniAndIdNot(eq(valeur.toUpperCase(java.util.Locale.ROOT)), anyLong());
        }

        String json = """
                {"nom":"Étudiant","prenom":"Test","%s":"%s"}
                """.formatted(champ, valeur);
        var pool = Executors.newFixedThreadPool(2);
        try {
            var premiere = pool.submit(() -> modifierProfil(etudiant, json).andReturn().getResponse());
            var seconde = pool.submit(() -> modifierProfil(autre, json).andReturn().getResponse());
            var reponses = List.of(premiere.get(30, TimeUnit.SECONDS), seconde.get(30, TimeUnit.SECONDS));
            assertEquals(List.of(200, 409), reponses.stream().map(r -> r.getStatus()).sorted().toList());
            String conflit = reponses.stream().filter(r -> r.getStatus() == 409).findFirst().orElseThrow()
                    .getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
            String message = "cne".equals(champ) ? "Ce CNE est déjà utilisé." : "Cette CNI est déjà utilisée.";
            assertEquals(message, com.jayway.jsonpath.JsonPath.read(conflit, "$.fieldErrors." + champ));
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void refuseNaissanceFutureEtFormatInvalide() throws Exception {
        modifierProfil(etudiant, """
                {"nom":"Étudiant","prenom":"Test","dateNaissance":"%s"}
                """.formatted(LocalDate.now().plusDays(1)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.dateNaissance").exists());
        mvc.perform(depot(MOTIVATION, true).param("dateNaissance", "04/03/2002"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.dateNaissance").exists());
    }

    @ParameterizedTest
    @ValueSource(ints = {19, 3001, 0})
    void refuseLesMotivationsHorsBornesApresNormalisation(int longueur) throws Exception {
        mvc.perform(depot(" \t\u00a0" + "a".repeat(longueur) + "\u202f \n", true))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.motivation").exists());
    }

    @ParameterizedTest
    @ValueSource(ints = {20, 3000})
    void accepteLesBornesDeMotivationAvecIdentitePreexistante(int longueur) throws Exception {
        enregistrerIdentiteComplete(etudiant);
        String motivation = "a".repeat(longueur);
        mvc.perform(depot(" \u00a0" + motivation + "\u202f ", true))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.motivation").value(motivation))
                .andExpect(jsonPath("$.statut").value("EN_ATTENTE"));
    }

    @Test
    void refuseUneIdentiteIncompleteEtUneMotivationAbsente() throws Exception {
        mvc.perform(depot(MOTIVATION, true))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.cne").exists())
                .andExpect(jsonPath("$.fieldErrors.dateNaissance").exists());
        mvc.perform(depot(null, true))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.motivation").exists());
        assertTrue(candidatures.findByOffreId(offre.getId()).isEmpty());
    }

    @Test
    void deposeEtMetAJourLeProfilEnUneRequetePuisProtegeLesLectures() throws Exception {
        mvc.perform(depot(MOTIVATION, true)
                        .param("nom", " Nouveau ").param("prenom", " Prénom ")
                        .param("cne", " cne-depot ").param("cni", " cni-depot ")
                        .param("diplomes", " Licence ").param("diplome", "Historique")
                        .param("province", "Province").param("ville", "Rabat")
                        .param("dateNaissance", "2001-12-03").param("lieuNaissance", "Agadir"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.motivation").value(MOTIVATION))
                .andExpect(jsonPath("$.diplome").value("Historique"))
                .andExpect(jsonPath("$.sourceCv").value("CANDIDATURE"))
                .andExpect(jsonPath("$.aCv").value(true))
                .andExpect(jsonPath("$.etudiantNom").value("Nouveau"));
        mvc.perform(get(PROFIL).header(HttpHeaders.AUTHORIZATION, bearer(etudiant)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cne").value("CNE-DEPOT"))
                .andExpect(jsonPath("$.cni").value("CNI-DEPOT"))
                .andExpect(jsonPath("$.diplomes").value("Licence"));
        mvc.perform(get("/api/etudiant/candidatures").header(HttpHeaders.AUTHORIZATION, bearer(etudiant)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].motivation").value(MOTIVATION));
        mvc.perform(get("/api/etudiant/candidatures").header(HttpHeaders.AUTHORIZATION, bearer(creerEtudiant())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());
        mvc.perform(get("/api/entreprise/candidatures").header(HttpHeaders.AUTHORIZATION, bearer(entreprise)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].motivation").value(MOTIVATION))
                .andExpect(jsonPath("$[0].diplome").value("Historique"))
                .andExpect(jsonPath("$[0].diplomes").value("Licence"))
                .andExpect(jsonPath("$[0].cne").doesNotHaveJsonPath())
                .andExpect(jsonPath("$[0].cni").doesNotHaveJsonPath())
                .andExpect(jsonPath("$[0].dateNaissance").doesNotHaveJsonPath())
                .andExpect(jsonPath("$[0].ville").doesNotHaveJsonPath());
        Entreprise autre = creerEntreprise();
        mvc.perform(get("/api/entreprise/candidatures").header(HttpHeaders.AUTHORIZATION, bearer(autre)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());
        mvc.perform(get("/api/entreprise/candidatures").param("offreId", offre.getId().toString())
                        .header(HttpHeaders.AUTHORIZATION, bearer(autre)))
                .andExpect(status().isForbidden());
    }

    @Test
    void refuseUnDepotSansCvEtUnDepotParUneEntreprise() throws Exception {
        mvc.perform(depot(MOTIVATION, false))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.cv").exists());
        mvc.perform(multipart("/api/offres/{id}/candidatures", offre.getId()).file(cv())
                        .header(HttpHeaders.AUTHORIZATION, bearer(entreprise)))
                .andExpect(status().isForbidden());
    }

    @Test
    void utiliseLeCvDuProfilEtResoutSaVersionCouranteAuTelechargementEntreprise() throws Exception {
        enregistrerIdentiteComplete(etudiant);
        byte[] cvInitial = "%PDF-profil-initial".getBytes(java.nio.charset.StandardCharsets.UTF_8);
        profilService.deposerCvProfil(etudiant.getEmail(), fichierProfil("Profil.pdf", cvInitial));

        var depot = mvc.perform(depot(MOTIVATION, false)).andExpect(status().isCreated())
                .andExpect(jsonPath("$.aCv").value(true))
                .andExpect(jsonPath("$.cvNomOriginal").value("Profil.pdf"))
                .andExpect(jsonPath("$.sourceCv").value("PROFIL"))
                .andReturn();
        Number idCandidatureLu = com.jayway.jsonpath.JsonPath.read(
                depot.getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8), "$.id");
        long idCandidature = idCandidatureLu.longValue();

        mvc.perform(get("/api/candidatures/{id}/cv", idCandidature)
                        .header(HttpHeaders.AUTHORIZATION, bearer(entreprise)))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content().bytes(cvInitial))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.header()
                        .string(HttpHeaders.CACHE_CONTROL, "no-store"))
                .andExpect(result -> assertEquals("Profil.pdf", ContentDisposition.parse(
                        result.getResponse().getHeader(HttpHeaders.CONTENT_DISPOSITION)).getFilename()));

        byte[] cvRemplace = "%PDF-profil-remplace".getBytes(java.nio.charset.StandardCharsets.UTF_8);
        profilService.deposerCvProfil(etudiant.getEmail(), fichierProfil("Profil-remplace.pdf", cvRemplace));
        mvc.perform(get("/api/candidatures/{id}/cv", idCandidature)
                        .header(HttpHeaders.AUTHORIZATION, bearer(entreprise)))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content().bytes(cvRemplace))
                .andExpect(result -> assertEquals("Profil-remplace.pdf", ContentDisposition.parse(
                        result.getResponse().getHeader(HttpHeaders.CONTENT_DISPOSITION)).getFilename()));

        mvc.perform(get("/api/entreprise/candidatures").header(HttpHeaders.AUTHORIZATION, bearer(entreprise)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].sourceCv").value("PROFIL"))
                .andExpect(jsonPath("$[0].cvNomOriginal").value("Profil-remplace.pdf"));
    }

    @Test
    void leCvSpecifiqueEstPrioritaireEtNeModifiePasLeProfil() throws Exception {
        enregistrerIdentiteComplete(etudiant);
        byte[] cvProfil = "%PDF-profil".getBytes(java.nio.charset.StandardCharsets.UTF_8);
        profilService.deposerCvProfil(etudiant.getEmail(), fichierProfil("profil.pdf", cvProfil));

        var depot = mvc.perform(depot(MOTIVATION, true)).andExpect(status().isCreated())
                .andExpect(jsonPath("$.aCv").value(true))
                .andExpect(jsonPath("$.cvNomOriginal").value("cv.pdf"))
                .andExpect(jsonPath("$.sourceCv").value("CANDIDATURE"))
                .andReturn();
        Number idCandidatureLu = com.jayway.jsonpath.JsonPath.read(
                depot.getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8), "$.id");
        long idCandidature = idCandidatureLu.longValue();
        byte[] cvProfilApres = Files.readAllBytes(stockageCv.findProfileFile(
                etudiants.findById(etudiant.getId()).orElseThrow().getCvProfilFichier()));
        assertEquals(new String(cvProfil, java.nio.charset.StandardCharsets.UTF_8),
                new String(cvProfilApres, java.nio.charset.StandardCharsets.UTF_8));

        mvc.perform(get("/api/candidatures/{id}/cv", idCandidature)
                        .header(HttpHeaders.AUTHORIZATION, bearer(etudiant)))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content()
                        .bytes("%PDF-exemple".getBytes(java.nio.charset.StandardCharsets.UTF_8)))
                .andExpect(result -> assertEquals("cv.pdf", ContentDisposition.parse(
                        result.getResponse().getHeader(HttpHeaders.CONTENT_DISPOSITION)).getFilename()));
        mvc.perform(get("/api/candidatures/{id}/cv", idCandidature)).andExpect(status().isUnauthorized());

        Administrateur administrateur = new Administrateur();
        initialiserCompte(administrateur, Role.ADMIN);
        administrateur.setNom("Administrateur de test");
        administrateurs.saveAndFlush(administrateur);
        mvc.perform(get("/api/candidatures/{id}/cv", idCandidature)
                        .header(HttpHeaders.AUTHORIZATION, bearer(administrateur)))
                .andExpect(status().isOk());

        Entreprise autre = creerEntreprise();
        mvc.perform(get("/api/candidatures/{id}/cv", idCandidature)
                        .header(HttpHeaders.AUTHORIZATION, bearer(autre)))
                .andExpect(status().isForbidden());
        Etudiant autreEtudiant = creerEtudiant();
        mvc.perform(get("/api/candidatures/{id}/cv", idCandidature)
                        .header(HttpHeaders.AUTHORIZATION, bearer(autreEtudiant)))
                .andExpect(status().isForbidden());
    }

    @Test
    void refuseUnCvSpecifiqueInvalideMemeSiLeProfilEnContientUn() throws Exception {
        enregistrerIdentiteComplete(etudiant);
        profilService.deposerCvProfil(etudiant.getEmail(), fichierProfil("profil.pdf",
                "%PDF-profil".getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        mvc.perform(depot(MOTIVATION, false).file(new MockMultipartFile(
                        "cv", "invalide.pdf", "application/pdf", "texte".getBytes(java.nio.charset.StandardCharsets.UTF_8))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.cv").exists());
        assertEquals("profil.pdf", etudiants.findById(etudiant.getId()).orElseThrow().getCvProfilNomOriginal());
        assertTrue(candidatures.findByOffreId(offre.getId()).isEmpty());
    }

    @Test
    void refuseUnCvSpecifiqueDepassantCinqMoSansRevenirAuProfil() throws Exception {
        enregistrerIdentiteComplete(etudiant);
        profilService.deposerCvProfil(etudiant.getEmail(), fichierProfil("profil.pdf",
                "%PDF-profil".getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        byte[] tropGrand = new byte[5 * 1024 * 1024 + 1];
        System.arraycopy("%PDF-".getBytes(java.nio.charset.StandardCharsets.UTF_8), 0, tropGrand, 0, 5);
        mvc.perform(depot(MOTIVATION, false).file(new MockMultipartFile(
                        "cv", "trop-grand.pdf", "application/pdf", tropGrand)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.cv").exists());
        assertEquals("profil.pdf", etudiants.findById(etudiant.getId()).orElseThrow().getCvProfilNomOriginal());
        assertTrue(candidatures.findByOffreId(offre.getId()).isEmpty());
    }

    @Test
    void ancienneCandidatureSansSourceNeBasculePasVersLeCvDeProfil() throws Exception {
        Etudiant ancien = etudiants.findById(-1L).orElseThrow();
        profilService.deposerCvProfil(ancien.getEmail(), fichierProfil("profil-historique.pdf",
                "%PDF-profil".getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        mvc.perform(get("/api/etudiant/candidatures").header(HttpHeaders.AUTHORIZATION, bearer(ancien)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].aCv").value(false))
                .andExpect(jsonPath("$[0].cvNomOriginal").isEmpty())
                .andExpect(jsonPath("$[0].sourceCv").isEmpty());
        mvc.perform(get("/api/candidatures/-1/cv").header(HttpHeaders.AUTHORIZATION, bearer(ancien)))
                .andExpect(status().isNotFound());
    }

    @Test
    void refuseUnDeuxiemeDepotSansModifierLeProfil() throws Exception {
        enregistrerIdentiteComplete(etudiant);
        mvc.perform(depot(MOTIVATION, true)).andExpect(status().isCreated());
        mvc.perform(depot(MOTIVATION, true).param("ville", "Autre ville"))
                .andExpect(status().isConflict());
        assertEquals(1, candidatures.findByOffreId(offre.getId()).size());
        assertEquals("Rabat", etudiants.findById(etudiant.getId()).orElseThrow().getVille());
    }

    @ParameterizedTest
    @ValueSource(strings = {"fermée", "masquée", "expirée"})
    void conserveLesRefusR1PourLesOffresIndisponibles(String cause) throws Exception {
        switch (cause) {
            case "fermée" -> offre.setStatut(StatutOffre.FERMEE);
            case "masquée" -> offre.setVisible(false);
            case "expirée" -> offre.setDateLimite(LocalDate.now().minusDays(1));
            default -> throw new IllegalArgumentException(cause);
        }
        offres.saveAndFlush(offre);
        mvc.perform(depot(MOTIVATION, true))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("expirée".equals(cause)
                        ? "La date limite de cette offre est dépassée."
                        : "Cette offre n'accepte plus de candidatures"));
    }

    @Test
    void litUneAncienneCandidatureSansMotivation() throws Exception {
        Etudiant ancien = etudiants.findById(-1L).orElseThrow();
        Entreprise proprietaire = entreprises.findById(-2L).orElseThrow();
        mvc.perform(get("/api/etudiant/candidatures").header(HttpHeaders.AUTHORIZATION, bearer(ancien)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(-1))
                .andExpect(jsonPath("$[0].motivation").isEmpty());
        mvc.perform(get("/api/entreprise/candidatures").header(HttpHeaders.AUTHORIZATION, bearer(proprietaire)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].motivation").isEmpty())
                .andExpect(jsonPath("$[0].diplome").value("Diplôme historique"));
    }

    @Test
    void annuleProfilEtCandidatureEtSupprimeUniquementLeNouveauCvAuRollback() throws Exception {
        enregistrerIdentiteComplete(etudiant);
        mvc.perform(depot(MOTIVATION, true)).andExpect(status().isCreated());
        Path dossier = uploads.resolve("cv");
        List<Path> anciens;
        try (var fichiers = Files.list(dossier)) {
            anciens = fichiers.sorted().toList();
        }
        Offre deuxieme = creerOffre(entreprise);
        var transaction = new TransactionTemplate(transactionManager);
        var identite = new IdentiteEtudiantRequest(null, null, null, null, null, null,
                "Ville à annuler", null, null);
        assertThrows(IllegalStateException.class, () -> transaction.executeWithoutResult(statut -> {
            candidatureService.postuler(deuxieme.getId(), etudiant.getEmail(), cv(), null, MOTIVATION, identite);
            throw new IllegalStateException("Échec simulé après l’écriture du CV et le flush SQL");
        }));
        assertTrue(candidatures.findByOffreId(deuxieme.getId()).isEmpty());
        assertEquals("Rabat", etudiants.findById(etudiant.getId()).orElseThrow().getVille());
        try (var fichiers = Files.list(dossier)) {
            assertEquals(anciens, fichiers.sorted().toList());
        }
    }

    @Test
    void annuleLeDepotEtNettoieLeCvQuandLeProfilEntreEnConflitAuFlush() throws Exception {
        enregistrerIdentiteComplete(etudiant);
        Etudiant autre = creerEtudiant();
        autre.setCne("CNE-PRISE-EN-BASE");
        etudiants.saveAndFlush(autre);
        doAnswer(invocation -> false).when(etudiants)
                .existsByCneAndIdNot("CNE-PRISE-EN-BASE", etudiant.getId());
        Path dossier = uploads.resolve("cv");
        Files.createDirectories(dossier);
        List<Path> anciens;
        try (var fichiers = Files.list(dossier)) {
            anciens = fichiers.sorted().toList();
        }
        mvc.perform(depot(MOTIVATION, true).param("cne", autre.getCne()).param("ville", "Ville à annuler"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.fieldErrors.cne").exists());
        Etudiant profil = etudiants.findById(etudiant.getId()).orElseThrow();
        assertEquals(etudiant.getCne(), profil.getCne());
        assertEquals("Rabat", profil.getVille());
        assertTrue(candidatures.findByOffreId(offre.getId()).isEmpty());
        try (var fichiers = Files.list(dossier)) {
            assertEquals(anciens, fichiers.sorted().toList());
        }
    }

    @Test
    void offreR2ResteVisiblePuisMasqueeEtClotureeSelonR1() throws Exception {
        Administrateur admin = new Administrateur();
        initialiserCompte(admin, Role.ADMIN);
        admin.setNom("Administration");
        administrateurs.saveAndFlush(admin);
        String dateLimite = LocalDate.now().plusDays(5).toString();
        mvc.perform(post("/api/offres").header(HttpHeaders.AUTHORIZATION, bearer(entreprise))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"titre":"R2 enrichie","description":"Description R2","duree":2,"secteur":"Java",
                                 "dateLimite":"%s","places":3,"lieu":"Rabat","competences":"Java",
                                 "dateDebut":"2030-01-01","dateFin":"2030-03-01"}
                                """.formatted(dateLimite)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.places").value(3))
                .andExpect(jsonPath("$.dateFin").value("2030-03-01"));
        mvc.perform(get("/api/offres").param("keyword", "R2 enrichie")
                        .header(HttpHeaders.AUTHORIZATION, bearer(etudiant)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].lieu").value("Rabat"))
                .andExpect(jsonPath("$[0].competences").value("Java"));
        mvc.perform(patch("/api/admin/offres/{id}/visibilite", offre.getId())
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.visible").value(false));
        mvc.perform(get("/api/offres/{id}", offre.getId()).header(HttpHeaders.AUTHORIZATION, bearer(etudiant)))
                .andExpect(status().isNotFound());
        mvc.perform(patch("/api/entreprise/offres/{id}/cloturer", offre.getId())
                        .header(HttpHeaders.AUTHORIZATION, bearer(entreprise)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.statut").value("FERMEE"));
    }

    private ResultActions modifierProfil(Etudiant cible, String json) throws Exception {
        return mvc.perform(put(PROFIL).header(HttpHeaders.AUTHORIZATION, bearer(cible))
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private MockMultipartHttpServletRequestBuilder depot(String motivation, boolean avecCv) {
        var requete = multipart("/api/offres/{id}/candidatures", offre.getId());
        requete.header(HttpHeaders.AUTHORIZATION, bearer(etudiant));
        if (avecCv) {
            requete.file(cv());
        }
        if (motivation != null) {
            requete.param("motivation", motivation);
        }
        return requete;
    }

    private MockMultipartFile cv() {
        return new MockMultipartFile("cv", "cv.pdf", "application/pdf",
                "%PDF-exemple".getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }

    private MockMultipartFile fichierProfil(String nom, byte[] contenu) {
        return new MockMultipartFile("cv", nom, "application/pdf", contenu);
    }

    private String bearer(Utilisateur compte) {
        return "Bearer " + jwtService.generateToken(compte);
    }

    private Etudiant creerEtudiant() {
        Etudiant compte = new Etudiant();
        initialiserCompte(compte, Role.ETUDIANT);
        compte.setNom("Étudiant");
        compte.setPrenom("Test");
        return etudiants.saveAndFlush(compte);
    }

    private Entreprise creerEntreprise() {
        Entreprise compte = new Entreprise();
        initialiserCompte(compte, Role.ENTREPRISE);
        compte.setNomEntreprise("Entreprise de test");
        return entreprises.saveAndFlush(compte);
    }

    private void initialiserCompte(Utilisateur compte, Role role) {
        compte.setRole(role);
        compte.setEmail(UUID.randomUUID() + "@example.test");
        compte.setMotDePasse("valeur-inutilisee-par-le-test-jwt");
    }

    private Offre creerOffre(Entreprise proprietaire) {
        Offre nouvelle = new Offre();
        nouvelle.setTitre("Offre de test");
        nouvelle.setDescription("Description");
        nouvelle.setSecteur("Java");
        nouvelle.setDuree(2);
        nouvelle.setDateLimite(LocalDate.now().plusDays(5));
        nouvelle.setEntreprise(proprietaire);
        return offres.saveAndFlush(nouvelle);
    }

    private void enregistrerIdentiteComplete(Etudiant compte) {
        compte.setCne("CNE-" + compte.getId());
        compte.setCni("CNI-" + compte.getId());
        compte.setDiplomes("Licence");
        compte.setProvince("Province");
        compte.setVille("Rabat");
        compte.setDateNaissance(LocalDate.of(2002, 3, 4));
        compte.setLieuNaissance("Agadir");
        etudiants.saveAndFlush(compte);
    }
}
