package com.pragma.powerup.infrastructure.input.rest;

import com.pragma.powerup.application.handler.IRestaurantEmployeeHandler;
import com.pragma.powerup.application.handler.IRestaurantHandler;
import com.pragma.powerup.infrastructure.out.jpa.security.config.JwtUtil;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(RestaurantRestController.class)
@AutoConfigureMockMvc(addFilters = false)
class RestaurantRestControllerValidationTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private IRestaurantHandler restaurantHandler;

    @MockBean
    private IRestaurantEmployeeHandler restaurantEmployeeHandler;

    @MockBean
    private JwtUtil jwtUtil;

    @ParameterizedTest
    @CsvSource({"page,-1", "size,0"})
    @DisplayName("Una paginación inválida se rechaza indicando el parámetro")
    void getAllRestaurant_InvalidPagination_ReturnsBadRequest(String parameter, String value) throws Exception {
        mockMvc.perform(get("/api/restaurantes").param(parameter, value))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors." + parameter).exists());

        verifyNoInteractions(restaurantHandler);
    }
}
