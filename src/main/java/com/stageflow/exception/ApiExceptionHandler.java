package com.stageflow.exception;

import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.http.HttpStatus;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.web.server.ResponseStatusException;

@RestControllerAdvice
public class ApiExceptionHandler {
    @ExceptionHandler(MissingServletRequestPartException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ApiError missingPart(MissingServletRequestPartException exception) {
        return new ApiError(400, "Requête invalide", "Le fichier CV est obligatoire.", Map.of());
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ApiError uploadTooLarge(MaxUploadSizeExceededException exception) {
        return new ApiError(400, "Requête invalide", "Le fichier CV ne doit pas dépasser 5 Mo.", Map.of());
    }

    @ExceptionHandler(AccessDeniedException.class)
    @ResponseStatus(HttpStatus.FORBIDDEN)
    public ApiError forbidden(AccessDeniedException exception) {
        return new ApiError(403, "Accès interdit", exception.getMessage(), Map.of());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ApiError validation(MethodArgumentNotValidException exception) {
        Map<String, String> fields = new LinkedHashMap<>();
        for (FieldError error : exception.getBindingResult().getFieldErrors()) {
            fields.putIfAbsent(error.getField(), messageFor(error));
        }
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
                : status == HttpStatus.CONFLICT ? "Conflit" : status.getReasonPhrase();
        return org.springframework.http.ResponseEntity.status(status)
                .body(new ApiError(status.value(), error, message, Map.of()));
    }

    private String messageFor(FieldError error) {
        return switch (error.getCode() == null ? "" : error.getCode()) {
            case "NotBlank", "NotEmpty", "NotNull" -> "Ce champ est obligatoire.";
            case "Positive", "PositiveOrZero" -> "La valeur doit \u00eatre sup\u00e9rieure \u00e0 z\u00e9ro.";
            case "Future" -> "La date doit être dans le futur.";
            default -> "Valeur invalide.";
        };
    }
}
