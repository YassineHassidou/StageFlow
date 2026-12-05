package com.stageflow.dto;

import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.time.LocalDate;

public record OffreRequest(
        @NotBlank String titre,
        @NotBlank String description,
        @Positive int duree,
        @NotBlank String secteur,
        @NotNull @Future LocalDate dateLimite
) {}
