package com.pragma.powerup.domain.exception;

public class ForbiddenException extends DomainException {
    public ForbiddenException(ErrorMessage error, Object... args) {
        super(error, args);
    }
}
