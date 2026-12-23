package com.pragma.powerup.domain.usecase;

import com.pragma.powerup.domain.exception.DomainException;
import com.pragma.powerup.domain.exception.ErrorMessage;
import com.pragma.powerup.domain.exception.ConflictException;
import com.pragma.powerup.domain.exception.ForbiddenException;
import com.pragma.powerup.domain.exception.NotFoundException;
import org.junit.jupiter.api.function.Executable;
import com.pragma.powerup.domain.model.Plate;
import com.pragma.powerup.domain.model.Restaurant;
import com.pragma.powerup.domain.spi.ICategoryPersistencePort;
import com.pragma.powerup.domain.spi.IPlatePersistencePort;
import com.pragma.powerup.domain.spi.IRestaurantPersistencePort;
import com.pragma.powerup.domain.spi.ITokenPort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PlateUseCaseTest {

    @Mock
    private IPlatePersistencePort platePersistencePort;

    @Mock
    private IRestaurantPersistencePort restaurantPersistencePort;

    @Mock
    private ITokenPort tokenPort;

    @Mock
    private ICategoryPersistencePort categoryPersistencePort;

    @InjectMocks
    private PlateUseCase plateUseCase;


    private static final Long RESTAURANT_ID = 1L;
    private static final Long OWNER_ID = 100L;
    private static final Long OTHER_USER_ID = 200L;
    private static final Long VALID_CATEGORY_ID = 1L;
    private Plate testPlate;
    private Restaurant testRestaurant;

    @BeforeEach
    void setUp() {
        testPlate = Plate.builder()
                .id(null)
                .name("Arepa con todo")
                .idCategory(VALID_CATEGORY_ID)
                .description("Plato típico")
                .price(15000L)
                .idRestaurant(RESTAURANT_ID)
                .urlImagen("http://img.com/arepa.png")
                .active(false)
                .build();

        testRestaurant = new Restaurant();
        testRestaurant.setId(RESTAURANT_ID);
        testRestaurant.setIdOwner(OWNER_ID);
        testRestaurant.setName("Arepas Don Juan");
    }

    @Test
    @DisplayName("Debería guardar un plato si no existe y el usuario es el propietario")
    void savePlate_Success() {
        when(tokenPort.getUserId()).thenReturn(OWNER_ID);
        when(restaurantPersistencePort.getRestaurantById(RESTAURANT_ID)).thenReturn(Optional.of(testRestaurant));
        when(platePersistencePort.existsPlateByName(anyString())).thenReturn(false);
        when(categoryPersistencePort.existsCategoryById(VALID_CATEGORY_ID)).thenReturn(true);

        plateUseCase.savePlate(testPlate);

        verify(platePersistencePort, times(1)).existsPlateByName(testPlate.getName());
        verify(platePersistencePort).savePlate(testPlate);
        assertTrue(testPlate.isActive());
    }

    @Test
    @DisplayName("Debería lanzar ConflictException PLATE_ALREADY_EXISTS si el plato ya existe (primera validación)")
    void savePlate_ThrowsPlateAlreadyExists() {

        when(tokenPort.getUserId()).thenReturn(OWNER_ID);
        when(restaurantPersistencePort.getRestaurantById(RESTAURANT_ID)).thenReturn(Optional.of(testRestaurant));
        when(categoryPersistencePort.existsCategoryById(VALID_CATEGORY_ID)).thenReturn(true);
        when(platePersistencePort.existsPlateByName(anyString())).thenReturn(true);


        assertDomainError(ConflictException.class, ErrorMessage.PLATE_ALREADY_EXISTS, () -> plateUseCase.savePlate(testPlate));
        verify(platePersistencePort, never()).savePlate(any(Plate.class));
    }

    @Test
    @DisplayName("Debería lanzar NotFoundException RESTAURANT_NOT_FOUND si el restaurante no existe")
    void savePlate_ThrowsRestaurantNotFound() {
        when(tokenPort.getUserId()).thenReturn(OWNER_ID);

        when(restaurantPersistencePort.getRestaurantById(RESTAURANT_ID)).thenReturn(Optional.empty());

        assertDomainError(NotFoundException.class, ErrorMessage.RESTAURANT_NOT_FOUND, () -> plateUseCase.savePlate(testPlate));
        verify(platePersistencePort, never()).existsPlateByName(anyString());
        verify(platePersistencePort, never()).savePlate(any(Plate.class));
    }

    @Test
    @DisplayName("Debería lanzar ForbiddenException USER_NOT_RESTAURANT_OWNER si el usuario no es propietario")
    void savePlate_ThrowsUserNotRestaurantOwner() {
        when(tokenPort.getUserId()).thenReturn(OTHER_USER_ID);
        when(restaurantPersistencePort.getRestaurantById(RESTAURANT_ID)).thenReturn(Optional.of(testRestaurant));


        assertDomainError(ForbiddenException.class, ErrorMessage.USER_NOT_RESTAURANT_OWNER, () -> plateUseCase.savePlate(testPlate));
        verify(platePersistencePort, never()).existsPlateByName(anyString());
        verify(platePersistencePort, never()).savePlate(any(Plate.class));
    }

    @Test
    @DisplayName("Debería lanzar NotFoundException CATEGORY_NOT_FOUND si la categoría del plato no existe")
    void savePlate_ThrowsCategoryNotFound() {
        Long invalidCategoryId = 999L;
        Long originalCategoryId = testPlate.getIdCategory();
        testPlate.setIdCategory(invalidCategoryId);

        when(tokenPort.getUserId()).thenReturn(OWNER_ID);
        when(restaurantPersistencePort.getRestaurantById(RESTAURANT_ID)).thenReturn(Optional.of(testRestaurant));

        when(categoryPersistencePort.existsCategoryById(invalidCategoryId)).thenReturn(false);

        assertDomainError(NotFoundException.class, ErrorMessage.CATEGORY_NOT_FOUND, () -> plateUseCase.savePlate(testPlate));

        verify(categoryPersistencePort, times(1)).existsCategoryById(invalidCategoryId);
        verify(platePersistencePort, never()).existsPlateByName(anyString());
        verify(platePersistencePort, never()).savePlate(any(Plate.class));
        testPlate.setIdCategory(originalCategoryId);

    }

    @Test
    @DisplayName("Debería actualizar el precio y la descripción de un plato")
    void updatePlate_UpdateAllFields_Success() {
        Long plateId = 5L;
        Long newPrice = 15000L;
        String newDescription = "Nueva descripción actualizada";

        Plate existingPlate = new Plate();
        existingPlate.setId(plateId);
        existingPlate.setIdRestaurant(RESTAURANT_ID);
        existingPlate.setPrice(10000L);
        existingPlate.setDescription("Vieja descripción");

        when(tokenPort.getUserId()).thenReturn(OWNER_ID);
        when(restaurantPersistencePort.getRestaurantById(RESTAURANT_ID)).thenReturn(Optional.of(testRestaurant));
        when(platePersistencePort.getPlateById(plateId)).thenReturn(Optional.of(existingPlate));

        plateUseCase.updatePlate(newPrice, newDescription, plateId);

        verify(platePersistencePort).updatePlate(existingPlate);
        assertEquals(newPrice, existingPlate.getPrice());
        assertEquals(newDescription, existingPlate.getDescription());
    }

    @Test
    @DisplayName("Debería actualizar solo el precio si la descripción es null")
    void updatePlate_UpdateOnlyPrice_Success() {
        Long plateId = 5L;
        Long newPrice = 15000L;
        String oldDescription = "Vieja descripción";

        Plate existingPlate = new Plate();
        existingPlate.setId(plateId);
        existingPlate.setIdRestaurant(RESTAURANT_ID);
        existingPlate.setPrice(10000L);
        existingPlate.setDescription(oldDescription);

        when(tokenPort.getUserId()).thenReturn(OWNER_ID);
        when(restaurantPersistencePort.getRestaurantById(RESTAURANT_ID)).thenReturn(Optional.of(testRestaurant));
        when(platePersistencePort.getPlateById(plateId)).thenReturn(Optional.of(existingPlate));

        plateUseCase.updatePlate(newPrice, null, plateId);

        verify(platePersistencePort).updatePlate(existingPlate);
        assertEquals(newPrice, existingPlate.getPrice());
        assertEquals(oldDescription, existingPlate.getDescription());
    }

    @Test
    @DisplayName("Debería lanzar NotFoundException PLATE_NOT_FOUND si el plato a actualizar no existe")
    void updatePlate_ThrowsPlateNotFound() {

        Long plateId = 5L;
        when(platePersistencePort.getPlateById(plateId)).thenReturn(Optional.empty());

        assertDomainError(NotFoundException.class, ErrorMessage.PLATE_NOT_FOUND, () -> plateUseCase.updatePlate(10000L, "Desc", plateId));
        verify(restaurantPersistencePort, never()).getRestaurantById(anyLong());
        verify(platePersistencePort, never()).updatePlate(any(Plate.class));
    }

    @Test
    @DisplayName("Debería lanzar ForbiddenException USER_NOT_RESTAURANT_OWNER si otro usuario intenta actualizar el plato")
    void updatePlate_ThrowsUserNotRestaurantOwner() {
        Long plateId = 5L;
        Plate existingPlate = new Plate();
        existingPlate.setId(plateId);
        existingPlate.setIdRestaurant(RESTAURANT_ID);

        when(tokenPort.getUserId()).thenReturn(OTHER_USER_ID);
        when(restaurantPersistencePort.getRestaurantById(RESTAURANT_ID)).thenReturn(Optional.of(testRestaurant));
        when(platePersistencePort.getPlateById(plateId)).thenReturn(Optional.of(existingPlate));

        assertDomainError(ForbiddenException.class, ErrorMessage.USER_NOT_RESTAURANT_OWNER, () -> plateUseCase.updatePlate(10000L, "Desc", plateId));
        verify(platePersistencePort, never()).updatePlate(any(Plate.class));
    }

    @Test
    @DisplayName("Debería habilitar el plato y llamar al puerto de persistencia")
    void updateActivePlate_EnablePlate_Success() {
        Long plateId = 5L;
        boolean newStatus = true;

        Plate existingPlate = new Plate();
        existingPlate.setId(plateId);
        existingPlate.setIdRestaurant(RESTAURANT_ID);
        existingPlate.setActive(false);

        when(tokenPort.getUserId()).thenReturn(OWNER_ID);
        when(restaurantPersistencePort.getRestaurantById(RESTAURANT_ID)).thenReturn(Optional.of(testRestaurant));
        when(platePersistencePort.getPlateById(plateId)).thenReturn(Optional.of(existingPlate));

        assertDoesNotThrow(() -> plateUseCase.updateActivePlate(newStatus, plateId));

        assertTrue(existingPlate.isActive());
        verify(platePersistencePort).updatePlate(existingPlate);
    }

    @Test
    @DisplayName("Debería deshabilitar el plato y llamar al puerto de persistencia")
    void updateActivePlate_DisablePlate_Success() {
        Long plateId = 6L;
        boolean newStatus = false;

        Plate existingPlate = new Plate();
        existingPlate.setId(plateId);
        existingPlate.setIdRestaurant(RESTAURANT_ID);
        existingPlate.setActive(true);


        when(tokenPort.getUserId()).thenReturn(OWNER_ID);
        when(restaurantPersistencePort.getRestaurantById(RESTAURANT_ID)).thenReturn(Optional.of(testRestaurant));
        when(platePersistencePort.getPlateById(plateId)).thenReturn(Optional.of(existingPlate));

        assertDoesNotThrow(() -> plateUseCase.updateActivePlate(newStatus, plateId));

        assertFalse(existingPlate.isActive());
        verify(platePersistencePort).updatePlate(existingPlate);
    }

    @Test
    @DisplayName("Debería lanzar NotFoundException PLATE_NOT_FOUND si el plato a cambiar estado no existe")
    void updateActivePlate_ThrowsPlateNotFound() {
        Long nonExistentPlateId = 99L;
        boolean newStatus = true;


        when(platePersistencePort.getPlateById(nonExistentPlateId)).thenReturn(Optional.empty());

        assertDomainError(NotFoundException.class, ErrorMessage.PLATE_NOT_FOUND,
                () -> plateUseCase.updateActivePlate(newStatus, nonExistentPlateId));

        verify(platePersistencePort, never()).updatePlate(any(Plate.class));
    }

    @Test
    @DisplayName("Debería lanzar ForbiddenException USER_NOT_RESTAURANT_OWNER si un usuario que no es propietario intenta cambiar el estado")
    void updateActivePlate_ThrowsUserNotRestaurantOwner() {
        Long plateId = 5L;
        boolean newStatus = false;

        Plate existingPlate = new Plate();
        existingPlate.setId(plateId);
        existingPlate.setIdRestaurant(RESTAURANT_ID);
        existingPlate.setActive(true);

        when(tokenPort.getUserId()).thenReturn(OTHER_USER_ID);
        when(restaurantPersistencePort.getRestaurantById(RESTAURANT_ID)).thenReturn(Optional.of(testRestaurant));
        when(platePersistencePort.getPlateById(plateId)).thenReturn(Optional.of(existingPlate));

        assertDomainError(ForbiddenException.class, ErrorMessage.USER_NOT_RESTAURANT_OWNER,
                () -> plateUseCase.updateActivePlate(newStatus, plateId));

        assertTrue(existingPlate.isActive());
        verify(platePersistencePort, never()).updatePlate(any(Plate.class));
    }

    @Test
    @DisplayName("Debería retornar la lista de platos de un restaurante cuando el restaurante existe")
    void getPlatesByRestaurant_Success() {
        Long restaurantId = 1L;
        int page = 0;
        int size = 10;
        String category = "Principal";

        List<Plate> mockPlates = List.of(
                Plate.builder()
                        .id(1L)
                        .name("Plato A")
                        .idCategory(1L)
                        .description("Desc")
                        .price(10000L)
                        .idRestaurant(restaurantId)
                        .urlImagen("url")
                        .active(true)
                        .build(),
                Plate.builder()
                        .id(2L)
                        .name("Plato B")
                        .idCategory(1L)
                        .description("Desc")
                        .price(12000L)
                        .idRestaurant(restaurantId)
                        .urlImagen("url")
                        .active(true)
                        .build()
        );

        when(restaurantPersistencePort.getRestaurantById(restaurantId)).thenReturn(Optional.of(testRestaurant));
        when(platePersistencePort.getPlatesByRestaurant(restaurantId, page, size, category)).thenReturn(mockPlates);
        when(categoryPersistencePort.existByName(anyString())).thenReturn(true);

        List<Plate> result = assertDoesNotThrow(
                () -> plateUseCase.getPlatesByRestaurant(restaurantId, page, size, category),
                "No debería lanzar excepción si el restaurante existe."
        );

        verify(restaurantPersistencePort).getRestaurantById(restaurantId);
        verify(platePersistencePort).getPlatesByRestaurant(restaurantId, page, size, category);
        assertNotNull(result);
        assertEquals(2, result.size());
    }

    @Test
    @DisplayName("Debería lanzar NotFoundException RESTAURANT_NOT_FOUND si el restaurante no existe al buscar platos")
    void getPlatesByRestaurant_ThrowsRestaurantNotFound() {
        Long nonExistentRestaurantId = 99L;
        int page = 0;
        int size = 10;
        String category = "Principal";

        when(restaurantPersistencePort.getRestaurantById(nonExistentRestaurantId)).thenReturn(Optional.empty());

        assertDomainError(NotFoundException.class, ErrorMessage.RESTAURANT_NOT_FOUND,
                () -> plateUseCase.getPlatesByRestaurant(nonExistentRestaurantId, page, size, category));

        verify(restaurantPersistencePort).getRestaurantById(nonExistentRestaurantId);
        verify(platePersistencePort, never()).getPlatesByRestaurant(anyLong(), anyInt(), anyInt(), anyString());
    }

    @Test
    @DisplayName("Debería retornar todos los platos del restaurante cuando no se filtra por categoría")
    void getPlatesByRestaurant_WithoutCategory_ReturnsAllPlates() {
        int page = 0;
        int size = 10;
        List<Plate> mockPlates = List.of(testPlate);

        when(restaurantPersistencePort.getRestaurantById(RESTAURANT_ID)).thenReturn(Optional.of(testRestaurant));
        when(platePersistencePort.getPlatesByRestaurant(RESTAURANT_ID, page, size, null)).thenReturn(mockPlates);

        List<Plate> result = plateUseCase.getPlatesByRestaurant(RESTAURANT_ID, page, size, null);

        assertEquals(1, result.size());
        verify(categoryPersistencePort, never()).existByName(any());
    }

    @Test
    @DisplayName("Debería lanzar NotFoundException CATEGORY_NOT_FOUND si se filtra por una categoría que no existe")
    void getPlatesByRestaurant_WithNonExistentCategory_ThrowsCategoryNotFound() {
        int page = 0;
        int size = 10;
        String category = "Inexistente";

        when(restaurantPersistencePort.getRestaurantById(RESTAURANT_ID)).thenReturn(Optional.of(testRestaurant));
        when(categoryPersistencePort.existByName(category)).thenReturn(false);

        assertDomainError(NotFoundException.class, ErrorMessage.CATEGORY_NOT_FOUND,
                () -> plateUseCase.getPlatesByRestaurant(RESTAURANT_ID, page, size, category));

        verify(platePersistencePort, never()).getPlatesByRestaurant(anyLong(), anyInt(), anyInt(), any());
    }

    private void assertDomainError(Class<? extends DomainException> type, ErrorMessage error, Executable executable) {
        DomainException exception = assertThrows(type, executable);
        assertEquals(error, exception.getError());
    }
}
