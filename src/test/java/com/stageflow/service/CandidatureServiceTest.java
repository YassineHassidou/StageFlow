package com.stageflow.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.stageflow.entity.Candidature;
import com.stageflow.entity.Entreprise;
import com.stageflow.entity.Etudiant;
import com.stageflow.entity.Offre;
import com.stageflow.entity.StatutCandidature;
import com.stageflow.entity.StatutOffre;
import com.stageflow.repository.CandidatureRepository;
import com.stageflow.repository.OffreRepository;
import com.stageflow.repository.UtilisateurRepository;
import java.time.LocalDate;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.server.ResponseStatusException;

@ExtendWith(MockitoExtension.class)
class CandidatureServiceTest {
    @Mock
    private CandidatureRepository candidatureRepository;
    @Mock
    private OffreRepository offreRepository;
    @Mock
    private UtilisateurRepository utilisateurRepository;
    @Mock
    private CvStorageService cvStorageService;
    @InjectMocks
    private CandidatureService candidatureService;

    private Etudiant etudiant;
    private Entreprise entreprise;
    private Offre offre;

    @BeforeEach
    void setUp() {
        etudiant = new Etudiant();
        etudiant.setId(1L);
        etudiant.setEmail("etudiant@test.fr");

        entreprise = new Entreprise();
        entreprise.setId(2L);
        entreprise.setEmail("entreprise@test.fr");
        entreprise.setNomEntreprise("Entreprise Exemple");

        offre = new Offre();
        offre.setId(3L);
        offre.setTitre("Stage Java");
        offre.setEntreprise(entreprise);
    }

    @Test
    void refuseDuplicateApplicationWith409() {
        when(utilisateurRepository.findByEmail(etudiant.getEmail())).thenReturn(Optional.of(etudiant));
        when(offreRepository.findByIdWithEntreprise(offre.getId())).thenReturn(Optional.of(offre));
        when(candidatureRepository.existsByEtudiantIdAndOffreId(etudiant.getId(), offre.getId())).thenReturn(true);

        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> candidatureService.postuler(offre.getId(), etudiant.getEmail(), null, null));

        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
        verify(candidatureRepository, never()).save(any());
    }

    @Test
    void refusesApplicationAfterDeadlineWith400() {
        offre.setDateLimite(LocalDate.now().minusDays(1));
        when(utilisateurRepository.findByEmail(etudiant.getEmail())).thenReturn(Optional.of(etudiant));
        when(offreRepository.findByIdWithEntreprise(offre.getId())).thenReturn(Optional.of(offre));
        when(candidatureRepository.existsByEtudiantIdAndOffreId(etudiant.getId(), offre.getId())).thenReturn(false);

        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> candidatureService.postuler(offre.getId(), etudiant.getEmail(), null, null));

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
        verify(candidatureRepository, never()).save(any());
    }

    @Test
    void refusesApplicationToClosedOfferWithRequestedMessage() {
        offre.setStatut(StatutOffre.FERMEE);
        when(utilisateurRepository.findByEmail(etudiant.getEmail())).thenReturn(Optional.of(etudiant));
        when(offreRepository.findByIdWithEntreprise(offre.getId())).thenReturn(Optional.of(offre));

        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> candidatureService.postuler(offre.getId(), etudiant.getEmail(), null, null));

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
        assertEquals("Cette offre n'accepte plus de candidatures", exception.getReason());
        verify(cvStorageService, never()).validate(any());
        verify(candidatureRepository, never()).save(any());
    }

    @ParameterizedTest
    @EnumSource(value = StatutCandidature.class, names = {"ACCEPTEE", "REFUSEE"})
    void acceptOrRefuseIsAllowedOnlyFromPending(StatutCandidature nouveauStatut) {
        Candidature candidature = candidature(StatutCandidature.ACCEPTEE);
        when(utilisateurRepository.findByEmail(entreprise.getEmail())).thenReturn(Optional.of(entreprise));
        when(candidatureRepository.findByIdWithDetails(candidature.getId())).thenReturn(Optional.of(candidature));

        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> candidatureService.changerStatut(candidature.getId(), entreprise.getEmail(), nouveauStatut));

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
        verify(candidatureRepository, never()).save(any());
    }

    @Test
    void refusesStatusChangeWhenOfferBelongsToAnotherCompany() {
        Entreprise autreEntreprise = new Entreprise();
        autreEntreprise.setId(99L);
        autreEntreprise.setEmail("autre@test.fr");
        Candidature candidature = candidature(StatutCandidature.EN_ATTENTE);
        when(utilisateurRepository.findByEmail(autreEntreprise.getEmail())).thenReturn(Optional.of(autreEntreprise));
        when(candidatureRepository.findByIdWithDetails(candidature.getId())).thenReturn(Optional.of(candidature));

        assertThrows(AccessDeniedException.class, () -> candidatureService.changerStatut(
                candidature.getId(), autreEntreprise.getEmail(), StatutCandidature.ACCEPTEE));

        verify(candidatureRepository, never()).save(any());
    }

    @Test
    void refusesCvDownloadByNonOwner() {
        Entreprise autreEntreprise = new Entreprise();
        autreEntreprise.setId(99L);
        autreEntreprise.setEmail("autre@test.fr");
        Candidature candidature = candidature(StatutCandidature.EN_ATTENTE);
        when(utilisateurRepository.findByEmail(autreEntreprise.getEmail())).thenReturn(Optional.of(autreEntreprise));
        when(candidatureRepository.findByIdWithDetails(candidature.getId())).thenReturn(Optional.of(candidature));

        assertThrows(AccessDeniedException.class, () -> candidatureService.telechargerCv(
                candidature.getId(), autreEntreprise.getEmail()));
    }

    @ParameterizedTest
    @EnumSource(value = StatutCandidature.class, names = {"ACCEPTEE", "REFUSEE"})
    void changesPendingApplicationToRequestedStatus(StatutCandidature nouveauStatut) {
        Candidature candidature = candidature(StatutCandidature.EN_ATTENTE);
        when(utilisateurRepository.findByEmail(entreprise.getEmail())).thenReturn(Optional.of(entreprise));
        when(candidatureRepository.findByIdWithDetails(candidature.getId())).thenReturn(Optional.of(candidature));
        when(candidatureRepository.save(candidature)).thenReturn(candidature);

        var response = candidatureService.changerStatut(candidature.getId(), entreprise.getEmail(), nouveauStatut);

        assertEquals(nouveauStatut, response.statut());
    }

    private Candidature candidature(StatutCandidature statut) {
        Candidature candidature = new Candidature();
        candidature.setId(4L);
        candidature.setEtudiant(etudiant);
        candidature.setOffre(offre);
        candidature.setStatut(statut);
        return candidature;
    }
}
