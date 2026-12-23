package com.pragma.powerup.domain.usecase;

import com.pragma.powerup.domain.exception.ConflictException;
import com.pragma.powerup.domain.exception.ErrorMessage;
import com.pragma.powerup.domain.exception.ForbiddenException;
import com.pragma.powerup.domain.exception.NotFoundException;
import com.pragma.powerup.domain.api.IRestaurantEmployeeServicePort;
import com.pragma.powerup.domain.model.Restaurant;
import com.pragma.powerup.domain.model.RestaurantEmployee;
import com.pragma.powerup.domain.spi.IRestaurantEmployeePersistencePort;
import com.pragma.powerup.domain.spi.IRestaurantPersistencePort;
import com.pragma.powerup.domain.spi.ITokenPort;
import com.pragma.powerup.domain.spi.IExternalServicesPort;

public class RestaurantEmployeeUseCase implements IRestaurantEmployeeServicePort {

    private final IRestaurantEmployeePersistencePort restaurantEmployeePersistencePort;
    private final IRestaurantPersistencePort restaurantPersistencePort;
    private final ITokenPort tokenPort;
    private final IExternalServicesPort externalServicesPort;

    public RestaurantEmployeeUseCase(IRestaurantEmployeePersistencePort restaurantEmployeePersistencePort, IRestaurantPersistencePort restaurantPersistencePort, ITokenPort tokenPort, IExternalServicesPort externalServicesPort) {
        this.restaurantEmployeePersistencePort = restaurantEmployeePersistencePort;
        this.restaurantPersistencePort = restaurantPersistencePort;
        this.tokenPort = tokenPort;
        this.externalServicesPort = externalServicesPort;
    }

    @Override
    public void saveEmployee(RestaurantEmployee restaurantEmployee) {
        Restaurant restaurant = restaurantPersistencePort.getRestaurantById(restaurantEmployee.getIdRestaurant())
                .orElseThrow(() -> new NotFoundException(ErrorMessage.RESTAURANT_NOT_FOUND, restaurantEmployee.getIdRestaurant()));
        restaurant.validateOwner(tokenPort.getUserId());
        if (restaurantEmployeePersistencePort.existsByUserId(restaurantEmployee.getIdUser())){
            throw new ConflictException(ErrorMessage.EMPLOYEE_ALREADY_ASSIGNED, restaurantEmployee.getIdUser());
        }
        if (Boolean.FALSE.equals(externalServicesPort.isUserEmployee(restaurantEmployee.getIdUser()))){
            throw new ForbiddenException(ErrorMessage.USER_NOT_EMPLOYEE, restaurantEmployee.getIdUser());
        }
        restaurantEmployeePersistencePort.saveEmployee(restaurantEmployee);
    }
}
