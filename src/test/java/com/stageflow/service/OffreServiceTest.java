package com.stageflow.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.stageflow.entity.Administrateur;
import com.stageflow.entity.Entreprise;
import com.stageflow.entity.Etudiant;
import com.stageflow.entity.Offre;
import com.stageflow.entity.Role;
import com.stageflow.entity.StatutOffre;
import com.stageflow.repository.CandidatureRepository;
import com.stageflow.repository.OffreRepository;
import com.stageflow.repository.UtilisateurRepository;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.server.ResponseStatusException;

@ExtendWith(MockitoExtension.class)
class OffreServiceTest {
    @Mock
    private OffreRepository offreRepository;
    @Mock
    private UtilisateurRepository utilisateurRepository;
    @Mock
    private CandidatureRepository candidatureRepository;
    @InjectMocks
    private OffreService offreService;

    private Entreprise entreprise;
    private Offre offre;

    @BeforeEach
    void setUp() {
        entreprise = new Entreprise();
        entreprise.setId(10L);
        entreprise.setEmail("entreprise@test.fr");
        entreprise.setNomEntreprise("Entreprise test");
        offre = new Offre();
        offre.setId(20L);
        offre.setTitre("Stage test");
        offre.setSecteur("Informatique");
        offre.setDuree(3);
        offre.setEntreprise(entreprise);
    }

    @Test
    void closesOfferOwnedByCompany() {
        when(offreRepository.findByIdWithEntreprise(20L)).thenReturn(Optional.of(offre));
        when(utilisateurRepository.findByEmail(entreprise.getEmail())).thenReturn(Optional.of(entreprise));
        when(offreRepository.save(offre)).thenReturn(offre);

        var response = offreService.cloturer(20L, entreprise.getEmail());

        assertEquals(StatutOffre.FERMEE, response.statut());
        assertTrue(response.visible());
        verify(offreRepository).save(offre);
    }

    @Test
    void catalogueExcludesClosedAndHiddenOffersButTreatsLegacyNullsAsDefaults() {
        Offre ouverte = offre(StatutOffre.OUVERTE, true);
        Offre fermee = offre(StatutOffre.FERMEE, true);
        Offre masquee = offre(StatutOffre.OUVERTE, false);
        Offre legacy = offre(null, null);
        when(offreRepository.rechercherCatalogue(null, "Informatique", StatutOffre.OUVERTE))
                .thenReturn(List.of(ouverte, fermee, masquee, legacy));

        var result = offreService.catalogue(" ", " Informatique ");

        assertEquals(2, result.size());
        assertEquals(StatutOffre.OUVERTE, result.get(1).statut());
        assertTrue(result.get(1).visible());
    }

    @Test
    void preventsDeletingOfferWithApplications() {
        when(offreRepository.findByIdWithEntreprise(20L)).thenReturn(Optional.of(offre));
        when(utilisateurRepository.findByEmail(entreprise.getEmail())).thenReturn(Optional.of(entreprise));
        when(candidatureRepository.countByOffreId(20L)).thenReturn(1L);

        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> offreService.supprimer(20L, entreprise.getEmail()));

        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
        assertEquals("Cette offre a des candidatures : clôturez-la plutôt que de la supprimer", exception.getReason());
        verify(offreRepository, never()).delete(offre);
    }

    @Test
    void onlyAdminCanToggleVisibility() {
        when(utilisateurRepository.findByEmail(entreprise.getEmail())).thenReturn(Optional.of(entreprise));

        assertThrows(AccessDeniedException.class,
                () -> offreService.basculerVisibilite(20L, entreprise.getEmail()));

        Administrateur admin = new Administrateur();
        admin.setId(1L);
        admin.setEmail("admin@test.fr");
        admin.setRole(Role.ADMIN);
        when(utilisateurRepository.findByEmail(admin.getEmail())).thenReturn(Optional.of(admin));
        when(offreRepository.findByIdWithEntreprise(20L)).thenReturn(Optional.of(offre));
        when(offreRepository.save(offre)).thenReturn(offre);
        when(candidatureRepository.countByOffreId(20L)).thenReturn(0L);

        var response = offreService.basculerVisibilite(20L, admin.getEmail());

        assertFalse(response.visible());
        verify(offreRepository).save(offre);
    }

    @Test
    void closedOfferCannotBeClosedTwice() {
        offre.setStatut(StatutOffre.FERMEE);
        when(offreRepository.findByIdWithEntreprise(20L)).thenReturn(Optional.of(offre));
        when(utilisateurRepository.findByEmail(entreprise.getEmail())).thenReturn(Optional.of(entreprise));

        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> offreService.cloturer(20L, entreprise.getEmail()));

        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
        verify(offreRepository, never()).save(offre);
    }

    private Offre offre(StatutOffre statut, Boolean visible) {
        Offre candidate = new Offre();
        candidate.setId((long) (30 + (statut == null ? 3 : statut.ordinal()) + (Boolean.FALSE.equals(visible) ? 10 : 0)));
        candidate.setTitre("Stage test");
        candidate.setSecteur("Informatique");
        candidate.setDuree(3);
        candidate.setStatut(statut);
        candidate.setVisible(visible);
        candidate.setEntreprise(entreprise);
        return candidate;
    }
}
