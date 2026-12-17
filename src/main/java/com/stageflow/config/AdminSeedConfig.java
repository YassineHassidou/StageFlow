package com.stageflow.config;

import com.stageflow.entity.Administrateur;
import com.stageflow.entity.Role;
import com.stageflow.entity.Utilisateur;
import com.stageflow.repository.AdministrateurRepository;
import com.stageflow.repository.UtilisateurRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;

@Configuration
@RequiredArgsConstructor
public class AdminSeedConfig {
    private final UtilisateurRepository utilisateurRepository;
    private final AdministrateurRepository administrateurRepository;
    private final PasswordEncoder passwordEncoder;

    @Bean
    CommandLineRunner seedAdministrateur(
            @Value("${stageflow.admin.email}") String email,
            @Value("${stageflow.admin.password}") String motDePasse,
            @Value("${stageflow.admin.nom}") String nom) {
        return args -> {
            if (!utilisateurRepository.existsByEmail(email)) {
                Administrateur admin = new Administrateur();
                admin.setEmail(Utilisateur.normaliserEmail(email));
                admin.setMotDePasse(passwordEncoder.encode(motDePasse));
                admin.setRole(Role.ADMIN);
                admin.setActif(true);
                admin.setNom(nom);
                administrateurRepository.save(admin);
            }
        };
    }
}