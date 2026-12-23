package com.pragma.powerup.domain.exception;

public class ConflictException extends DomainException {
    public ConflictException(ErrorMessage error, Object... args) {
        super(error, args);
    }
}
