package com.stageflow.exception;

import com.stageflow.dto.AdminIdentifiantsRequest;
import com.stageflow.service.ConventionStorageService;
import com.stageflow.dto.EvaluationRequest;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.dao.PessimisticLockingFailureException;
import jakarta.persistence.PessimisticLockException;
import jakarta.persistence.LockTimeoutException;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.http.HttpStatus;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.web.server.ResponseStatusException;

@RestControllerAdvice
public class ApiExceptionHandler {
    @ExceptionHandler(org.springframework.web.method.annotation.MethodArgumentTypeMismatchException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ApiError parametreInvalide() {
        return new ApiError(400, "Requête invalide", "Le format du paramètre est invalide.", Map.of());
    }

    @ExceptionHandler(MissingServletRequestPartException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ApiError missingPart(MissingServletRequestPartException exception) {
        return new ApiError(400, "Requête invalide", "Le fichier CV est obligatoire.",
                Map.of("cv", "Le fichier CV est obligatoire."));
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ApiError uploadTooLarge(MaxUploadSizeExceededException exception, HttpServletRequest request) {
        if (estDepotConvention(request)) {
            String erreur = ConventionStorageService.TROP_LOURD;
            return new ApiError(400, "Requête invalide", erreur, Map.of("fichier", erreur));
        }
        String message = "Le fichier CV ne doit pas dépasser 5 Mo.";
        String chemin = request.getRequestURI().substring(request.getContextPath().length());
        boolean estDepotCandidature = "POST".equals(request.getMethod())
                && chemin.matches("/api/offres/[^/]+/candidatures");
        return new ApiError(400, "Requête invalide", message,
                estDepotCvProfil(request) || estDepotCandidature ? Map.of("cv", message) : Map.of());
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    @ResponseStatus(HttpStatus.UNSUPPORTED_MEDIA_TYPE)
    public ApiError typeRequeteInvalide(HttpMediaTypeNotSupportedException exception, HttpServletRequest request)
            throws HttpMediaTypeNotSupportedException {
        String chemin = request.getRequestURI().substring(request.getContextPath().length());
        if ("POST".equals(request.getMethod()) && chemin.matches("/api/entreprise/candidatures/[^/]+/terminer")) {
            return new ApiError(415, "Format de requête non pris en charge",
                    "L’évaluation doit être envoyée dans une requête application/json.", Map.of());
        }
        if (estDepotConvention(request)) {
            return new ApiError(415, "Format de requête non pris en charge",
                    "La convention doit être envoyée dans une requête multipart/form-data.", Map.of());
        }
        if (!estDepotCvProfil(request)) {
            throw exception;
        }
        return new ApiError(415, "Format de requête non pris en charge",
                "Le CV doit être envoyé dans une requête multipart/form-data.", Map.of());
    }

    private boolean estDepotConvention(HttpServletRequest request) {
        return "POST".equals(request.getMethod())
                && request.getRequestURI().equals(request.getContextPath() + "/api/admin/convention-document");
    }

    private boolean estDepotCvProfil(HttpServletRequest request) {
        return "POST".equals(request.getMethod())
                && request.getRequestURI().equals(request.getContextPath() + "/api/etudiant/profil/cv");
    }

    @ExceptionHandler(AccessDeniedException.class)
    @ResponseStatus(HttpStatus.FORBIDDEN)
    public ApiError forbidden(AccessDeniedException exception) {
        return new ApiError(403, "Accès interdit", exception.getMessage(), Map.of());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ApiError validation(MethodArgumentNotValidException exception) {
        boolean identifiants = exception.getBindingResult().getTarget() instanceof AdminIdentifiantsRequest;
        boolean evaluation = exception.getBindingResult().getTarget() instanceof EvaluationRequest;
        Map<String, String> fields = new LinkedHashMap<>();
        for (FieldError error : exception.getBindingResult().getFieldErrors()) {
            fields.putIfAbsent(error.getField(), identifiants || evaluation
                    ? error.getDefaultMessage() : messageFor(error));
        }
        if (identifiants) return new ApiError(400, "Requête invalide", "Les données sont invalides.", fields);
        return new ApiError(400, "Validation \u00e9chou\u00e9e", "Certains champs sont invalides.", fields);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ApiError unreadable(HttpMessageNotReadableException exception) {
        return new ApiError(400, "Requ\u00eate invalide", "Le corps JSON est absent ou mal form\u00e9.", Map.of());
    }

    @ExceptionHandler(ResponseStatusException.class)
    public org.springframework.http.ResponseEntity<ApiError> status(ResponseStatusException exception) {
        HttpStatus status = HttpStatus.valueOf(exception.getStatusCode().value());
        String message = exception.getReason() == null ? status.getReasonPhrase() : exception.getReason();
        String error = status == HttpStatus.NOT_FOUND ? "Introuvable"
                : status == HttpStatus.BAD_REQUEST ? "Requ\u00eate invalide"
                : status == HttpStatus.FORBIDDEN ? "Accès interdit"
                : status == HttpStatus.UNAUTHORIZED ? "Non authentifié"
                : status == HttpStatus.CONFLICT ? "Conflit"
                : status == HttpStatus.INTERNAL_SERVER_ERROR ? "Erreur interne" : status.getReasonPhrase();
        Map<String, String> fields = exception instanceof ApiFieldException invalid
                ? invalid.getFieldErrors() : Map.of();
        return org.springframework.http.ResponseEntity.status(status)
                .body(new ApiError(status.value(), error, message, fields));
    }

    @ExceptionHandler({PessimisticLockingFailureException.class, PessimisticLockException.class, LockTimeoutException.class})
    @ResponseStatus(HttpStatus.CONFLICT)
    public ApiError conflitVerrou() {
        return new ApiError(409, "Conflit", "Modification simultanée. Actualisez les données.", Map.of());
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public org.springframework.http.ResponseEntity<ApiError> integrity(DataIntegrityViolationException exception,
                                                                      HttpServletRequest request) {
        for (Throwable cause = exception; cause != null; cause = cause.getCause()) {
            // Les anciennes tables H2 portent un nom d’index UNIQUE généré.
            if (cause instanceof java.sql.SQLException sql && "23505".equals(sql.getSQLState())
                    && sql.getMessage().toUpperCase(Locale.ROOT).contains("UTILISATEURS(EMAIL")) {
                return status(ApiFieldException.emailIndisponible());
            }
            if (cause instanceof ConstraintViolationException violation && violation.getConstraintName() != null) {
                String constraint = violation.getConstraintName().toLowerCase(Locale.ROOT);
                if (constraint.contains("uk_etudiant_cne")) {
                    return status(new ApiFieldException(HttpStatus.CONFLICT, "Un identifiant est déjà utilisé.",
                            Map.of("cne", ApiFieldException.CNE_INDISPONIBLE)));
                }
                if (constraint.contains("uk_etudiant_cni")) {
                    return status(new ApiFieldException(HttpStatus.CONFLICT, "Un identifiant est déjà utilisé.",
                            Map.of("cni", ApiFieldException.CNI_INDISPONIBLE)));
                }
                if (constraint.contains("uk_candidature_etudiant_offre")) {
                    return status(new ResponseStatusException(HttpStatus.CONFLICT,
                            "Vous avez déjà candidaté à cette offre."));
                }
                if (constraint.contains("uk_evaluation_candidature")) {
                    return status(new ResponseStatusException(HttpStatus.CONFLICT, "Ce stage a déjà été évalué."));
                }
            }
        }
        return erreurSuivi(exception, request);
    }

    @ExceptionHandler(RuntimeException.class)
    public org.springframework.http.ResponseEntity<ApiError> erreurSuivi(RuntimeException exception,
                                                                         HttpServletRequest request) {
        String chemin = request.getRequestURI().substring(request.getContextPath().length());
        if (!chemin.matches("/api/admin/(candidatures(/[^/]+/confirmer)?|conventions/[^/]+/relancer)")) {
            throw exception;
        }
        return status(new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
                "Impossible de traiter la demande."));
    }

    private String messageFor(FieldError error) {
        return switch (error.getCode() == null ? "" : error.getCode()) {
            case "NotBlank", "NotEmpty", "NotNull" -> "Ce champ est obligatoire.";
            case "Size" -> "motDePasse".equals(error.getField())
                    ? "Le mot de passe doit contenir au moins 8 caractères."
                    : "Ce champ dépasse la longueur autorisée.";
            case "Min" -> "Le nombre de places doit être au moins égal à 1.";
            case "Positive", "PositiveOrZero" -> "La valeur doit \u00eatre sup\u00e9rieure \u00e0 z\u00e9ro.";
            case "Future" -> "La date doit être dans le futur.";
            default -> "Valeur invalide.";
        };
    }
}
