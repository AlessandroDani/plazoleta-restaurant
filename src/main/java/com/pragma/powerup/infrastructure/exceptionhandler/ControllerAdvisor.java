package com.pragma.powerup.infrastructure.exceptionhandler;

import com.fasterxml.jackson.databind.exc.InvalidFormatException;
import com.pragma.powerup.domain.exception.ConflictException;
import com.pragma.powerup.domain.exception.DomainException;
import com.pragma.powerup.domain.exception.DomainValidationException;
import com.pragma.powerup.domain.exception.ErrorMessage;
import com.pragma.powerup.domain.exception.ForbiddenException;
import com.pragma.powerup.domain.exception.NotFoundException;
import com.pragma.powerup.infrastructure.exception.ExternalServiceException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.TypeMismatchException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.lang.Nullable;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import javax.servlet.http.HttpServletRequest;
import javax.validation.ConstraintViolation;
import javax.validation.ConstraintViolationException;
import java.util.LinkedHashMap;
import java.util.Map;

@Slf4j
@RestControllerAdvice
public class ControllerAdvisor extends ResponseEntityExceptionHandler {

    private static final String MALFORMED_REQUEST = "MALFORMED_REQUEST";
    private static final String INVALID_PARAMETER = "INVALID_PARAMETER";
    private static final String INTERNAL_ERROR = "INTERNAL_ERROR";

    @ExceptionHandler(NotFoundException.class)
    public ResponseEntity<ErrorResponse> handleNotFound(NotFoundException ex, HttpServletRequest request) {
        return domainError(HttpStatus.NOT_FOUND, ex, request.getRequestURI());
    }

    @ExceptionHandler(ConflictException.class)
    public ResponseEntity<ErrorResponse> handleConflict(ConflictException ex, HttpServletRequest request) {
        return domainError(HttpStatus.CONFLICT, ex, request.getRequestURI());
    }

    @ExceptionHandler(ForbiddenException.class)
    public ResponseEntity<ErrorResponse> handleForbidden(ForbiddenException ex, HttpServletRequest request) {
        return domainError(HttpStatus.FORBIDDEN, ex, request.getRequestURI());
    }

    @ExceptionHandler(DomainValidationException.class)
    public ResponseEntity<ErrorResponse> handleDomainValidation(DomainValidationException ex, HttpServletRequest request) {
        return domainError(HttpStatus.BAD_REQUEST, ex, request.getRequestURI());
    }

    @ExceptionHandler(ExternalServiceException.class)
    public ResponseEntity<ErrorResponse> handleExternalService(ExternalServiceException ex, HttpServletRequest request) {
        return respond(ErrorResponse.of(ex.getStatus(), ex.getCode(), ex.getMessage(), request.getRequestURI()));
    }

    // Parámetros de la URL validados con @Validated en el controlador (page, size…).
    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ErrorResponse> handleConstraintViolation(ConstraintViolationException ex, HttpServletRequest request) {
        Map<String, String> errors = new LinkedHashMap<>();
        for (ConstraintViolation<?> violation : ex.getConstraintViolations()) {
            String path = violation.getPropertyPath().toString();
            errors.putIfAbsent(path.substring(path.lastIndexOf('.') + 1), violation.getMessage());
        }
        return respond(invalidFields(request.getRequestURI(), errors));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleUnexpected(Exception ex, HttpServletRequest request) {
        log.error("Error inesperado en {} {}", request.getMethod(), request.getRequestURI(), ex);
        return respond(ErrorResponse.of(HttpStatus.INTERNAL_SERVER_ERROR, INTERNAL_ERROR,
                "Ocurrió un error inesperado.", request.getRequestURI()));
    }

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException ex, HttpHeaders headers,
                                                                  HttpStatus status, WebRequest request) {
        Map<String, String> errors = new LinkedHashMap<>();
        for (FieldError fieldError : ex.getBindingResult().getFieldErrors()) {
            errors.putIfAbsent(fieldError.getField(), fieldError.getDefaultMessage());
        }
        return new ResponseEntity<>(invalidFields(path(request), errors), headers, HttpStatus.BAD_REQUEST);
    }

    @Override
    protected ResponseEntity<Object> handleHttpMessageNotReadable(HttpMessageNotReadableException ex, HttpHeaders headers,
                                                                  HttpStatus status, WebRequest request) {
        String message = "Error en el formato de la petición JSON. Verifique la sintaxis.";
        if (ex.getCause() instanceof InvalidFormatException) {
            InvalidFormatException cause = (InvalidFormatException) ex.getCause();
            String field = cause.getPath().isEmpty() ? "un campo" : cause.getPath().get(cause.getPath().size() - 1).getFieldName();
            message = String.format("El valor '%s' del campo '%s' no tiene el formato esperado (%s).",
                    cause.getValue(), field, cause.getTargetType().getSimpleName());
        }
        ErrorResponse body = ErrorResponse.of(HttpStatus.BAD_REQUEST, MALFORMED_REQUEST, message, path(request));
        return new ResponseEntity<>(body, headers, HttpStatus.BAD_REQUEST);
    }

    @Override
    protected ResponseEntity<Object> handleMissingServletRequestParameter(MissingServletRequestParameterException ex,
                                                                          HttpHeaders headers, HttpStatus status, WebRequest request) {
        ErrorResponse body = ErrorResponse.of(HttpStatus.BAD_REQUEST, INVALID_PARAMETER,
                String.format("El parámetro '%s' es obligatorio.", ex.getParameterName()), path(request));
        return new ResponseEntity<>(body, headers, HttpStatus.BAD_REQUEST);
    }

    @Override
    protected ResponseEntity<Object> handleTypeMismatch(TypeMismatchException ex, HttpHeaders headers,
                                                        HttpStatus status, WebRequest request) {
        Throwable rootCause = ex.getRootCause();
        if (rootCause instanceof DomainValidationException) {
            DomainException domainException = (DomainException) rootCause;
            return new ResponseEntity<>(ErrorResponse.of(HttpStatus.BAD_REQUEST, domainException.getError().name(),
                    domainException.getMessage(), path(request)), headers, HttpStatus.BAD_REQUEST);
        }
        String parameter = ex instanceof MethodArgumentTypeMismatchException
                ? ((MethodArgumentTypeMismatchException) ex).getName() : ex.getPropertyName();
        ErrorResponse body = ErrorResponse.of(HttpStatus.BAD_REQUEST, INVALID_PARAMETER,
                String.format("El valor '%s' no es válido para el parámetro '%s'.", ex.getValue(), parameter),
                path(request));
        return new ResponseEntity<>(body, headers, HttpStatus.BAD_REQUEST);
    }

    @Override
    protected ResponseEntity<Object> handleExceptionInternal(Exception ex, @Nullable Object body, HttpHeaders headers,
                                                             HttpStatus status, WebRequest request) {
        Object errorBody = body != null ? body : ErrorResponse.of(status, status.name(), ex.getMessage(), path(request));
        return super.handleExceptionInternal(ex, errorBody, headers, status, request);
    }

    private ErrorResponse invalidFields(String path, Map<String, String> errors) {
        ErrorMessage error = ErrorMessage.INVALID_FIELDS;
        return ErrorResponse.of(HttpStatus.BAD_REQUEST, error.name(), error.format(), path, errors);
    }

    private ResponseEntity<ErrorResponse> domainError(HttpStatus status, DomainException ex, String path) {
        return respond(ErrorResponse.of(status, ex.getError().name(), ex.getMessage(), path));
    }

    private ResponseEntity<ErrorResponse> respond(ErrorResponse body) {
        return ResponseEntity.status(body.getStatus()).body(body);
    }

    private String path(WebRequest request) {
        return ((ServletWebRequest) request).getRequest().getRequestURI();
    }
}
