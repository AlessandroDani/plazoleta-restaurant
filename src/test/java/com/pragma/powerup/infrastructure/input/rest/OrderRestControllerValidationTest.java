package com.pragma.powerup.infrastructure.input.rest;

import com.pragma.powerup.application.dto.request.OrderRequestDto;
import com.pragma.powerup.application.handler.IOrderHandler;
import com.pragma.powerup.domain.model.OrderStatus;
import com.pragma.powerup.domain.exception.ErrorMessage;
import com.pragma.powerup.infrastructure.out.jpa.converter.OrderStatusStringConverter;
import com.pragma.powerup.infrastructure.out.jpa.security.config.JwtUtil;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(OrderRestController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import(OrderStatusStringConverter.class)
class OrderRestControllerValidationTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private IOrderHandler orderHandler;

    @MockBean
    private JwtUtil jwtUtil;

    @ParameterizedTest
    @ValueSource(strings = {"{\"id_restaurante\": 1, \"platos\": []}", "{\"id_restaurante\": 1}"})
    @DisplayName("Un pedido sin platos se rechaza")
    void saveOrder_WithoutPlates_ReturnsBadRequest(String body) throws Exception {
        mockMvc.perform(post("/api/pedidos").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.plates").value("El pedido debe incluir al menos un plato"));

        verifyNoInteractions(orderHandler);
    }

    @Test
    @DisplayName("Un pedido con platos se acepta")
    void saveOrder_WithPlates_ReturnsCreated() throws Exception {
        mockMvc.perform(post("/api/pedidos").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"id_restaurante\": 1, \"platos\": [{\"id_plato\": 3, \"cantidad\": 2}]}"))
                .andExpect(status().isCreated());

        verify(orderHandler).saveOrder(any(OrderRequestDto.class));
    }

    @Test
    @DisplayName("Un estado que no existe se rechaza indicando los valores permitidos")
    void getAllOrders_UnknownStatus_ReturnsBadRequest() throws Exception {
        mockMvc.perform(get("/api/pedidos").param("status", "XYZ"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(ErrorMessage.INVALID_ORDER_STATUS.name()))
                .andExpect(jsonPath("$.message").value(ErrorMessage.INVALID_ORDER_STATUS.format("XYZ")));

        verifyNoInteractions(orderHandler);
    }

    @Test
    @DisplayName("Un estado válido filtra los pedidos con la paginación por defecto")
    void getAllOrders_ValidStatus_ReturnsOk() throws Exception {
        mockMvc.perform(get("/api/pedidos").param("status", "PENDIENTE"))
                .andExpect(status().isOk());

        verify(orderHandler).getOrdersByStatus(OrderStatus.PENDING, 0, 5);
    }

    @ParameterizedTest
    @CsvSource({"page,-1", "size,0"})
    @DisplayName("Una paginación inválida se rechaza indicando el parámetro")
    void getAllOrders_InvalidPagination_ReturnsBadRequest(String parameter, String value) throws Exception {
        mockMvc.perform(get("/api/pedidos").param(parameter, value))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors." + parameter).exists());

        verifyNoInteractions(orderHandler);
    }
}
