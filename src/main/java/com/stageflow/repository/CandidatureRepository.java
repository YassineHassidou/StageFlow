package com.stageflow.repository;

import com.stageflow.entity.Candidature;
import com.stageflow.entity.StatutCandidature;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CandidatureRepository extends JpaRepository<Candidature, Long> {
    @Query("""
            select c.id from Candidature c
            where c.statutEnvoiConvention = com.stageflow.entity.StatutEnvoiConvention.EN_ATTENTE
              and (c.envoiReserve = false or c.dateDerniereTentativeConvention < :seuil)
            order by c.id
            """)
    List<Long> envoisATraiter(java.time.LocalDateTime seuil, org.springframework.data.domain.Pageable limite);

    @Query("""
            select count(c) > 0 from Candidature c
            where c.envoiReserve = true and c.envoiSimule = false
              and (c.etudiant.id = :id or c.offre.entreprise.id = :id)
            """)
    boolean envoiActifPour(Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Candidature c where c.id = :id")
    Optional<Candidature> findByIdForUpdate(@Param("id") Long id);

    @Query("select c from Candidature c join fetch c.etudiant e join fetch c.offre o "
            + "join fetch o.entreprise where e.id = :etudiantId order by c.dateCandidature desc")
    List<Candidature> findByEtudiantIdWithDetails(@Param("etudiantId") Long etudiantId);

    @Query("select c.cvFichier from Candidature c where c.etudiant.id = :etudiantId and c.cvFichier is not null")
    List<String> findCvFichiersByEtudiantId(@Param("etudiantId") Long etudiantId);

    @Query("select c.cvFichier from Candidature c where c.offre.id in :offreIds and c.cvFichier is not null")
    List<String> findCvFichiersByOffreIdIn(@Param("offreIds") List<Long> offreIds);

    List<Candidature> findByOffreId(Long offreId);

    @Query("select c.offre.id as offreId, count(c.id) as nombreCandidatures, "
            + "sum(case when c.statut in :statutsAttribues then 1 else 0 end) as placesAttribuees "
            + "from Candidature c where c.offre.id in :offreIds group by c.offre.id")
    List<OffreStatistiquesProjection> statistiquesParOffre(@Param("offreIds") List<Long> offreIds,
            @Param("statutsAttribues") List<StatutCandidature> statutsAttribues);

    long countByOffreIdAndStatutIn(Long offreId, List<StatutCandidature> statuts);

    @Query("select c from Candidature c join fetch c.etudiant e join fetch c.offre o "
            + "join fetch o.entreprise entreprise where entreprise.id = :entrepriseId "
            + "and (:offreId is null or o.id = :offreId) "
            + "and (:statut is null or c.statut = :statut) order by c.dateCandidature desc")
    List<Candidature> findByEntrepriseIdWithDetails(@Param("entrepriseId") Long entrepriseId,
            @Param("offreId") Long offreId, @Param("statut") StatutCandidature statut);

    @Query("select c from Candidature c join fetch c.etudiant e join fetch c.offre o "
            + "join fetch o.entreprise where c.id = :id")
    Optional<Candidature> findByIdWithDetails(@Param("id") Long id);

    @Query("select c from Candidature c join fetch c.etudiant e join fetch c.offre o "
            + "join fetch o.entreprise where (:statut is null or c.statut = :statut) "
            + "order by c.dateCandidature desc")
    List<Candidature> findAllWithDetailsAndOptionalStatus(@Param("statut") StatutCandidature statut);

    @Query("select c from Candidature c join fetch c.etudiant e join fetch c.offre o "
            + "join fetch o.entreprise where e.id = :etudiantId and (:statut is null or c.statut = :statut) "
            + "order by c.dateCandidature desc")
    List<Candidature> findByEtudiantIdWithDetailsAndOptionalStatus(@Param("etudiantId") Long etudiantId,
            @Param("statut") StatutCandidature statut);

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
