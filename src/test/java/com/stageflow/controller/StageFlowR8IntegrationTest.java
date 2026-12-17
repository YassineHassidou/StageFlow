package com.stageflow.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.stageflow.entity.*;
import com.stageflow.repository.*;
import com.stageflow.security.JwtService;
import com.stageflow.service.CvStorageService;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:stageflow_r8;MODE=MySQL;DB_CLOSE_DELAY=-1",
        "spring.sql.init.mode=always", "spring.sql.init.encoding=UTF-8",
        "spring.sql.init.schema-locations=classpath:r3-schema-avant-migration.sql,classpath:schema.sql",
        "spring.jpa.hibernate.ddl-auto=update",
        "stageflow.admin.email=admin-r8@example.test", "stageflow.admin.password=AdminFictif8!"
})
class StageFlowR8IntegrationTest {
    private static final String USERS = "/api/admin/utilisateurs";
    private static final String LOGIN = "/api/auth/login";
    private static final String OFFRES = "/api/offres";
    private static final String INITIAL = "ExempleFictif8!";
    private static final String NOUVEAU = " Nouveau fictif 2026! ";
    @TempDir static Path uploads;
    @DynamicPropertySource
    static void stockage(DynamicPropertyRegistry props) {
        props.add("app.upload-dir", uploads::toString);
    }

    @Autowired WebApplicationContext context;
    @Autowired UtilisateurRepository comptes;
    @Autowired OffreRepository offres;
    @Autowired CandidatureRepository candidatures;
    @Autowired EvaluationRepository evaluations;
    @Autowired CvStorageService cv;
    @Autowired PasswordEncoder encoder;
    @Autowired JwtService jwt;
    @Autowired JdbcTemplate jdbc;
    @Autowired ObjectMapper json;
    @Value("${stageflow.jwt.secret}") String cle;
    private MockMvc mvc;
    private Utilisateur admin;
    private Etudiant etudiant;
    private Entreprise entreprise;
    private String token;
    private String hash;

    @BeforeEach
    void init() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        hash = encoder.encode(INITIAL);
        admin = comptes.findByEmail("admin-r8@example.test").orElseThrow();
        token = bearer(admin);
        etudiant = creer(new Etudiant(), Role.ETUDIANT);
        entreprise = creer(new Entreprise(), Role.ENTREPRISE);
    }

    private <T extends Utilisateur> T creer(T u, Role role) {
        u.setRole(role);
        u.setEmail(adresse());
        u.setMotDePasse(hash);
        if (u instanceof Etudiant e) {
            e.setNom("Test");
            e.setPrenom("Salma");
            e.setTelephone("0102030405");
            e.setCne(UUID.randomUUID().toString());
            e.setCni(UUID.randomUUID().toString());
            e.setFiliere("Génie logiciel");
            e.setNiveau("M2");
            e.setDiplomes("Licence");
            e.setProvince("Casablanca");
            e.setVille("Casablanca");
            e.setDateNaissance(LocalDate.of(2000, 5, 1));
            e.setLieuNaissance("Rabat");
        }
        if (u instanceof Entreprise e) {
            e.setNomEntreprise("Entreprise R8");
            e.setSecteur("Informatique");
            e.setNomDirigeant("Test");
            e.setAdresse("Casablanca");
        }
        return comptes.saveAndFlush(u);
    }

    private String adresse() { return UUID.randomUUID() + "@example.test"; }
    private String bearer(Utilisateur u) { return "Bearer " + jwt.generateToken(u); }
    private Utilisateur relire(Utilisateur u) { return comptes.findById(u.getId()).orElseThrow(); }
    private ResultActions requete(MockHttpServletRequestBuilder req, String auth) throws Exception {
        if (auth != null) req.header("Authorization", auth);
        return mvc.perform(req);
    }
    private ResultActions modifier(Utilisateur u, Map<String, ?> data) throws Exception {
        return requete(put(USERS + "/" + u.getId()).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsBytes(data)), token);
    }
    private Map<String, String> corps(String email, String mdp) {
        return Map.of("email", email, "motDePasse", mdp, "confirmationMotDePasse", mdp);
    }
    private ResultActions login(String email, String mdp) throws Exception {
        return mvc.perform(post(LOGIN).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsBytes(Map.of("email", email, "motDePasse", mdp))));
    }
    private ResultActions action(Utilisateur cible, String operation) throws Exception {
        return requete(put(USERS + "/" + cible.getId() + "/" + operation), token);
    }
    private void intact(Utilisateur cible) {
        Utilisateur apres = relire(cible);
        assertThat(apres.getEmail()).isEqualTo(cible.getEmail());
        assertThat(apres.getMotDePasse()).isEqualTo(cible.getMotDePasse());
        assertThat(apres.getVersionJeton()).isEqualTo(cible.getVersionJeton());
    }

    @Test
    void listeUnifieeLimiteeAuxChampsPublicsAdminEtAnciennesRoutes() throws Exception {
        var liste = json.readTree(requete(get(USERS), token).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray());
        for (Utilisateur u : List.of(admin, etudiant, entreprise)) {
            var ligne = liste.valueStream().filter(n -> n.get("id").longValue() == u.getId()).findFirst().orElseThrow();
            assertThat(ligne.propertyNames()).containsExactlyInAnyOrder("id","email","role","actif",
                    "nom","prenom","nomEntreprise","telephone");
            assertThat(ligne.get("role").asString()).isEqualTo(u.getRole().name());
            assertThat(ligne.toString()).doesNotContain(u.getMotDePasse());
        }
        for (String route : List.of("etudiants","entreprises")) {
            requete(get("/api/admin/" + route), token).andExpect(status().isOk());
        }
    }

    @Test
    void rechercheParNomRoleEntrepriseEtEmailSansCasse() throws Exception {
        for (String recherche : List.of("salma TEST", " EtUdIaNt ", "entreprise r8", entreprise.getEmail())) {
            requete(get(USERS).param("recherche", recherche), token).andExpect(status().isOk())
                    .andExpect(jsonPath("$[0].id").exists());
        }
        requete(get(USERS).param("recherche", adresse()), token).andExpect(content().json("[]"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"anonyme","etudiant","entreprise","invalide","adminBloque"})
    void accesRestreint(String role) throws Exception {
        var auth = switch (role) {
            case "etudiant" -> bearer(etudiant);
            case "entreprise" -> bearer(entreprise);
            case "invalide" -> "Bearer invalide";
            case "adminBloque" -> {
                var autre = creer(new Administrateur(), Role.ADMIN);
                String ancien = bearer(autre);
                autre.setActif(false);
                comptes.saveAndFlush(autre);
                yield ancien;
            }
            default -> null;
        };
        int code = role.equals("etudiant") || role.equals("entreprise") ? 403 : 401;
        requete(get(USERS), auth).andExpect(status().is(code));
        requete(put(USERS + "/" + etudiant.getId()).contentType(MediaType.APPLICATION_JSON)
                .content("{}"), auth).andExpect(status().is(code));
        intact(etudiant);
    }

    @Test
    void protectionDeTousLesAdminsEtUtilisateurAbsent() throws Exception {
        for (var cible : List.of(admin, creer(new Administrateur(), Role.ADMIN))) {
            modifier(cible, corps(adresse(), NOUVEAU)).andExpect(status().isForbidden());
            action(cible, "bloquer").andExpect(status().isBadRequest());
            action(cible, "debloquer").andExpect(status().isForbidden());
            requete(delete(USERS + "/" + cible.getId()), token).andExpect(status().isBadRequest());
            intact(cible);
        }
        requete(put(USERS + "/-9999").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"personne@example.test\"}"), token).andExpect(status().isNotFound());
    }

    @ParameterizedTest
    @ValueSource(strings = {"role","id","actif","bloque","candidatures","evaluations","cvProfilFichier","dateFin"})
    void refuseToutChampEtranger(String champ) throws Exception {
        modifier(etudiant, Map.of("email",adresse(),champ,"ADMIN")).andExpect(status().isBadRequest());
        intact(etudiant);
        assertThat(relire(etudiant).getRole()).isEqualTo(Role.ETUDIANT);
    }

    @ParameterizedTest
    @EnumSource(value = Role.class, names = {"ETUDIANT","ENTREPRISE"})
    void emailSeulPuisReattributionSansConfusion(Role role) throws Exception {
        var cible = role == Role.ETUDIANT ? etudiant : entreprise;
        String ancien = bearer(cible);
        String email = adresse();
        modifier(cible, Map.of("email","  "+email.toUpperCase(Locale.ROOT)+"  "))
                .andExpect(status().isOk()).andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.motDePasse").doesNotHaveJsonPath())
                .andExpect(jsonPath("$.id").value(cible.getId().intValue()));
        assertThat(relire(cible).getMotDePasse()).isEqualTo(hash);
        login(cible.getEmail(), INITIAL).andExpect(status().isUnauthorized());
        login(email.toUpperCase(Locale.ROOT), INITIAL).andExpect(status().isOk());
        requete(get(OFFRES), ancien).andExpect(status().isUnauthorized());
        var autre = role == Role.ETUDIANT ? creer(new Etudiant(),role) : creer(new Entreprise(),role);
        modifier(autre, Map.of("email",cible.getEmail())).andExpect(status().isOk());
        login(cible.getEmail(), INITIAL).andExpect(jsonPath("$.id").value(autre.getId().intValue()));
        requete(get(OFFRES), ancien).andExpect(status().isUnauthorized());
        modifier(cible, Map.of("email",adresse())).andExpect(status().isOk());
        requete(get(USERS), token).andExpect(status().isOk());
    }

    @ParameterizedTest
    @ValueSource(strings = {"","    ","invalide","a@@example.test","a b@example.test"})
    void emailInvalide(String email) throws Exception {
        modifier(etudiant, corps(email,NOUVEAU)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.email").exists());
        intact(etudiant);
    }

    @Test
    void emailObligatoire() throws Exception {
        modifier(etudiant,Map.of()).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.email").exists());
    }

    @ParameterizedTest
    @EnumSource(Role.class)
    void conflitsEntreTousLesRoles(Role role) throws Exception {
        var proprio = switch (role) {
            case ETUDIANT -> creer(new Etudiant(),role);
            case ENTREPRISE -> creer(new Entreprise(),role);
            case ADMIN -> admin;
        };
        for (var cible : List.of(etudiant,entreprise)) {
            modifier(cible, corps(" "+proprio.getEmail().toUpperCase(Locale.ROOT)+" ",NOUVEAU))
                    .andExpect(status().isConflict()).andExpect(jsonPath("$.error").value("Conflit"))
                    .andExpect(jsonPath("$.fieldErrors.email").value("Cette adresse e-mail est déjà utilisée."));
            intact(cible);
        }
    }

    @Test
    void anciennesAdressesEtInscriptionNormalisee() throws Exception {
        String mixte = "Mixte"+adresse();
        etudiant.setEmail(mixte);
        comptes.saveAndFlush(etudiant);
        login(" "+mixte.toLowerCase(Locale.ROOT)+" ", INITIAL).andExpect(status().isOk());
        modifier(etudiant,Map.of("email",mixte.toLowerCase(Locale.ROOT))).andExpect(status().isOk());
        intact(etudiant);
        modifier(entreprise,Map.of("email",mixte.toUpperCase(Locale.ROOT))).andExpect(status().isConflict());
        for (String email : List.of(mixte.toUpperCase(Locale.ROOT), adresse().toUpperCase(Locale.ROOT))) {
            var res = mvc.perform(post("/api/auth/register/etudiant").contentType(MediaType.APPLICATION_JSON)
                    .content(json.writeValueAsBytes(Map.of("email"," "+email+" ","nom","Test","prenom","Test",
                            "motDePasse",INITIAL))));
            if (email.equalsIgnoreCase(mixte)) res.andExpect(status().isConflict());
            else res.andExpect(status().isOk()).andExpect(jsonPath("$.email").value(email.toLowerCase(Locale.ROOT)));
        }
    }

    @Test
    void aucuneModificationConserveHashEtJwt() throws Exception {
        String jwtAvant = bearer(etudiant);
        modifier(etudiant,Map.of("email",etudiant.getEmail())).andExpect(status().isOk());
        modifier(etudiant,corps(etudiant.getEmail(),"")).andExpect(status().isOk());
        modifier(etudiant,corps(etudiant.getEmail(),INITIAL)).andExpect(status().isOk());
        var nul = new HashMap<String,String>();
        nul.put("email",etudiant.getEmail());
        nul.put("motDePasse",null);
        modifier(etudiant,nul).andExpect(status().isOk());
        intact(etudiant);
        requete(get(OFFRES),jwtAvant).andExpect(status().isOk());
    }

    @ParameterizedTest
    @EnumSource(value = Role.class, names = {"ETUDIANT","ENTREPRISE"})
    void changementSecretInvalideSeulementLesSessionsCiblees(Role role) throws Exception {
        var cible = role == Role.ETUDIANT ? etudiant : entreprise;
        var tiers = role == Role.ETUDIANT ? entreprise : etudiant;
        String avant = bearer(cible), autre = bearer(tiers);
        String resultat = modifier(cible,corps(cible.getEmail(),NOUVEAU)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String apres = relire(cible).getMotDePasse();
        assertThat(resultat).doesNotContain(NOUVEAU, apres, "motDePasse", "token");
        assertThat(apres).startsWith("$2").isNotEqualTo(hash);
        assertThat(encoder.matches(NOUVEAU,apres)).isTrue();
        login(cible.getEmail(),INITIAL).andExpect(status().isUnauthorized());
        login(cible.getEmail(),NOUVEAU.strip()).andExpect(status().isUnauthorized());
        var reponse = login(cible.getEmail(),NOUVEAU).andExpect(status().isOk()).andReturn().getResponse();
        String neuf = "Bearer " + json.readTree(reponse.getContentAsByteArray()).get("token").asString();
        requete(get(OFFRES),neuf).andExpect(status().isOk());
        requete(get(OFFRES),avant).andExpect(status().isUnauthorized());
        requete(get(OFFRES),autre).andExpect(status().isOk());
        requete(get(USERS),token).andExpect(status().isOk());
    }

    @Test
    void motsDePasseInvalidesSansEcriturePartielleNiFuite() throws Exception {
        for (String invalide : List.of("trop","          ","é".repeat(37),"a".repeat(73))) {
            modifier(etudiant,corps(adresse(),invalide)).andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.fieldErrors.motDePasse").exists());
            intact(etudiant);
        }
        for (var champs : List.of(Map.of("email",adresse(),"motDePasse",NOUVEAU),
                Map.of("email",adresse(),"motDePasse",NOUVEAU,"confirmationMotDePasse",INITIAL))) {
            var erreur = modifier(etudiant,champs).andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.fieldErrors.confirmationMotDePasse").exists())
                    .andReturn().getResponse().getContentAsString();
            assertThat(erreur).doesNotContain(NOUVEAU, INITIAL, hash);
            intact(etudiant);
        }
        modifier(etudiant,Map.of("email",adresse(),"confirmationMotDePasse",NOUVEAU))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.fieldErrors.motDePasse").exists());
        modifier(etudiant,Map.of("email",adresse(),"motDePasse",123456789,"confirmationMotDePasse",123456789))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.fieldErrors.motDePasse").exists());
        intact(etudiant);
        modifier(etudiant,corps(etudiant.getEmail(),"é".repeat(36))).andExpect(status().isOk());
    }

    @ParameterizedTest
    @EnumSource(value = Role.class, names = {"ETUDIANT","ENTREPRISE"})
    void suspensionPuisModificationEtReactivation(Role role) throws Exception {
        var cible = role == Role.ETUDIANT ? etudiant : entreprise;
        String avant = bearer(cible);
        action(cible,"bloquer").andExpect(status().isOk()).andExpect(jsonPath("$.actif").value(false));
        requete(get(OFFRES),avant).andExpect(status().isUnauthorized());
        action(cible,"debloquer").andExpect(status().isOk());
        requete(get(OFFRES),avant).andExpect(status().isUnauthorized());
        action(cible,"bloquer").andExpect(status().isOk());
        String email = adresse();
        modifier(cible,corps(email,NOUVEAU)).andExpect(status().isOk()).andExpect(jsonPath("$.actif").value(false));
        requete(get(USERS).param("recherche",email),token).andExpect(jsonPath("$[0].actif").value(false));
        login(email,NOUVEAU).andExpect(status().isUnauthorized());
        action(cible,"debloquer").andExpect(status().isOk()).andExpect(jsonPath("$.email").value(email));
        login(email,NOUVEAU).andExpect(status().isOk());
        requete(get(OFFRES),avant).andExpect(status().isUnauthorized());
    }

    @Test
    void migrationEtJetonHistoriqueAvecIdEtSansVersion() throws Exception {
        var ancien = comptes.findById(-1L).orElseThrow();
        assertThat(ancien.getVersionJeton()).isZero();
        var key = Keys.hmacShaKeyFor(Decoders.BASE64.decode(cle));
        var jeton = Jwts.builder().subject(ancien.getEmail()).claim("role","ETUDIANT")
                .expiration(new Date(System.currentTimeMillis()+60000));
        requete(get(OFFRES),"Bearer "+jeton.signWith(key).compact()).andExpect(status().isUnauthorized());
        String historique = "Bearer "+jeton.claim("id",ancien.getId()).signWith(key).compact();
        requete(get(OFFRES),historique).andExpect(status().isOk());
        modifier(ancien,Map.of("email",adresse())).andExpect(status().isOk());
        modifier(ancien,Map.of("email",ancien.getEmail())).andExpect(status().isOk());
        requete(get(OFFRES),historique).andExpect(status().isUnauthorized());
        assertThat(relire(ancien).getVersionJeton()).isEqualTo(2);
    }

    @Test
    void reattributionAVersionZeroApresSuppressionEtReinscription() throws Exception {
        String avant = bearer(etudiant);
        requete(delete(USERS + "/" + etudiant.getId()), token).andExpect(status().isNoContent());
        mvc.perform(post("/api/auth/register/etudiant").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsBytes(Map.of("email",etudiant.getEmail(),"nom","Nouveau",
                        "prenom","Test","motDePasse",INITIAL)))).andExpect(status().isOk());
        var nouveau = comptes.findByEmail(etudiant.getEmail()).orElseThrow();
        assertThat(nouveau.getId()).isNotEqualTo(etudiant.getId());
        assertThat(nouveau.getVersionJeton()).isEqualTo(etudiant.getVersionJeton());
        requete(get("/api/etudiant/profil"),avant).andExpect(status().isUnauthorized());
        requete(get("/api/etudiant/profil"),bearer(nouveau)).andExpect(status().isOk());
    }

    @Test
    void anciennesAdressesAmbiguesExigentLaCasseExacte() throws Exception {
        String email = etudiant.getEmail();
        entreprise.setEmail(email.toUpperCase(Locale.ROOT));
        comptes.saveAndFlush(entreprise);
        for (var compte : List.of(etudiant,entreprise)) {
            login(compte.getEmail(),INITIAL).andExpect(status().isOk())
                    .andExpect(jsonPath("$.id").value(compte.getId().intValue()));
        }
        login(email.replace("example","Example"),INITIAL).andExpect(status().isUnauthorized());
    }

    @Test
    void emailTropLongEtCorpsAbsent() throws Exception {
        modifier(etudiant,Map.of("email","a".repeat(256)+"@example.test")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.email").exists());
        requete(put(USERS + "/" + etudiant.getId()).contentType(MediaType.APPLICATION_JSON),token)
                .andExpect(status().isBadRequest());
        intact(etudiant);
    }

    @Test
    void deuxChangementsDeSecretSurUnCompteSontSerialises() throws Exception {
        var depart = new CyclicBarrier(2);
        var pool = Executors.newFixedThreadPool(2);
        try {
            var secrets = List.of("Fictif-A-8","Fictif-B-8");
            var requetes = secrets.stream().map(secret -> pool.submit(() -> {
                depart.await(5, TimeUnit.SECONDS);
                return modifier(etudiant, corps(etudiant.getEmail(),secret)).andReturn().getResponse().getStatus();
            })).toList();
            for (var requete : requetes) assertThat(requete.get(15,TimeUnit.SECONDS)).isEqualTo(200);
            Utilisateur apres = relire(etudiant);
            assertThat(apres.getVersionJeton()).isEqualTo(2);
            assertThat(secrets.stream().filter(m -> encoder.matches(m, apres.getMotDePasse())).count()).isOne();
            requete(get(OFFRES), bearer(etudiant)).andExpect(status().isUnauthorized());
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void concurrenceSurLaMemeAdresse() throws Exception {
        String email = adresse();
        var depart = new CyclicBarrier(2);
        var pool = Executors.newFixedThreadPool(2);
        try {
            var reponses = List.of(etudiant, entreprise).stream().map(cible -> pool.submit(() -> {
                depart.await(5, TimeUnit.SECONDS);
                return modifier(cible,corps(cible == etudiant ? email : email.toUpperCase(Locale.ROOT),NOUVEAU))
                        .andReturn().getResponse();
            })).toList();
            List<Integer> codes = new ArrayList<>();
            for (var future : reponses) {
                var rep = future.get(15,TimeUnit.SECONDS);
                codes.add(rep.getStatus());
                if (rep.getStatus()==409) {
                    assertThat(json.readTree(rep.getContentAsByteArray()).path("fieldErrors").has("email")).isTrue();
                }
            }
            assertThat(codes).containsExactlyInAnyOrder(200,409);
            var gagnant = comptes.findByEmail(email).orElseThrow();
            assertThat(encoder.matches(NOUVEAU,gagnant.getMotDePasse())).isTrue();
            intact(gagnant.getId().equals(etudiant.getId()) ? entreprise : etudiant);
        } finally {
            pool.shutdownNow();
        }
    }

    private Path profil(Etudiant e) {
        var fichier = cv.storeProfile(pdf());
        e.setCvProfilFichier(fichier.fileName());
        e.setCvProfilNomOriginal(fichier.originalFileName());
        comptes.saveAndFlush(e);
        return cv.findProfileFile(fichier.fileName());
    }

    private MockMultipartFile pdf() {
        return new MockMultipartFile("cv","test.pdf","application/pdf",
                "%PDF-1.7\nCV fictif R8".getBytes(StandardCharsets.UTF_8));
    }

    private Candidature dossier(Etudiant e, Entreprise societe, SourceCv source, boolean termine) {
        Offre offre = new Offre();
        offre.setTitre("Stage R8");
        offre.setDescription("Stage fictif");
        offre.setEntreprise(societe);
        offre.setDuree(3);
        offre.setDatePublication(LocalDate.now());
        offres.saveAndFlush(offre);
        var c = new Candidature();
        c.setEtudiant(e);
        c.setOffre(offre);
        c.setMotivation("Ma motivation pour le stage R8");
        c.setSourceCv(source);
        if (source == SourceCv.CANDIDATURE) {
            c.setCvFichier(cv.store(pdf()).fileName());
            c.setCvNomOriginal("test.pdf");
        }
        c.setDateConfirmation(LocalDateTime.now());
        c.setStatut(termine ? StatutCandidature.TERMINEE : StatutCandidature.EN_COURS);
        if (termine) c.setDateFinReelle(LocalDate.now());
        candidatures.saveAndFlush(c);
        if (termine) {
            Evaluation evaluation = new Evaluation();
            evaluation.setCandidature(c);
            evaluation.setDateEvaluation(LocalDateTime.now());
            evaluation.setNote(17);
            evaluations.saveAndFlush(evaluation);
        }
        return c;
    }

    @ParameterizedTest
    @ValueSource(booleans = {true,false})
    void integriteEtSuppressionCiblee(boolean supprimerEtudiant) throws Exception {
        var tiers = creer(new Etudiant(),Role.ETUDIANT);
        var autre = creer(new Entreprise(),Role.ENTREPRISE);
        Path fichier = profil(etudiant), temoin = profil(tiers);
        var fini = dossier(etudiant,entreprise,SourceCv.CANDIDATURE,true);
        var enCours = dossier(etudiant,entreprise,SourceCv.PROFIL,false);
        var independant = dossier(tiers,autre,SourceCv.CANDIDATURE,true);
        Path specifique = cv.findStoredFile(fini.getCvFichier());
        Path autreCv = cv.findStoredFile(independant.getCvFichier());
        List<String> tables = List.of("etudiants","entreprises","offres","candidatures","evaluations");
        var avant = tables.stream().map(table -> jdbc.queryForList("select * from "+table+" order by id")).toList();
        for (var u : List.of(etudiant,entreprise)) {
            modifier(u,corps(adresse(),NOUVEAU)).andExpect(status().isOk());
            action(u,"bloquer").andExpect(status().isOk());
            action(u,"debloquer").andExpect(status().isOk());
        }
        assertThat(tables.stream().map(table -> jdbc.queryForList("select * from "+table+" order by id")).toList())
                .isEqualTo(avant);
        assertThat(fichier).isRegularFile();
        assertThat(specifique).isRegularFile();
        var cible = relire(supprimerEtudiant ? etudiant : entreprise);
        String ancien = bearer(cible);
        requete(delete(USERS+"/"+cible.getId()),token).andExpect(status().isNoContent());
        assertThat(comptes.existsById(cible.getId())).isFalse();
        assertThat(candidatures.existsById(fini.getId())).isFalse();
        assertThat(candidatures.existsById(enCours.getId())).isFalse();
        assertThat(evaluations.existsByCandidatureId(fini.getId())).isFalse();
        assertThat(offres.existsById(fini.getOffre().getId())).isEqualTo(supprimerEtudiant);
        assertThat(specifique).doesNotExist();
        if (supprimerEtudiant) assertThat(fichier).doesNotExist();
        else assertThat(fichier).isRegularFile();
        assertThat(temoin).isRegularFile();
        assertThat(autreCv).isRegularFile();
        assertThat(evaluations.existsByCandidatureId(independant.getId())).isTrue();
        requete(get(OFFRES),ancien).andExpect(status().isUnauthorized());
    }
}
