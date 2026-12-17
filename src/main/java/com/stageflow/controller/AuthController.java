package com.stageflow.controller;

import com.stageflow.dto.AuthResponse;
import com.stageflow.dto.LoginRequest;
import com.stageflow.dto.RegisterEntrepriseRequest;
import com.stageflow.dto.RegisterEtudiantRequest;
import com.stageflow.entity.Entreprise;
import com.stageflow.entity.Etudiant;
import com.stageflow.entity.Role;
import com.stageflow.entity.Utilisateur;
import com.stageflow.repository.EntrepriseRepository;
import com.stageflow.repository.EtudiantRepository;
import com.stageflow.repository.UtilisateurRepository;
import com.stageflow.security.JwtService;
import com.stageflow.security.UtilisateurDetails;
import com.stageflow.exception.ApiFieldException;
import jakarta.validation.Valid;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {
    private final UtilisateurRepository utilisateurRepository;
    private final EtudiantRepository etudiantRepository;
    private final EntrepriseRepository entrepriseRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;

    @PostMapping("/register/etudiant")
    public AuthResponse registerEtudiant(@Valid @RequestBody RegisterEtudiantRequest request) {
        verifierInscription(request.email(), request.motDePasse());
        Etudiant etudiant = new Etudiant();
        etudiant.setEmail(request.email());
        etudiant.setMotDePasse(passwordEncoder.encode(request.motDePasse()));
        etudiant.setRole(Role.ETUDIANT);
        etudiant.setActif(true);
        etudiant.setNom(request.nom());
        etudiant.setPrenom(request.prenom());
        etudiant.setTelephone(request.telephone());
        etudiant.setFiliere(request.filiere());
        etudiant.setNiveau(request.niveau());
        return creerReponse(etudiantRepository.save(etudiant));
    }

    @PostMapping("/register/entreprise")
    public AuthResponse registerEntreprise(@Valid @RequestBody RegisterEntrepriseRequest request) {
        verifierInscription(request.email(), request.motDePasse());
        Entreprise entreprise = new Entreprise();
        entreprise.setEmail(request.email());
        entreprise.setMotDePasse(passwordEncoder.encode(request.motDePasse()));
        entreprise.setRole(Role.ENTREPRISE);
        entreprise.setActif(true);
        entreprise.setNomEntreprise(request.nomEntreprise());
        entreprise.setSecteur(request.secteur());
        entreprise.setNomDirigeant(request.nomDirigeant());
        entreprise.setAdresse(request.adresse());
        entreprise.setSiteWeb(request.siteWeb());
        return creerReponse(entrepriseRepository.save(entreprise));
    }

    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest request) {
        if (request.motDePasse().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Identifiants invalides");
        }
        Utilisateur utilisateur = utilisateurRepository.findByEmail(request.email())
                .or(() -> utilisateurRepository.pourConnexion(request.email()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Identifiants invalides"));
        if (!utilisateur.isActif()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Compte bloqué");
        }
        try {
            Authentication authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(utilisateur.getEmail(), request.motDePasse()));
            if (!authentication.isAuthenticated()
                    || !(authentication.getPrincipal() instanceof UtilisateurDetails details)
                    || !details.getUtilisateur().getId().equals(utilisateur.getId())) {
                throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Identifiants invalides");
            }
            return creerReponse(details.getUtilisateur());
        } catch (AuthenticationException exception) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Identifiants invalides");
        }
    }

    private void verifierInscription(String email, String secret) {
        if (secret.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ApiFieldException(HttpStatus.BAD_REQUEST, "Mot de passe trop long.",
                    Map.of("motDePasse", "Le mot de passe ne doit pas dépasser 72 octets UTF-8."));
        }
        if (utilisateurRepository.existsByEmail(email)) {
            throw ApiFieldException.emailIndisponible();
        }
    }

    private AuthResponse creerReponse(Utilisateur utilisateur) {
        return new AuthResponse(jwtService.generateToken(utilisateur), utilisateur.getRole(),
                utilisateur.getId(), utilisateur.getEmail());
    }
}
