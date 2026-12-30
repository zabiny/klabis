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
public final class TransportSeating {

    private static final TransportSeating EMPTY = new TransportSeating(CapacityAllocation.empty(), false);

    private final CapacityAllocation bus;
    private final boolean hasBus;
    private final List<Car> cars;
    private final Map<UUID, CarId> seated;
    private final List<UUID> allOrder;
    private final boolean allowsCars;

    TransportSeating(CapacityAllocation bus) {
        this(bus, true);
    }

    /**
     * @param bus    allocation of all members who want transport; without a bus against no places at all
     * @param hasBus whether the allocation is made against the capacity of a club bus
     */
    TransportSeating(CapacityAllocation bus, boolean hasBus) {
        this(bus, hasBus, List.of(), Map.of(), bus.order());
    }

    /**
     * @param cars    cars shown in the current transport mode
     * @param seated  car of every registration seated in one of them
     * @param allOrder every member who wants transport, in the order of requests
     */
    TransportSeating(CapacityAllocation bus, boolean hasBus, List<Car> cars, Map<UUID, CarId> seated,
                     List<UUID> allOrder) {
        this(bus, hasBus, cars, seated, allOrder, !cars.isEmpty());
    }

    /**
     * @param allowsCars whether the transport mode of the event allows cars
     */
    TransportSeating(CapacityAllocation bus, boolean hasBus, List<Car> cars, Map<UUID, CarId> seated,
                     List<UUID> allOrder, boolean allowsCars) {
        this.allowsCars = allowsCars;
        this.bus = bus;
        this.hasBus = hasBus;
        this.cars = cars;
        this.seated = seated;
        this.allOrder = allOrder;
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
     * Registration ids seated in the car, in the order of requests.
     */
    public List<UUID> passengersOf(CarId carId) {
        return allOrder.stream().filter(id -> carId.equals(seated.get(id))).toList();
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
     * Status as shown to the viewers: it is meaningful only against a limited bus capacity or when cars can
     * seat the members.
     */
    public Optional<AllocationStatus> reportedStatusOf(UUID registrationId) {
        return capacity().isLimited() || allowsCars ? statusOf(registrationId) : Optional.empty();
    }

    /**
     * Hint for the given registration, or for a not yet existing one when {@code null}: given only to a not excused
     * registration that is not in the order yet.
     */
    public Optional<ServiceHint> hintFor(@Nullable EventRegistration registration) {
        if (registration != null && (registration.isExcused() || registration.transportRequest().isPresent())) {
            return Optional.empty();
        }
        return prospectiveHint();
    }

    /**
     * Limit of the places; unlimited while the event has no bus.
     */
    public Capacity capacity() {
        return hasBus ? bus.capacity() : Capacity.unlimited();
    }

    /**
     * What a member without a transport request would get by asking now. Empty without a bus or without a
     * limited capacity.
     */
    public Optional<ServiceHint> prospectiveHint() {
        return hasBus ? bus.prospectiveHint() : Optional.empty();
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
        return allOrder;
    }

    public int placesTaken() {
        return hasBus ? bus.placesTaken() : 0;
    }

    public int substitutesWaiting() {
        return hasBus ? bus.substitutesWaiting() : 0;
    }

    public ServiceTotals totals() {
        boolean unlimited = hasBus && !capacity().isLimited();
        int busSeats = hasBus && capacity().placesOrNull() != null ? capacity().placesOrNull() : 0;
        int seats = busSeats + cars.stream().mapToInt(car -> car.seats().value()).sum();
        int taken = placesTaken() + seated.size();
        int interested = allOrder.size();
        return new ServiceTotals(taken, unlimited ? null : seats, substitutesWaiting(), interested,
                unlimited ? null : Math.max(0, seats - taken), unlimited ? 0 : Math.max(0, interested - seats));
    }
}
