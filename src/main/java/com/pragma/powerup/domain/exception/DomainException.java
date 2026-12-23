package com.pragma.powerup.domain.exception;

public abstract class DomainException extends RuntimeException {

    private final ErrorMessage error;

    protected DomainException(ErrorMessage error, Object... args) {
        super(error.format(args));
        this.error = error;
    }

    public ErrorMessage getError() {
        return error;
    }
}
