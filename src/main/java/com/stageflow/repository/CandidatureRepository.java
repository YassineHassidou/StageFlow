package com.stageflow.repository;

import com.stageflow.entity.Candidature;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CandidatureRepository extends JpaRepository<Candidature, Long> {
    List<Candidature> findByEtudiantId(Long etudiantId);
    List<Candidature> findByOffreId(Long offreId);
    List<Candidature> findByOffreEntrepriseId(Long entrepriseId);
    boolean existsByEtudiantIdAndOffreId(Long etudiantId, Long offreId);
    long countByOffreId(Long offreId);
}