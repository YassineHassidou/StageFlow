package com.stageflow.repository;

import com.stageflow.entity.Candidature;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CandidatureRepository extends JpaRepository<Candidature, Long> {
    @Query("select c from Candidature c join fetch c.etudiant e join fetch c.offre o "
            + "join fetch o.entreprise where e.id = :etudiantId order by c.dateCandidature desc")
    List<Candidature> findByEtudiantIdWithDetails(@Param("etudiantId") Long etudiantId);

    List<Candidature> findByOffreId(Long offreId);

    @Query("select c from Candidature c join fetch c.etudiant e join fetch c.offre o "
            + "join fetch o.entreprise entreprise where entreprise.id = :entrepriseId "
            + "and (:offreId is null or o.id = :offreId) order by c.dateCandidature desc")
    List<Candidature> findByEntrepriseIdWithDetails(@Param("entrepriseId") Long entrepriseId,
                                                    @Param("offreId") Long offreId);

    @Query("select c from Candidature c join fetch c.etudiant e join fetch c.offre o "
            + "join fetch o.entreprise where c.id = :id")
    Optional<Candidature> findByIdWithDetails(@Param("id") Long id);

    boolean existsByEtudiantIdAndOffreId(Long etudiantId, Long offreId);
    long countByOffreId(Long offreId);

    @Modifying
    @Query("delete from Candidature c where c.etudiant.id = :etudiantId")
    int deleteByEtudiantId(@Param("etudiantId") Long etudiantId);

    @Modifying
    @Query("delete from Candidature c where c.offre.id = :offreId")
    int deleteByOffreId(@Param("offreId") Long offreId);

    @Modifying
    @Query("delete from Candidature c where c.offre.id in :offreIds")
    int deleteByOffreIdIn(@Param("offreIds") List<Long> offreIds);
}
