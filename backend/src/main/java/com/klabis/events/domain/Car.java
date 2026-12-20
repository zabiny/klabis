package com.klabis.events.domain;

import com.klabis.common.users.UserId;
import org.jmolecules.ddd.annotation.Entity;
import org.jmolecules.ddd.annotation.Identity;
import org.jspecify.annotations.Nullable;
import org.springframework.util.Assert;
import org.springframework.util.StringUtils;

/**
 * A private car offered for one event. Belongs to the event, not to a registration; passengers are the
 * registrations whose transport request names the car.
 */
@Entity
public record Car(@Identity CarId id, UserId driver, CarSeats seats, @Nullable String note) {

    public Car {
        Assert.notNull(id, "id is required");
        Assert.notNull(driver, "driver is required");
        Assert.notNull(seats, "seats are required");
        note = StringUtils.hasText(note) ? note.trim() : null;
    }

    public boolean isDrivenBy(UserId user) {
        return driver.equals(user);
    }

    Car with(CarSeats seats, @Nullable String note) {
        return new Car(id, driver, seats, note);
    }
}
