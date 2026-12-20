package com.klabis.events.infrastructure.jdbc;

import com.klabis.common.users.UserId;
import com.klabis.events.domain.Car;
import com.klabis.events.domain.CarId;
import com.klabis.events.domain.CarSeats;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Column;
import org.springframework.data.relational.core.mapping.Table;

import java.util.UUID;

/**
 * Memento for a row of events.event_cars, part of the Event aggregate.
 */
@Table(schema = "events", value = "event_cars")
class EventCarMemento {

    @Id
    @Column("id")
    private UUID id;

    @Column("driver_user_id")
    private UUID driverUserId;

    @Column("seats")
    private int seats;

    @Column("note")
    private String note;

    protected EventCarMemento() {
    }

    static EventCarMemento from(Car car) {
        EventCarMemento memento = new EventCarMemento();
        memento.id = car.id().value();
        memento.driverUserId = car.driver().uuid();
        memento.seats = car.seats().value();
        memento.note = car.note();
        return memento;
    }

    Car toCar() {
        return new Car(new CarId(id), new UserId(driverUserId), new CarSeats(seats), note);
    }
}
