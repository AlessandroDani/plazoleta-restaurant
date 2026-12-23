package com.pragma.powerup.infrastructure.exceptionhandler;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Getter;
import org.springframework.http.HttpStatus;

import java.time.LocalDateTime;
import java.util.Map;

@Getter
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(description = "Formato único de error de la API")
public class ErrorResponse {

    @Schema(description = "Código HTTP", example = "404")
    private final int status;

    @Schema(description = "Código del error: la regla de negocio que falló o el estado HTTP", example = "ORDER_NOT_FOUND")
    private final String code;

    @Schema(description = "Mensaje para el cliente", example = "El pedido con id 7 no existe.")
    private final String message;

    @Schema(description = "Ruta de la petición", example = "/api/pedidos/7/trazabilidad")
    private final String path;

    @Schema(description = "Fecha y hora del error")
    private final LocalDateTime timestamp;

    @Schema(description = "Errores por campo; solo en errores de validación")
    private final Map<String, String> errors;

    public static ErrorResponse of(HttpStatus status, String code, String message, String path) {
        return of(status, code, message, path, null);
    }

    public static ErrorResponse of(HttpStatus status, String code, String message, String path, Map<String, String> errors) {
        return ErrorResponse.builder()
                .status(status.value())
                .code(code)
                .message(message)
                .path(path)
                .timestamp(LocalDateTime.now())
                .errors(errors)
                .build();
    }
}
