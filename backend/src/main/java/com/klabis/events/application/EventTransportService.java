package com.klabis.events.application;

import com.klabis.common.authorization.AuthorizationEvaluator;
import com.klabis.common.authorization.TargetRef;
import com.klabis.common.users.Authority;
import com.klabis.common.users.UserId;
import com.klabis.events.EventId;
import com.klabis.events.domain.Car;
import com.klabis.events.domain.CarId;
import com.klabis.events.domain.CarNotFoundException;
import com.klabis.events.domain.CarSeats;
import com.klabis.events.domain.Event;
import com.klabis.events.domain.EventRegistration;
import com.klabis.events.domain.EventRepository;
import com.klabis.events.domain.TransportMode;
import com.klabis.events.domain.TransportSeating;
import org.jmolecules.ddd.annotation.Service;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
class EventTransportService implements EventTransportPort {

    private final EventManagementPort eventManagement;
    private final EventRepository eventRepository;
    private final AuthorizationEvaluator authorizationEvaluator;

    EventTransportService(EventManagementPort eventManagement, EventRepository eventRepository,
                          AuthorizationEvaluator authorizationEvaluator) {
        this.eventManagement = eventManagement;
        this.eventRepository = eventRepository;
        this.authorizationEvaluator = authorizationEvaluator;
    }

    @Override
    public TransportOverview getTransportOverview(@NonNull EventId eventId, @NonNull UserId viewer) {
        Event event = eventManagement.getEvent(eventId, false);
        if (event.getTransportOffer().mode() == TransportMode.NONE) {
            throw new EventNotFoundException(eventId);
        }

        TransportSeating seating = event.transportSeating();
        Map<UUID, EventRegistration> registrationsById = event.getRegistrations().stream()
                .collect(Collectors.toMap(EventRegistration::id, Function.identity()));
        List<EventRegistration> members = seating.registrationIds().stream().map(registrationsById::get).toList();

        Set<CarId> manageable = event.isCarpoolOpen()
                ? seating.cars().stream().filter(car -> mayManage(event, car, viewer)).map(Car::id)
                .collect(Collectors.toUnmodifiableSet())
                : Set.of();
        return new TransportOverview(event, seating, members, event.canOfferCar(viewer), manageable);
    }

    @Override
    @Transactional
    public void offerCar(@NonNull EventId eventId, @NonNull UserId actor, @NonNull CarSeats seats,
                         @Nullable String note) {
        Event event = load(eventId);
        event.offerCar(actor, seats, note);
        eventRepository.save(event);
    }

    @Override
    @Transactional
    public void changeCar(@NonNull EventId eventId, @NonNull CarId carId, @NonNull CarSeats seats,
                          @Nullable String note, @NonNull UserId actor) {
        Event event = load(eventId);
        assertMayManage(event, carId, actor);
        event.changeCar(carId, seats, note);
        eventRepository.save(event);
    }

    @Override
    @Transactional
    public void cancelCar(@NonNull EventId eventId, @NonNull CarId carId, @NonNull UserId actor) {
        Event event = load(eventId);
        assertMayManage(event, carId, actor);
        event.cancelCar(carId);
        eventRepository.save(event);
    }

    private Event load(EventId eventId) {
        return eventRepository.findById(eventId).orElseThrow(() -> new EventNotFoundException(eventId));
    }

    private void assertMayManage(Event event, CarId carId, UserId actor) {
        Car car = event.findCar(carId).orElseThrow(() -> new CarNotFoundException(carId));
        if (!mayManage(event, car, actor)) {
            throw new AccessDeniedException("Not authorized to manage car " + carId.value());
        }
    }

    private boolean mayManage(Event event, Car car, UserId actor) {
        return car.isDrivenBy(actor)
                || authorizationEvaluator.has(Authority.EVENTS_REGISTER_MEMBER)
                || authorizationEvaluator.isAllowed(List.of(Authority.EVENTS_MANAGE_REGISTRATIONS),
                TargetRef.event(event.getId().value()));
    }
}
