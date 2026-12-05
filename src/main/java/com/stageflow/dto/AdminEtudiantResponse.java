package com.stageflow.dto;

import com.stageflow.entity.Etudiant;

public record AdminEtudiantResponse(Long id, String nom, String prenom, String filiere,
                                    String email, String telephone, boolean actif) {
    public static AdminEtudiantResponse from(Etudiant etudiant) {
        return new AdminEtudiantResponse(etudiant.getId(), etudiant.getNom(), etudiant.getPrenom(),
                etudiant.getFiliere(), etudiant.getEmail(), etudiant.getTelephone(), etudiant.isActif());
    }
}
