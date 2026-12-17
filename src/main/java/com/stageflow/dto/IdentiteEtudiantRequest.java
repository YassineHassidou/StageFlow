package com.stageflow.dto;

public record IdentiteEtudiantRequest(String nom, String prenom, String cne, String cni,
                                     String diplomes, String province, String ville,
                                     String dateNaissance, String lieuNaissance) { }
