package com.stageflow.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.LocalDate;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "offres")
@Getter
@Setter
@NoArgsConstructor
public class Offre {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String titre;

    @Column(nullable = false, length = 5000)
    private String description;

    @Column(nullable = false)
    private int duree;

    @Column(nullable = false)
    private LocalDate datePublication;

    private LocalDate dateLimite;
    private String secteur;

    @Column(nullable = true)
    private Integer places = 1;

    private String lieu;
    @Column(length = 5000)
    private String competences;
    private LocalDate dateDebut;
    private LocalDate dateFin;

    @Enumerated(jakarta.persistence.EnumType.STRING)
    @Column(nullable = true)
    private StatutOffre statut = StatutOffre.OUVERTE;

    @Column(nullable = true)
    private Boolean visible = true;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "entreprise_id", nullable = false)
    private Entreprise entreprise;

    @PrePersist
    void definirDatePublication() {
        if (datePublication == null) {
            datePublication = LocalDate.now();
        }
        if (statut == null) {
            statut = StatutOffre.OUVERTE;
        }
        if (visible == null) {
            visible = true;
        }
        if (places == null) {
            places = 1;
        }
    }

    public StatutOffre getStatutEffectif() {
        return statut == null ? StatutOffre.OUVERTE : statut;
    }

    public boolean isVisibleEffectivement() {
        return visible == null || visible;
    }

    public int getPlacesEffectives() {
        return places == null ? 1 : places;
    }
}
