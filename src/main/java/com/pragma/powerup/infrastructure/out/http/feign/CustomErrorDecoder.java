package com.pragma.powerup.infrastructure.out.http.feign;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.pragma.powerup.infrastructure.exception.ExternalServiceException;
import feign.Response;
import feign.codec.ErrorDecoder;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

import java.io.IOException;
import java.io.InputStream;

@RequiredArgsConstructor
public class CustomErrorDecoder implements ErrorDecoder {

    private final ObjectMapper objectMapper;

    @Override
    public Exception decode(String methodKey, Response response) {
        HttpStatus remoteStatus = HttpStatus.resolve(response.status());
        HttpStatus status = remoteStatus != null && remoteStatus.is4xxClientError() ? remoteStatus : HttpStatus.BAD_GATEWAY;
        JsonNode body = readBody(response);

        String code = text(body, "code", ExternalServiceException.DEFAULT_CODE);
        String message = text(body, "message",
                String.format("El servicio externo respondió con el estado %d (%s).", response.status(), methodKey));
        return new ExternalServiceException(status, code, message);
    }

    private JsonNode readBody(Response response) {
        if (response.body() == null) {
            return null;
        }
        try (InputStream body = response.body().asInputStream()) {
            return objectMapper.readTree(body);
        } catch (IOException e) {
            return null;
        }
    }

    private String text(JsonNode body, String field, String defaultValue) {
        if (body == null || !body.hasNonNull(field)) {
            return defaultValue;
        }
        return body.get(field).asText();
    }
}
