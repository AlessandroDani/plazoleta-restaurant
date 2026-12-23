package com.pragma.powerup.domain.exception;

public class NotFoundException extends DomainException {
    public NotFoundException(ErrorMessage error, Object... args) {
        super(error, args);
    }
}
