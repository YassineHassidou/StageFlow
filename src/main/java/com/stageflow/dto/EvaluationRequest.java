package com.stageflow.dto;

import com.stageflow.validation.EvaluationRequestValide;
import tools.jackson.databind.JsonNode;

@EvaluationRequestValide
public record EvaluationRequest(JsonNode note, JsonNode commentaire) {
    public Integer noteEntiere() {
        return note.intValue();
    }

    public String commentaireNormalise() {
        String texte = commentaire == null || commentaire.isNull() ? null : commentaire.asString();
        return texte == null || texte.codePoints().allMatch(c -> Character.isWhitespace(c) || Character.isSpaceChar(c))
                ? null : texte;
    }
}
