package com.stageflow.service;

import com.stageflow.dto.EvaluationResponse;
import com.stageflow.entity.Candidature;
import com.stageflow.entity.StatutCandidature;
import com.stageflow.repository.EvaluationRepository;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class EvaluationService {
    private final EvaluationRepository evaluationRepository;

    Map<Long, EvaluationResponse> pourCandidatures(List<Candidature> candidaturesAutorisees) {
        List<Long> ids = candidaturesAutorisees.stream()
                .filter(candidature -> candidature.getStatut() == StatutCandidature.TERMINEE)
                .map(Candidature::getId)
                .toList();
        if (ids.isEmpty()) {
            return Map.of();
        }
        Map<Long, EvaluationResponse> evaluations = new HashMap<>();
        evaluationRepository.findByCandidatureIds(ids).forEach(evaluation ->
                evaluations.put(evaluation.getCandidature().getId(), EvaluationResponse.from(evaluation)));
        return evaluations;
    }
}
