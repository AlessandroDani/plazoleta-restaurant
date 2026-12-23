package com.pragma.powerup.infrastructure.input.rest;

import com.pragma.powerup.application.dto.request.PlatePathActiveRequestDto;
import com.pragma.powerup.application.handler.IPlateHandler;
import com.pragma.powerup.infrastructure.out.jpa.security.config.JwtUtil;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(PlateRestController.class)
@AutoConfigureMockMvc(addFilters = false)
class PlateRestControllerValidationTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private IPlateHandler plateHandler;

    @MockBean
    private JwtUtil jwtUtil;

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"activo\": null}"})
    @DisplayName("Sin el campo activo se rechaza la petición y el plato no cambia")
    void updateStatus_WithoutActive_ReturnsBadRequest(String body) throws Exception {
        mockMvc.perform(patch("/api/platos/3").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.active").value("El estado es obligatorio"));

        verifyNoInteractions(plateHandler);
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    @DisplayName("Con el campo activo se habilita o deshabilita el plato")
    void updateStatus_WithActive_ReturnsOk(boolean active) throws Exception {
        mockMvc.perform(patch("/api/platos/3").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"activo\": " + active + "}"))
                .andExpect(status().isOk());

        ArgumentCaptor<PlatePathActiveRequestDto> captor = ArgumentCaptor.forClass(PlatePathActiveRequestDto.class);
        verify(plateHandler).updateStatusPlate(captor.capture(), eq(3L));
        assertEquals(active, captor.getValue().getActive());
    }

    @ParameterizedTest
    @CsvSource({"page,-1", "size,0"})
    @DisplayName("Una paginación inválida se rechaza indicando el parámetro")
    void getPlatesByRestaurant_InvalidPagination_ReturnsBadRequest(String parameter, String value) throws Exception {
        mockMvc.perform(get("/api/platos").param("restaurantId", "1").param(parameter, value))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors." + parameter).exists());

        verifyNoInteractions(plateHandler);
    }

    @Test
    @DisplayName("Sin restaurantId se rechaza la petición")
    void getPlatesByRestaurant_WithoutRestaurantId_ReturnsBadRequest() throws Exception {
        mockMvc.perform(get("/api/platos"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("El parámetro 'restaurantId' es obligatorio."));
    }

    @Test
    @DisplayName("Un restaurantId que no es un número se rechaza")
    void getPlatesByRestaurant_NonNumericRestaurantId_ReturnsBadRequest() throws Exception {
        mockMvc.perform(get("/api/platos").param("restaurantId", "abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("El valor 'abc' no es válido para el parámetro 'restaurantId'."));
    }
}
