package com.pragma.powerup.infrastructure.exception;

import org.springframework.http.HttpStatus;

public class ExternalServiceException extends RuntimeException {

    public static final String DEFAULT_CODE = "EXTERNAL_SERVICE_ERROR";

    private final HttpStatus status;
    private final String code;

    public ExternalServiceException(HttpStatus status, String code, String message) {
        super(message);
        this.status = status;
        this.code = code;
    }

    public ExternalServiceException(HttpStatus status, String message, Throwable cause) {
        super(message, cause);
        this.status = status;
        this.code = DEFAULT_CODE;
    }

    public HttpStatus getStatus() {
        return status;
    }

    public String getCode() {
        return code;
    }
}
