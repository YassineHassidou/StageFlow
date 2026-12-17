package com.stageflow.dto;

import com.stageflow.entity.Etudiant;
import java.time.LocalDate;

public record EtudiantProfilResponse(Long id, String nom, String prenom, String email,
                                     String telephone, String filiere, String niveau,
                                     String cne, String cni, String diplomes, String province,
                                     String ville, LocalDate dateNaissance, String lieuNaissance,
                                     boolean aCvProfil, String cvProfilNomOriginal) {
    public static EtudiantProfilResponse from(Etudiant etudiant) {
        boolean aCvProfil = etudiant.hasCvProfil();
        return new EtudiantProfilResponse(etudiant.getId(), etudiant.getNom(), etudiant.getPrenom(),
                etudiant.getEmail(), etudiant.getTelephone(), etudiant.getFiliere(), etudiant.getNiveau(),
                etudiant.getCne(), etudiant.getCni(), etudiant.getDiplomes(), etudiant.getProvince(),
                etudiant.getVille(), etudiant.getDateNaissance(), etudiant.getLieuNaissance(),
                aCvProfil, aCvProfil ? etudiant.getCvProfilNomOriginal() : null);
    }
}
