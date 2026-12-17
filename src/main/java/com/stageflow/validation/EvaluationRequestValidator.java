package com.stageflow.validation;

import com.stageflow.dto.EvaluationRequest;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import tools.jackson.databind.JsonNode;

public class EvaluationRequestValidator implements ConstraintValidator<EvaluationRequestValide, EvaluationRequest> {
    @Override
    public boolean isValid(EvaluationRequest request, ConstraintValidatorContext context) {
        if (request == null) {
            return true;
        }
        String note = erreurNote(request.note());
        String commentaire = erreurCommentaire(request.commentaire());
        if (note == null && commentaire == null) {
            return true;
        }
        context.disableDefaultConstraintViolation();
        ajouterErreur(context, "note", note);
        ajouterErreur(context, "commentaire", commentaire);
        return false;
    }

    private static String erreurNote(JsonNode note) {
        if (note == null || note.isNull()) {
            return "La note est obligatoire.";
        }
        if (!note.isIntegralNumber()) {
            return "La note doit être un nombre entier.";
        }
        if (!note.canConvertToInt() || note.intValue() < 0 || note.intValue() > 20) {
            return "La note doit être comprise entre 0 et 20.";
        }
        return null;
    }

    private static String erreurCommentaire(JsonNode commentaire) {
        if (commentaire == null || commentaire.isNull()) {
            return null;
        }
        if (!commentaire.isString()) {
            return "Le commentaire doit être un texte.";
        }
        if (commentaire.asString().length() > 5000) {
            return "Le commentaire ne doit pas dépasser 5 000 caractères.";
        }
        return null;
    }

    private static void ajouterErreur(ConstraintValidatorContext context, String champ, String message) {
        if (message != null) {
            context.buildConstraintViolationWithTemplate(message).addPropertyNode(champ).addConstraintViolation();
        }
    }
}
