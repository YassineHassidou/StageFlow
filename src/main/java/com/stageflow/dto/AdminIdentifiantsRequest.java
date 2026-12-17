package com.stageflow.dto;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.stageflow.entity.Utilisateur;
import com.stageflow.exception.ApiFieldException;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.http.HttpStatus;
import tools.jackson.databind.JsonNode;

public final class AdminIdentifiantsRequest {
    @NotBlank(message = "L’adresse e-mail est obligatoire.")
    @Email(message = "L’adresse e-mail est invalide.")
    @Size(max = 255, message = "L’adresse e-mail ne doit pas dépasser 255 caractères.")
    private String email;
    private JsonNode motDePasse;
    private JsonNode confirmationMotDePasse;
    private boolean champInterdit;

    public void setEmail(String email) {
        this.email = Utilisateur.normaliserEmail(email);
    }

    public String email() {
        return email;
    }

    public void setMotDePasse(JsonNode valeur) {
        motDePasse = valeur;
    }

    public void setConfirmationMotDePasse(JsonNode valeur) {
        confirmationMotDePasse = valeur;
    }

    @JsonAnySetter
    public void refuserChamp(String nom, JsonNode valeur) {
        champInterdit = true;
    }

    private static boolean absent(JsonNode valeur) {
        return valeur == null || valeur.isNull() || (valeur.isString() && valeur.asString().isEmpty());
    }

    public String nouveauMotDePasse() {
        if (champInterdit) {
            throw new ApiFieldException(HttpStatus.BAD_REQUEST, "La requête contient un champ non autorisé.", Map.of());
        }
        if (absent(motDePasse) && absent(confirmationMotDePasse)) return null;
        Map<String, String> erreurs = new LinkedHashMap<>();
        String secret = motDePasse != null && motDePasse.isString() ? motDePasse.asString() : "";
        if (secret.length() < 8 || secret.getBytes(StandardCharsets.UTF_8).length > 72
                || secret.codePoints().allMatch(c -> Character.isWhitespace(c) || Character.isSpaceChar(c))) {
            erreurs.put("motDePasse", "Le mot de passe ne respecte pas les règles de sécurité.");
        }
        if (absent(confirmationMotDePasse)) {
            erreurs.put("confirmationMotDePasse", "La confirmation du mot de passe est obligatoire.");
        } else if (!confirmationMotDePasse.isString() || !secret.equals(confirmationMotDePasse.asString())) {
            erreurs.put("confirmationMotDePasse", "Les mots de passe ne correspondent pas.");
        }
        if (!erreurs.isEmpty()) {
            throw new ApiFieldException(HttpStatus.BAD_REQUEST, "Les données sont invalides.", erreurs);
        }
        return secret;
    }
}
