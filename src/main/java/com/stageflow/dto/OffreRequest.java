package com.stageflow.dto;

import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

public record OffreRequest(
        @NotBlank @Size(max = 255) String titre,
        @NotBlank @Size(max = 5000) String description,
        @Positive int duree,
        @NotBlank @Size(max = 255) String secteur,
        @NotNull @Future LocalDate dateLimite,
        @Min(value = 1, message = "Le nombre de places doit être au moins égal à 1.") Integer places,
        @Size(max = 255) String lieu,
        @Size(max = 5000) String competences,
        LocalDate dateDebut,
        LocalDate dateFin
) {}
