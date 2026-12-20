package com.klabis.events.application;

import com.klabis.common.users.UserId;
import com.klabis.events.EventId;
import com.klabis.events.domain.AllocationStatus;
import com.klabis.events.domain.Car;
import com.klabis.events.domain.Event;
import com.klabis.events.domain.EventRegistration;
import com.klabis.events.domain.TransportSeating;
import com.klabis.members.MemberId;
import com.klabis.members.Members;
import com.klabis.members.application.UserContact;
import com.klabis.members.application.UserContacts;
import org.jmolecules.ddd.annotation.Service;
import org.jspecify.annotations.NonNull;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
class TransportListService implements TransportListPort {

    private record Entry(UserId user, TransportList.Group group, boolean substitute, UserId driver) {
    }

    private final EventManagementPort eventManagement;
    private final Members members;
    private final UserContacts userContacts;

    TransportListService(EventManagementPort eventManagement, Members members, UserContacts userContacts) {
        this.eventManagement = eventManagement;
        this.members = members;
        this.userContacts = userContacts;
    }

    @Override
    public TransportList getTransportList(@NonNull EventId eventId) {
        Event event = eventManagement.getEvent(eventId, false);
        if (!event.getTransportOffer().offersTransport()) {
            throw new AccessDeniedException("Transport list is available only when the event offers shared transport");
        }

        List<Entry> entries = entries(event);

        Set<UserId> users = entries.stream().map(Entry::user).collect(Collectors.toCollection(LinkedHashSet::new));
        Map<UserId, UserContact> contacts = userContacts.resolve(users).stream()
                .collect(Collectors.toMap(UserContact::userId, Function.identity()));
        Map<MemberId, String> telephones = members.findEffectiveTelephonesByIds(
                users.stream().map(MemberId::fromUserId).toList());

        List<TransportList.Row> rows = entries.stream()
                .filter(entry -> contacts.containsKey(entry.user()))
                .map(entry -> {
                    UserContact contact = contacts.get(entry.user());
                    String telephone = telephones.getOrDefault(MemberId.fromUserId(entry.user()), contact.phone());
                    UserContact driver = entry.driver() == null ? null : contacts.get(entry.driver());
                    return new TransportList.Row(contact.firstName(), contact.lastName(), telephone,
                            entry.substitute(), entry.group(),
                            driver == null ? null : driver.firstName() + " " + driver.lastName());
                })
                .toList();
        return new TransportList(eventId, event.getName(), rows);
    }

    private List<Entry> entries(Event event) {
        TransportSeating seating = event.transportSeating();
        Map<UUID, EventRegistration> registrationsById = event.getRegistrations().stream()
                .collect(Collectors.toMap(EventRegistration::id, Function.identity()));
        boolean withCars = event.getTransportOffer().allowsCars();

        List<Entry> result = new ArrayList<>();
        for (Car car : seating.cars()) {
            result.add(new Entry(car.driver(), TransportList.Group.CAR, false, car.driver()));
            seating.passengersOf(car.id()).stream()
                    .map(id -> registrationsById.get(id).memberId().toUserId())
                    .forEach(passenger -> result.add(new Entry(passenger, TransportList.Group.CAR, false, car.driver())));
        }

        List<Entry> bus = new ArrayList<>();
        List<Entry> substitutes = new ArrayList<>();
        List<Entry> notSeated = new ArrayList<>();
        for (UUID id : seating.registrationIds()) {
            if (seating.carOf(id).isPresent()) {
                continue;
            }
            UserId user = registrationsById.get(id).memberId().toUserId();
            AllocationStatus status = seating.statusOf(id).orElse(AllocationStatus.NONE);
            switch (status) {
                case PLACE -> bus.add(new Entry(user, TransportList.Group.BUS, false, null));
                case SUBSTITUTE -> substitutes.add(new Entry(user, TransportList.Group.BUS, true, null));
                case NONE -> {
                    if (withCars) {
                        notSeated.add(new Entry(user, TransportList.Group.NOT_SEATED, false, null));
                    }
                }
            }
        }
        result.addAll(bus);
        result.addAll(substitutes);
        result.addAll(notSeated);
        return result;
    }
}
