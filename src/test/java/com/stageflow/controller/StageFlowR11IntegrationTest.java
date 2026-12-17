package com.stageflow.controller;

import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {"spring.datasource.url=jdbc:h2:mem:r11;MODE=MySQL;DB_CLOSE_DELAY=-1",
        "stageflow.mail.mode=LOG"})
class StageFlowR11IntegrationTest extends DossierR10 {
    @Test void longueursProfilAvantPersistance() throws Exception {
        String texte = "x".repeat(256);
        mvc.perform(put("/api/etudiant/profil").header("Authorization",jeton(etudiant)).contentType("application/json")
                .content(json.writeValueAsBytes(Map.of("nom","Profil","prenom","Camille",
                        "telephone",texte,"filiere",texte,"niveau",texte))))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.fieldErrors.telephone").exists())
                .andExpect(jsonPath("$.fieldErrors.filiere").exists()).andExpect(jsonPath("$.fieldErrors.niveau").exists());
    }

    @Test void jetonSigneMaisExpire() throws Exception {
        var horlogePassee = new com.stageflow.security.JwtService(
                contexte.getEnvironment().getRequiredProperty("stageflow.jwt.secret"), -60000);
        mvc.perform(get(LISTE).header("Authorization", "Bearer " + horlogePassee.generateToken(administrateur)))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.status").value(401));
    }

    @ParameterizedTest
    @ValueSource(strings={"etudiant","entreprise"})
    void longueurBcryptEnOctets(String role) throws Exception {
        String chemin = "/api/auth/register/" + role;
        String email = role + "@example.test";
        for (int taille : new int[]{37,36}) {
            var requete = new java.util.HashMap<>(Map.of("email",email,"motDePasse","é".repeat(taille)));
            if (role.equals("etudiant")) {
                requete.put("nom","Essai");
                requete.put("prenom","Camille");
            } else requete.put("nomEntreprise","Essai");
            var reponse = mvc.perform(post(chemin).contentType("application/json")
                    .content(json.writeValueAsBytes(requete)));
            if (taille == 37) reponse.andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.fieldErrors.motDePasse").isNotEmpty());
            else reponse.andExpect(status().isOk()).andExpect(jsonPath("$.token").isNotEmpty());
        }
        mvc.perform(post("/api/auth/login").contentType("application/json")
                .content(json.writeValueAsBytes(Map.of("email",email,"motDePasse","é".repeat(37)))))
                .andExpect(status().isUnauthorized());
    }

    @Test void limitesOffreAvantPersistance() throws Exception {
        mvc.perform(post("/api/offres").header("Authorization",jeton(entreprise)).contentType("application/json")
                .content(json.writeValueAsBytes(Map.of("titre","x".repeat(256),"description","x".repeat(5001),
                        "secteur","Web","duree",3,"dateLimite",java.time.LocalDate.now().plusDays(1)))))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.fieldErrors.titre").exists())
                .andExpect(jsonPath("$.fieldErrors.description").exists());
    }

    @ParameterizedTest
    @ValueSource(strings={"diplome","cv"})
    void longueurChampsCandidature(String champ) throws Exception {
        var nom = champ.equals("cv") ? "x".repeat(252)+".pdf" : "stage.pdf";
        mvc.perform(multipart("/api/offres/{id}/candidatures",offre.getId())
                .file(new MockMultipartFile("cv",nom,"application/pdf",ConventionTestPdf.pdf("CV")))
                .param("diplome",champ.equals("diplome") ? "x".repeat(256) : "Licence")
                .param("motivation","Je souhaite rejoindre cette équipe.")
                .header("Authorization",jeton(etudiant))).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors."+champ).exists());
    }
}
