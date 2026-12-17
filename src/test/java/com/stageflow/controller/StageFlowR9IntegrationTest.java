package com.stageflow.controller;

import static com.stageflow.controller.ConventionTestPdf.pdf;
import static org.assertj.core.api.Assertions.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.stageflow.entity.*;
import com.stageflow.repository.*;
import com.stageflow.security.JwtService;
import com.stageflow.service.ConventionService;
import java.net.URI;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "spring.datasource.url=jdbc:h2:mem:stageflow_r9;MODE=MySQL;DB_CLOSE_DELAY=-1",
        "spring.sql.init.schema-locations=classpath:r3-schema-avant-migration.sql,classpath:r6-schema-avant-evaluation.sql,classpath:schema.sql",
        "spring.jpa.hibernate.ddl-auto=update"
})
class StageFlowR9IntegrationTest {
    private static final String DOC = "/api/admin/convention-document";
    private static final String COURANT = DOC + "/telecharger";
    private static final String CONFIRMER = "/api/admin/candidatures/{id}/confirmer";
    private static final String LIRE = "/api/candidatures/{id}/convention";
    private static final int MIO = 1024 * 1024;

    @TempDir static Path uploads;
    @DynamicPropertySource
    static void stockage(DynamicPropertyRegistry registry) {
        registry.add("app.upload-dir", uploads::toString);
    }

    @LocalServerPort int port;
    @Autowired WebApplicationContext context;
    @Autowired UtilisateurRepository comptes;
    @Autowired OffreRepository offres;
    @Autowired CandidatureRepository dossiers;
    @Autowired JwtService jwt;
    @Autowired JdbcTemplate jdbc;
    @Autowired ConventionService service;
    @Autowired TransactionTemplate transactions;
    @Autowired ObjectMapper json;
    MockMvc mvc;
    String admin;
    Etudiant etudiant;
    Entreprise entreprise;
    long id;

    @BeforeEach
    void initialiser() {
        jdbc.update("update convention_courante set document_id=null where id=1");
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        admin = jeton(compte(new Administrateur(), Role.ADMIN));
        etudiant = compte(new Etudiant(), Role.ETUDIANT);
        entreprise = compte(new Entreprise(), Role.ENTREPRISE);
        id = candidature(etudiant, StatutCandidature.ACCEPTEE);
    }

    private <T extends Utilisateur> T compte(T u, Role role) {
        u.setEmail(UUID.randomUUID()+"@example.test");
        u.setRole(role);
        u.setMotDePasse("fictif");
        return comptes.saveAndFlush(u);
    }

    private long candidature(Etudiant e, StatutCandidature statut) {
        var offre = new Offre();
        offre.setEntreprise(entreprise);
        offre.setTitre("Stage R9");
        offre.setDescription("Stage de test");
        offre.setDuree(3);
        var c = new Candidature();
        c.setOffre(offres.saveAndFlush(offre));
        c.setEtudiant(e);
        c.setStatut(statut);
        return dossiers.saveAndFlush(c).getId();
    }

    private String jeton(Utilisateur u) {
        return "Bearer " + jwt.generateToken(u);
    }

    private ResultActions deposer(String nom, byte[] contenu) throws Exception {
        return mvc.perform(multipart(DOC).file(new MockMultipartFile("fichier",nom,"application/pdf",contenu)).header("Authorization", admin));
    }

    private ResultActions confirmer(long cible) throws Exception {
        return mvc.perform(put(CONFIRMER, cible).header("Authorization", admin));
    }

    private ResultActions lire(long cible, Utilisateur lecteur) throws Exception {
        return mvc.perform(get(LIRE, cible).header("Authorization", jeton(lecteur)));
    }

    private ResultActions courant() throws Exception {
        return mvc.perform(get(COURANT).header("Authorization", admin));
    }

    private Path fichierCourant() {
        return uploads.resolve("conventions").resolve(jdbc.queryForObject(
                "select reference_stockage from convention_documents where id=(select document_id from convention_courante)",
                String.class));
    }

    private void nonConfirme() {
        var c = dossiers.findById(id).orElseThrow();
        assertThat(c.getStatut()).isEqualTo(StatutCandidature.ACCEPTEE);
        assertThat(c.getDateConfirmation()).isNull();
        assertThat(c.getConventionDocument()).isNull();
    }

    @Test
    void aucunDocumentInterditConfirmationEtTelechargement() throws Exception {
        mvc.perform(get(DOC).header("Authorization",admin)).andExpect(status().isOk())
                .andExpect(jsonPath("$.disponible").value(false)).andExpect(jsonPath("$.id").isEmpty());
        courant().andExpect(status().isNotFound());
        confirmer(id).andExpect(status().isConflict());
        nonConfirme();
    }

    @Test
    void versionsDistinctesPartageEtFinDeStage() throws Exception {
        byte[] a = pdf("A"), b = pdf("B");
        var rep = deposer("C:\\fakepath\\Officielle.PDF", a).andExpect(status().isOk())
                .andExpect(jsonPath("$.nomOriginal").value("Officielle.PDF"))
                .andExpect(jsonPath("$.dateDepot").isNotEmpty())
                .andExpect(jsonPath("$.taille").value(a.length)).andReturn().getResponse();
        assertThat(json.readTree(rep.getContentAsByteArray()).propertyNames()).containsExactlyInAnyOrder(
                "id","disponible","nomOriginal","taille","dateDepot");
        Path fichierA = fichierCourant();
        long partage = candidature(etudiant, StatutCandidature.ACCEPTEE);
        for (long cible : List.of(id,partage)) {
            confirmer(cible).andExpect(status().isOk()).andExpect(jsonPath("$.conventionAssociee").value(true))
                    .andExpect(jsonPath("$.statut").value("EN_COURS"));
        }
        deposer("Officielle.PDF", b).andExpect(status().isOk());
        assertThat(fichierCourant()).isNotEqualTo(fichierA);
        assertThat(fichierA).hasBinaryContent(a);
        courant().andExpect(content().bytes(b));
        var second = compte(new Etudiant(),Role.ETUDIANT);
        long idB = candidature(second, StatutCandidature.ACCEPTEE);
        confirmer(idB).andExpect(status().isOk());
        confirmer(id).andExpect(status().isConflict());
        lire(idB, second).andExpect(content().bytes(b));
        lire(idB, entreprise).andExpect(content().bytes(b));
        lire(id, second).andExpect(status().isForbidden());
        lire(id, compte(new Entreprise(),Role.ENTREPRISE)).andExpect(status().isForbidden());
        lire(id,etudiant).andExpect(content().bytes(a));
        mvc.perform(post("/api/entreprise/candidatures/{id}/terminer",id)
                .contentType(MediaType.APPLICATION_JSON).content("{\"note\":18}")
                .header("Authorization",jeton(entreprise))).andExpect(status().isOk())
                .andExpect(jsonPath("$.conventionAssociee").value(true));
        for (var lecteur : List.of(etudiant, entreprise)) {
            lire(id,lecteur).andExpect(status().isOk()).andExpect(content().bytes(a))
                    .andExpect(content().contentType(MediaType.APPLICATION_PDF))
                    .andExpect(header().string("Cache-Control","no-store"))
                    .andExpect(header().string("Content-Disposition",org.hamcrest.Matchers.containsString("Officielle.PDF")));
        }
        dossiers.deleteById(partage);
        lire(id,etudiant).andExpect(content().bytes(a));
        for (var entree : Map.of("admin",admin,"entreprise",jeton(entreprise),"etudiant",jeton(etudiant)).entrySet()) {
            mvc.perform(get("/api/"+entree.getKey()+"/candidatures?statut=TERMINEE")
                    .header("Authorization",entree.getValue())).andExpect(status().isOk())
                    .andExpect(jsonPath("$[?(@.id == "+id+")].conventionAssociee").value(org.hamcrest.Matchers.hasItem(true)))
                    .andExpect(jsonPath("$[0].referenceStockage").doesNotHaveJsonPath());
        }
    }

    @ParameterizedTest
    @EnumSource(StatutCandidature.class)
    void aucunReportAutomatiqueSurDossiersSansConvention(StatutCandidature statut) throws Exception {
        deposer("stage.pdf",pdf("actuelle")).andExpect(status().isOk());
        long autre = candidature(etudiant,statut);
        lire(autre,etudiant).andExpect(status().isNotFound());
        lire(autre,entreprise).andExpect(status().isNotFound());
        if (statut != StatutCandidature.ACCEPTEE) confirmer(autre).andExpect(status().isConflict());
        assertThat(dossiers.findById(-1L).orElseThrow().getConventionDocument()).isNull();
    }

    @Test
    void permissionsEtAnonymat() throws Exception {
        var fichier = new MockMultipartFile("fichier","a.pdf","application/pdf",pdf("A"));
        mvc.perform(multipart(DOC).file(fichier)).andExpect(status().isUnauthorized());
        mvc.perform(get(DOC)).andExpect(status().isUnauthorized());
        mvc.perform(get(LIRE,id)).andExpect(status().isUnauthorized());
        mvc.perform(get(COURANT)).andExpect(status().isUnauthorized());
        for (var lecteur : List.of(etudiant,entreprise)) {
            String token = jeton(lecteur);
            mvc.perform(get(DOC).header("Authorization",token)).andExpect(status().isForbidden());
            mvc.perform(multipart(DOC).file(fichier).header("Authorization",token)).andExpect(status().isForbidden());
            mvc.perform(get(COURANT).header("Authorization",token)).andExpect(status().isForbidden());
        }
        deposer("a.pdf",pdf("A")).andExpect(status().isOk());
        confirmer(id).andExpect(status().isOk());
        String ancien = jeton(etudiant);
        mvc.perform(put("/api/admin/utilisateurs/{id}/bloquer",etudiant.getId())
                .header("Authorization",admin)).andExpect(status().isOk());
        mvc.perform(get(LIRE,id).header("Authorization",ancien)).andExpect(status().isUnauthorized());
        lire(-99999,entreprise).andExpect(status().isNotFound());
        mvc.perform(get("/uploads/conventions/"+fichierCourant().getFileName())).andExpect(status().isUnauthorized());
    }

    @ParameterizedTest
    @ValueSource(strings={"image.png","test.doc","test.docx","test.pdf.exe","sans-extension",".pdf"})
    void refuseLesExtensions(String nom) throws Exception {
        deposer(nom,pdf("A")).andExpect(status().isBadRequest()).andExpect(jsonPath("$.fieldErrors.fichier").exists());
    }

    @Test
    void refuseLesContenusInvalidesSansRemplacer() throws Exception {
        byte[] a = pdf("A");
        deposer("a.pdf",a).andExpect(status().isOk());
        mvc.perform(multipart(DOC).header("Authorization",admin)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.fichier").exists());
        mvc.perform(post(DOC).contentType(MediaType.APPLICATION_JSON).content("{}").header("Authorization",admin))
                .andExpect(status().isUnsupportedMediaType());
        for (byte[] mauvais : List.of(new byte[0],"image".getBytes(),"%PDF-1.7\nfaux\n%%EOF".getBytes(),
                Arrays.copyOf(a,a.length/2),new byte[10*MIO+1])) {
            deposer("test.pdf",mauvais).andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.fieldErrors.fichier").exists());
        }
        mvc.perform(multipart(DOC).file(new MockMultipartFile("fichier","test.pdf","image/jpeg",a))
                .header("Authorization",admin)).andExpect(status().isBadRequest());
        courant().andExpect(content().bytes(a));
    }

    @ParameterizedTest
    @ValueSource(booleans={true,false})
    void absenceOuCorruptionDuFichierBloqueLaConfirmation(boolean absent) throws Exception {
        byte[] a = pdf("A");
        deposer("stage.pdf",a).andExpect(status().isOk());
        if (absent) Files.delete(fichierCourant());
        else Files.write(fichierCourant(),new byte[a.length]);
        mvc.perform(get(DOC).header("Authorization",admin)).andExpect(jsonPath("$.disponible").value(false));
        courant().andExpect(status().isNotFound());
        confirmer(id).andExpect(status().isConflict());
        nonConfirme();
    }

    @Test
    void refuseUnDocumentSansPageEtUnDocumentChiffre() throws Exception {
        try (var document = new org.apache.pdfbox.pdmodel.PDDocument();
             var sortie = new java.io.ByteArrayOutputStream()) {
            document.save(sortie);
            deposer("vide.pdf",sortie.toByteArray()).andExpect(status().isBadRequest());
            sortie.reset();
            document.addPage(new org.apache.pdfbox.pdmodel.PDPage());
            document.protect(new org.apache.pdfbox.pdmodel.encryption.StandardProtectionPolicy(
                    "test", "", new org.apache.pdfbox.pdmodel.encryption.AccessPermission()));
            document.save(sortie);
            deposer("chiffre.pdf",sortie.toByteArray()).andExpect(status().isBadRequest());
        }
        courant().andExpect(status().isNotFound());
    }

    @Test
    void migrationRejouablePreserveLeCourantEtLesAnciensStages() throws Exception {
        var a = pdf("A");
        deposer("stage.pdf",a).andExpect(status().isOk());
        new org.springframework.jdbc.datasource.init.ResourceDatabasePopulator(
                new org.springframework.core.io.ClassPathResource("schema.sql")).execute(jdbc.getDataSource());
        courant().andExpect(content().bytes(a));
        var ancien = comptes.findById(-1L).orElseThrow();
        for (long historique : List.of(-4L,-5L)) {
            lire(historique,ancien).andExpect(status().isNotFound());
            assertThat(dossiers.findById(historique).orElseThrow().getConventionDocument()).isNull();
        }
    }

    @Test
    void uneReferenceExterieureEstInaccessibleMemeAvecLaBonneEmpreinte() throws Exception {
        deposer("a.pdf",pdf("A")).andExpect(status().isOk());
        Path fichier = fichierCourant();
        Files.copy(fichier,uploads.resolve("exterieur.pdf"));
        jdbc.update("update convention_documents set reference_stockage=? where reference_stockage=?",
                "../exterieur.pdf",fichier.getFileName().toString());
        courant().andExpect(status().isNotFound());
        confirmer(id).andExpect(status().isConflict());
        nonConfirme();
    }

    @Test
    void comptesBloquesNePeuventNiLireNiRemplacer() throws Exception {
        var titulaire = compte(new Administrateur(),Role.ADMIN);
        String ancien = jeton(titulaire);
        titulaire.setActif(false);
        comptes.saveAndFlush(titulaire);
        mvc.perform(get(DOC).header("Authorization",ancien)).andExpect(status().isUnauthorized());
        mvc.perform(multipart(DOC).file(new MockMultipartFile("fichier","a.pdf","application/pdf",pdf("A")))
                .header("Authorization",ancien)).andExpect(status().isUnauthorized());
        courant().andExpect(status().isNotFound());
    }

    @Test
    void historiqueManquantNeBasculePasVersLaNouvelleVersion() throws Exception {
        deposer("a.pdf",pdf("A")).andExpect(status().isOk());
        confirmer(id).andExpect(status().isOk());
        Files.delete(fichierCourant());
        deposer("b.pdf",pdf("B")).andExpect(status().isOk());
        lire(id,etudiant).andExpect(status().isNotFound());
    }

    @Test
    void annulationDuRemplacementNettoieSeulementLaNouvelleVersion() throws Exception {
        var a = pdf("A");
        deposer("a.pdf",a).andExpect(status().isOk());
        var racine = uploads.resolve("conventions");
        var b = new MockMultipartFile("fichier","b.pdf","application/pdf",pdf("B"));
        long avant;
        try (var fichiers = Files.list(racine)) { avant = fichiers.count(); }
        transactions.executeWithoutResult(tx -> {
            service.deposer(b);
            tx.setRollbackOnly();
        });
        try (var fichiers = Files.list(racine)) { assertThat(fichiers.count()).isEqualTo(avant); }
        courant().andExpect(content().bytes(a));
    }

    @Test
    void depotConcurrentAvecConfirmationNeMelangePasLesVersions() throws Exception {
        byte[] a = pdf("A"), b = pdf("B");
        deposer("a.pdf",a).andExpect(status().isOk());
        var pool = Executors.newFixedThreadPool(2);
        var debut = new CyclicBarrier(2);
        try {
            var confirmation = pool.submit(() -> {
                debut.await(5,TimeUnit.SECONDS);
                return confirmer(id).andReturn().getResponse().getStatus();
            });
            var depot = pool.submit(() -> {
                debut.await(5,TimeUnit.SECONDS);
                return deposer("b.pdf",b).andReturn().getResponse().getStatus();
            });
            assertThat(confirmation.get(15,TimeUnit.SECONDS)).isEqualTo(200);
            assertThat(depot.get(15,TimeUnit.SECONDS)).isEqualTo(200);
            courant().andExpect(content().bytes(b));
            var associe = lire(id,etudiant).andReturn().getResponse().getContentAsByteArray();
            assertThat(Arrays.equals(associe,a) || Arrays.equals(associe,b)).isTrue();
            deposer("c.pdf",pdf("C")).andExpect(status().isOk());
            lire(id,entreprise).andExpect(content().bytes(associe));
        } finally {
            pool.shutdownNow();
        }
    }

    private HttpResponse<String> envoyer(String route, String auth, byte[] fichier) throws Exception {
        return envoyer(route,auth,fichier,0);
    }

    private HttpResponse<String> envoyer(String route, String auth, byte[] fichier, int supplement) throws Exception {
        String champ = route.equals(DOC) ? "fichier" : "cv";
        var req = HttpRequest.newBuilder(URI.create("http://127.0.0.1:"+port+route))
                .header("Authorization",auth).header("Content-Type","multipart/form-data; boundary=limiteR9")
                .POST(HttpRequest.BodyPublishers.concat(
                    HttpRequest.BodyPublishers.ofString("--limiteR9\r\nContent-Disposition: form-data; name=\""
                            +champ+"\"; filename=\"stage.pdf\"\r\nContent-Type: application/pdf\r\n\r\n"),
                    HttpRequest.BodyPublishers.ofByteArray(fichier),
                    HttpRequest.BodyPublishers.ofString("\r\n--limiteR9\r\nContent-Disposition: form-data; name=\"extra\"; filename=\"x\"\r\n\r\n"),
                    HttpRequest.BodyPublishers.ofByteArray(new byte[supplement]),
                    HttpRequest.BodyPublishers.ofString("\r\n--limiteR9--\r\n"))).build();
        return HttpClient.newHttpClient().send(req,HttpResponse.BodyHandlers.ofString());
    }

    @Test
    void tomcatGereSeparementLesLimitesEtLesAutorisations() throws Exception {
        byte[] petit = pdf("A");
        assertThat(envoyer(DOC,jeton(etudiant),petit).statusCode()).isEqualTo(403);
        byte[] limite = new byte[10*MIO];
        int debut = new String(petit,StandardCharsets.ISO_8859_1).lastIndexOf("startxref");
        int fin = limite.length-(petit.length-debut);
        System.arraycopy(petit,0,limite,0,debut);
        Arrays.fill(limite,debut,fin,(byte)' ');
        System.arraycopy(petit,debut,limite,fin,petit.length-debut);
        var rep = envoyer(DOC,admin,limite);
        assertThat(rep.statusCode()).as(rep.body()).isEqualTo(200);
        assertThat(json.readTree(rep.body()).get("taille").longValue()).isEqualTo(limite.length);
        for (int taille : List.of(10*MIO+1,11*MIO+1)) {
            var trop = envoyer(DOC,admin,new byte[taille]);
            assertThat(trop.statusCode()).as(trop.body()).isEqualTo(400);
            assertThat(trop.body()).contains("fichier","10 Mio").doesNotContain("CV");
        }
        var enveloppe = envoyer(DOC,admin,limite,MIO);
        assertThat(enveloppe.statusCode()).as(enveloppe.body()).isEqualTo(400);
        courant().andExpect(content().bytes(limite));
        for (String route : List.of("/api/etudiant/profil/cv","/api/offres/1/candidatures")) {
            var cv = envoyer(route,jeton(etudiant),Arrays.copyOf(petit,5*MIO),MIO);
            assertThat(cv.statusCode()).as(cv.body()).isEqualTo(400);
            assertThat(cv.body()).contains("cv","5 Mo");
        }
    }
}
