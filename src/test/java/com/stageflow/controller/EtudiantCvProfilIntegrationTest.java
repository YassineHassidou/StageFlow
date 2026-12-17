package com.stageflow.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.stageflow.entity.Administrateur;
import com.stageflow.entity.Candidature;
import com.stageflow.entity.Entreprise;
import com.stageflow.entity.Etudiant;
import com.stageflow.entity.Offre;
import com.stageflow.entity.Role;
import com.stageflow.entity.Utilisateur;
import com.stageflow.repository.AdministrateurRepository;
import com.stageflow.repository.CandidatureRepository;
import com.stageflow.repository.EntrepriseRepository;
import com.stageflow.repository.EtudiantRepository;
import com.stageflow.repository.OffreRepository;
import com.stageflow.security.JwtService;
import com.stageflow.service.AdminService;
import com.stageflow.service.CvStorageService;
import com.stageflow.service.EtudiantProfilService;
import com.stageflow.service.StoredCv;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.context.WebApplicationContext;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "server.address=127.0.0.1",
        "spring.datasource.url=jdbc:h2:mem:stageflow_r4_test;MODE=MySQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.sql.init.mode=always",
        "spring.sql.init.encoding=UTF-8",
        "spring.sql.init.schema-locations=classpath:r3-schema-avant-migration.sql,classpath:schema.sql",
        "spring.jpa.hibernate.ddl-auto=update"
})
class EtudiantCvProfilIntegrationTest {
    private static final String PROFIL = "/api/etudiant/profil";
    private static final String CV = PROFIL + "/cv";
    private static final int CINQ_MO = 5 * 1024 * 1024;

    @TempDir
    static Path uploads;

    @DynamicPropertySource
    static void fichiersDeTest(DynamicPropertyRegistry registry) {
        registry.add("app.upload-dir", uploads::toString);
    }

    @LocalServerPort private int port;
    @Autowired private WebApplicationContext context;
    @Autowired private EtudiantRepository etudiants;
    @Autowired private EntrepriseRepository entreprises;
    @Autowired private AdministrateurRepository administrateurs;
    @Autowired private OffreRepository offres;
    @Autowired private CandidatureRepository candidatures;
    @Autowired private JwtService jwtService;
    @Autowired private EtudiantProfilService profilService;
    @Autowired private AdminService adminService;
    @Autowired private CvStorageService stockage;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private PlatformTransactionManager transactionManager;

    private MockMvc mvc;
    private Etudiant etudiant;

    @BeforeEach
    void initialiser() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        etudiant = creerEtudiant();
    }

    @Test
    void conserveUnAncienProfilSansCvApresLaMigration() throws Exception {
        Etudiant ancien = etudiants.findById(-1L).orElseThrow();
        mvc.perform(get(PROFIL).header(HttpHeaders.AUTHORIZATION, bearer(ancien)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nom").value("Profil historique"))
                .andExpect(jsonPath("$.aCvProfil").value(false))
                .andExpect(jsonPath("$.cvProfilNomOriginal").hasJsonPath())
                .andExpect(jsonPath("$.cvProfilNomOriginal").isEmpty());
    }

    @Test
    void profilNeufEtTelechargementSansCv() throws Exception {
        mvc.perform(get(PROFIL).header(HttpHeaders.AUTHORIZATION, bearer(etudiant)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.aCvProfil").value(false));
        telecharger(etudiant).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Aucun CV n'est enregistré dans votre profil."));
    }

    @Test
    void premierDepotPdfEtTelechargementAvecNomOriginalEtNouveauJwt() throws Exception {
        byte[] pdf = pdf("premier");
        deposer(etudiant, fichier("C:\\fakepath\\CV_Étudiant.pdf", pdf))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.aCvProfil").value(true))
                .andExpect(jsonPath("$.cvProfilNomOriginal").value("CV_Étudiant.pdf"))
                .andExpect(jsonPath("$.cvProfilFichier").doesNotHaveJsonPath());
        String nouveauJeton = bearer(recharger(etudiant));
        mvc.perform(get(PROFIL).header(HttpHeaders.AUTHORIZATION, nouveauJeton))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cvProfilNomOriginal").value("CV_Étudiant.pdf"));
        mvc.perform(get(CV).header(HttpHeaders.AUTHORIZATION, nouveauJeton))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF))
                .andExpect(content().bytes(pdf))
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
                .andExpect(resultat -> assertEquals("CV_Étudiant.pdf", ContentDisposition.parse(
                        resultat.getResponse().getHeader(HttpHeaders.CONTENT_DISPOSITION)).getFilename()));
        mvc.perform(get("/uploads/cv-profil/{nom}", recharger(etudiant).getCvProfilFichier())
                        .header(HttpHeaders.AUTHORIZATION, nouveauJeton))
                .andExpect(status().isNotFound());
    }

    @Test
    void accepteDocEtSertSonType() throws Exception {
        byte[] doc = {(byte) 0xd0, (byte) 0xcf, 0x11, (byte) 0xe0, (byte) 0xa1, (byte) 0xb1, 0x1a, (byte) 0xe1};
        deposer(etudiant, fichier("CV.doc", doc)).andExpect(status().isOk());
        telecharger(etudiant).andExpect(status().isOk())
                .andExpect(content().contentType("application/msword")).andExpect(content().bytes(doc));
    }

    @Test
    void accepteDocxEtSertSonType() throws Exception {
        byte[] docx = docx();
        deposer(etudiant, fichier("CV.docx", docx)).andExpect(status().isOk());
        telecharger(etudiant).andExpect(status().isOk())
                .andExpect(content().contentType("application/vnd.openxmlformats-officedocument.wordprocessingml.document"))
                .andExpect(content().bytes(docx));
    }

    @Test
    void refuseLAbsenceDuFichierEtUnFichierVide() throws Exception {
        mvc.perform(multipart(CV).header(HttpHeaders.AUTHORIZATION, bearer(etudiant)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.fieldErrors.cv").exists());
        deposer(etudiant, fichier("vide.pdf", new byte[0]))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.fieldErrors.cv").exists());
    }

    @ParameterizedTest
    @ValueSource(strings = {"cv.exe", "cv.doc", "cv.docx"})
    void refuseUnFormatInterditOuIncoherent(String nom) throws Exception {
        deposer(etudiant, fichier(nom, pdf("Contenu PDF")))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.fieldErrors.cv").exists());
    }

    @Test
    void refuseUnCorpsNonMultipartAvecUnMessageEnFrancais() throws Exception {
        mvc.perform(post(CV).header(HttpHeaders.AUTHORIZATION, bearer(etudiant))
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.message").value("Le CV doit être envoyé dans une requête multipart/form-data."));
    }

    @Test
    void accepteExactementCinqMoAvecLEnveloppeMultipartSurTomcat() throws Exception {
        var reponse = deposerViaHttp(CINQ_MO);
        assertEquals(200, reponse.statusCode(), reponse.body());
        assertEquals(CINQ_MO, Files.size(cheminProfil(etudiant)));
    }

    @Test
    void refuseCinqMoPlusUnOctetSurTomcat() throws Exception {
        var reponse = deposerViaHttp(CINQ_MO + 1);
        assertEquals(400, reponse.statusCode(), reponse.body());
        assertEquals("Le fichier CV ne doit pas dépasser 5 Mo.",
                com.jayway.jsonpath.JsonPath.read(reponse.body(), "$.fieldErrors.cv"));
        assertFalse(recharger(etudiant).hasCvProfil());
    }

    @Test
    void conserveLeCvApresEditionEtIgnoreLesMetadonneesFourniesEnJson() throws Exception {
        deposer(etudiant, fichier("original.pdf", pdf("original"))).andExpect(status().isOk());
        Path original = cheminProfil(etudiant);
        mvc.perform(put(PROFIL).header(HttpHeaders.AUTHORIZATION, bearer(etudiant))
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"nom":"Profil modifié","prenom":"Test","ville":"Rabat",
                                 "cvProfilFichier":"autre.pdf","cvProfilNomOriginal":"faux.pdf","aCvProfil":false}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ville").value("Rabat"))
                .andExpect(jsonPath("$.aCvProfil").value(true))
                .andExpect(jsonPath("$.cvProfilNomOriginal").value("original.pdf"));
        assertEquals(original, cheminProfil(etudiant));
    }

    @Test
    void remplaceLeFichierAnterieurUniquementApresCommit() throws Exception {
        deposer(etudiant, fichier("initial.pdf", pdf("initial"))).andExpect(status().isOk());
        Path ancien = cheminProfil(etudiant);
        new TransactionTemplate(transactionManager).executeWithoutResult(statut -> {
            profilService.deposerCvProfil(etudiant.getEmail(), fichier("nouveau.pdf", pdf("nouveau")));
            assertTrue(Files.isRegularFile(ancien));
        });
        assertFalse(Files.exists(ancien));
        telecharger(etudiant).andExpect(status().isOk()).andExpect(content().bytes(pdf("nouveau")));
    }

    @Test
    void conserveLeCvEtSesMetadonneesSiLeNouveauFichierEstInvalide() throws Exception {
        deposer(etudiant, fichier("ancien.pdf", pdf("ancien"))).andExpect(status().isOk());
        Set<Path> anciens = fichiersProfil();
        deposer(etudiant, fichier("invalide.pdf", "texte".getBytes(StandardCharsets.UTF_8)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.fieldErrors.cv").exists());
        assertEquals("ancien.pdf", recharger(etudiant).getCvProfilNomOriginal());
        assertEquals(anciens, fichiersProfil());
        telecharger(etudiant).andExpect(status().isOk()).andExpect(content().bytes(pdf("ancien")));
    }

    @Test
    void nettoieLeNouveauFichierEtConserveLAncienApresRollback() throws Exception {
        deposer(etudiant, fichier("ancien.pdf", pdf("ancien"))).andExpect(status().isOk());
        Set<Path> anciens = fichiersProfil();
        assertThrows(IllegalStateException.class,
                () -> new TransactionTemplate(transactionManager).executeWithoutResult(statut -> {
                    profilService.deposerCvProfil(etudiant.getEmail(), fichier("nouveau.pdf", pdf("nouveau")));
                    throw new IllegalStateException("Annulation simulée après le flush");
                }));
        assertEquals(anciens, fichiersProfil());
        assertEquals("ancien.pdf", recharger(etudiant).getCvProfilNomOriginal());
        telecharger(etudiant).andExpect(status().isOk()).andExpect(content().bytes(pdf("ancien")));
    }

    @Test
    void retourneUnMessageFrancaisEtNettoieLeNouveauFichierQuandH2RefuseLeRemplacement() throws Exception {
        deposer(etudiant, fichier("ancien.pdf", pdf("ancien"))).andExpect(status().isOk());
        Set<Path> anciens = fichiersProfil();
        jdbc.execute("alter table etudiants add constraint refuser_cv_test "
                + "check (cv_profil_nom_original <> 'refuse-en-base.pdf')");
        try {
            deposer(etudiant, fichier("refuse-en-base.pdf", pdf("nouveau")))
                    .andExpect(status().isInternalServerError())
                    .andExpect(jsonPath("$.message").value("Le CV du profil n'a pas pu être enregistré."));
        } finally {
            jdbc.execute("alter table etudiants drop constraint refuser_cv_test");
        }
        assertEquals(anciens, fichiersProfil());
        assertEquals("ancien.pdf", recharger(etudiant).getCvProfilNomOriginal());
        telecharger(etudiant).andExpect(status().isOk()).andExpect(content().bytes(pdf("ancien")));
    }

    @Test
    void deuxRemplacementsConcurrentsGardentUniquementLeCvCourant() throws Exception {
        deposer(etudiant, fichier("initial.pdf", pdf("initial"))).andExpect(status().isOk());
        Set<Path> autresFichiers = new java.util.HashSet<>(fichiersProfil());
        autresFichiers.remove(cheminProfil(etudiant));
        CountDownLatch premierEcrit = new CountDownLatch(1);
        CountDownLatch secondDemarre = new CountDownLatch(1);
        var pool = Executors.newFixedThreadPool(2);
        try {
            var premier = pool.submit(() -> new TransactionTemplate(transactionManager).executeWithoutResult(statut -> {
                profilService.deposerCvProfil(etudiant.getEmail(), fichier("premier.pdf", pdf("premier")));
                premierEcrit.countDown();
                attendre(secondDemarre);
            }));
            var second = pool.submit(() -> {
                attendre(premierEcrit);
                secondDemarre.countDown();
                profilService.deposerCvProfil(etudiant.getEmail(), fichier("second.pdf", pdf("second")));
            });
            premier.get(20, TimeUnit.SECONDS);
            second.get(20, TimeUnit.SECONDS);
        } finally {
            pool.shutdownNow();
        }
        autresFichiers.add(cheminProfil(etudiant));
        assertEquals(autresFichiers, fichiersProfil());
        assertEquals("second.pdf", recharger(etudiant).getCvProfilNomOriginal());
        telecharger(etudiant).andExpect(status().isOk()).andExpect(content().bytes(pdf("second")));
    }

    @Test
    void refuseLeTelechargementQuandLeFichierPhysiqueManque() throws Exception {
        deposer(etudiant, fichier("ancien.pdf", pdf("ancien"))).andExpect(status().isOk());
        Files.delete(cheminProfil(etudiant));
        telecharger(etudiant).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Fichier CV introuvable."));
    }

    @Test
    void exigeUnJwtPourLesDeuxOperations() throws Exception {
        mvc.perform(get(CV)).andExpect(status().isUnauthorized());
        mvc.perform(multipart(CV).file(fichier("cv.pdf", pdf("cv")))).andExpect(status().isUnauthorized());
    }

    @Test
    void refuseEntrepriseEtAdminSurLesDeuxOperations() throws Exception {
        for (Utilisateur compte : new Utilisateur[]{creerEntreprise(), creerAdmin()}) {
            telecharger(compte).andExpect(status().isForbidden());
            deposer(compte, fichier("cv.pdf", pdf("cv"))).andExpect(status().isForbidden());
        }
    }

    @Test
    void bloqueLAccesSansSupprimerLeCvEtLeRetrouveApresDeblocage() throws Exception {
        Utilisateur admin = creerAdmin();
        deposer(etudiant, fichier("cv.pdf", pdf("cv"))).andExpect(status().isOk());
        Path original = cheminProfil(etudiant);
        actionAdmin("bloquer", admin).andExpect(status().isOk());
        telecharger(etudiant).andExpect(status().isUnauthorized());
        deposer(etudiant, fichier("autre.pdf", pdf("autre"))).andExpect(status().isUnauthorized());
        assertTrue(Files.isRegularFile(original));
        actionAdmin("debloquer", admin).andExpect(status().isOk());
        // R8 : émettre le nouveau JWT avec la version courante après révocation.
        telecharger(recharger(etudiant)).andExpect(status().isOk()).andExpect(content().bytes(pdf("cv")));
    }

    @Test
    void isoleDeuxEtudiantsMemeSiUnIdEstSoumisParLeClient() throws Exception {
        Etudiant autre = creerEtudiant();
        deposer(etudiant, fichier("titulaire.pdf", pdf("titulaire"))).andExpect(status().isOk());
        mvc.perform(get(CV).param("etudiantId", etudiant.getId().toString())
                        .header(HttpHeaders.AUTHORIZATION, bearer(autre)))
                .andExpect(status().isNotFound());
        mvc.perform(multipart(CV).file(fichier("autre.pdf", pdf("autre"))).param("id", etudiant.getId().toString())
                        .header(HttpHeaders.AUTHORIZATION, bearer(autre)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.id").value(autre.getId().intValue()));
        telecharger(etudiant).andExpect(status().isOk()).andExpect(content().bytes(pdf("titulaire")));
        telecharger(autre).andExpect(status().isOk()).andExpect(content().bytes(pdf("autre")));
    }

    @Test
    void supprimeLeCvDuCompteSupprimeEtConserveCeuxDesAutresEtudiants() throws Exception {
        Etudiant autre = creerEtudiant();
        ListeCv cvAutre = enregistrerLesDeuxCv(autre);
        ListeCv cvSupprime = enregistrerLesDeuxCv(etudiant);
        mvc.perform(delete("/api/admin/utilisateurs/{id}", etudiant.getId())
                        .header(HttpHeaders.AUTHORIZATION, bearer(creerAdmin())))
                .andExpect(status().isNoContent());
        assertTrue(etudiants.findById(etudiant.getId()).isEmpty());
        assertFalse(Files.exists(cvSupprime.profil()));
        assertFalse(Files.exists(cvSupprime.candidature()));
        assertTrue(Files.isRegularFile(cvAutre.profil()));
        assertTrue(Files.isRegularFile(cvAutre.candidature()));
    }

    @Test
    void suppressionEntrepriseNettoieLesCvDeSesCandidaturesSansSupprimerLeCvProfil() throws Exception {
        deposer(etudiant, fichier("profil-conserve.pdf", pdf("profil"))).andExpect(status().isOk());
        Entreprise entreprise = creerEntreprise();
        Offre offre = new Offre();
        offre.setTitre("Stage de suppression entreprise");
        offre.setDescription("Description");
        offre.setDuree(2);
        offre.setEntreprise(entreprise);
        offres.saveAndFlush(offre);
        StoredCv fichierCandidature = stockage.store(fichier("candidature-nettoyee.pdf", pdf("candidature")));
        Candidature candidature = new Candidature();
        candidature.setEtudiant(etudiant);
        candidature.setOffre(offre);
        candidature.setSourceCv(com.stageflow.entity.SourceCv.CANDIDATURE);
        candidature.setCvFichier(fichierCandidature.fileName());
        candidature.setCvNomOriginal(fichierCandidature.originalFileName());
        candidatures.saveAndFlush(candidature);
        Path profil = cheminProfil(etudiant);
        Path cvCandidature = stockage.findStoredFile(fichierCandidature.fileName());

        mvc.perform(delete("/api/admin/utilisateurs/{id}", entreprise.getId())
                        .header(HttpHeaders.AUTHORIZATION, bearer(creerAdmin())))
                .andExpect(status().isNoContent());

        assertFalse(entreprises.findById(entreprise.getId()).isPresent());
        assertFalse(candidatures.findById(candidature.getId()).isPresent());
        assertFalse(Files.exists(cvCandidature));
        assertTrue(Files.isRegularFile(profil));
        telecharger(etudiant).andExpect(status().isOk()).andExpect(content().bytes(pdf("profil")));
    }

    @Test
    void annulationDeSuppressionDeCompteConserveLesFichiers() throws Exception {
        ListeCv cv = enregistrerLesDeuxCv(etudiant);
        assertThrows(IllegalStateException.class,
                () -> new TransactionTemplate(transactionManager).executeWithoutResult(statut -> {
                    adminService.supprimer(etudiant.getId());
                    assertTrue(Files.isRegularFile(cv.profil()));
                    assertTrue(Files.isRegularFile(cv.candidature()));
                    throw new IllegalStateException("Suppression annulée");
                }));
        assertTrue(etudiants.findById(etudiant.getId()).isPresent());
        assertTrue(Files.isRegularFile(cv.profil()));
        assertTrue(Files.isRegularFile(cv.candidature()));
    }

    @Test
    void resteIndependantDuCvDeCandidatureEtDeSonTelechargement() throws Exception {
        ListeCv cv = enregistrerLesDeuxCv(etudiant);
        deposer(etudiant, fichier("remplacement.pdf", pdf("remplacement"))).andExpect(status().isOk());
        assertFalse(Files.exists(cv.profil()));
        assertTrue(Files.isRegularFile(cv.candidature()));
        mvc.perform(get("/api/candidatures/{id}/cv", cv.candidatureId())
                        .header(HttpHeaders.AUTHORIZATION, bearer(etudiant)))
                .andExpect(status().isOk()).andExpect(content().bytes(pdf("candidature")));
        mvc.perform(multipart("/api/offres/{id}/candidatures", cv.offreId())
                        .header(HttpHeaders.AUTHORIZATION, bearer(etudiant)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Vous avez déjà candidaté à cette offre."));
    }

    private ResultActions deposer(Utilisateur compte, MockMultipartFile fichier) throws Exception {
        return mvc.perform(multipart(CV).file(fichier).header(HttpHeaders.AUTHORIZATION, bearer(compte)));
    }

    private ResultActions telecharger(Utilisateur compte) throws Exception {
        return mvc.perform(get(CV).header(HttpHeaders.AUTHORIZATION, bearer(compte)));
    }

    private ResultActions actionAdmin(String action, Utilisateur admin) throws Exception {
        return mvc.perform(put("/api/admin/utilisateurs/{id}/{action}", etudiant.getId(), action)
                .header(HttpHeaders.AUTHORIZATION, bearer(admin)));
    }

    private HttpResponse<String> deposerViaHttp(int taille) throws IOException, InterruptedException {
        String boundary = "stageflow-test-r4";
        byte[] octets = new byte[taille];
        byte[] signature = pdf("limite");
        System.arraycopy(signature, 0, octets, 0, signature.length);
        var requete = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + CV))
                .header(HttpHeaders.AUTHORIZATION, bearer(etudiant))
                .header(HttpHeaders.CONTENT_TYPE, "multipart/form-data; boundary=" + boundary)
                .POST(HttpRequest.BodyPublishers.concat(
                        HttpRequest.BodyPublishers.ofString("--" + boundary + "\r\n"
                                + "Content-Disposition: form-data; name=\"cv\"; filename=\"limite.pdf\"\r\n"
                                + "Content-Type: application/pdf\r\n\r\n"),
                        HttpRequest.BodyPublishers.ofByteArray(octets),
                        HttpRequest.BodyPublishers.ofString("\r\n--" + boundary + "--\r\n")))
                .timeout(java.time.Duration.ofSeconds(15)).build();
        return HttpClient.newHttpClient().send(requete, HttpResponse.BodyHandlers.ofString());
    }

    private static void attendre(CountDownLatch signal) {
        try {
            assertTrue(signal.await(10, TimeUnit.SECONDS));
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(exception);
        }
    }

    private ListeCv enregistrerLesDeuxCv(Etudiant titulaire) throws Exception {
        deposer(titulaire, fichier("profil.pdf", pdf("profil"))).andExpect(status().isOk());
        Offre offre = new Offre();
        offre.setTitre("Stage de test");
        offre.setDescription("Description de test");
        offre.setDuree(2);
        offre.setEntreprise(creerEntreprise());
        offres.saveAndFlush(offre);
        var fichier = stockage.store(fichier("candidature.pdf", pdf("candidature")));
        Candidature candidature = new Candidature();
        candidature.setEtudiant(titulaire);
        candidature.setOffre(offre);
        candidature.setCvFichier(fichier.fileName());
        candidature.setCvNomOriginal(fichier.originalFileName());
        candidatures.saveAndFlush(candidature);
        return new ListeCv(cheminProfil(titulaire), stockage.findStoredFile(fichier.fileName()),
                candidature.getId(), offre.getId());
    }

    private record ListeCv(Path profil, Path candidature, Long candidatureId, Long offreId) { }

    private Set<Path> fichiersProfil() throws IOException {
        try (var fichiers = Files.list(uploads.resolve("cv-profil"))) {
            return fichiers.collect(Collectors.toSet());
        }
    }

    private Path cheminProfil(Etudiant titulaire) {
        return stockage.findProfileFile(recharger(titulaire).getCvProfilFichier());
    }

    private Etudiant recharger(Etudiant titulaire) {
        return etudiants.findById(titulaire.getId()).orElseThrow();
    }

    private String bearer(Utilisateur compte) {
        return "Bearer " + jwtService.generateToken(compte);
    }

    private Etudiant creerEtudiant() {
        Etudiant compte = new Etudiant();
        initialiser(compte, Role.ETUDIANT);
        compte.setNom("Étudiant");
        compte.setPrenom("Test");
        return etudiants.saveAndFlush(compte);
    }

    private Entreprise creerEntreprise() {
        Entreprise compte = new Entreprise();
        initialiser(compte, Role.ENTREPRISE);
        compte.setNomEntreprise("Entreprise de test");
        return entreprises.saveAndFlush(compte);
    }

    private Administrateur creerAdmin() {
        Administrateur compte = new Administrateur();
        initialiser(compte, Role.ADMIN);
        compte.setNom("Administration de test");
        return administrateurs.saveAndFlush(compte);
    }

    private void initialiser(Utilisateur compte, Role role) {
        compte.setEmail(UUID.randomUUID() + "@example.test");
        compte.setRole(role);
        compte.setMotDePasse("inutilise-par-le-test-jwt");
    }

    private static MockMultipartFile fichier(String nom, byte[] octets) {
        return new MockMultipartFile("cv", nom, MediaType.APPLICATION_OCTET_STREAM_VALUE, octets);
    }

    private static byte[] pdf(String texte) {
        return ("%PDF-1.7\n" + texte).getBytes(StandardCharsets.UTF_8);
    }

    private static byte[] docx() throws IOException {
        var octets = new ByteArrayOutputStream();
        try (var zip = new ZipOutputStream(octets)) {
            zip.putNextEntry(new ZipEntry("word/document.xml"));
            zip.write("<document/>".getBytes(StandardCharsets.UTF_8));
            zip.closeEntry();
        }
        return octets.toByteArray();
    }
}
