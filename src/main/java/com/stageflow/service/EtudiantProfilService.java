package com.stageflow.service;

import com.stageflow.security.UtilisateurDetails;
import com.stageflow.dto.EtudiantProfilRequest;
import com.stageflow.dto.EtudiantProfilResponse;
import com.stageflow.dto.IdentiteEtudiantRequest;
import com.stageflow.entity.Etudiant;
import com.stageflow.entity.Utilisateur;
import com.stageflow.exception.ApiFieldException;
import com.stageflow.repository.EtudiantRepository;
import com.stageflow.repository.UtilisateurRepository;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class EtudiantProfilService {
    private static final Pattern DATE_ISO = Pattern.compile("[0-9]{4}-[0-9]{2}-[0-9]{2}");
    private static final Pattern ESPACES_EXTERIEURS = Pattern.compile("(?U)\\A\\s+|(?<!\\s)\\s+\\z");

    private final UtilisateurRepository utilisateurRepository;
    private final EtudiantRepository etudiantRepository;
    private final CvStorageService cvStorageService;

    @Transactional(readOnly = true)
    public EtudiantProfilResponse lire(String email) {
        return EtudiantProfilResponse.from(etudiantConnecte(email));
    }

    @Transactional
    public EtudiantProfilResponse modifier(String email, EtudiantProfilRequest request) {
        Etudiant etudiant = etudiantPourModification(email);
        appliquerIdentite(etudiant, request.identite(), false);
        etudiant.setTelephone(request.telephone());
        etudiant.setFiliere(request.filiere());
        etudiant.setNiveau(request.niveau());
        return EtudiantProfilResponse.from(etudiantRepository.saveAndFlush(etudiant));
    }

    @Transactional
    public EtudiantProfilResponse deposerCvProfil(String email, MultipartFile fichier) {
        Etudiant etudiant = etudiantPourModification(email);
        if (!etudiant.isActif()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Ce compte est bloqué.");
        }
        StoredCv cv;
        try {
            cv = cvStorageService.storeProfile(fichier);
        } catch (ResponseStatusException exception) {
            if (exception.getStatusCode() == HttpStatus.BAD_REQUEST) {
                throw new ApiFieldException(HttpStatus.BAD_REQUEST, "Le fichier CV est invalide.",
                        Map.of("cv", exception.getReason()));
            }
            throw exception;
        }

        String ancien = etudiant.getCvProfilFichier();
        etudiant.setCvProfilFichier(cv.fileName());
        etudiant.setCvProfilNomOriginal(cv.originalFileName());
        etudiantRepository.saveAndFlush(etudiant);
        cvStorageService.deleteProfileAfterCommit(ancien);
        return EtudiantProfilResponse.from(etudiant);
    }

    @Transactional(readOnly = true)
    public CvDownload telechargerCvProfil(String email) {
        Etudiant etudiant = etudiantConnecte(email);
        if (!etudiant.hasCvProfil()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Aucun CV n'est enregistré dans votre profil.");
        }
        String reference = etudiant.getCvProfilFichier();
        return new CvDownload(cvStorageService.findProfileFile(reference),
                etudiant.getCvProfilNomOriginal(), cvStorageService.contentType(reference));
    }

    Etudiant etudiantPourModification(String email) {
        return etudiantRepository.findByEmailForUpdate(email)
                .filter(UtilisateurDetails::memeSession)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Étudiant introuvable."));
    }

    void appliquerIdentite(Etudiant etudiant, IdentiteEtudiantRequest request, boolean identiteComplete) {
        String nom = texteEffectif(request.nom(), etudiant.getNom());
        String prenom = texteEffectif(request.prenom(), etudiant.getPrenom());
        String cne = identifiantEffectif(request.cne(), etudiant.getCne());
        String cni = identifiantEffectif(request.cni(), etudiant.getCni());
        String diplomes = texteEffectif(request.diplomes(), etudiant.getDiplomes());
        String province = texteEffectif(request.province(), etudiant.getProvince());
        String ville = texteEffectif(request.ville(), etudiant.getVille());
        String lieuNaissance = texteEffectif(request.lieuNaissance(), etudiant.getLieuNaissance());

        Map<String, String> erreurs = new LinkedHashMap<>();
        LocalDate dateNaissance = dateEffective(request.dateNaissance(), etudiant.getDateNaissance(), erreurs);
        validerTexte(erreurs, "nom", nom, 255, true);
        validerTexte(erreurs, "prenom", prenom, 255, true);
        validerTexte(erreurs, "cne", cne, 50, identiteComplete);
        validerTexte(erreurs, "cni", cni, 50, identiteComplete);
        validerTexte(erreurs, "diplomes", diplomes, 5000, identiteComplete);
        validerTexte(erreurs, "province", province, 255, identiteComplete);
        validerTexte(erreurs, "ville", ville, 255, identiteComplete);
        validerTexte(erreurs, "lieuNaissance", lieuNaissance, 255, identiteComplete);
        if (identiteComplete && dateNaissance == null) {
            erreurs.putIfAbsent("dateNaissance", "La date de naissance est obligatoire.");
        }
        if (!erreurs.isEmpty()) {
            throw new ApiFieldException(HttpStatus.BAD_REQUEST, "Les données sont invalides.", erreurs);
        }

        if (cne != null && etudiantRepository.existsByCneAndIdNot(cne, etudiant.getId())) {
            erreurs.put("cne", ApiFieldException.CNE_INDISPONIBLE);
        }
        if (cni != null && etudiantRepository.existsByCniAndIdNot(cni, etudiant.getId())) {
            erreurs.put("cni", ApiFieldException.CNI_INDISPONIBLE);
        }
        if (!erreurs.isEmpty()) {
            throw new ApiFieldException(HttpStatus.CONFLICT, "Un identifiant est déjà utilisé.", erreurs);
        }

        etudiant.setNom(nom);
        etudiant.setPrenom(prenom);
        etudiant.setCne(cne);
        etudiant.setCni(cni);
        etudiant.setDiplomes(diplomes);
        etudiant.setProvince(province);
        etudiant.setVille(ville);
        etudiant.setDateNaissance(dateNaissance);
        etudiant.setLieuNaissance(lieuNaissance);
    }

    static String normaliserTexte(String texte) {
        return texte == null ? "" : ESPACES_EXTERIEURS.matcher(texte).replaceAll("");
    }

    private static String texteEffectif(String fourni, String existant) {
        String valeur = normaliserTexte(fourni);
        if (valeur.isEmpty()) {
            valeur = normaliserTexte(existant);
        }
        return valeur.isEmpty() ? null : valeur;
    }

    private static String identifiantEffectif(String fourni, String existant) {
        String valeur = texteEffectif(fourni, existant);
        return valeur == null ? null : valeur.toUpperCase(Locale.ROOT);
    }

    private static LocalDate dateEffective(String fournie, LocalDate existante, Map<String, String> erreurs) {
        LocalDate date = existante;
        String valeur = normaliserTexte(fournie);
        if (!valeur.isEmpty()) {
            if (!DATE_ISO.matcher(valeur).matches()) {
                erreurs.put("dateNaissance", "La date de naissance doit être au format YYYY-MM-DD.");
                return null;
            }
            try {
                date = LocalDate.parse(valeur);
            } catch (DateTimeParseException exception) {
                erreurs.put("dateNaissance", "La date de naissance est invalide.");
                return null;
            }
        }
        if (date != null && date.isAfter(LocalDate.now())) {
            erreurs.put("dateNaissance", "La date de naissance ne peut pas être dans le futur.");
        }
        return date;
    }

    private static void validerTexte(Map<String, String> erreurs, String champ, String valeur,
                                     int maximum, boolean obligatoire) {
        if (valeur == null && obligatoire) {
            erreurs.put(champ, "Ce champ est obligatoire.");
        } else if (valeur != null && valeur.length() > maximum) {
            erreurs.put(champ, "Ce champ ne doit pas dépasser " + maximum + " caractères.");
        }
    }

    private Etudiant etudiantConnecte(String email) {
        Utilisateur utilisateur = utilisateurRepository.findByEmail(email)
                .filter(UtilisateurDetails::memeSession)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Utilisateur introuvable."));
        if (utilisateur instanceof Etudiant etudiant) {
            return etudiant;
        }
        throw new AccessDeniedException("Cette action est réservée aux étudiants.");
    }
}
