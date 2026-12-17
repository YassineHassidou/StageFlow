package com.stageflow.repository;

import com.stageflow.entity.Offre;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import com.stageflow.entity.StatutOffre;

public interface OffreRepository extends JpaRepository<Offre, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from Offre o where o.id = :id")
    Optional<Offre> findByIdForUpdate(@Param("id") Long id);

    @Query("select o from Offre o join fetch o.entreprise e where o.id = :id")
    Optional<Offre> findByIdWithEntreprise(@Param("id") Long id);

    @Query("select o from Offre o join fetch o.entreprise e "
            + "where (o.statut is null or o.statut = :statut) "
            + "and (o.visible is null or o.visible = true) "
            + "and (:keyword is null or lower(o.titre) like lower(concat('%', :keyword, '%')) "
            + "or lower(o.description) like lower(concat('%', :keyword, '%'))) "
            + "and (:secteur is null or lower(o.secteur) = lower(:secteur)) "
            + "and (o.dateLimite is null or o.dateLimite >= current_date) "
            + "order by o.datePublication desc")
    List<Offre> rechercherCatalogue(@Param("keyword") String keyword, @Param("secteur") String secteur,
                                   @Param("statut") StatutOffre statut);

    @Query("select o from Offre o join fetch o.entreprise e "
            + "where (:keyword is null or lower(o.titre) like lower(concat('%', :keyword, '%')) "
            + "or lower(o.description) like lower(concat('%', :keyword, '%'))) "
            + "and (:secteur is null or lower(o.secteur) = lower(:secteur)) "
            + "and (o.dateLimite is null or o.dateLimite >= current_date) "
            + "order by o.datePublication desc")
    List<Offre> rechercher(@Param("keyword") String keyword, @Param("secteur") String secteur);

    @Query("select o from Offre o join fetch o.entreprise e where e.id = :entrepriseId order by o.datePublication desc")
    List<Offre> trouverParEntreprise(@Param("entrepriseId") Long entrepriseId);

    @Query("select o from Offre o join fetch o.entreprise order by o.datePublication desc")
    List<Offre> findAllWithEntreprise();
}
