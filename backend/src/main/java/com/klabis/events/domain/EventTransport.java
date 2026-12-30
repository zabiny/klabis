package com.klabis.events.domain;

import com.klabis.common.users.UserId;
import com.klabis.events.EventId;
import com.klabis.members.MemberId;
import org.jmolecules.ddd.annotation.Entity;
import org.jmolecules.ddd.annotation.Identity;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.ListIterator;
import java.util.Optional;

/**
 * Transport of an {@link Event}: owns the transport offer and the cars. Identified by the owning event, as it is 1:1 with it;
 * persisted in the event's own row and its car rows. A passenger's seat is stored on the passenger's own
 * {@link TransportRequest}, so the seating cannot disagree with a passenger list.
 */
@Entity
class EventTransport {

    @Identity
    private final EventId eventId;
    private TransportOffer offer;
    private final List<Car> cars = new ArrayList<>();

    EventTransport(EventId eventId, TransportOffer offer) {
        this.eventId = eventId;
        this.offer = offer;
    }

    TransportOffer offer() {
        return offer;
    }

    void changeOffer(TransportOffer offer) {
        this.offer = offer;
    }

    List<Car> cars() {
        return List.copyOf(cars);
    }

    void restoreCars(Collection<Car> cars) {
        this.cars.addAll(cars);
    }

    Optional<Car> findCar(CarId carId) {
        return cars.stream().filter(car -> car.id().equals(carId)).findFirst();
    }

    Optional<Car> carOf(UserId driver) {
        return cars.stream().filter(car -> car.isDrivenBy(driver)).findFirst();
    }

    Optional<CarpoolNotAllowedException> offerViolation(UserId driver, Collection<EventRegistration> registrations) {
        if (!offer.allowsCars()) {
            return Optional.of(CarpoolNotAllowedException.modeWithoutCars());
        }
        if (registrationOf(driver, registrations).filter(EventRegistration::isExcused).isPresent()) {
            return Optional.of(CarpoolNotAllowedException.driverExcused());
        }
        if (cars.stream().anyMatch(car -> car.isDrivenBy(driver))) {
            return Optional.of(CarpoolNotAllowedException.alreadyDriver());
        }
        return Optional.empty();
    }

    Car offerCar(UserId driver, CarSeats seats, @Nullable String note, List<EventRegistration> registrations) {
        Car car = addCar(driver, seats, note, registrations);
        registrationOf(driver, registrations).ifPresent(registration -> replace(registrations, registration,
                registration.withTransportRequest(null)));
        return car;
    }

    private Car addCar(UserId driver, CarSeats seats, @Nullable String note,
                       Collection<EventRegistration> registrations) {
        offerViolation(driver, registrations).ifPresent(violation -> {
            throw violation;
        });
        Car car = new Car(CarId.newId(), driver, seats, note);
        cars.add(car);
        return car;
    }

    void changeCar(CarId carId, CarSeats seats, @Nullable String note, List<EventRegistration> registrations) {
        Car car = visibleCar(carId);
        int passengers = passengersOf(carId, registrations).size();
        if (seats.value() < passengers) {
            throw new CarSeatsBelowPassengersException(passengers);
        }
        cars.set(cars.indexOf(car), car.with(seats, note));
    }

    void cancelCar(CarId carId, List<EventRegistration> registrations) {
        removeCar(visibleCar(carId), registrations);
    }

    /**
     * A car is offered, changed or cancelled only by the member themself, in a mode with cars.
     */
    boolean isCarOfferChangeable(UserId member, @Nullable UserId actor) {
        return offer.allowsCars() && member.equals(actor);
    }

    /**
     * Applies the member's requested choice and returns {@code subject} carrying the resulting transport request.
     * All checks run before any change to cars or other registrations, so a refused choice leaves them untouched.
     * <p>
     * A car offer that is not {@link #isCarOfferChangeable changeable} keeps the car and the current choice. While the
     * event offers no transport the current choice is kept.
     *
     * @param registrations registrations of the event; {@code subject} is a new one when none of them belongs to
     *                      its member, and a new registration never cancels a car offered before it
     * @throws CarpoolNotAllowedException       when a car is offered by another user, in a mode without cars or by an
     *                                          excused member
     * @throws CarSeatsBelowPassengersException when the seats are lowered below the seated passengers
     */
    EventRegistration choose(EventRegistration subject, TransportChoice requested, @Nullable UserId actor,
                             List<EventRegistration> registrations) {
        UserId member = subject.memberId().toUserId();
        boolean own = member.equals(actor);
        boolean newRegistration = registrationOf(member, registrations).isEmpty();
        Optional<Car> car = carOf(member);
        boolean keepsCar = !newRegistration && car.isPresent() && !isCarOfferChangeable(member, actor);

        if (requested instanceof TransportChoice.OffersCar offered) {
            if (!own && !keepsCar) {
                throw CarpoolNotAllowedException.onlyOwnRegistration();
            }
            if (!keepsCar) {
                offerOrChangeCar(member, car, offered.seats(), registrations);
                return subject.withTransportRequest(null);
            }
        }

        boolean wantsTransport = requested instanceof TransportChoice.WantsTransport;
        if (newRegistration) {
            boolean requests = wantsTransport && offer.offersTransport() && car.isEmpty();
            return subject.withTransportRequest(requests ? new TransportRequest(subject.registeredAt()) : null);
        }
        if (keepsCar) {
            return subject;
        }
        car.ifPresent(cancelled -> removeCar(cancelled, registrations));
        if (!offer.offersTransport()) {
            return subject;
        }
        return subject.withTransportRequest(
                wantsTransport ? subject.transportRequest().orElseGet(TransportRequest::now) : null);
    }

    private void offerOrChangeCar(UserId driver, Optional<Car> car, CarSeats seats,
                                  List<EventRegistration> registrations) {
        if (car.isPresent()) {
            changeCar(car.get().id(), seats, car.get().note(), registrations);
            return;
        }
        addCar(driver, seats, null, registrations);
    }

    /**
     * Drops the member's car, also while the mode hides the cars, and unseats its passengers.
     */
    void release(MemberId member, List<EventRegistration> registrations) {
        carOf(member.toUserId()).ifPresent(car -> removeCar(car, registrations));
    }

    private void removeCar(Car car, List<EventRegistration> registrations) {
        for (EventRegistration passenger : passengersOf(car.id(), registrations)) {
            replace(registrations, passenger,
                    passenger.withTransportRequest(passenger.transportRequest().orElseThrow().withoutCar()));
        }
        cars.remove(car);
    }

    void seatPassenger(CarId carId, MemberId memberId, List<EventRegistration> registrations) {
        Car car = visibleCar(carId);
        EventRegistration registration = registrations.stream()
                .filter(r -> r.memberId().equals(memberId)).findFirst()
                .orElseThrow(CarSeatingNotAllowedException::memberNotRegistered);
        if (registration.isExcused()) {
            throw CarSeatingNotAllowedException.memberExcused();
        }
        TransportRequest request = registration.transportRequest()
                .orElseThrow(CarSeatingNotAllowedException::memberWithoutTransport);
        if (cars.stream().anyMatch(c -> c.isDrivenBy(memberId.toUserId()))) {
            throw CarSeatingNotAllowedException.memberIsDriver();
        }
        if (carId.equals(request.carId())) {
            return;
        }
        if (passengersOf(carId, registrations).size() >= car.seats().value()) {
            throw CarSeatingNotAllowedException.carFull();
        }
        replace(registrations, registration, registration.withTransportRequest(request.inCar(carId)));
    }

    void unseatPassenger(CarId carId, MemberId memberId, List<EventRegistration> registrations) {
        visibleCar(carId);
        EventRegistration registration = passengersOf(carId, registrations).stream()
                .filter(r -> r.memberId().equals(memberId)).findFirst()
                .orElseThrow(CarSeatingNotAllowedException::passengerNotInCar);
        replace(registrations, registration,
                registration.withTransportRequest(registration.transportRequest().orElseThrow().withoutCar()));
    }

    private Car visibleCar(CarId carId) {
        if (!offer.allowsCars()) {
            throw CarpoolNotAllowedException.modeWithoutCars();
        }
        return findCar(carId).orElseThrow(() -> new CarNotFoundException(carId));
    }

    private static List<EventRegistration> passengersOf(CarId carId, Collection<EventRegistration> registrations) {
        return registrations.stream()
                .filter(registration -> registration.transportRequest()
                        .map(request -> carId.equals(request.carId())).orElse(false))
                .toList();
    }

    private static Optional<EventRegistration> registrationOf(UserId user, Collection<EventRegistration> registrations) {
        return registrations.stream().filter(r -> r.memberId().uuid().equals(user.uuid())).findFirst();
    }

    private static void replace(List<EventRegistration> registrations, EventRegistration current,
                                EventRegistration updated) {
        ListIterator<EventRegistration> iterator = registrations.listIterator();
        while (iterator.hasNext()) {
            if (iterator.next() == current) {
                iterator.set(updated);
                return;
            }
        }
    }

    /**
     * Bus only: all seats taken. With cars: more members want transport than all seats, once there is a seat.
     * An unlimited bus or no seat at all is never reached.
     */
    boolean limitReached(List<EventRegistration> registrations) {
        if (!offer.offersTransport()) {
            return false;
        }
        ServiceTotals totals = seating(registrations).totals();
        Integer seats = totals.capacity();
        if (seats == null || seats == 0) {
            return false;
        }
        return offer.allowsCars() ? totals.missing() > 0 : totals.taken() >= seats;
    }

    TransportSeating seating(List<EventRegistration> registrations) {
        return TransportSeating.of(offer, cars, registrations);
    }
}
