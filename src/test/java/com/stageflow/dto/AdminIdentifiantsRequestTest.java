package com.stageflow.dto;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.stageflow.exception.ApiFieldException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.json.JsonMapper;

class AdminIdentifiantsRequestTest {
    private final JsonMapper mapper = JsonMapper.builder().build();

    @Test
    void conserveLesEspacesSignificatifsEtMasqueLeSecret() {
        var demande = mapper.readValue("""
            {"email":" Compte@Example.Test ", "motDePasse":" test R8 ", "confirmationMotDePasse":" test R8 "}
            """, AdminIdentifiantsRequest.class);
        assertThat(demande.email()).isEqualTo("compte@example.test");
        assertThat(demande.nouveauMotDePasse()).isEqualTo(" test R8 ");
        assertThat(demande.toString()).doesNotContain("test R8");
    }

    @ParameterizedTest
    @ValueSource(strings = {"12345678", "éééééééé"})
    void confirmationExacteObligatoire(String mot) {
        var demande = new AdminIdentifiantsRequest();
        demande.setMotDePasse(mapper.valueToTree(mot));
        demande.setConfirmationMotDePasse(mapper.valueToTree(mot + " "));
        assertThatThrownBy(demande::nouveauMotDePasse).isInstanceOfSatisfying(ApiFieldException.class,
                ex -> assertThat(ex.getFieldErrors()).containsOnlyKeys("confirmationMotDePasse"));
    }

    @Test
    void refuseLesEspacesInsecables() {
        var demande = new AdminIdentifiantsRequest();
        demande.setMotDePasse(mapper.valueToTree("\u00a0".repeat(8)));
        assertThatThrownBy(demande::nouveauMotDePasse).isInstanceOfSatisfying(ApiFieldException.class,
                ex -> assertThat(ex.getFieldErrors()).containsKey("motDePasse"));
    }
}
