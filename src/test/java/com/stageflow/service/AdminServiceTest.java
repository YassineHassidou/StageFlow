package com.stageflow.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.stageflow.entity.Administrateur;
import com.stageflow.entity.Entreprise;
import com.stageflow.entity.Etudiant;
import com.stageflow.entity.Offre;
import com.stageflow.entity.Role;
import com.stageflow.repository.CandidatureRepository;
import com.stageflow.repository.EntrepriseRepository;
import com.stageflow.repository.EtudiantRepository;
import com.stageflow.repository.OffreRepository;
import com.stageflow.repository.UtilisateurRepository;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

@ExtendWith(MockitoExtension.class)
class AdminServiceTest {
    @Mock
    private jakarta.persistence.EntityManager entityManager;
    @Mock
    private EtudiantRepository etudiantRepository;
    @Mock
    private EntrepriseRepository entrepriseRepository;
    @Mock
    private UtilisateurRepository utilisateurRepository;
    @Mock
    private OffreRepository offreRepository;
    @Mock
    private CandidatureRepository candidatureRepository;
    @Mock
    private CvStorageService cvStorageService;
    @InjectMocks
    private AdminService adminService;

    @Test
    void adminAccountCannotBeBlocked() {
        Administrateur admin = new Administrateur();
        admin.setId(5L);
        admin.setRole(Role.ADMIN);
        admin.setActif(true);
        when(utilisateurRepository.findById(5L)).thenReturn(Optional.of(admin));

        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> adminService.bloquer(5L));

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
        assertEquals("Un administrateur ne peut pas être bloqué.", exception.getReason());
        verify(utilisateurRepository, never()).save(admin);
    }

    @Test
    void deletingCompanyRemovesApplicationsThenOffersThenCompany() {
        Entreprise entreprise = new Entreprise();
        entreprise.setId(8L);
        entreprise.setRole(Role.ENTREPRISE);
        Offre first = new Offre();
        first.setId(21L);
        Offre second = new Offre();
        second.setId(22L);
        List<Offre> offres = List.of(first, second);
        when(utilisateurRepository.findById(8L)).thenReturn(Optional.of(entreprise));
        when(offreRepository.trouverParEntreprise(8L)).thenReturn(offres);
        when(candidatureRepository.findCvFichiersByOffreIdIn(List.of(21L, 22L))).thenReturn(List.of("stage.pdf"));

        adminService.supprimer(8L);

        InOrder order = inOrder(candidatureRepository, cvStorageService, offreRepository, utilisateurRepository);
        order.verify(candidatureRepository).findCvFichiersByOffreIdIn(List.of(21L, 22L));
        order.verify(cvStorageService).deleteAfterCommit("stage.pdf");
        order.verify(candidatureRepository).deleteByOffreIdIn(List.of(21L, 22L));
        order.verify(offreRepository).deleteAll(offres);
        order.verify(utilisateurRepository).delete(entreprise);
    }

    @Test
    void deletingStudentRemovesApplicationsBeforeStudent() {
        Etudiant etudiant = new Etudiant();
        etudiant.setId(9L);
        etudiant.setRole(Role.ETUDIANT);
        etudiant.setCvProfilFichier("profil.pdf");
        when(etudiantRepository.findByIdForUpdate(9L)).thenReturn(Optional.of(etudiant));
        when(candidatureRepository.findCvFichiersByEtudiantId(9L)).thenReturn(List.of("candidature.pdf"));

        adminService.supprimer(9L);

        InOrder order = inOrder(etudiantRepository, cvStorageService, candidatureRepository, utilisateurRepository);
        order.verify(etudiantRepository).findByIdForUpdate(9L);
        order.verify(cvStorageService).deleteProfileAfterCommit("profil.pdf");
        order.verify(cvStorageService).deleteAfterCommit("candidature.pdf");
        order.verify(candidatureRepository).deleteByEtudiantId(9L);
        order.verify(utilisateurRepository).delete(etudiant);
    }
}
