package com.klabis.events.domain;

import com.klabis.common.exceptions.ResourceNotFoundException;
import com.klabis.common.exceptions.UserFacingError;

public class CarNotFoundException extends ResourceNotFoundException implements UserFacingError {

    public CarNotFoundException(CarId carId) {
        super("Car " + carId.value() + " does not exist");
    }
}
