package com.stageflow.repository;

import com.stageflow.entity.Utilisateur;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UtilisateurRepository extends JpaRepository<Utilisateur, Long> {
    Optional<Utilisateur> findByEmail(String email);

    @Query("select u from Utilisateur u where lower(trim(u.email)) = lower(trim(:email))")
    List<Utilisateur> parEmailNormalise(String email);

    default boolean existsByEmail(String email) {
        return !parEmailNormalise(email).isEmpty();
    }

    // Préserver la connexion exacte si deux anciennes lignes diffèrent seulement par la casse.
    default Optional<Utilisateur> pourConnexion(String email) {
        List<Utilisateur> comptes = parEmailNormalise(email);
        return comptes.size() == 1 ? Optional.of(comptes.get(0)) : Optional.empty();
    }
}