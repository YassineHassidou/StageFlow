package com.stageflow.repository;

import com.stageflow.entity.Evaluation;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface EvaluationRepository extends JpaRepository<Evaluation, Long> {
    Optional<Evaluation> findByCandidatureId(Long candidatureId);

    boolean existsByCandidatureId(Long candidatureId);

    @Query("select e from Evaluation e join fetch e.candidature c where c.id in :candidatureIds")
    List<Evaluation> findByCandidatureIds(@Param("candidatureIds") Collection<Long> candidatureIds);
}
