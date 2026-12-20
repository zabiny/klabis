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
import com.klabis.members.MemberDto;
import com.klabis.members.MemberId;
import com.klabis.members.Members;
import org.jmolecules.ddd.annotation.Service;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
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
    private final Members members;

    EventTransportService(EventManagementPort eventManagement, EventRepository eventRepository,
                          AuthorizationEvaluator authorizationEvaluator, Members members) {
        this.members = members;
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
        Map<CarId, List<TransportOverview.SeatOption>> seatOptions = event.isCarpoolOpen()
                ? seatOptions(event, seating, registrationsById, viewer) : Map.of();
        Set<UUID> unseatable = event.isCarpoolOpen() ? unseatable(event, seating, registrationsById, viewer) : Set.of();
        return new TransportOverview(event, seating, members, event.canOfferCar(viewer), manageable, seatOptions,
                unseatable);
    }

    private Map<CarId, List<TransportOverview.SeatOption>> seatOptions(Event event, TransportSeating seating,
                                                                       Map<UUID, EventRegistration> registrationsById,
                                                                       UserId viewer) {
        Set<UUID> drivers = seating.cars().stream().map(car -> car.driver().uuid()).collect(Collectors.toSet());
        Map<CarId, List<EventRegistration>> candidates = new LinkedHashMap<>();
        for (Car car : seating.cars()) {
            if (seating.freeSeatsOf(car.id()) == 0) {
                continue;
            }
            List<EventRegistration> seatable = seating.registrationIds().stream()
                    .map(registrationsById::get)
                    .filter(r -> !drivers.contains(r.memberId().uuid()))
                    .filter(r -> !car.id().equals(seating.carOf(r.id()).orElse(null)))
                    .filter(r -> maySeat(event, car, r.memberId(), seating.carOf(r.id()).orElse(null), viewer))
                    .toList();
            if (!seatable.isEmpty()) {
                candidates.put(car.id(), seatable);
            }
        }
        Set<MemberId> ids = candidates.values().stream().flatMap(List::stream).map(EventRegistration::memberId)
                .collect(Collectors.toSet());
        Map<MemberId, MemberDto> names = ids.isEmpty() ? Map.of() : members.findByIds(ids);
        Map<CarId, List<TransportOverview.SeatOption>> options = new LinkedHashMap<>();
        candidates.forEach((carId, registrations) -> {
            List<TransportOverview.SeatOption> list = registrations.stream()
                    .filter(r -> names.containsKey(r.memberId()))
                    .map(r -> new TransportOverview.SeatOption(r.memberId().uuid(),
                            names.get(r.memberId()).firstName() + " " + names.get(r.memberId()).lastName()))
                    .toList();
            if (!list.isEmpty()) {
                options.put(carId, list);
            }
        });
        return options;
    }

    private Set<UUID> unseatable(Event event, TransportSeating seating,
                                 Map<UUID, EventRegistration> registrationsById, UserId viewer) {
        return seating.cars().stream()
                .flatMap(car -> seating.passengersOf(car.id()).stream()
                        .map(id -> registrationsById.get(id).memberId())
                        .filter(member -> maySeat(event, car, member, car.id(), viewer)))
                .map(MemberId::uuid)
                .collect(Collectors.toUnmodifiableSet());
    }

    @Override
    @Transactional
    public void seatPassenger(@NonNull EventId eventId, @NonNull CarId carId, @NonNull MemberId memberId,
                              @NonNull UserId actor) {
        Event event = load(eventId);
        assertMaySeat(event, carId, memberId, actor);
        event.seatPassenger(carId, memberId);
        eventRepository.save(event);
    }

    @Override
    @Transactional
    public void unseatPassenger(@NonNull EventId eventId, @NonNull CarId carId, @NonNull MemberId memberId,
                                @NonNull UserId actor) {
        Event event = load(eventId);
        assertMaySeat(event, carId, memberId, actor);
        event.unseatPassenger(carId, memberId);
        eventRepository.save(event);
    }

    private void assertMaySeat(Event event, CarId carId, MemberId memberId, UserId actor) {
        Car car = event.findCar(carId).orElseThrow(() -> new CarNotFoundException(carId));
        if (!maySeat(event, car, memberId, currentCarOf(event, memberId), actor)) {
            throw new AccessDeniedException("Not authorized to seat " + memberId.uuid() + " in car " + carId.value());
        }
    }

    private static @Nullable CarId currentCarOf(Event event, MemberId memberId) {
        return event.getRegistrations().stream()
                .filter(r -> r.memberId().equals(memberId)).findFirst()
                .flatMap(r -> event.transportSeating().carOf(r.id()))
                .orElse(null);
    }

    private boolean maySeat(Event event, Car car, MemberId memberId, @Nullable CarId currentCar, UserId actor) {
        return (car.isDrivenBy(actor) && (currentCar == null || currentCar.equals(car.id())))
                || authorizationEvaluator.isAllowed(List.of(Authority.EVENTS_REGISTER_MEMBER),
                TargetRef.member(memberId.uuid()))
                || authorizationEvaluator.isAllowed(List.of(Authority.EVENTS_MANAGE_REGISTRATIONS),
                TargetRef.event(event.getId().value()));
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
