package com.stageflow.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "etudiants")
@Getter
@Setter
@NoArgsConstructor
public class Etudiant extends Utilisateur {
    private String nom;
    private String prenom;
    private String telephone;
    private String filiere;
    private String cv;
    private String niveau;
}