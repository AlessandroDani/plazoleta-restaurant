package com.pragma.powerup.domain.usecase;

import com.pragma.powerup.domain.exception.DomainException;
import com.pragma.powerup.domain.exception.ErrorMessage;
import com.pragma.powerup.domain.exception.ConflictException;
import com.pragma.powerup.domain.exception.ForbiddenException;
import com.pragma.powerup.domain.exception.NotFoundException;
import org.junit.jupiter.api.function.Executable;
import com.pragma.powerup.domain.model.Restaurant;
import com.pragma.powerup.domain.model.RestaurantEmployee;
import com.pragma.powerup.domain.spi.IExternalServicesPort;
import com.pragma.powerup.domain.spi.IRestaurantEmployeePersistencePort;
import com.pragma.powerup.domain.spi.IRestaurantPersistencePort;
import com.pragma.powerup.domain.spi.ITokenPort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RestaurantEmployeeUseCaseTest {

    @Mock
    private IRestaurantEmployeePersistencePort restaurantEmployeePersistencePort;

    @Mock
    private IRestaurantPersistencePort restaurantPersistencePort;

    @Mock
    private ITokenPort tokenPort;

    @Mock
    private IExternalServicesPort externalServicesPort;

    @InjectMocks
    private RestaurantEmployeeUseCase restaurantEmployeeUseCase;

    private static final Long RESTAURANT_ID = 1L;
    private static final Long OWNER_ID = 100L;
    private static final Long OTHER_OWNER_ID = 200L;
    private static final Long EMPLOYEE_ID = 15L;
    private RestaurantEmployee restaurantEmployee;
    private Restaurant restaurant;

    @BeforeEach
    void setUp() {
        restaurantEmployee = new RestaurantEmployee(null, EMPLOYEE_ID, RESTAURANT_ID);

        restaurant = Restaurant.builder()
                .id(RESTAURANT_ID)
                .name("La Parrilla")
                .idOwner(OWNER_ID)
                .build();
    }

    @Test
    @DisplayName("Debería asociar el empleado si el restaurante es del propietario y el usuario tiene rol de Empleado")
    void saveEmployee_Success() {
        when(restaurantPersistencePort.getRestaurantById(RESTAURANT_ID)).thenReturn(Optional.of(restaurant));
        when(tokenPort.getUserId()).thenReturn(OWNER_ID);
        when(restaurantEmployeePersistencePort.existsByUserId(EMPLOYEE_ID)).thenReturn(false);
        when(externalServicesPort.isUserEmployee(EMPLOYEE_ID)).thenReturn(true);

        assertDoesNotThrow(() -> restaurantEmployeeUseCase.saveEmployee(restaurantEmployee));

        verify(restaurantEmployeePersistencePort).saveEmployee(restaurantEmployee);
    }

    @Test
    @DisplayName("Debería lanzar NotFoundException RESTAURANT_NOT_FOUND si el restaurante no existe")
    void saveEmployee_ThrowsRestaurantNotFound() {
        when(restaurantPersistencePort.getRestaurantById(RESTAURANT_ID)).thenReturn(Optional.empty());

        assertDomainError(NotFoundException.class, ErrorMessage.RESTAURANT_NOT_FOUND,
                () -> restaurantEmployeeUseCase.saveEmployee(restaurantEmployee));

        verifyNoInteractions(restaurantEmployeePersistencePort, externalServicesPort);
    }

    @Test
    @DisplayName("Debería lanzar ForbiddenException USER_NOT_RESTAURANT_OWNER si el restaurante es de otro propietario")
    void saveEmployee_ThrowsUserNotRestaurantOwner() {
        when(restaurantPersistencePort.getRestaurantById(RESTAURANT_ID)).thenReturn(Optional.of(restaurant));
        when(tokenPort.getUserId()).thenReturn(OTHER_OWNER_ID);

        assertDomainError(ForbiddenException.class, ErrorMessage.USER_NOT_RESTAURANT_OWNER,
                () -> restaurantEmployeeUseCase.saveEmployee(restaurantEmployee));

        verifyNoInteractions(restaurantEmployeePersistencePort, externalServicesPort);
    }

    @Test
    @DisplayName("Debería lanzar ConflictException EMPLOYEE_ALREADY_ASSIGNED si el empleado ya está asociado a un restaurante")
    void saveEmployee_ThrowsEmployeeAlreadyAssigned() {
        when(restaurantPersistencePort.getRestaurantById(RESTAURANT_ID)).thenReturn(Optional.of(restaurant));
        when(tokenPort.getUserId()).thenReturn(OWNER_ID);
        when(restaurantEmployeePersistencePort.existsByUserId(EMPLOYEE_ID)).thenReturn(true);

        assertDomainError(ConflictException.class, ErrorMessage.EMPLOYEE_ALREADY_ASSIGNED,
                () -> restaurantEmployeeUseCase.saveEmployee(restaurantEmployee));

        verifyNoInteractions(externalServicesPort);
        verify(restaurantEmployeePersistencePort, never()).saveEmployee(any(RestaurantEmployee.class));
    }

    @Test
    @DisplayName("Debería lanzar ForbiddenException USER_NOT_EMPLOYEE si el usuario no tiene rol de Empleado")
    void saveEmployee_ThrowsUserNotEmployee() {
        when(restaurantPersistencePort.getRestaurantById(RESTAURANT_ID)).thenReturn(Optional.of(restaurant));
        when(tokenPort.getUserId()).thenReturn(OWNER_ID);
        when(restaurantEmployeePersistencePort.existsByUserId(EMPLOYEE_ID)).thenReturn(false);
        when(externalServicesPort.isUserEmployee(EMPLOYEE_ID)).thenReturn(false);

        assertDomainError(ForbiddenException.class, ErrorMessage.USER_NOT_EMPLOYEE,
                () -> restaurantEmployeeUseCase.saveEmployee(restaurantEmployee));

        verify(restaurantEmployeePersistencePort, never()).saveEmployee(any(RestaurantEmployee.class));
    }

    @Test
    @DisplayName("No debería asociar el empleado si falla la consulta al servicio de usuarios")
    void saveEmployee_ExternalServiceFails_DoesNotSave() {
        when(restaurantPersistencePort.getRestaurantById(RESTAURANT_ID)).thenReturn(Optional.of(restaurant));
        when(tokenPort.getUserId()).thenReturn(OWNER_ID);
        when(restaurantEmployeePersistencePort.existsByUserId(EMPLOYEE_ID)).thenReturn(false);
        when(externalServicesPort.isUserEmployee(EMPLOYEE_ID))
                .thenThrow(new RuntimeException("El servicio de usuarios no está disponible"));

        assertThrows(RuntimeException.class,
                () -> restaurantEmployeeUseCase.saveEmployee(restaurantEmployee));

        verify(restaurantEmployeePersistencePort, never()).saveEmployee(any(RestaurantEmployee.class));
    }

    private void assertDomainError(Class<? extends DomainException> type, ErrorMessage error, Executable executable) {
        DomainException exception = assertThrows(type, executable);
        assertEquals(error, exception.getError());
    }
}
