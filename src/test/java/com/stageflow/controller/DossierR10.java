package com.stageflow.controller;

import static com.stageflow.controller.ConventionTestPdf.pdf;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.stageflow.entity.*;
import com.stageflow.repository.*;
import com.stageflow.security.JwtService;
import com.stageflow.service.*;
import java.nio.file.*;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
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

abstract class DossierR10 {
    static void smtpLocal(DynamicPropertyRegistry p, SmtpLocal serveur, boolean copie) {
        p.add("stageflow.mail.mode", () -> "SMTP");
        p.add("stageflow.mail.host", () -> "127.0.0.1");
        p.add("stageflow.mail.port", serveur::port);
        p.add("stageflow.mail.auth", () -> false);
        p.add("stageflow.mail.securite", () -> "LOCAL");
        p.add("stageflow.mail.cc-entreprise", () -> copie);
        p.add("stageflow.mail.from", () -> "stageflow@example.test");
    }

    static final String RELANCE = "/api/admin/conventions/{id}/relancer";
    static final String LISTE = "/api/admin/candidatures";
    static final String PDF = "/api/candidatures/{id}/convention";

    @TempDir static Path uploads;
    @DynamicPropertySource
    static void stockage(DynamicPropertyRegistry props) {
        props.add("app.upload-dir", uploads::toString);
    }

    @Autowired WebApplicationContext contexte;
    @Autowired UtilisateurRepository comptes;
    @Autowired OffreRepository offres;
    @Autowired CandidatureRepository dossiers;
    @Autowired JwtService jwt;
    @Autowired JdbcTemplate jdbc;
    @Autowired TransactionTemplate transactions;
    @Autowired ObjectMapper json;
    @Autowired AdminService administration;
    @Autowired ConventionEnvoiService suivi;
    @Autowired ConventionEnvoiProcessor traitement;
    MockMvc mvc;
    Administrateur administrateur;
    String admin;
    Etudiant etudiant;
    Entreprise entreprise;
    Offre offre;

    @BeforeEach
    void initialiser() {
        mvc = MockMvcBuilders.webAppContextSetup(contexte).apply(springSecurity()).build();
        administrateur = compte(new Administrateur(), Role.ADMIN);
        admin = jeton(administrateur);
        etudiant = compte(new Etudiant(), Role.ETUDIANT);
        entreprise = new Entreprise();
        entreprise.setNomEntreprise("Études & Associés");
        compte(entreprise, Role.ENTREPRISE);
        offre = new Offre();
        offre.setEntreprise(entreprise);
        offre.setTitre("Qualité <test>");
        offre.setDescription("Stage de test");
        offre.setDuree(3);
        offre.setPlaces(2);
        offre.setDateDebut(LocalDate.of(2030, 2, 1));
        offre.setDateFin(LocalDate.of(2030, 4, 30));
        offres.saveAndFlush(offre);
    }

    <T extends Utilisateur> T compte(T u, Role role) {
        u.setEmail(UUID.randomUUID()+"@example.test");
        u.setRole(role);
        u.setMotDePasse("fictif");
        return comptes.saveAndFlush(u);
    }

    long accepter(Etudiant e) throws Exception {
        var reponse = mvc.perform(multipart("/api/offres/{id}/candidatures", offre.getId())
                .file(new MockMultipartFile("cv", "cv.pdf", "application/pdf", pdf("CV")))
                .param("motivation", "Je souhaite approfondir mes compétences Java.")
                .param("nom","Noël").param("prenom","Léa").param("cne","CNE-"+e.getId())
                .param("cni","CNI-"+e.getId()).param("diplomes","Licence").param("province","Rabat")
                .param("ville","Rabat").param("dateNaissance","2001-05-12").param("lieuNaissance","Agadir")
                .header("Authorization",jeton(e))).andExpect(status().isCreated()).andReturn().getResponse();
        long id = json.readTree(reponse.getContentAsByteArray()).get("id").asLong();
        mvc.perform(put("/api/candidatures/{id}/accepter",id).header("Authorization",jeton(entreprise)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.statut").value("ACCEPTEE"));
        return id;
    }

    String jeton(Utilisateur u) { return "Bearer " + jwt.generateToken(u); }

    byte[] deposer(String nom) throws Exception {
        byte[] contenu = pdf(nom);
        mvc.perform(multipart("/api/admin/convention-document")
                .file(new MockMultipartFile("fichier",nom,"application/pdf",contenu))
                .header("Authorization",admin)).andExpect(status().isOk());
        return contenu;
    }

    ResultActions confirmer(long id) throws Exception {
        return mvc.perform(put(LISTE+"/{id}/confirmer",id).header("Authorization",admin));
    }

    ResultActions relancer(long id) throws Exception {
        return mvc.perform(post(RELANCE,id).header("Authorization",admin));
    }

    void terminer(long id) throws Exception {
        mvc.perform(post("/api/entreprise/candidatures/{id}/terminer",id)
                .contentType("application/json").content("{\"note\":18,\"commentaire\":\"Privé\"}")
                .header("Authorization",jeton(entreprise))).andExpect(status().isOk())
                .andExpect(jsonPath("$.statut").value("TERMINEE"));
    }

    Candidature dossier(long id) { return dossiers.findById(id).orElseThrow(); }
}
