package com.stageflow.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.stageflow.entity.Administrateur;
import com.stageflow.entity.Candidature;
import com.stageflow.entity.Entreprise;
import com.stageflow.entity.Etudiant;
import com.stageflow.entity.Offre;
import com.stageflow.entity.Role;
import com.stageflow.entity.StatutCandidature;
import com.stageflow.entity.StatutOffre;
import com.stageflow.entity.Utilisateur;
import com.stageflow.repository.AdministrateurRepository;
import com.stageflow.repository.CandidatureRepository;
import com.stageflow.repository.EntrepriseRepository;
import com.stageflow.repository.EtudiantRepository;
import com.stageflow.repository.OffreRepository;
import com.stageflow.security.JwtService;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:stageflow_r6_test;MODE=MySQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.sql.init.mode=always",
        "spring.sql.init.encoding=UTF-8",
        "spring.sql.init.schema-locations=classpath:r3-schema-avant-migration.sql,classpath:schema.sql",
        "spring.jpa.hibernate.ddl-auto=update"
})
class StageFlowR6IntegrationTest {
    private static final String CANDIDATURES = "/api/candidatures/";

    @TempDir
    static java.nio.file.Path uploads;

    @DynamicPropertySource
    static void repertoireFichiers(DynamicPropertyRegistry registry) {
        registry.add("app.upload-dir", uploads::toString);
    }

    @Autowired private WebApplicationContext context;
    @Autowired private EtudiantRepository etudiants;
    @Autowired private EntrepriseRepository entreprises;
    @Autowired private AdministrateurRepository administrateurs;
    @Autowired private OffreRepository offres;
    @Autowired private CandidatureRepository candidatures;
    @Autowired private JwtService jwtService;
    @Autowired private JdbcTemplate jdbc;

    private MockMvc mvc;
    private Entreprise entreprise;
    private Administrateur admin;

    @BeforeEach
    void preparer() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        entreprise = creerEntreprise();
        admin = creerAdmin();
    }

    @Test
    void accepteEtRefuseUniquementUneCandidatureEnAttente() throws Exception {
        Offre offre = creerOffre(2);
        Candidature acceptee = creerCandidature(offre, StatutCandidature.EN_ATTENTE);
        mvc.perform(put(CANDIDATURES + acceptee.getId() + "/accepter").header(HttpHeaders.AUTHORIZATION, bearer(entreprise)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.statut").value("ACCEPTEE"))
                .andExpect(jsonPath("$.places").value(2))
                .andExpect(jsonPath("$.placesAttribuees").value(1))
                .andExpect(jsonPath("$.placesRestantes").value(1))
                .andExpect(jsonPath("$.dateConfirmation").isEmpty());
        mvc.perform(put(CANDIDATURES + acceptee.getId() + "/accepter").header(HttpHeaders.AUTHORIZATION, bearer(entreprise)))
                .andExpect(status().isConflict());
        mvc.perform(put(CANDIDATURES + acceptee.getId() + "/refuser").header(HttpHeaders.AUTHORIZATION, bearer(entreprise)))
                .andExpect(status().isConflict());

        Candidature refusee = creerCandidature(offre, StatutCandidature.EN_ATTENTE);
        mvc.perform(put(CANDIDATURES + refusee.getId() + "/refuser").header(HttpHeaders.AUTHORIZATION, bearer(entreprise)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.statut").value("REFUSEE"));
        mvc.perform(put(CANDIDATURES + refusee.getId() + "/accepter").header(HttpHeaders.AUTHORIZATION, bearer(entreprise)))
                .andExpect(status().isConflict());
    }

    @Test
    void verifieLesPlacesEtLesFiltresDansLesTroisEspaces() throws Exception {
        Offre offre = creerOffre(3);
        Etudiant candidatStages = creerEtudiant();
        creerCandidature(offre, StatutCandidature.ACCEPTEE);
        creerCandidature(offre, StatutCandidature.EN_COURS);
        creerCandidature(offre, StatutCandidature.TERMINEE);
        creerCandidature(offre, StatutCandidature.EN_ATTENTE);
        creerCandidature(offre, StatutCandidature.REFUSEE);
        creerCandidature(offre, StatutCandidature.EN_ATTENTE, candidatStages);

        MvcResult offresEntreprise = mvc.perform(get("/api/entreprise/offres")
                        .header(HttpHeaders.AUTHORIZATION, bearer(entreprise)))
                .andExpect(status().isOk()).andReturn();
        Map<String, Object> offreEntreprise = trouverObjet(offresEntreprise, "id", offre.getId());
        assertEquals(3L, ((Number) offreEntreprise.get("placesAttribuees")).longValue());
        assertEquals(0L, ((Number) offreEntreprise.get("placesRestantes")).longValue());
        MvcResult offresAdmin = mvc.perform(get("/api/admin/offres").header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isOk()).andReturn();
        assertEquals(3L, ((Number) trouverObjet(offresAdmin, "id", offre.getId())
                .get("placesAttribuees")).longValue());
        MvcResult listeAdmin = mvc.perform(get("/api/admin/candidatures").param("statut", "TERMINEE")
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isOk()).andReturn();
        assertEquals("TERMINEE", trouverObjet(listeAdmin, "offreId", offre.getId()).get("statut"));
        mvc.perform(get("/api/admin/candidatures").param("statut", "INCONNU")
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Le filtre statut est invalide."));
        mvc.perform(get("/api/entreprise/candidatures").param("offreId", offre.getId().toString())
                        .param("statut", "EN_COURS").header(HttpHeaders.AUTHORIZATION, bearer(entreprise)))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].statut").value("EN_COURS"))
                .andExpect(jsonPath("$[0].placesAttribuees").value(3));
        mvc.perform(get("/api/etudiant/candidatures").param("statut", "EN_ATTENTE")
                        .header(HttpHeaders.AUTHORIZATION, bearer(candidatStages)))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].statut").value("EN_ATTENTE"));

        Candidature attente = candidatures.findByOffreId(offre.getId()).stream()
                .filter(c -> c.getStatut() == StatutCandidature.EN_ATTENTE).findFirst().orElseThrow();
        mvc.perform(put(CANDIDATURES + attente.getId() + "/accepter")
                        .header(HttpHeaders.AUTHORIZATION, bearer(entreprise)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Toutes les places de cette offre sont déjà attribuées."));
    }

    @Test
    void confirmeUniquementLesCandidaturesAccepteesMemeApresCloture() throws Exception {
        ConventionTestPdf.deposer(mvc, bearer(admin));
        Offre offre = creerOffre(1);
        Candidature candidature = creerCandidature(offre, StatutCandidature.ACCEPTEE);
        offre.setStatut(StatutOffre.FERMEE);
        offres.saveAndFlush(offre);
        mvc.perform(put("/api/admin/candidatures/{id}/confirmer", candidature.getId())
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.statut").value("EN_COURS"))
                .andExpect(jsonPath("$.dateConfirmation").isNotEmpty())
                .andExpect(jsonPath("$.placesAttribuees").value(1))
                .andExpect(jsonPath("$.placesRestantes").value(0));
        mvc.perform(put("/api/admin/candidatures/{id}/confirmer", candidature.getId())
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isConflict());
        mvc.perform(put("/api/admin/candidatures/{id}/confirmer", candidature.getId())
                        .header(HttpHeaders.AUTHORIZATION, bearer(entreprise)))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/entreprise/candidatures").param("statut", "EN_COURS")
                        .header(HttpHeaders.AUTHORIZATION, bearer(entreprise)))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].dateConfirmation").isNotEmpty());
    }

    @Test
    void refuseAcceptationSurOffreFermeeMaisAutoriseLeRefus() throws Exception {
        Offre offre = creerOffre(1);
        offre.setStatut(StatutOffre.FERMEE);
        offres.saveAndFlush(offre);
        Candidature attente = creerCandidature(offre, StatutCandidature.EN_ATTENTE);
        mvc.perform(put(CANDIDATURES + attente.getId() + "/accepter").header(HttpHeaders.AUTHORIZATION, bearer(entreprise)))
                .andExpect(status().isConflict());
        mvc.perform(put(CANDIDATURES + attente.getId() + "/refuser").header(HttpHeaders.AUTHORIZATION, bearer(entreprise)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.statut").value("REFUSEE"));
    }

    @Test
    void interditDeReduireLaCapaciteSousLeNombreAttribueEtAutoriseLesAutresModifications() throws Exception {
        Offre offre = creerOffre(5);
        creerCandidature(offre, StatutCandidature.ACCEPTEE);
        creerCandidature(offre, StatutCandidature.EN_COURS);
        creerCandidature(offre, StatutCandidature.TERMINEE);
        mvc.perform(put("/api/offres/{id}", offre.getId()).header(HttpHeaders.AUTHORIZATION, bearer(entreprise))
                        .contentType(MediaType.APPLICATION_JSON).content(corpsOffre(2)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.fieldErrors.places").value("Cette offre possède déjà 3 places attribuées."));
        mvc.perform(put("/api/offres/{id}", offre.getId()).header(HttpHeaders.AUTHORIZATION, bearer(entreprise))
                        .contentType(MediaType.APPLICATION_JSON).content(corpsOffre(3)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.places").value(3))
                .andExpect(jsonPath("$.placesAttribuees").value(3)).andExpect(jsonPath("$.placesRestantes").value(0));
        mvc.perform(put("/api/offres/{id}", offre.getId()).header(HttpHeaders.AUTHORIZATION, bearer(entreprise))
                        .contentType(MediaType.APPLICATION_JSON).content(corpsOffreSansPlaces("Titre mis à jour")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.titre").value("Titre mis à jour"));
    }

    @Test
    void migreLesAnciensStatutsSansPerdreLesLignesEtPermetLesNouveauxStatuts() {
        Candidature historique = candidatures.findById(-1L).orElseThrow();
        assertEquals(StatutCandidature.EN_ATTENTE, historique.getStatut());
        Offre offre = creerOffre(2);
        Candidature enCours = creerCandidature(offre, StatutCandidature.EN_COURS);
        Candidature terminee = creerCandidature(offre, StatutCandidature.TERMINEE);
        assertEquals(StatutCandidature.EN_COURS, candidatures.findById(enCours.getId()).orElseThrow().getStatut());
        assertEquals(StatutCandidature.TERMINEE, candidatures.findById(terminee.getId()).orElseThrow().getStatut());
        assertEquals(1, jdbc.queryForObject(
                "select count(*) from candidatures where id = -1 and statut = 'EN_ATTENTE'", Integer.class));
    }

    @Test
    void offreHistoriqueSansPlacesUtiliseLaCapaciteParDefautUne() throws Exception {
        Offre offre = creerOffre(1);
        jdbc.update("update offres set places = null where id = ?", offre.getId());
        Offre ancienne = offres.findById(offre.getId()).orElseThrow();
        Candidature candidature = creerCandidature(ancienne, StatutCandidature.EN_ATTENTE);
        mvc.perform(put(CANDIDATURES + candidature.getId() + "/accepter")
                        .header(HttpHeaders.AUTHORIZATION, bearer(entreprise)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.places").value(1));
    }

    @Test
    void deuxAcceptationsConcurrentesNeDepassentPasLaDernierePlace() throws Exception {
        Offre offre = creerOffre(1);
        Candidature a = creerCandidature(offre, StatutCandidature.EN_ATTENTE);
        Candidature b = creerCandidature(offre, StatutCandidature.EN_ATTENTE);
        List<Integer> statuts = executerEnParallele(
                () -> accepter(a.getId()), () -> accepter(b.getId()));
        assertEquals(List.of(200, 409), statuts.stream().sorted().toList());
        assertEquals(1L, candidatures.countByOffreIdAndStatutIn(offre.getId(),
                List.of(StatutCandidature.ACCEPTEE, StatutCandidature.EN_COURS, StatutCandidature.TERMINEE)));
        assertEquals(1, candidatures.findByOffreId(offre.getId()).stream()
                .filter(c -> c.getStatut() == StatutCandidature.EN_ATTENTE).count());
    }

    @Test
    void deuxAcceptationsConcurrentesDeLaMemeCandidatureNeFontQuUneTransition() throws Exception {
        Offre offre = creerOffre(1);
        Candidature candidature = creerCandidature(offre, StatutCandidature.EN_ATTENTE);
        List<Integer> statuts = executerEnParallele(
                () -> accepter(candidature.getId()), () -> accepter(candidature.getId()));
        assertEquals(List.of(200, 409), statuts.stream().sorted().toList());
        assertEquals(1L, candidatures.countByOffreIdAndStatutIn(offre.getId(),
                List.of(StatutCandidature.ACCEPTEE, StatutCandidature.EN_COURS, StatutCandidature.TERMINEE)));
    }

    @Test
    void acceptationEtRefusSimultanesNeProduisentQuUneTransition() throws Exception {
        Offre offre = creerOffre(1);
        Candidature candidature = creerCandidature(offre, StatutCandidature.EN_ATTENTE);
        List<Integer> statuts = executerEnParallele(
                () -> accepter(candidature.getId()), () -> refuser(candidature.getId()));
        assertEquals(List.of(200, 409), statuts.stream().sorted().toList());
        StatutCandidature finalStatut = candidatures.findById(candidature.getId()).orElseThrow().getStatut();
        assertTrue(finalStatut == StatutCandidature.ACCEPTEE || finalStatut == StatutCandidature.REFUSEE);
    }

    @Test
    void deuxConfirmationsAdminConsecutivesSousConcurrenceNeFontQuUneTransition() throws Exception {
        ConventionTestPdf.deposer(mvc, bearer(admin));
        Offre offre = creerOffre(1);
        Candidature candidature = creerCandidature(offre, StatutCandidature.ACCEPTEE);
        List<Integer> statuts = executerEnParallele(
                () -> confirmer(candidature.getId()), () -> confirmer(candidature.getId()));
        assertEquals(List.of(200, 409), statuts.stream().sorted().toList());
        Candidature actualisee = candidatures.findById(candidature.getId()).orElseThrow();
        assertEquals(StatutCandidature.EN_COURS, actualisee.getStatut());
        assertNotNull(actualisee.getDateConfirmation());
        assertEquals(1L, candidatures.countByOffreIdAndStatutIn(offre.getId(),
                List.of(StatutCandidature.ACCEPTEE, StatutCandidature.EN_COURS, StatutCandidature.TERMINEE)));
    }

    @Test
    void reductionDeCapaciteEtAcceptationConcurrentesRestentCoherentes() throws Exception {
        Offre offre = creerOffre(2);
        creerCandidature(offre, StatutCandidature.ACCEPTEE);
        Candidature attente = creerCandidature(offre, StatutCandidature.EN_ATTENTE);
        List<Integer> statuts = executerEnParallele(
                () -> modifierCapacite(offre.getId(), 1), () -> accepter(attente.getId()));
        assertEquals(List.of(200, 409), statuts.stream().sorted().toList());
        Offre etatFinal = offres.findById(offre.getId()).orElseThrow();
        long attribuees = candidatures.countByOffreIdAndStatutIn(offre.getId(),
                List.of(StatutCandidature.ACCEPTEE, StatutCandidature.EN_COURS, StatutCandidature.TERMINEE));
        assertTrue(attribuees <= etatFinal.getPlacesEffectives());
    }

    @Test
    void clotureEtAcceptationConcurrentesNePermettentPasUneAcceptationApresFermeture() throws Exception {
        Offre offre = creerOffre(1);
        Candidature attente = creerCandidature(offre, StatutCandidature.EN_ATTENTE);
        List<Integer> statuts = executerEnParallele(
                () -> accepter(attente.getId()), () -> cloturer(offre.getId()));
        assertTrue(List.of(List.of(200, 200), List.of(200, 409)).contains(statuts.stream().sorted().toList()));
        Offre etatFinal = offres.findById(offre.getId()).orElseThrow();
        assertEquals(StatutOffre.FERMEE, etatFinal.getStatut());
        Candidature actualisee = candidatures.findById(attente.getId()).orElseThrow();
        assertEquals(statuts.stream().sorted().toList().contains(409)
                ? StatutCandidature.EN_ATTENTE : StatutCandidature.ACCEPTEE, actualisee.getStatut());
    }

    @Test
    void filtreEtProprietaireEntrepriseSontVerifiesEtLesRolesSontDistincts() throws Exception {
        Offre offre = creerOffre(1);
        Candidature enCours = creerCandidature(offre, StatutCandidature.EN_COURS);
        Entreprise autre = creerEntreprise();
        Etudiant etudiant = creerEtudiant();
        mvc.perform(get("/api/entreprise/candidatures").param("offreId", offre.getId().toString())
                        .header(HttpHeaders.AUTHORIZATION, bearer(autre)))
                .andExpect(status().isForbidden());
        mvc.perform(put(CANDIDATURES + enCours.getId() + "/accepter")
                        .header(HttpHeaders.AUTHORIZATION, bearer(etudiant)))
                .andExpect(status().isForbidden());
        mvc.perform(put("/api/admin/candidatures/{id}/confirmer", enCours.getId())
                        .header(HttpHeaders.AUTHORIZATION, bearer(etudiant)))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/admin/candidatures").header(HttpHeaders.AUTHORIZATION, bearer(entreprise)))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/admin/candidatures")).andExpect(status().isUnauthorized());
    }

    @Test
    void entrepriseBloqueeNePeutPasAccepter() throws Exception {
        Offre offre = creerOffre(1);
        Candidature candidature = creerCandidature(offre, StatutCandidature.EN_ATTENTE);
        entreprise.setActif(false);
        entreprises.saveAndFlush(entreprise);

        mvc.perform(put(CANDIDATURES + candidature.getId() + "/accepter")
                        .header(HttpHeaders.AUTHORIZATION, bearer(entreprise)))
                .andExpect(status().isUnauthorized());
        assertEquals(StatutCandidature.EN_ATTENTE,
                candidatures.findById(candidature.getId()).orElseThrow().getStatut());
    }

    private List<Integer> executerEnParallele(Callable<Integer> a, Callable<Integer> b) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CyclicBarrier barrier = new CyclicBarrier(2);
        Callable<Integer> synchroniseeA = () -> { barrier.await(10, TimeUnit.SECONDS); return a.call(); };
        Callable<Integer> synchroniseeB = () -> { barrier.await(10, TimeUnit.SECONDS); return b.call(); };
        try {
            Future<Integer> premier = pool.submit(synchroniseeA);
            Future<Integer> second = pool.submit(synchroniseeB);
            return List.of(premier.get(20, TimeUnit.SECONDS), second.get(20, TimeUnit.SECONDS));
        } finally {
            pool.shutdownNow();
        }
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> trouverObjet(MvcResult resultat, String cle, Long id) throws Exception {
        List<Map<String, Object>> objets = com.jayway.jsonpath.JsonPath.read(
                resultat.getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8), "$");
        return objets.stream().filter(objet -> ((Number) objet.get(cle)).longValue() == id)
                .findFirst().orElseThrow(() -> new AssertionError("Objet " + id + " absent de " + objets));
    }

    private int accepter(Long id) throws Exception {
        return mvc.perform(put(CANDIDATURES + id + "/accepter")
                .header(HttpHeaders.AUTHORIZATION, bearer(entreprise))).andReturn().getResponse().getStatus();
    }

    private int refuser(Long id) throws Exception {
        return mvc.perform(put(CANDIDATURES + id + "/refuser")
                .header(HttpHeaders.AUTHORIZATION, bearer(entreprise))).andReturn().getResponse().getStatus();
    }

    private int confirmer(Long id) throws Exception {
        return mvc.perform(put("/api/admin/candidatures/{id}/confirmer", id)
                .header(HttpHeaders.AUTHORIZATION, bearer(admin))).andReturn().getResponse().getStatus();
    }

    private int cloturer(Long id) throws Exception {
        return mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .patch("/api/entreprise/offres/{id}/cloturer", id)
                .header(HttpHeaders.AUTHORIZATION, bearer(entreprise))).andReturn().getResponse().getStatus();
    }

    private int modifierCapacite(Long id, int places) throws Exception {
        return mvc.perform(put("/api/offres/{id}", id).header(HttpHeaders.AUTHORIZATION, bearer(entreprise))
                .contentType(MediaType.APPLICATION_JSON).content(corpsOffre(places)))
                .andReturn().getResponse().getStatus();
    }

    private static String corpsOffre(int places) {
        return """
                {"titre":"Offre R6","description":"Description R6","duree":2,"secteur":"Java",
                 "dateLimite":"2099-12-31","places":%d}
                """.formatted(places);
    }

    private static String corpsOffreSansPlaces(String titre) {
        return """
                {"titre":"%s","description":"Description R6","duree":2,"secteur":"Java",
                 "dateLimite":"2099-12-31"}
                """.formatted(titre);
    }

    private Offre creerOffre(Integer places) {
        Offre offre = new Offre();
        offre.setTitre("Offre R6 " + UUID.randomUUID());
        offre.setDescription("Description de test");
        offre.setDuree(3);
        offre.setSecteur("Java");
        offre.setDateLimite(LocalDate.now().plusDays(30));
        offre.setPlaces(places);
        offre.setStatut(StatutOffre.OUVERTE);
        offre.setVisible(true);
        offre.setDateDebut(LocalDate.now().plusDays(60));
        offre.setDateFin(LocalDate.now().plusDays(150));
        offre.setEntreprise(entreprise);
        return offres.saveAndFlush(offre);
    }

    private Candidature creerCandidature(Offre offre, StatutCandidature statut) {
        return creerCandidature(offre, statut, creerEtudiant());
    }

    private Candidature creerCandidature(Offre offre, StatutCandidature statut, Etudiant etudiant) {
        Candidature candidature = new Candidature();
        candidature.setEtudiant(etudiant);
        candidature.setOffre(offre);
        candidature.setStatut(statut);
        candidature.setDateCandidature(LocalDateTime.now());
        return candidatures.saveAndFlush(candidature);
    }

    private Etudiant creerEtudiant() {
        Etudiant etudiant = new Etudiant();
        initialiser(etudiant, Role.ETUDIANT);
        etudiant.setNom("Etudiant");
        etudiant.setPrenom("Test");
        return etudiants.saveAndFlush(etudiant);
    }

    private Entreprise creerEntreprise() {
        Entreprise entreprise = new Entreprise();
        initialiser(entreprise, Role.ENTREPRISE);
        entreprise.setNomEntreprise("Entreprise de test");
        return entreprises.saveAndFlush(entreprise);
    }

    private Administrateur creerAdmin() {
        Administrateur administrateur = new Administrateur();
        initialiser(administrateur, Role.ADMIN);
        administrateur.setNom("Administrateur test");
        return administrateurs.saveAndFlush(administrateur);
    }

    private void initialiser(Utilisateur utilisateur, Role role) {
        utilisateur.setEmail(UUID.randomUUID() + "@example.test");
        utilisateur.setRole(role);
        utilisateur.setMotDePasse("inutilise-par-test");
        utilisateur.setActif(true);
    }

    private String bearer(Utilisateur utilisateur) {
        return "Bearer " + jwtService.generateToken(utilisateur);
    }
}
