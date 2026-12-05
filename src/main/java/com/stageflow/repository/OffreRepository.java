package com.stageflow.repository;

import com.stageflow.entity.Offre;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OffreRepository extends JpaRepository<Offre, Long> {
    List<Offre> findByEntrepriseId(Long entrepriseId);
    List<Offre> findBySecteurIgnoreCase(String secteur);
    List<Offre> findByTitreContainingIgnoreCaseOrDescriptionContainingIgnoreCase(String titre, String description);
}