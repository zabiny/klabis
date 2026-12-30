package com.klabis.events.domain;

import com.klabis.common.users.UserId;
import org.jmolecules.ddd.annotation.ValueObject;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Derived transport order of an event: the seat status of every registered, not excused member who asked for
 * transport, and the totals. Never persisted; empty while the event offers no transport. Without a bus every
 * such member is not seated.
 */
@ValueObject
public final class TransportSeating implements SharedServiceView<TransportHint> {

    private final boolean offered;
    private final CapacityAllocation bus;
    private final boolean hasBus;
    private final List<Car> cars;
    private final Map<UUID, CarId> seated;
    private final List<EventRegistration> requesting;
    private final boolean allowsCars;

    private TransportSeating(TransportOffer offer, CapacityAllocation bus, List<Car> cars, Map<UUID, CarId> seated,
                             List<EventRegistration> requesting) {
        this.offered = offer.offersTransport();
        this.hasBus = offer.hasBus();
        this.allowsCars = offer.allowsCars();
        this.bus = bus;
        this.cars = cars;
        this.seated = seated;
        this.requesting = requesting;
    }

    /**
     * @param cars          cars of the event; those the transport mode does not allow are left out
     * @param registrations registrations of the event
     */
    static TransportSeating of(TransportOffer offer, List<Car> cars, List<EventRegistration> registrations) {
        if (!offer.offersTransport()) {
            return new TransportSeating(offer, CapacityAllocation.empty(), List.of(), Map.of(), List.of());
        }
        List<Car> visibleCars = offer.allowsCars() ? List.copyOf(cars) : List.of();
        Set<CarId> carIds = visibleCars.stream().map(Car::id).collect(Collectors.toSet());
        List<CapacityAllocation.Entry> entries =
                ServiceRequests.of(registrations, EventRegistration::transportRequest);

        Map<UUID, CarId> seated = new HashMap<>();
        List<CapacityAllocation.Entry> busEntries = new ArrayList<>();
        for (CapacityAllocation.Entry entry : entries) {
            CarId carId = ((TransportRequest) entry.request()).carId();
            if (carId != null && carIds.contains(carId)) {
                seated.put(entry.registrationId(), carId);
            } else {
                busEntries.add(entry);
            }
        }

        CapacityAllocation bus = offer.hasBus()
                ? CapacityAllocation.of(offer.busCapacity(), busEntries)
                : CapacityAllocation.withoutPlaces(busEntries);
        List<EventRegistration> requesting = ServiceRequests.inOrder(
                CapacityAllocation.withoutPlaces(entries).order(), registrations);
        return new TransportSeating(offer, bus, visibleCars, seated, requesting);
    }

    /**
     * Empty for a registration that is not in the order (excused, without a transport request).
     */
    public Optional<AllocationStatus> statusOf(UUID registrationId) {
        if (seated.containsKey(registrationId)) {
            return Optional.of(AllocationStatus.PLACE);
        }
        return bus.statusOf(registrationId);
    }

    /**
     * Cars of the event while the transport mode allows them.
     */
    public List<Car> cars() {
        return cars;
    }

    public Optional<UserId> driverOf(UUID registrationId) {
        return carOf(registrationId)
                .flatMap(carId -> cars.stream().filter(car -> car.id().equals(carId)).findFirst())
                .map(Car::driver);
    }

    public Optional<CarId> carOf(UUID registrationId) {
        return Optional.ofNullable(seated.get(registrationId));
    }

    /**
     * Registrations seated in the car, in the order of requests.
     */
    public List<EventRegistration> passengersOf(CarId carId) {
        return requesting.stream().filter(registration -> carId.equals(seated.get(registration.id()))).toList();
    }

    @Override
    public boolean offered() {
        return offered;
    }

    @Override
    public List<Requester> requesters() {
        return requesting.stream()
                .map(registration -> new Requester(registration, statusOf(registration.id()).orElseThrow()))
                .toList();
    }

    public int freeSeatsOf(CarId carId) {
        int seats = cars.stream().filter(car -> car.id().equals(carId)).findFirst()
                .map(car -> car.seats().value()).orElse(0);
        return Math.max(0, seats - passengersOf(carId).size());
    }

    public boolean allowsCars() {
        return allowsCars;
    }

    /**
     * The choice as it currently stands; empty while the event offers no transport. A car the mode does not allow
     * is not part of it.
     */
    public Optional<TransportChoice> choiceOf(EventRegistration registration) {
        if (!offered) {
            return Optional.empty();
        }
        return Optional.of(carDrivenBy(registration.memberId().toUserId())
                .<TransportChoice>map(car -> new TransportChoice.OffersCar(car.seats()))
                .orElseGet(() -> registration.wantsSharedTransport()
                        ? new TransportChoice.WantsTransport() : new TransportChoice.NoTransport()));
    }

    public Optional<Car> carDrivenBy(UserId driver) {
        return cars.stream().filter(car -> car.isDrivenBy(driver)).findFirst();
    }

    /**
     * Free seats in all cars shown in the current transport mode.
     */
    public int carFreeSeats() {
        return cars.stream().mapToInt(car -> freeSeatsOf(car.id())).sum();
    }

    /**
     * Meaningful only against a limited bus capacity or when cars can seat the members.
     */
    @Override
    public Optional<AllocationStatus> shownStatusOf(EventRegistration registration) {
        return capacity().isLimited() || allowsCars ? statusOf(registration.id()) : Optional.empty();
    }

    /**
     * The bus part goes only to a registration that has not asked yet; the free car seats also to one that did,
     * as it may still be waiting for a seat.
     */
    @Override
    public Optional<TransportHint> hintFor(@Nullable EventRegistration registration) {
        if (registration != null && registration.isExcused()) {
            return Optional.empty();
        }
        ServiceHint busHint = registration != null && registration.transportRequest().isPresent()
                ? null : prospectiveBusHint().orElse(null);
        Integer freeCarSeats = allowsCars ? carFreeSeats() : null;
        return busHint == null && freeCarSeats == null
                ? Optional.empty() : Optional.of(new TransportHint(busHint, freeCarSeats));
    }

    public int placesTaken() {
        return hasBus ? bus.placesTaken() : 0;
    }

    public int substitutesWaiting() {
        return hasBus ? bus.substitutesWaiting() : 0;
    }

    /**
     * Limit of the places; unlimited while the event has no bus.
     */
    private Capacity capacity() {
        return hasBus ? bus.capacity() : Capacity.unlimited();
    }

    private Optional<ServiceHint> prospectiveBusHint() {
        return hasBus ? bus.prospectiveHint() : Optional.empty();
    }

    @Override
    public ServiceTotals totals() {
        boolean unlimited = !offered || hasBus && !capacity().isLimited();
        int busSeats = hasBus && capacity().placesOrNull() != null ? capacity().placesOrNull() : 0;
        int seats = busSeats + cars.stream().mapToInt(car -> car.seats().value()).sum();
        int taken = placesTaken() + seated.size();
        int interested = requesting.size();
        return new ServiceTotals(taken, unlimited ? null : seats, substitutesWaiting(), interested,
                unlimited ? null : Math.max(0, seats - taken), unlimited ? 0 : Math.max(0, interested - seats));
    }
}
