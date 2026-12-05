package com.stageflow.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "entreprises")
@Getter
@Setter
@NoArgsConstructor
public class Entreprise extends Utilisateur {
    private String nomEntreprise;
    private String secteur;
    private String nomDirigeant;
    private String adresse;
    private String siteWeb;
}