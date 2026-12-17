package com.stageflow.dto;

import com.stageflow.entity.ConventionDocument;
import java.time.LocalDateTime;

public record ConventionDocumentResponse(boolean disponible, Long id, String nomOriginal,
                                         Long taille, LocalDateTime dateDepot) {
    public static ConventionDocumentResponse from(ConventionDocument pdf) {
        return pdf == null ? new ConventionDocumentResponse(false, null, null, null, null)
                : new ConventionDocumentResponse(true, pdf.getId(), pdf.getNomOriginal(),
                        pdf.getTaille(), pdf.getDateDepot());
    }
}
