package com.stageflow.dto;

import com.stageflow.entity.Etudiant;

public record EtudiantProfilResponse(Long id, String nom, String prenom, String email,
                                     String telephone, String filiere, String niveau) {
    public static EtudiantProfilResponse from(Etudiant etudiant) {
        return new EtudiantProfilResponse(etudiant.getId(), etudiant.getNom(), etudiant.getPrenom(),
                etudiant.getEmail(), etudiant.getTelephone(), etudiant.getFiliere(), etudiant.getNiveau());
    }
}
