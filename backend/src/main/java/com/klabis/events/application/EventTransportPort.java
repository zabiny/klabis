package com.klabis.events.application;

import com.klabis.common.users.UserId;
import com.klabis.events.EventId;
import com.klabis.events.domain.CarId;
import com.klabis.events.domain.CarSeats;
import com.klabis.members.MemberId;
import org.jmolecules.architecture.hexagonal.PrimaryPort;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

@PrimaryPort
public interface EventTransportPort {

    /**
     * Transport overview of an event that offers transport and is not in DRAFT; for anybody who may list the
     * registrations of the event. Tells what the viewer may do with cars.
     *
     * @throws EventNotFoundException when the event does not exist, is in DRAFT or offers no transport
     */
    TransportOverview getTransportOverview(@NonNull EventId eventId, @NonNull UserId viewer);

    /**
     * The actor offers a car of their own.
     */
    void offerCar(@NonNull EventId eventId, @NonNull UserId actor, @NonNull CarSeats seats, @Nullable String note);

    /**
     * @throws org.springframework.security.access.AccessDeniedException unless the actor drives the car, manages
     *                                                                   registrations of all members or of the event
     */
    void changeCar(@NonNull EventId eventId, @NonNull CarId carId, @NonNull CarSeats seats, @Nullable String note,
                   @NonNull UserId actor);

    /**
     * @throws org.springframework.security.access.AccessDeniedException as {@link #changeCar}
     */
    void cancelCar(@NonNull EventId eventId, @NonNull CarId carId, @NonNull UserId actor);

    /**
     * @throws org.springframework.security.access.AccessDeniedException unless the actor manages registrations of
     *                                                                   the member or of the event, or drives the car
     */
    void seatPassenger(@NonNull EventId eventId, @NonNull CarId carId, @NonNull MemberId memberId,
                       @NonNull UserId actor);

    /**
     * @throws org.springframework.security.access.AccessDeniedException as {@link #seatPassenger}
     */
    void unseatPassenger(@NonNull EventId eventId, @NonNull CarId carId, @NonNull MemberId memberId,
                         @NonNull UserId actor);
}
