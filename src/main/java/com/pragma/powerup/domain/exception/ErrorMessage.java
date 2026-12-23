package com.pragma.powerup.domain.exception;

public enum ErrorMessage {
    RESTAURANT_NOT_FOUND("El restaurante con id %s no existe."),
    RESTAURANT_ALREADY_EXISTS("Ya existe un restaurante registrado con el NIT %s."),
    USER_NOT_RESTAURANT_OWNER("El usuario autenticado no es el propietario de este restaurante."),
    OWNER_NOT_VALID("El usuario %s no tiene rol de propietario."),

    USER_NOT_ASSIGNED_TO_RESTAURANT("El usuario no tiene asignado un restaurante."),
    USER_NOT_EMPLOYEE("El usuario %s no tiene rol de empleado."),
    EMPLOYEE_ALREADY_ASSIGNED("El usuario %s ya fue asignado a un restaurante."),
    EMPLOYEE_NOT_IN_RESTAURANT("El empleado no está asociado al restaurante de este pedido."),

    CATEGORY_NOT_FOUND("La categoría %s no existe."),
    PLATE_NOT_FOUND("El plato con id %s no existe."),
    PLATE_ALREADY_EXISTS("Ya existe un plato registrado con el nombre %s."),
    PLATE_NOT_AVAILABLE("El plato %s no está disponible o no pertenece al restaurante."),

    ORDER_NOT_FOUND("El pedido con id %s no existe."),
    USER_HAS_ACTIVE_ORDER("El cliente ya tiene un pedido activo."),
    ORDER_NOT_PENDING("El pedido debe estar en estado PENDIENTE para esta operación; su estado actual es %s."),
    ORDER_NOT_IN_PREPARATION("El pedido debe estar en estado EN_PREPARACION para esta operación; su estado actual es %s."),
    ORDER_NOT_READY("El pedido debe estar en estado LISTO para esta operación; su estado actual es %s."),
    ORDER_INCORRECT_PIN("El PIN de seguridad proporcionado para la entrega es incorrecto."),
    ORDER_CANNOT_BE_CANCELED("Lo sentimos, tu pedido ya está en preparación y no puede cancelarse"),
    EMPLOYEE_NOT_ASSIGNED_TO_ORDER("Solo el empleado asignado al pedido puede marcarlo como listo."),
    CLIENT_NOT_ORDER_OWNER("Solo el propietario del pedido tiene permitido realizar esta operación."),
    INVALID_ORDER_STATUS("El estado de pedido '%s' no existe. Los valores permitidos son: PENDIENTE, EN_PREPARACION, LISTO, ENTREGADO, CANCELADO."),

    INVALID_FIELDS("Uno o más campos no son válidos.");

    private final String template;

    ErrorMessage(String template) {
        this.template = template;
    }

    public String format(Object... args) {
        return String.format(template, args);
    }
}
