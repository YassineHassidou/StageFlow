package com.stageflow.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.Immutable;

@Entity
@Table(name = "convention_documents")
@Immutable
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ConventionDocument {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false)
    private String nomOriginal;
    @Column(nullable = false, unique = true, length = 40)
    private String referenceStockage;
    @Column(nullable = false, length = 64)
    private String empreinte;
    @Column(nullable = false)
    private long taille;
    @Column(nullable = false)
    private LocalDateTime dateDepot;

    public ConventionDocument(String nomOriginal, String reference, String empreinte, long taille) {
        this.nomOriginal = nomOriginal;
        this.referenceStockage = reference;
        this.empreinte = empreinte;
        this.taille = taille;
        this.dateDepot = LocalDateTime.now().truncatedTo(ChronoUnit.MICROS);
    }
}
