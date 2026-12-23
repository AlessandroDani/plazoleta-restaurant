package com.pragma.powerup.infrastructure.out.http.adapter;

import com.pragma.powerup.domain.model.EmployeePerformance;
import com.pragma.powerup.domain.model.OrderEfficiency;
import com.pragma.powerup.domain.model.Traceability;
import com.pragma.powerup.domain.model.User;
import com.pragma.powerup.domain.spi.IExternalServicesPort;
import com.pragma.powerup.infrastructure.exception.ExternalServiceException;
import com.pragma.powerup.infrastructure.out.http.feign.ISmsFeignClient;
import com.pragma.powerup.infrastructure.out.http.feign.ITraceabilityFeignClient;
import com.pragma.powerup.infrastructure.out.http.feign.IUserFeignClient;
import com.pragma.powerup.infrastructure.out.http.mapper.ITraceabilityFeignResponseMapper;
import com.pragma.powerup.infrastructure.out.http.mapper.ITraceabilityRequestMapper;
import com.pragma.powerup.infrastructure.out.http.mapper.IUserRequestMapper;
import com.pragma.powerup.infrastructure.out.http.request.SmsRequestDto;
import com.pragma.powerup.infrastructure.out.http.request.TraceabilityRequestDto;
import com.pragma.powerup.infrastructure.out.http.response.EmployeePerformanceResponseDto;
import com.pragma.powerup.infrastructure.out.http.response.OrderEfficiencyResponseDto;
import com.pragma.powerup.infrastructure.out.http.response.TraceabilityResponseDto;
import com.pragma.powerup.infrastructure.out.http.response.UserResponseDto;
import feign.RetryableException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.function.Supplier;

@Slf4j
@Component
@RequiredArgsConstructor
public class ExternalServiceAdapter implements IExternalServicesPort {

    private final IUserFeignClient userFeignClient;
    private final ISmsFeignClient smsFeignClient;
    private final IUserRequestMapper userRequestMapper;
    private final ITraceabilityFeignClient traceabilityFeignClient;
    private final ITraceabilityRequestMapper traceabilityRequestMapper;
    private final ITraceabilityFeignResponseMapper traceabilityResponseMapper;

    private static final String TRACEABILITY = "trazabilidad";
    private static final String USERS = "usuarios";
    private static final String TWILIO = "mensajeria";

    @Override
    public Boolean isUserOwner(Long userId) {
        return executeExternalCall(() -> {
            ResponseEntity<Boolean> response = userFeignClient.checkRole(userId, "PROPIETARIO");
            return response.getBody();
        }, USERS);
    }

    @Override
    public Boolean isUserEmployee(Long userId) {
        Boolean hasRole = executeExternalCall(() -> {
            ResponseEntity<Boolean> response = userFeignClient.checkRole(userId, "EMPLEADO");
            return response.getBody();
        }, USERS);
        return hasRole != null && hasRole;
    }

    @Override
    public void sendSms(String phoneNumber, String message) {
        SmsRequestDto request = new SmsRequestDto();
        request.setPhoneNumber(phoneNumber);
        request.setMessage(message);
        executeExternalCall(() -> {
            smsFeignClient.sendSms(request);
            return null;
        }, TWILIO);
    }

    @Override
    public void saveOrderTrace(Traceability traceability) {
        TraceabilityRequestDto traceabilityRequestDto = traceabilityRequestMapper.toRequestDto(traceability);
        executeExternalCall(() -> {
            traceabilityFeignClient.saveOrderTrace(traceabilityRequestDto);
            return null;
        }, TRACEABILITY);
    }

    @Override
    public User getUserById(Long clientId) {
        UserResponseDto userResponse = executeExternalCall(() ->
                userFeignClient.getUserById(clientId), USERS);
        return userRequestMapper.toModel(userResponse);
    }

    @Override
    public List<EmployeePerformance> getEmployeePerformance(Long restaurantId) {
        List<EmployeePerformanceResponseDto> employees = executeExternalCall(() ->
                traceabilityFeignClient.getEmployeesRanking(restaurantId), TRACEABILITY);
        return traceabilityResponseMapper.toEmployeeList(employees);
    }

    @Override
    public List<OrderEfficiency> getOrderEfficiency(Long restaurantId) {
        List<OrderEfficiencyResponseDto> orders = executeExternalCall(() ->
                traceabilityFeignClient.getOrdersEfficiency(restaurantId), TRACEABILITY);
        return traceabilityResponseMapper.toOrderList(orders);
    }

    @Override
    public List<Traceability> getTracesByOrderId(Long orderId) {
        List<TraceabilityResponseDto> trace = executeExternalCall(() ->
                traceabilityFeignClient.getOrderTrace(orderId), TRACEABILITY);
        return traceabilityResponseMapper.toModelList(trace);
    }


    private <T> T executeExternalCall(Supplier<T> feignCall, String serviceName) {
        try {
            return feignCall.get();
        } catch (ExternalServiceException e) {
            throw e;
        } catch (RetryableException e) {
            log.warn("El servicio de {} no está disponible", serviceName, e);
            throw new ExternalServiceException(HttpStatus.SERVICE_UNAVAILABLE,
                    "El servicio de " + serviceName + " no está disponible.", e);
        } catch (Exception e) {
            log.error("Error inesperado al comunicarse con el servicio de {}", serviceName, e);
            throw new ExternalServiceException(HttpStatus.BAD_GATEWAY,
                    "Error inesperado al comunicarse con el servicio de " + serviceName + ".", e);
        }
    }
}