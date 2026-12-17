package com.stageflow.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.LocalDate;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "etudiants", uniqueConstraints = {
        @UniqueConstraint(name = "uk_etudiant_cne", columnNames = "cne"),
        @UniqueConstraint(name = "uk_etudiant_cni", columnNames = "cni")
})
@Getter
@Setter
@NoArgsConstructor
public class Etudiant extends Utilisateur {
    private String nom;
    private String prenom;
    private String telephone;
    private String filiere;
    private String niveau;

    @Column(length = 50)
    private String cne;

    @Column(length = 50)
    private String cni;

    @Column(length = 5000)
    private String diplomes;

    private String province;
    private String ville;
    private LocalDate dateNaissance;
    private String lieuNaissance;

    private String cvProfilFichier;
    private String cvProfilNomOriginal;

    public boolean hasCvProfil() {
        return cvProfilFichier != null && !cvProfilFichier.isBlank()
                && cvProfilNomOriginal != null && !cvProfilNomOriginal.isBlank();
    }
}
