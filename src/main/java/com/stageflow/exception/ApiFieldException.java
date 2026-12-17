package com.stageflow.exception;

import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

public class ApiFieldException extends ResponseStatusException {
    public static final String CNE_INDISPONIBLE = "Ce CNE est déjà utilisé.";
    public static final String CNI_INDISPONIBLE = "Cette CNI est déjà utilisée.";
    private final Map<String, String> fieldErrors;

    public static ApiFieldException emailIndisponible() {
        String message = "Cette adresse e-mail est déjà utilisée.";
        return new ApiFieldException(HttpStatus.CONFLICT, message, Map.of("email", message));
    }

    public ApiFieldException(HttpStatus status, String message, Map<String, String> fieldErrors) {
        super(status, message);
        this.fieldErrors = Map.copyOf(fieldErrors);
    }

    public Map<String, String> getFieldErrors() {
        return fieldErrors;
    }
}
