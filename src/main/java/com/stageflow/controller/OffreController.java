package com.stageflow.controller;

import com.stageflow.dto.EntrepriseOffreResponse;
import com.stageflow.dto.OffreRequest;
import com.stageflow.dto.OffreResponse;
import com.stageflow.entity.Entreprise;
import com.stageflow.entity.Offre;
import com.stageflow.entity.Utilisateur;
import com.stageflow.repository.CandidatureRepository;
import com.stageflow.repository.OffreRepository;
import com.stageflow.repository.UtilisateurRepository;
import com.stageflow.service.OffreService;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.transaction.annotation.Transactional;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class OffreController {
    private final OffreRepository offreRepository;
    private final UtilisateurRepository utilisateurRepository;
    private final CandidatureRepository candidatureRepository;
    private final OffreService offreService;

    @GetMapping("/offres")
    public List<OffreResponse> lister(@RequestParam(required = false) String keyword,
                                      @RequestParam(required = false) String secteur) {
        return offreService.catalogue(keyword, secteur);
    }

    @GetMapping("/offres/{id}")
    public OffreResponse detail(@PathVariable Long id, Authentication authentication) {
        return offreService.detail(id, authentication.getName());
    }

    @PostMapping("/offres")
    @ResponseStatus(HttpStatus.CREATED)
    public OffreResponse creer(@Valid @RequestBody OffreRequest request, Authentication authentication) {
        Entreprise entreprise = entrepriseConnectee(authentication);
        Offre offre = new Offre();
        appliquer(offre, request);
        offre.setEntreprise(entreprise);
        return OffreResponse.from(offreRepository.save(offre));
    }

    @PutMapping("/offres/{id}")
    public OffreResponse modifier(@PathVariable Long id, @Valid @RequestBody OffreRequest request,
                                  Authentication authentication) {
        Offre offre = trouverOffre(id);
        verifierProprietaire(offre, entrepriseConnectee(authentication));
        appliquer(offre, request);
        return OffreResponse.from(offreRepository.save(offre));
    }

    @DeleteMapping("/offres/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Transactional
    public void supprimer(@PathVariable Long id, Authentication authentication) {
        offreService.supprimer(id, authentication.getName());
    }

    @org.springframework.web.bind.annotation.PatchMapping("/entreprise/offres/{id}/cloturer")
    public OffreResponse cloturer(@PathVariable Long id, Authentication authentication) {
        return offreService.cloturer(id, authentication.getName());
    }

    @GetMapping("/entreprise/offres")
    public List<EntrepriseOffreResponse> offresEntreprise(Authentication authentication) {
        Entreprise entreprise = entrepriseConnectee(authentication);
        return offreRepository.trouverParEntreprise(entreprise.getId()).stream()
                .map(offre -> EntrepriseOffreResponse.from(OffreResponse.from(offre),
                        candidatureRepository.countByOffreId(offre.getId())))
                .toList();
    }

    private Offre trouverOffre(Long id) {
        return offreRepository.findByIdWithEntreprise(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Offre introuvable"));
    }

    private Entreprise entrepriseConnectee(Authentication authentication) {
        Utilisateur utilisateur = utilisateurRepository.findByEmail(authentication.getName())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Utilisateur introuvable"));
        if (!(utilisateur instanceof Entreprise entreprise)) {
            throw new AccessDeniedException("Acc\u00e8s r\u00e9serv\u00e9 aux entreprises");
        }
        return entreprise;
    }

    private void verifierProprietaire(Offre offre, Entreprise entreprise) {
        if (!offre.getEntreprise().getId().equals(entreprise.getId())) {
            throw new AccessDeniedException("Cette offre appartient \u00e0 une autre entreprise");
        }
    }

    private void appliquer(Offre offre, OffreRequest request) {
        offre.setTitre(request.titre().trim());
        offre.setDescription(request.description().trim());
        offre.setDuree(request.duree());
        offre.setSecteur(request.secteur().trim());
        offre.setDateLimite(request.dateLimite());
    }

}
