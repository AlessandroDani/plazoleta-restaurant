package com.pragma.powerup.domain.exception;

public class DomainValidationException extends DomainException {
    public DomainValidationException(ErrorMessage error, Object... args) {
        super(error, args);
    }
}
