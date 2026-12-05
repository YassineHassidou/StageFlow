package com.stageflow.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

import com.stageflow.dto.LoginRequest;
import com.stageflow.entity.Etudiant;
import com.stageflow.entity.Role;
import com.stageflow.repository.EntrepriseRepository;
import com.stageflow.repository.EtudiantRepository;
import com.stageflow.repository.UtilisateurRepository;
import com.stageflow.security.JwtService;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

@ExtendWith(MockitoExtension.class)
class AuthControllerTest {
    @Mock
    private UtilisateurRepository utilisateurRepository;
    @Mock
    private EtudiantRepository etudiantRepository;
    @Mock
    private EntrepriseRepository entrepriseRepository;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private AuthenticationManager authenticationManager;
    @Mock
    private JwtService jwtService;
    @InjectMocks
    private AuthController authController;

    @Test
    void blockedUserCannotLogIn() {
        Etudiant etudiant = new Etudiant();
        etudiant.setEmail("bloque@example.com");
        etudiant.setRole(Role.ETUDIANT);
        etudiant.setActif(false);
        when(utilisateurRepository.findByEmail(etudiant.getEmail())).thenReturn(Optional.of(etudiant));

        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> authController.login(new LoginRequest(etudiant.getEmail(), "MotDePasse123!")));

        assertEquals(HttpStatus.UNAUTHORIZED, exception.getStatusCode());
        assertEquals("Compte bloqué", exception.getReason());
    }
}
