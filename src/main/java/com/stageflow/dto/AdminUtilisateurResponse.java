package com.stageflow.dto;

import com.stageflow.entity.Administrateur;
import com.stageflow.entity.Entreprise;
import com.stageflow.entity.Etudiant;
import com.stageflow.entity.Role;
import com.stageflow.entity.Utilisateur;

public record AdminUtilisateurResponse(Long id, String email, Role role, boolean actif,
                                      String nom, String prenom, String nomEntreprise, String telephone) {
    public String nomAffiche() {
        return nomEntreprise != null ? nomEntreprise
                : ((prenom == null ? "" : prenom) + " " + (nom == null ? "" : nom)).strip();
    }

    public static AdminUtilisateurResponse from(Utilisateur utilisateur) {
        String nom = null;
        String prenom = null;
        String nomEntreprise = null;
        if (utilisateur instanceof Etudiant etudiant) {
            nom = etudiant.getNom();
            prenom = etudiant.getPrenom();
        } else if (utilisateur instanceof Entreprise entreprise) {
            nomEntreprise = entreprise.getNomEntreprise();
        } else if (utilisateur instanceof Administrateur administrateur) {
            nom = administrateur.getNom();
        }
        return new AdminUtilisateurResponse(utilisateur.getId(), utilisateur.getEmail(), utilisateur.getRole(),
                utilisateur.isActif(), nom, prenom, nomEntreprise,
                utilisateur instanceof Etudiant e ? e.getTelephone() : null);
    }
}
