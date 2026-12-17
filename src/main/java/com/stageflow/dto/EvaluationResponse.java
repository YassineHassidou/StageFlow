package com.stageflow.dto;

import com.stageflow.entity.Evaluation;
import java.time.LocalDateTime;

public record EvaluationResponse(Long id, Integer note, String commentaire, LocalDateTime dateEvaluation) {
    public static EvaluationResponse from(Evaluation evaluation) {
        return evaluation == null ? null : new EvaluationResponse(evaluation.getId(), evaluation.getNote(),
                evaluation.getCommentaire(), evaluation.getDateEvaluation());
    }
}
