package com.pragma.powerup.domain.usecase;

import com.pragma.powerup.domain.exception.DomainException;
import com.pragma.powerup.domain.exception.ErrorMessage;
import com.pragma.powerup.domain.exception.ConflictException;
import com.pragma.powerup.domain.exception.DomainValidationException;
import com.pragma.powerup.domain.exception.ForbiddenException;
import com.pragma.powerup.domain.exception.NotFoundException;
import org.junit.jupiter.api.function.Executable;
import com.pragma.powerup.domain.model.*;
import com.pragma.powerup.domain.spi.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OrderUseCaseTest {

    @Mock
    private IOrderPersistencePort orderPersistencePort;

    @Mock
    private IRestaurantPersistencePort restaurantPersistencePort;

    @Mock
    private ITokenPort tokenPort;

    @Mock
    private IPlatePersistencePort platePersistencePort;

    @Mock
    private IRestaurantEmployeePersistencePort restaurantEmployeePersistencePort;

    @Mock
    private IExternalServicesPort externalServicesPort;

    @InjectMocks
    private OrderUseCase orderUseCase;

    private static final Long RESTAURANT_ID = 1L;
    private static final Long CLIENT_ID = 200L;
    private static final Long EMPLOYEE_ID = 300L;
    private static final Long PLATE_ID_1 = 10L;
    private static final Long PLATE_ID_2 = 11L;
    private static final Long ORDER_ID = 50L;
    private static final Integer SECURITY_PIN = 1234;

    private Order testOrder;
    private User testClient;
    private User testEmployeeUser;
    private Restaurant testRestaurant;
    private RestaurantEmployee testEmployee;

    @BeforeEach
    void setUp() {
        testRestaurant = new Restaurant();
        testRestaurant.setId(RESTAURANT_ID);
        testRestaurant.setIdOwner(1L);
        testRestaurant.setName("Test Restaurant");

        testEmployee = new RestaurantEmployee();
        testEmployee.setIdRestaurant(RESTAURANT_ID);
        testEmployee.setIdUser(EMPLOYEE_ID);

        testOrder = new Order();
        testOrder.setId(ORDER_ID);
        testOrder.setIdClient(CLIENT_ID);
        testOrder.setIdRestaurant(RESTAURANT_ID);
        testOrder.setStatus(OrderStatus.PENDING);

        testClient = new User();
        testClient.setId(CLIENT_ID);
        testClient.setEmail("cliente@test.com");
        testClient.setPhoneNumber("+573001234567");

        testEmployeeUser = new User();
        testEmployeeUser.setId(EMPLOYEE_ID);
        testEmployeeUser.setEmail("empleado@test.com");
    }

    @Test
    @DisplayName("Debería guardar una orden exitosamente si todas las validaciones pasan")
    void saveOrder_Success() {
        OrderPlate op1 = new OrderPlate();
        op1.setIdPlate(PLATE_ID_1);
        op1.setQuantity(4);

        OrderPlate op2 = new OrderPlate();
        op2.setIdPlate(PLATE_ID_2);
        op2.setQuantity(2);

        Order localTestOrder = Order.builder()
                .idRestaurant(RESTAURANT_ID)
                .idClient(CLIENT_ID)
                .plates(List.of(op1, op2))
                .build();

        when(tokenPort.getUserId()).thenReturn(CLIENT_ID);
        when(restaurantPersistencePort.getRestaurantById(RESTAURANT_ID)).thenReturn(Optional.of(testRestaurant));
        when(orderPersistencePort.hasActiveOrder(CLIENT_ID)).thenReturn(false);

        when(platePersistencePort.getPlatesIdsByRestaurant(RESTAURANT_ID))
                .thenReturn(List.of(PLATE_ID_1, PLATE_ID_2));

        when(externalServicesPort.getUserById(CLIENT_ID)).thenReturn(testClient);

        Order savedMockOrder = Order.builder().id(1L).build();
        when(orderPersistencePort.saveOrder(any(Order.class))).thenReturn(savedMockOrder);

        assertDoesNotThrow(() -> orderUseCase.saveOrder(localTestOrder));

        verify(platePersistencePort).getPlatesIdsByRestaurant(RESTAURANT_ID);
        verify(orderPersistencePort).saveOrder(any(Order.class));
    }

    @Test
    @DisplayName("Debería registrar la traza de creación con el id del cliente del pedido y sin empleado")
    void saveOrder_RegistersCreationTraceWithoutEmployee() {
        OrderPlate op1 = new OrderPlate();
        op1.setIdPlate(PLATE_ID_1);
        op1.setQuantity(1);

        Order localTestOrder = Order.builder()
                .idRestaurant(RESTAURANT_ID)
                .plates(List.of(op1))
                .build();

        when(tokenPort.getUserId()).thenReturn(CLIENT_ID);
        when(restaurantPersistencePort.getRestaurantById(RESTAURANT_ID)).thenReturn(Optional.of(testRestaurant));
        when(orderPersistencePort.hasActiveOrder(CLIENT_ID)).thenReturn(false);
        when(platePersistencePort.getPlatesIdsByRestaurant(RESTAURANT_ID)).thenReturn(List.of(PLATE_ID_1));
        when(orderPersistencePort.saveOrder(any(Order.class))).thenAnswer(invocation -> {
            Order saved = invocation.getArgument(0);
            saved.setId(ORDER_ID);
            return saved;
        });
        when(externalServicesPort.getUserById(CLIENT_ID)).thenReturn(userWithoutId("cliente@test.com"));

        orderUseCase.saveOrder(localTestOrder);

        ArgumentCaptor<Traceability> traceCaptor = ArgumentCaptor.forClass(Traceability.class);
        verify(externalServicesPort).saveOrderTrace(traceCaptor.capture());

        Traceability trace = traceCaptor.getValue();
        assertEquals(RESTAURANT_ID, trace.getRestaurantId());
        assertEquals(ORDER_ID, trace.getOrderId());
        assertEquals(CLIENT_ID, trace.getClientId());
        assertEquals("cliente@test.com", trace.getClientEmail());
        assertNull(trace.getEmployeeId());
        assertNull(trace.getEmployeeEmail());
        assertEquals("NONE", trace.getLastStatus());
        assertEquals(OrderStatus.PENDING.getDbValue(), trace.getNewStatus());
    }

    @Test
    @DisplayName("Debería lanzar NotFoundException RESTAURANT_NOT_FOUND si el restaurante no existe")
    void saveOrder_ThrowsRestaurantNotFound() {
        Long nonExistentRestaurantId = 99L;

        OrderPlate op1 = new OrderPlate();
        op1.setIdPlate(PLATE_ID_1);
        op1.setQuantity(4);

        Order localTestOrder = new Order();
        localTestOrder.setIdRestaurant(nonExistentRestaurantId);
        localTestOrder.setPlates(List.of(op1));


        when(tokenPort.getUserId()).thenReturn(CLIENT_ID);
        when(restaurantPersistencePort.getRestaurantById(nonExistentRestaurantId)).thenReturn(Optional.empty());

        assertDomainError(NotFoundException.class, ErrorMessage.RESTAURANT_NOT_FOUND, () -> orderUseCase.saveOrder(localTestOrder));

        verify(orderPersistencePort, never()).hasActiveOrder(anyLong());
        verify(orderPersistencePort, never()).saveOrder(any(Order.class));
    }

    @Test
    @DisplayName("Debería lanzar ConflictException USER_HAS_ACTIVE_ORDER si el cliente ya tiene una orden activa")
    void saveOrder_ThrowsUserHasActiveOrder() {
        OrderPlate op1 = new OrderPlate();
        op1.setIdPlate(PLATE_ID_1);
        op1.setQuantity(4);

        Order localTestOrder = new Order();
        localTestOrder.setIdRestaurant(RESTAURANT_ID);
        localTestOrder.setPlates(List.of(op1));

        when(tokenPort.getUserId()).thenReturn(CLIENT_ID);
        when(restaurantPersistencePort.getRestaurantById(RESTAURANT_ID)).thenReturn(Optional.of(testRestaurant));
        when(orderPersistencePort.hasActiveOrder(CLIENT_ID)).thenReturn(true);


        assertDomainError(ConflictException.class, ErrorMessage.USER_HAS_ACTIVE_ORDER, () -> orderUseCase.saveOrder(localTestOrder));

        verify(orderPersistencePort, times(1)).hasActiveOrder(CLIENT_ID);
        verify(platePersistencePort, never()).getPlateById(anyLong());
        verify(orderPersistencePort, never()).saveOrder(any(Order.class));
    }

    @Test
    @DisplayName("Debería lanzar DomainValidationException PLATE_NOT_AVAILABLE si un plato no pertenece al restaurante")
    void saveOrder_ThrowsPlateBelongsToAnotherRestaurantException() {
        OrderPlate op1 = new OrderPlate();
        op1.setIdPlate(PLATE_ID_1);
        op1.setQuantity(4);

        OrderPlate op2 = new OrderPlate();
        op2.setIdPlate(PLATE_ID_2);
        op2.setQuantity(2);

        Order localTestOrder = Order.builder()
                .idRestaurant(RESTAURANT_ID)
                .plates(List.of(op1,op2))
                .build();

        when(tokenPort.getUserId()).thenReturn(CLIENT_ID);
        when(restaurantPersistencePort.getRestaurantById(RESTAURANT_ID)).thenReturn(Optional.of(testRestaurant));

        when(platePersistencePort.getPlatesIdsByRestaurant(RESTAURANT_ID))
                .thenReturn(List.of(999L));

        assertDomainError(DomainValidationException.class, ErrorMessage.PLATE_NOT_AVAILABLE, () -> orderUseCase.saveOrder(localTestOrder));

        verify(orderPersistencePort, never()).saveOrder(any(Order.class));
    }

    @Test
    @DisplayName("Debería obtener la lista de órdenes por estado exitosamente para un empleado")
    void getOrdersByStatus_Success() {
        int page = 0;
        int size = 10;
        OrderStatus status = OrderStatus.PENDING;

        List<Order> expectedOrders = new ArrayList<>();
        expectedOrders.add(Order.builder()
                .id(10L)
                .idClient(CLIENT_ID)
                .date(LocalDateTime.now())
                .status(status)
                .idChef(1L)
                .idRestaurant(testRestaurant.getId())
                .build());

        when(tokenPort.getUserId()).thenReturn(EMPLOYEE_ID);
        when(restaurantEmployeePersistencePort.getEmployee(EMPLOYEE_ID)).thenReturn(Optional.of(testEmployee));

        when(orderPersistencePort.getOrdersByRestaurantAndStatus(RESTAURANT_ID, status, page, size)).thenReturn(expectedOrders);

        List<Order> actualOrders = orderUseCase.getOrdersByStatus(status, page, size);

        assertEquals(expectedOrders.size(), actualOrders.size());

        verify(restaurantEmployeePersistencePort, times(1)).getEmployee(EMPLOYEE_ID);
        verify(orderPersistencePort, times(1)).getOrdersByRestaurantAndStatus(RESTAURANT_ID, status, page, size);
    }

    @Test
    @DisplayName("Debería asignar y cambiar estado a EN_PREPARACION exitosamente")
    void assignOrderAndChangeStatus_Success() {
        testOrder.setStatus(OrderStatus.PENDING);

        when(orderPersistencePort.getOrderById(ORDER_ID)).thenReturn(Optional.of(testOrder));
        when(tokenPort.getUserId()).thenReturn(EMPLOYEE_ID);
        when(restaurantEmployeePersistencePort.getEmployee(EMPLOYEE_ID)).thenReturn(Optional.of(testEmployee));
        when(externalServicesPort.getUserById(CLIENT_ID)).thenReturn(testClient);
        when(externalServicesPort.getUserById(EMPLOYEE_ID)).thenReturn(testEmployeeUser);

        assertDoesNotThrow(() -> orderUseCase.transitionToPreparation(ORDER_ID));

        ArgumentCaptor<Order> orderCaptor = ArgumentCaptor.forClass(Order.class);
        verify(orderPersistencePort, times(1)).saveOrder(orderCaptor.capture());

        Order savedOrder = orderCaptor.getValue();
        assertEquals(OrderStatus.IN_PREPARATION, savedOrder.getStatus());
        assertEquals(EMPLOYEE_ID, savedOrder.getIdChef());

        verify(externalServicesPort, times(1)).saveOrderTrace(any(Traceability.class));
    }

    @Test
    @DisplayName("Debería registrar la traza del cambio de estado con el id del cliente del pedido y el id del empleado del token")
    void transitionToPreparation_RegistersTraceWithIdsFromOrderAndToken() {
        testOrder.setStatus(OrderStatus.PENDING);

        when(orderPersistencePort.getOrderById(ORDER_ID)).thenReturn(Optional.of(testOrder));
        when(tokenPort.getUserId()).thenReturn(EMPLOYEE_ID);
        when(restaurantEmployeePersistencePort.getEmployee(EMPLOYEE_ID)).thenReturn(Optional.of(testEmployee));
        when(externalServicesPort.getUserById(CLIENT_ID)).thenReturn(userWithoutId("cliente@test.com"));
        when(externalServicesPort.getUserById(EMPLOYEE_ID)).thenReturn(userWithoutId("empleado@test.com"));

        orderUseCase.transitionToPreparation(ORDER_ID);

        ArgumentCaptor<Traceability> traceCaptor = ArgumentCaptor.forClass(Traceability.class);
        verify(externalServicesPort).saveOrderTrace(traceCaptor.capture());

        Traceability trace = traceCaptor.getValue();
        assertEquals(RESTAURANT_ID, trace.getRestaurantId());
        assertEquals(ORDER_ID, trace.getOrderId());
        assertEquals(CLIENT_ID, trace.getClientId());
        assertEquals("cliente@test.com", trace.getClientEmail());
        assertEquals(EMPLOYEE_ID, trace.getEmployeeId());
        assertEquals("empleado@test.com", trace.getEmployeeEmail());
        assertEquals(OrderStatus.PENDING.getDbValue(), trace.getLastStatus());
        assertEquals(OrderStatus.IN_PREPARATION.getDbValue(), trace.getNewStatus());
    }

    @Test
    @DisplayName("Debería lanzar NotFoundException ORDER_NOT_FOUND si la orden no existe al asignar")
    void assignOrderAndChangeStatus_ThrowsOrderNotFound() {
        when(orderPersistencePort.getOrderById(ORDER_ID)).thenReturn(Optional.empty());
        when(tokenPort.getUserId()).thenReturn(EMPLOYEE_ID); // Se necesita para el checkOrder

        assertDomainError(NotFoundException.class, ErrorMessage.ORDER_NOT_FOUND, () -> orderUseCase.transitionToPreparation(ORDER_ID));

        verify(orderPersistencePort, never()).saveOrder(any(Order.class));
    }

    @Test
    @DisplayName("Debería lanzar ConflictException ORDER_NOT_PENDING si el estado no es PENDIENTE")
    void assignOrderAndChangeStatus_ThrowsNotInPending() {
        testOrder.setStatus(OrderStatus.READY);

        when(orderPersistencePort.getOrderById(ORDER_ID)).thenReturn(Optional.of(testOrder));
        when(tokenPort.getUserId()).thenReturn(EMPLOYEE_ID);
        when(restaurantEmployeePersistencePort.getEmployee(EMPLOYEE_ID)).thenReturn(Optional.of(testEmployee));

        assertDomainError(ConflictException.class, ErrorMessage.ORDER_NOT_PENDING, () -> orderUseCase.transitionToPreparation(ORDER_ID));

        verify(orderPersistencePort, never()).saveOrder(any(Order.class));
    }

    @Test
    @DisplayName("Debería notificar y cambiar estado a LISTO exitosamente")
    void notifyOrderReady_Success() {
        testOrder.setStatus(OrderStatus.IN_PREPARATION);
        testOrder.setIdChef(EMPLOYEE_ID);

        when(orderPersistencePort.getOrderById(ORDER_ID)).thenReturn(Optional.of(testOrder));
        when(tokenPort.getUserId()).thenReturn(EMPLOYEE_ID);
        when(restaurantEmployeePersistencePort.getEmployee(EMPLOYEE_ID)).thenReturn(Optional.of(testEmployee));
        when(externalServicesPort.getUserById(CLIENT_ID)).thenReturn(testClient);
        when(externalServicesPort.getUserById(EMPLOYEE_ID)).thenReturn(testEmployeeUser);

        assertDoesNotThrow(() -> orderUseCase.transitionToReady(ORDER_ID));

        ArgumentCaptor<Order> orderCaptor = ArgumentCaptor.forClass(Order.class);
        verify(orderPersistencePort, times(1)).saveOrder(orderCaptor.capture());

        Order savedOrder = orderCaptor.getValue();
        assertEquals(OrderStatus.READY, savedOrder.getStatus());
        assertNotNull(savedOrder.getSecurityPin());

        verify(externalServicesPort, times(1)).sendSms(eq(testClient.getPhoneNumber()), contains("Tu pedido está listo. Reclámalo con el PIN: "));
        verify(externalServicesPort, times(1)).saveOrderTrace(any(Traceability.class));
    }

    @Test
    @DisplayName("Debería lanzar ConflictException ORDER_NOT_IN_PREPARATION si el estado no es EN_PREPARACION")
    void notifyOrderReady_ThrowsNotInPreparation() {
        testOrder.setStatus(OrderStatus.PENDING);

        when(orderPersistencePort.getOrderById(ORDER_ID)).thenReturn(Optional.of(testOrder));
        when(tokenPort.getUserId()).thenReturn(EMPLOYEE_ID);
        when(restaurantEmployeePersistencePort.getEmployee(EMPLOYEE_ID)).thenReturn(Optional.of(testEmployee));

        assertDomainError(ConflictException.class, ErrorMessage.ORDER_NOT_IN_PREPARATION, () -> orderUseCase.transitionToReady(ORDER_ID));

        verify(externalServicesPort, never()).sendSms(anyString(), anyString());
        verify(orderPersistencePort, never()).saveOrder(any(Order.class));
    }

    @Test
    @DisplayName("HU14.1: Debería lanzar ForbiddenException EMPLOYEE_NOT_ASSIGNED_TO_ORDER si otro empleado del mismo restaurante marca el pedido como LISTO")
    void notifyOrderReady_ThrowsWhenEmployeeIsNotAssigned() {
        Long assignedEmployeeId = 301L;
        testOrder.setStatus(OrderStatus.IN_PREPARATION);
        testOrder.setIdChef(assignedEmployeeId);

        when(orderPersistencePort.getOrderById(ORDER_ID)).thenReturn(Optional.of(testOrder));
        when(tokenPort.getUserId()).thenReturn(EMPLOYEE_ID);
        when(restaurantEmployeePersistencePort.getEmployee(EMPLOYEE_ID)).thenReturn(Optional.of(testEmployee));

        assertDomainError(ForbiddenException.class, ErrorMessage.EMPLOYEE_NOT_ASSIGNED_TO_ORDER, () -> orderUseCase.transitionToReady(ORDER_ID));

        assertEquals(OrderStatus.IN_PREPARATION, testOrder.getStatus());
        assertNull(testOrder.getSecurityPin());
        verify(orderPersistencePort, never()).saveOrder(any(Order.class));
        verify(externalServicesPort, never()).sendSms(anyString(), anyString());
        verify(externalServicesPort, never()).saveOrderTrace(any(Traceability.class));
    }

    @Test
    @DisplayName("Debería cambiar estado a ENTREGADO con PIN correcto")
    void transitionToDelivered_Success() {
        testOrder.setStatus(OrderStatus.READY);
        testOrder.setSecurityPin(SECURITY_PIN);

        when(orderPersistencePort.getOrderById(ORDER_ID)).thenReturn(Optional.of(testOrder));
        when(tokenPort.getUserId()).thenReturn(EMPLOYEE_ID);
        when(restaurantEmployeePersistencePort.getEmployee(EMPLOYEE_ID)).thenReturn(Optional.of(testEmployee));

        when(externalServicesPort.getUserById(CLIENT_ID)).thenReturn(testClient);
        when(externalServicesPort.getUserById(EMPLOYEE_ID)).thenReturn(testEmployeeUser);

        assertDoesNotThrow(() -> orderUseCase.transitionToDelivered(ORDER_ID, SECURITY_PIN));

        ArgumentCaptor<Order> orderCaptor = ArgumentCaptor.forClass(Order.class);
        verify(orderPersistencePort, times(1)).saveOrder(orderCaptor.capture());

        Order savedOrder = orderCaptor.getValue();
        assertEquals(OrderStatus.DELIVERED, savedOrder.getStatus());
        verify(externalServicesPort, times(1)).saveOrderTrace(any(Traceability.class));
    }

    @Test
    @DisplayName("Debería lanzar ConflictException ORDER_INCORRECT_PIN si el PIN es incorrecto")
    void transitionToDelivered_ThrowsIncorrectPin() {
        testOrder.setStatus(OrderStatus.READY);
        testOrder.setSecurityPin(SECURITY_PIN);
        int incorrectPin = 9999;

        when(orderPersistencePort.getOrderById(ORDER_ID)).thenReturn(Optional.of(testOrder));
        when(tokenPort.getUserId()).thenReturn(EMPLOYEE_ID);
        when(restaurantEmployeePersistencePort.getEmployee(EMPLOYEE_ID)).thenReturn(Optional.of(testEmployee));

        assertDomainError(ConflictException.class, ErrorMessage.ORDER_INCORRECT_PIN, () -> orderUseCase.transitionToDelivered(ORDER_ID, incorrectPin));

        verify(orderPersistencePort, never()).saveOrder(any(Order.class));
        verify(externalServicesPort, never()).saveOrderTrace(any(Traceability.class));
    }

    @ParameterizedTest(name = "Debería lanzar ConflictException ORDER_NOT_READY al entregar un pedido en estado {0} (aún sin PIN)")
    @EnumSource(value = OrderStatus.class, names = {"PENDING", "IN_PREPARATION", "CANCELED"})
    void transitionToDelivered_ThrowsNotInReady_WhenOrderHasNoPinYet(OrderStatus status) {
        testOrder.setStatus(status);
        testOrder.setSecurityPin(null);

        when(orderPersistencePort.getOrderById(ORDER_ID)).thenReturn(Optional.of(testOrder));
        when(tokenPort.getUserId()).thenReturn(EMPLOYEE_ID);
        when(restaurantEmployeePersistencePort.getEmployee(EMPLOYEE_ID)).thenReturn(Optional.of(testEmployee));

        assertDomainError(ConflictException.class, ErrorMessage.ORDER_NOT_READY, () -> orderUseCase.transitionToDelivered(ORDER_ID, SECURITY_PIN));

        verify(orderPersistencePort, never()).saveOrder(any(Order.class));
        verify(externalServicesPort, never()).saveOrderTrace(any(Traceability.class));
    }

    @Test
    @DisplayName("Debería validar el estado antes que el PIN: un pedido ya ENTREGADO responde que no está LISTO aunque el PIN sea incorrecto")
    void transitionToDelivered_AlreadyDeliveredWithIncorrectPin_ThrowsNotInReady() {
        testOrder.setStatus(OrderStatus.DELIVERED);
        testOrder.setSecurityPin(SECURITY_PIN);
        int incorrectPin = 9999;

        when(orderPersistencePort.getOrderById(ORDER_ID)).thenReturn(Optional.of(testOrder));
        when(tokenPort.getUserId()).thenReturn(EMPLOYEE_ID);
        when(restaurantEmployeePersistencePort.getEmployee(EMPLOYEE_ID)).thenReturn(Optional.of(testEmployee));

        assertDomainError(ConflictException.class, ErrorMessage.ORDER_NOT_READY, () -> orderUseCase.transitionToDelivered(ORDER_ID, incorrectPin));

        verify(orderPersistencePort, never()).saveOrder(any(Order.class));
    }

    @Test
    @DisplayName("Debería cancelar la orden si está en estado PENDIENTE y es el dueño")
    void transitionToCanceled_Success() {
        testOrder.setStatus(OrderStatus.PENDING);
        testOrder.setIdClient(CLIENT_ID);

        when(orderPersistencePort.getOrderById(ORDER_ID)).thenReturn(Optional.of(testOrder));
        when(tokenPort.getUserId()).thenReturn(CLIENT_ID);
        when(externalServicesPort.getUserById(CLIENT_ID)).thenReturn(testClient);

        when(externalServicesPort.getUserById(CLIENT_ID)).thenReturn(testClient);

        assertDoesNotThrow(() -> orderUseCase.transitionToCanceled(ORDER_ID));

        verify(orderPersistencePort).saveOrder(any(Order.class));
    }

    @Test
    @DisplayName("Debería registrar la traza de cancelación con el id del cliente del pedido y sin empleado")
    void transitionToCanceled_RegistersTraceWithoutEmployee() {
        testOrder.setStatus(OrderStatus.PENDING);

        when(orderPersistencePort.getOrderById(ORDER_ID)).thenReturn(Optional.of(testOrder));
        when(tokenPort.getUserId()).thenReturn(CLIENT_ID);
        when(externalServicesPort.getUserById(CLIENT_ID)).thenReturn(userWithoutId("cliente@test.com"));

        orderUseCase.transitionToCanceled(ORDER_ID);

        ArgumentCaptor<Traceability> traceCaptor = ArgumentCaptor.forClass(Traceability.class);
        verify(externalServicesPort).saveOrderTrace(traceCaptor.capture());

        Traceability trace = traceCaptor.getValue();
        assertEquals(RESTAURANT_ID, trace.getRestaurantId());
        assertEquals(ORDER_ID, trace.getOrderId());
        assertEquals(CLIENT_ID, trace.getClientId());
        assertEquals("cliente@test.com", trace.getClientEmail());
        assertNull(trace.getEmployeeId());
        assertNull(trace.getEmployeeEmail());
        assertEquals(OrderStatus.PENDING.getDbValue(), trace.getLastStatus());
        assertEquals(OrderStatus.CANCELED.getDbValue(), trace.getNewStatus());
    }

    @Test
    @DisplayName("Debería lanzar ForbiddenException CLIENT_NOT_ORDER_OWNER si el cliente no es el dueño")
    void transitionToCanceled_ThrowsNotOwner() {
        Long anotherClientId = 999L;
        testOrder.setStatus(OrderStatus.PENDING);
        testOrder.setIdClient(CLIENT_ID);

        when(orderPersistencePort.getOrderById(ORDER_ID)).thenReturn(Optional.of(testOrder));
        when(tokenPort.getUserId()).thenReturn(anotherClientId);

        assertDomainError(ForbiddenException.class, ErrorMessage.CLIENT_NOT_ORDER_OWNER, () -> orderUseCase.transitionToCanceled(ORDER_ID));

        verify(orderPersistencePort, never()).saveOrder(any(Order.class));
        verify(externalServicesPort, never()).sendSms(anyString(), anyString());
    }

    @ParameterizedTest(name = "HU16.3: Debería lanzar ConflictException ORDER_CANNOT_BE_CANCELED al cancelar un pedido en estado {0}, sin guardar ni llamar a otros servicios")
    @EnumSource(value = OrderStatus.class, names = {"IN_PREPARATION", "READY", "DELIVERED", "CANCELED"})
    void transitionToCanceled_NotPending_ThrowsCannotBeCanceled(OrderStatus status) {
        testOrder.setStatus(status);
        testOrder.setIdClient(CLIENT_ID);

        when(orderPersistencePort.getOrderById(ORDER_ID)).thenReturn(Optional.of(testOrder));
        when(tokenPort.getUserId()).thenReturn(CLIENT_ID);

        assertDomainError(ConflictException.class, ErrorMessage.ORDER_CANNOT_BE_CANCELED,
                () -> orderUseCase.transitionToCanceled(ORDER_ID));

        assertEquals(status, testOrder.getStatus());
        verify(orderPersistencePort, never()).saveOrder(any(Order.class));
        verifyNoInteractions(externalServicesPort);
    }

    @Test
    @DisplayName("Debería obtener la trazabilidad de la orden si el usuario es el dueño")
    void getTracesByOrderId_IsOwner_Success() {
        testOrder.setIdClient(CLIENT_ID);
        Traceability mockTrace = Traceability.builder()
                .orderId(ORDER_ID)
                .clientId(CLIENT_ID)
                .restaurantId(RESTAURANT_ID)
                .newStatus(OrderStatus.READY.getDbValue())
                .date(LocalDateTime.now())
                .build();

        List<Traceability> expectedTraces = List.of(mockTrace);

        when(orderPersistencePort.getOrderById(ORDER_ID)).thenReturn(Optional.of(testOrder));
        when(tokenPort.getUserId()).thenReturn(CLIENT_ID);
        when(externalServicesPort.getTracesByOrderId(ORDER_ID)).thenReturn(expectedTraces);

        List<Traceability> actualTraces = assertDoesNotThrow(() -> orderUseCase.getTracesByOrderId(ORDER_ID));

        assertFalse(actualTraces.isEmpty());
        verify(externalServicesPort, times(1)).getTracesByOrderId(ORDER_ID);
    }

    @Test
    @DisplayName("Debería lanzar ForbiddenException CLIENT_NOT_ORDER_OWNER si el usuario no es el dueño al pedir trazabilidad")
    void getTracesByOrderId_IsNotOwner_Throws() {
        Long anotherUserId = 999L;
        testOrder.setIdClient(CLIENT_ID);

        when(orderPersistencePort.getOrderById(ORDER_ID)).thenReturn(Optional.of(testOrder));
        when(tokenPort.getUserId()).thenReturn(anotherUserId);

        assertDomainError(ForbiddenException.class, ErrorMessage.CLIENT_NOT_ORDER_OWNER, () -> orderUseCase.getTracesByOrderId(ORDER_ID));

        verify(externalServicesPort, never()).getTracesByOrderId(anyLong());
    }

    @Test
    @DisplayName("Debería obtener el ranking de empleados si el usuario es el dueño del restaurante")
    void getEmployeePerformances_Success() {
        List<EmployeePerformance> expectedRanking = List.of(new EmployeePerformance());
        testRestaurant.setIdOwner(CLIENT_ID);

        when(restaurantPersistencePort.getRestaurantById(RESTAURANT_ID)).thenReturn(Optional.of(testRestaurant));
        when(tokenPort.getUserId()).thenReturn(CLIENT_ID);
        when(externalServicesPort.getEmployeePerformance(RESTAURANT_ID)).thenReturn(expectedRanking);

        List<EmployeePerformance> actualRanking = assertDoesNotThrow(() -> orderUseCase.getEmployeePerformances(RESTAURANT_ID));

        assertFalse(actualRanking.isEmpty());
        verify(externalServicesPort, times(1)).getEmployeePerformance(RESTAURANT_ID);
    }

    @Test
    @DisplayName("Debería lanzar ForbiddenException USER_NOT_RESTAURANT_OWNER si no es el dueño al pedir ranking")
    void getEmployeePerformances_ThrowsNotOwner() {
        Long anotherUserId = 999L;
        testRestaurant.setIdOwner(CLIENT_ID);

        when(restaurantPersistencePort.getRestaurantById(RESTAURANT_ID)).thenReturn(Optional.of(testRestaurant));
        when(tokenPort.getUserId()).thenReturn(anotherUserId);

        assertDomainError(ForbiddenException.class, ErrorMessage.USER_NOT_RESTAURANT_OWNER, () -> orderUseCase.getEmployeePerformances(RESTAURANT_ID));

        verify(externalServicesPort, never()).getEmployeePerformance(anyLong());
    }

    @Test
    @DisplayName("Debería obtener métricas de eficiencia si el usuario es el dueño del restaurante")
    void getOrderMetrics_Success() {
        List<OrderEfficiency> expectedMetrics = List.of(new OrderEfficiency());
        testRestaurant.setIdOwner(CLIENT_ID);

        when(restaurantPersistencePort.getRestaurantById(RESTAURANT_ID)).thenReturn(Optional.of(testRestaurant));
        when(tokenPort.getUserId()).thenReturn(CLIENT_ID);
        when(externalServicesPort.getOrderEfficiency(RESTAURANT_ID)).thenReturn(expectedMetrics);

        List<OrderEfficiency> actualMetrics = assertDoesNotThrow(() -> orderUseCase.getOrderMetrics(RESTAURANT_ID));

        assertFalse(actualMetrics.isEmpty());
        verify(externalServicesPort, times(1)).getOrderEfficiency(RESTAURANT_ID);
    }

    // Igual que la respuesta real de plazoleta-users, que no incluye el id del usuario.
    private User userWithoutId(String email) {
        User user = new User();
        user.setEmail(email);
        return user;
    }

    private void assertDomainError(Class<? extends DomainException> type, ErrorMessage error, Executable executable) {
        DomainException exception = assertThrows(type, executable);
        assertEquals(error, exception.getError());
    }
}
