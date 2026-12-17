package com.stageflow.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.LocalDate;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "candidatures",
        indexes = @jakarta.persistence.Index(name = "idx_candidatures_envoi", columnList = "statut_envoi_convention, envoi_reserve"),
        uniqueConstraints = @UniqueConstraint(
        name = "uk_candidature_etudiant_offre", columnNames = {"etudiant_id", "offre_id"}))
@Getter
@Setter
@NoArgsConstructor
public class Candidature {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private LocalDateTime dateCandidature;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private StatutCandidature statut = StatutCandidature.EN_ATTENTE;

    private String cvFichier;
    private String cvNomOriginal;

    @Enumerated(EnumType.STRING)
    private SourceCv sourceCv;

    private String diplome;

    @Column(length = 3000)
    private String motivation;

    @Column(name = "date_confirmation")
    private LocalDateTime dateConfirmation;

    private LocalDate dateFinReelle;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "convention_document_id")
    private ConventionDocument conventionDocument;

    @Enumerated(EnumType.STRING)
    @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.VARCHAR)
    @Column(name = "statut_envoi_convention", length = 16)
    private StatutEnvoiConvention statutEnvoiConvention;
    private LocalDateTime dateEnvoiConvention;
    private LocalDateTime dateDerniereTentativeConvention;
    @Column(nullable = false, columnDefinition = "INTEGER DEFAULT 0")
    private int nombreTentativesConvention;
    @Column(length = 255)
    private String erreurEnvoiConvention;
    @Column(nullable = false, columnDefinition = "BOOLEAN DEFAULT FALSE")
    private boolean envoiSimule;
    @Column(nullable = false, columnDefinition = "BOOLEAN DEFAULT FALSE")
    private boolean resultatIncertain;
    @Column(name = "envoi_reserve", nullable = false, columnDefinition = "BOOLEAN DEFAULT FALSE")
    private boolean envoiReserve;

    public boolean stageConfirme() {
        return statut == StatutCandidature.EN_COURS || statut == StatutCandidature.TERMINEE;
    }

    public void demanderEnvoi(boolean simulation) {
        statutEnvoiConvention = StatutEnvoiConvention.EN_ATTENTE;
        envoiSimule = simulation;
        erreurEnvoiConvention = null;
        resultatIncertain = false;
    }

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "etudiant_id", nullable = false)
    private Etudiant etudiant;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "offre_id", nullable = false)
    private Offre offre;

    public SourceCv getSourceCvEffective() {
        if (sourceCv != null) {
            return sourceCv;
        }
        return cvFichier != null && !cvFichier.isBlank() ? SourceCv.CANDIDATURE : null;
    }

    @PrePersist
    void definirValeursInitiales() {
        if (dateCandidature == null) {
            dateCandidature = LocalDateTime.now();
        }
        if (statut == null) {
            statut = StatutCandidature.EN_ATTENTE;
        }
    }
}
