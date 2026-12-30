package com.klabis.events.domain;

import com.klabis.common.users.UserId;
import org.jmolecules.ddd.annotation.ValueObject;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Derived transport order of an event: the seat status of every registered, not excused member who asked for
 * transport, and the totals. Never persisted; empty while the event offers no transport. Without a bus every
 * such member is not seated.
 */
@ValueObject
public final class TransportSeating implements SharedServiceView<TransportHint> {

    private static final TransportSeating EMPTY = new TransportSeating(CapacityAllocation.empty(), false);

    private final CapacityAllocation bus;
    private final boolean hasBus;
    private final List<Car> cars;
    private final Map<UUID, CarId> seated;
    private final List<EventRegistration> requesting;
    private final boolean allowsCars;

    TransportSeating(CapacityAllocation bus) {
        this(bus, true);
    }

    /**
     * @param bus    allocation of all members who want transport; without a bus against no places at all
     * @param hasBus whether the allocation is made against the capacity of a club bus
     */
    TransportSeating(CapacityAllocation bus, boolean hasBus) {
        this(bus, hasBus, List.of(), Map.of(), List.of(), false);
    }

    /**
     * @param cars       cars shown in the current transport mode
     * @param seated     car of every registration seated in one of them
     * @param requesting every member who wants transport, in the order of requests
     * @param allowsCars whether the transport mode of the event allows cars
     */
    TransportSeating(CapacityAllocation bus, boolean hasBus, List<Car> cars, Map<UUID, CarId> seated,
                     List<EventRegistration> requesting, boolean allowsCars) {
        this.allowsCars = allowsCars;
        this.bus = bus;
        this.hasBus = hasBus;
        this.cars = cars;
        this.seated = seated;
        this.requesting = requesting;
    }

    static TransportSeating empty() {
        return EMPTY;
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
        return this != EMPTY;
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

    /**
     * Limit of the places; unlimited while the event has no bus.
     */
    public Capacity capacity() {
        return hasBus ? bus.capacity() : Capacity.unlimited();
    }

    /**
     * Registration ids in the order of requests; empty while the event has no bus.
     */
    public List<UUID> order() {
        return hasBus ? bus.order() : List.of();
    }

    /**
     * Registration ids of every member who wants transport, in the order of requests, whatever their status.
     */
    public List<UUID> registrationIds() {
        return requesting.stream().map(EventRegistration::id).toList();
    }

    public int placesTaken() {
        return hasBus ? bus.placesTaken() : 0;
    }

    public int substitutesWaiting() {
        return hasBus ? bus.substitutesWaiting() : 0;
    }

    private Optional<ServiceHint> prospectiveBusHint() {
        return hasBus ? bus.prospectiveHint() : Optional.empty();
    }

    @Override
    public ServiceTotals totals() {
        boolean unlimited = hasBus && !capacity().isLimited();
        int busSeats = hasBus && capacity().placesOrNull() != null ? capacity().placesOrNull() : 0;
        int seats = busSeats + cars.stream().mapToInt(car -> car.seats().value()).sum();
        int taken = placesTaken() + seated.size();
        int interested = requesting.size();
        return new ServiceTotals(taken, unlimited ? null : seats, substitutesWaiting(), interested,
                unlimited ? null : Math.max(0, seats - taken), unlimited ? 0 : Math.max(0, interested - seats));
    }
}
