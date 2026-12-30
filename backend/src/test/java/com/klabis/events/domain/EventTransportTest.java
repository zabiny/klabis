package com.klabis.events.domain;

import com.klabis.common.ApplicationClock;
import com.klabis.common.FixedApplicationClock;
import com.klabis.common.exceptions.BusinessRuleViolationException;
import com.klabis.events.EventTestDataBuilder;
import com.klabis.members.MemberId;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("Event transport")
@FixedApplicationClock(EventTransportTest.REGISTERED)
class EventTransportTest {

    static final String REGISTERED = "2026-06-01T10:00:00Z";
    private static final Instant LATER = Instant.parse("2026-06-02T10:00:00Z");
    private static final Instant EVEN_LATER = Instant.parse("2026-06-03T10:00:00Z");
    private static final LocalDate EVENT_DATE = LocalDate.of(2026, 7, 1);
    private static final LocalDate DEADLINE = LocalDate.of(2026, 6, 5);
    private static final LocalDate AFTER_DEADLINE = LocalDate.of(2026, 6, 10);

    private final MemberId memberId = new MemberId(UUID.randomUUID());

    private static void setNow(Instant now) {
        ApplicationClock.useSource(Clock.fixed(now, ZoneOffset.UTC));
    }

    private static Event.CreateEvent createCommand(TransportOffer offer) {
        return EventCreateEventBuilder.builder()
                .name("Race").eventDate(EVENT_DATE).location("Forest").organizer("Club")
                .registrationDeadlines(RegistrationDeadlines.single(DEADLINE))
                .transportOffer(offer)
                .build();
    }

    private static Event activeEvent() {
        Event event = Event.create(createCommand(TransportOffer.of(TransportMode.CLUB_BUS)));
        event.publish();
        return event;
    }

    private void register(Event event, boolean wantsTransport) {
        event.registerMember(memberId, EventRegisterCommandBuilder.builder()
                .siCardNumber("123456").transport(wantsTransport
                        ? new com.klabis.events.domain.TransportChoice.WantsTransport()
                        : new com.klabis.events.domain.TransportChoice.NoTransport()).build());
    }

    private void edit(Event event, boolean wantsTransport, String orisNote) {
        event.editRegistration(memberId, EventEditRegistrationCommandBuilder.builder()
                .siCardNumber(SiCardNumber.of("123456"))
                .transport(wantsTransport
                        ? new com.klabis.events.domain.TransportChoice.WantsTransport()
                        : new com.klabis.events.domain.TransportChoice.NoTransport())
                .orisNote(RegistrationNote.ofNullable(orisNote))
                .build());
    }

    private EventRegistration registration(Event event) {
        return event.findRegistration(memberId).orElseThrow();
    }

    private Instant requestedAt(Event event) {
        return registration(event).transportRequest().orElseThrow().requestedAt();
    }

    @Nested
    @FixedApplicationClock(REGISTERED)
    @DisplayName("transport mode")
    class Mode {

        @Test
        @DisplayName("is NONE when the event is created without a transport offer")
        void defaultsToNone() {
            Event event = Event.create(createCommand(null));

            assertThat(event.getTransportOffer()).isEqualTo(TransportOffer.none());
            assertThat(event.getTransportOffer().hasBus()).isFalse();
            assertThat(event.getTransportOffer().allowsCars()).isFalse();
        }

        @Test
        @DisplayName("can be chosen as CLUB_BUS when the event is created")
        void chosenOnCreate() {
            Event event = Event.create(createCommand(TransportOffer.of(TransportMode.CLUB_BUS)));

            assertThat(event.getTransportOffer().mode()).isEqualTo(TransportMode.CLUB_BUS);
            assertThat(event.getTransportOffer().hasBus()).isTrue();
            assertThat(event.getTransportOffer().allowsCars()).isFalse();
        }

        @Test
        @DisplayName("is NONE for an event created from ORIS")
        void noneForOrisEvent() {
            Event event = Event.createFromOris(EventCreateEventFromOrisBuilder.builder()
                    .name("Race").eventDate(EVENT_DATE).organizer("Club").build());

            assertThat(event.getTransportOffer()).isEqualTo(TransportOffer.none());
        }

        @Test
        @DisplayName("can be changed on a DRAFT event")
        void changedOnDraft() {
            Event event = Event.create(createCommand(null));

            event.update(EventUpdateEventBuilder.builder(Event.UpdateEvent.from(event))
                    .transportOffer(TransportOffer.of(TransportMode.CLUB_BUS)).build());

            assertThat(event.getTransportOffer().hasBus()).isTrue();
        }

        @Test
        @DisplayName("can be changed on an ACTIVE event, also back to NONE")
        void changedOnActive() {
            Event event = activeEvent();

            event.update(EventUpdateEventBuilder.builder(Event.UpdateEvent.from(event))
                    .transportOffer(TransportOffer.none()).build());

            assertThat(event.getTransportOffer().hasBus()).isFalse();
        }

        @Test
        @DisplayName("is kept by an update that does not touch it")
        void keptByUntouchedUpdate() {
            Event event = activeEvent();

            event.update(Event.UpdateEvent.from(event));

            assertThat(event.getTransportOffer().mode()).isEqualTo(TransportMode.CLUB_BUS);
        }

        @Test
        @DisplayName("falls back to NONE when an update carries no offer")
        void updateWithoutOfferMeansNone() {
            Event event = activeEvent();

            event.update(EventUpdateEventBuilder.builder(Event.UpdateEvent.from(event))
                    .transportOffer(null).build());

            assertThat(event.getTransportOffer()).isEqualTo(TransportOffer.none());
        }

        @Test
        @DisplayName("cannot be changed on a FINISHED event")
        void refusedOnFinished() {
            Event event = activeEvent();
            event.finish();

            assertThatThrownBy(() -> event.update(EventUpdateEventBuilder.builder(Event.UpdateEvent.from(event))
                    .transportOffer(TransportOffer.none()).build()))
                    .isInstanceOf(BusinessRuleViolationException.class);
            assertThat(event.getTransportOffer().hasBus()).isTrue();
        }

        @Test
        @DisplayName("cannot be changed on a CANCELLED event")
        void refusedOnCancelled() {
            Event event = activeEvent();
            event.cancel();

            assertThatThrownBy(() -> event.update(EventUpdateEventBuilder.builder(Event.UpdateEvent.from(event))
                    .transportOffer(TransportOffer.none()).build()))
                    .isInstanceOf(BusinessRuleViolationException.class);
            assertThat(event.getTransportOffer().hasBus()).isTrue();
        }

        @Test
        @DisplayName("is required by the offer and the request")
        void requiredValues() {
            assertThatThrownBy(() -> TransportOffer.of(null)).isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> new TransportRequest(null)).isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Nested
    @FixedApplicationClock(REGISTERED)
    @DisplayName("modes with cars")
    class ModesWithCars {

        private final Capacity capacity15 = Capacity.limited(15, Substitutes.limited(3));

        private Event eventIn(TransportMode mode, Capacity capacity) {
            Event event = Event.create(createCommand(TransportOffer.of(mode, capacity)));
            event.publish();
            return event;
        }

        private void updateOffer(Event event, java.util.function.UnaryOperator<TransportOffer> change) {
            event.update(EventUpdateEventBuilder.builder(Event.UpdateEvent.from(event))
                    .transportOffer(change.apply(event.getTransportOffer())).build());
        }

        @Test
        @DisplayName("COMBINED can be chosen on creation with bus capacity")
        void combinedChosenOnCreate() {
            Event event = Event.create(createCommand(TransportOffer.of(TransportMode.COMBINED, capacity15)));

            assertThat(event.getTransportOffer().mode()).isEqualTo(TransportMode.COMBINED);
            assertThat(event.getTransportOffer().busCapacity()).isEqualTo(capacity15);
        }

        @Test
        @DisplayName("CARPOOL can be chosen on creation")
        void carpoolChosenOnCreate() {
            Event event = Event.create(createCommand(TransportOffer.of(TransportMode.CARPOOL)));

            assertThat(event.getTransportOffer().mode()).isEqualTo(TransportMode.CARPOOL);
        }

        @Test
        @DisplayName("mode can be changed to CARPOOL and COMBINED on an ACTIVE event")
        void changedOnActive() {
            Event event = eventIn(TransportMode.NONE, Capacity.unlimited());

            updateOffer(event, offer -> offer.withMode(TransportMode.CARPOOL));
            assertThat(event.getTransportOffer().mode()).isEqualTo(TransportMode.CARPOOL);

            updateOffer(event, offer -> offer.withMode(TransportMode.COMBINED));
            assertThat(event.getTransportOffer().mode()).isEqualTo(TransportMode.COMBINED);
        }

        @Test
        @DisplayName("bus capacity is kept when switching through CARPOOL and applies again in COMBINED")
        void capacityKeptThroughCarpool() {
            Event event = eventIn(TransportMode.COMBINED, capacity15);

            updateOffer(event, offer -> offer.withMode(TransportMode.CARPOOL));
            assertThat(event.getTransportOffer().hasBus()).isFalse();
            assertThat(event.getTransportOffer().busCapacity()).isEqualTo(capacity15);

            updateOffer(event, offer -> offer.withMode(TransportMode.COMBINED));
            assertThat(event.getTransportOffer().hasBus()).isTrue();
            assertThat(event.getTransportOffer().busCapacity()).isEqualTo(capacity15);
        }

        @Test
        @DisplayName("bus order in COMBINED behaves as in CLUB_BUS: seat, substitute, no place")
        void busOrderInCombined() {
            Event event = eventIn(TransportMode.COMBINED, Capacity.limited(1, Substitutes.limited(1)));
            MemberId second = new MemberId(UUID.randomUUID());
            MemberId third = new MemberId(UUID.randomUUID());
            register(event, true);
            setNow(LATER);
            event.registerMember(second, EventRegisterCommandBuilder.builder()
                    .siCardNumber("123456").transport(new com.klabis.events.domain.TransportChoice.WantsTransport()).build());
            setNow(EVEN_LATER);
            event.registerMember(third, EventRegisterCommandBuilder.builder()
                    .siCardNumber("123456").transport(new com.klabis.events.domain.TransportChoice.WantsTransport()).build());

            TransportSeating seating = event.transportSeating();

            assertThat(seating.statusOf(registration(event).id())).contains(AllocationStatus.PLACE);
            assertThat(seating.statusOf(event.findRegistration(second).orElseThrow().id()))
                    .contains(AllocationStatus.SUBSTITUTE);
            assertThat(seating.statusOf(event.findRegistration(third).orElseThrow().id()))
                    .contains(AllocationStatus.NONE);
        }

        @Test
        @DisplayName("CARPOOL has no bus, so seating is empty")
        void noBusInCarpool() {
            Event event = eventIn(TransportMode.CARPOOL, capacity15);
            register(event, true);

            assertThat(event.transportSeating().requesters())
                    .extracting(SharedServiceView.Requester::status)
                    .containsExactly(AllocationStatus.NONE);
        }

        @Test
        @DisplayName("COMBINED takes the transport choice of a registration")
        void combinedRecordsTransportRequest() {
            Event event = eventIn(TransportMode.COMBINED, Capacity.unlimited());
            register(event, true);

            assertThat(registration(event).wantsSharedTransport()).isTrue();
        }
    }

    @Nested
    @FixedApplicationClock(REGISTERED)
    @DisplayName("bus capacity")
    class BusCapacity {

        private final Capacity capacity15 = Capacity.limited(15, Substitutes.limited(3));

        private Event busEvent(Capacity capacity) {
            return Event.create(createCommand(TransportOffer.of(TransportMode.CLUB_BUS, capacity)));
        }

        private void updateOffer(Event event, java.util.function.UnaryOperator<TransportOffer> change) {
            event.update(EventUpdateEventBuilder.builder(Event.UpdateEvent.from(event))
                    .transportOffer(change.apply(event.getTransportOffer())).build());
        }

        @Test
        @DisplayName("is unlimited when the offer carries no capacity")
        void unlimitedByDefault() {
            assertThat(TransportOffer.none().busCapacity()).isEqualTo(Capacity.unlimited());
            assertThat(TransportOffer.of(TransportMode.CLUB_BUS).busCapacity()).isEqualTo(Capacity.unlimited());
            assertThat(Event.create(createCommand(null)).getTransportOffer().busCapacity())
                    .isEqualTo(Capacity.unlimited());
        }

        @Test
        @DisplayName("is set with substitutes when the event is created")
        void setOnCreate() {
            Event event = busEvent(capacity15);

            assertThat(event.getTransportOffer().busCapacity()).isEqualTo(capacity15);
        }

        @Test
        @DisplayName("can be changed on an ACTIVE event")
        void changedOnActive() {
            Event event = busEvent(Capacity.limited(2, Substitutes.limited(1)));
            event.publish();

            updateOffer(event, offer -> offer.withBusCapacity(Capacity.limited(3, Substitutes.limited(1))));

            assertThat(event.getTransportOffer().busCapacity())
                    .isEqualTo(Capacity.limited(3, Substitutes.limited(1)));
        }

        @Test
        @DisplayName("can be lowered below the number of members who already have a seat")
        void loweredWithoutError() {
            Event event = busEvent(capacity15);
            event.publish();

            updateOffer(event, offer -> offer.withBusCapacity(Capacity.limited(10, Substitutes.limited(3))));

            assertThat(event.getTransportOffer().busCapacity())
                    .isEqualTo(Capacity.limited(10, Substitutes.limited(3)));
        }

        @Test
        @DisplayName("can be cleared to unlimited")
        void clearedToUnlimited() {
            Event event = busEvent(capacity15);

            updateOffer(event, offer -> offer.withBusCapacity(Capacity.unlimited()));

            assertThat(event.getTransportOffer().busCapacity()).isEqualTo(Capacity.unlimited());
        }

        @Test
        @DisplayName("is kept when the mode changes to NONE and back")
        void keptAcrossModeSwitch() {
            Event event = busEvent(capacity15);

            updateOffer(event, offer -> offer.withMode(TransportMode.NONE));
            assertThat(event.getTransportOffer().hasBus()).isFalse();
            assertThat(event.getTransportOffer().busCapacity()).isEqualTo(capacity15);

            updateOffer(event, offer -> offer.withMode(TransportMode.CLUB_BUS));
            assertThat(event.getTransportOffer().hasBus()).isTrue();
            assertThat(event.getTransportOffer().busCapacity()).isEqualTo(capacity15);
        }

        @Test
        @DisplayName("is kept by an update that does not touch the offer")
        void keptByUntouchedUpdate() {
            Event event = busEvent(capacity15);

            event.update(Event.UpdateEvent.from(event));

            assertThat(event.getTransportOffer().busCapacity()).isEqualTo(capacity15);
        }

        @Test
        @DisplayName("cannot be changed on a FINISHED event")
        void refusedOnFinished() {
            Event event = busEvent(capacity15);
            event.publish();
            event.finish();

            assertThatThrownBy(() -> updateOffer(event, offer -> offer.withBusCapacity(Capacity.unlimited())))
                    .isInstanceOf(EventNotUpdatableException.class);
            assertThat(event.getTransportOffer().busCapacity()).isEqualTo(capacity15);
        }

        @Test
        @DisplayName("cannot be changed on a CANCELLED event")
        void refusedOnCancelled() {
            Event event = busEvent(capacity15);
            event.cancel();

            assertThatThrownBy(() -> updateOffer(event, offer -> offer.withBusCapacity(Capacity.unlimited())))
                    .isInstanceOf(EventNotUpdatableException.class);
            assertThat(event.getTransportOffer().busCapacity()).isEqualTo(capacity15);
        }

        @Test
        @DisplayName("is required by the offer")
        void requiredByOffer() {
            assertThatThrownBy(() -> TransportOffer.of(TransportMode.CLUB_BUS, null))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Nested
    @FixedApplicationClock(REGISTERED)
    @DisplayName("transport request time")
    class RequestTime {

        @Test
        @DisplayName("is the registration time when the member registers with transport")
        void registrationTimeOnRegister() {
            Event event = activeEvent();

            register(event, true);

            assertThat(registration(event).wantsSharedTransport()).isTrue();
            assertThat(requestedAt(event)).isEqualTo(registration(event).registeredAt());
            assertThat(requestedAt(event)).isEqualTo(Instant.parse(REGISTERED));
        }

        @Test
        @DisplayName("is absent when the member registers without transport")
        void absentWithoutTransport() {
            Event event = activeEvent();

            register(event, false);

            assertThat(registration(event).wantsSharedTransport()).isFalse();
            assertThat(registration(event).transportRequest()).isEmpty();
        }

        @Test
        @DisplayName("is the time of the edit when transport becomes chosen")
        void nowWhenChosenInEdit() {
            Event event = activeEvent();
            register(event, false);

            setNow(LATER);
            edit(event, true, null);

            assertThat(requestedAt(event)).isEqualTo(LATER);
            assertThat(registration(event).registeredAt()).isEqualTo(Instant.parse(REGISTERED));
        }

        @Test
        @DisplayName("is removed when transport is no longer chosen")
        void removedWhenUnchosen() {
            Event event = activeEvent();
            register(event, true);

            edit(event, false, null);

            assertThat(registration(event).transportRequest()).isEmpty();
        }

        @Test
        @DisplayName("is new when transport is unchosen and chosen again, so the member goes to the end")
        void newWhenChosenAgain() {
            Event event = activeEvent();
            register(event, true);
            setNow(LATER);
            edit(event, false, null);
            setNow(EVEN_LATER);
            edit(event, true, null);

            assertThat(requestedAt(event)).isEqualTo(EVEN_LATER);
        }

        @Test
        @DisplayName("keeps its time when an edit leaves the saved choice unchanged")
        void keptByUntouchedEdit() {
            Event event = activeEvent();
            register(event, true);

            setNow(LATER);
            edit(event, true, "changed note");

            assertThat(requestedAt(event)).isEqualTo(Instant.parse(REGISTERED));
            assertThat(RegistrationNote.textOrNull(registration(event).orisNote())).isEqualTo("changed note");
        }

        @Test
        @DisplayName("is kept when the event stopped offering transport and an edit carries no choice")
        void keptWhileOfferIsOff() {
            Event event = activeEvent();
            register(event, true);
            event.update(EventUpdateEventBuilder.builder(Event.UpdateEvent.from(event))
                    .transportOffer(TransportOffer.none()).build());

            setNow(LATER);
            edit(event, false, null);

            assertThat(requestedAt(event)).isEqualTo(Instant.parse(REGISTERED));
        }

        @Test
        @DisplayName("keeps its time when the mode is switched to NONE and back")
        void keptAcrossModeSwitch() {
            Event event = activeEvent();
            register(event, true);

            event.update(EventUpdateEventBuilder.builder(Event.UpdateEvent.from(event))
                    .transportOffer(TransportOffer.none()).build());
            event.update(EventUpdateEventBuilder.builder(Event.UpdateEvent.from(event))
                    .transportOffer(TransportOffer.of(TransportMode.CLUB_BUS)).build());

            assertThat(requestedAt(event)).isEqualTo(Instant.parse(REGISTERED));
        }

        @Test
        @DisplayName("is kept while the registration is excused")
        void keptWhileExcused() {
            Event event = activeEvent();
            register(event, true);

            event.excuseRegistration(memberId, ExcuseReason.of("Nemoc"), AFTER_DEADLINE);

            assertThat(requestedAt(event)).isEqualTo(Instant.parse(REGISTERED));
        }

        @Test
        @DisplayName("is the time the excuse is withdrawn, so the member goes to the end")
        void nowWhenExcuseWithdrawn() {
            Event event = activeEvent();
            register(event, true);
            event.excuseRegistration(memberId, ExcuseReason.of("Nemoc"), AFTER_DEADLINE);

            setNow(LATER);
            event.withdrawExcuse(memberId, AFTER_DEADLINE);

            assertThat(requestedAt(event)).isEqualTo(LATER);
        }

        @Test
        @DisplayName("stays absent when an excuse is withdrawn from a registration without transport")
        void absentAfterExcuseWithdrawnWithoutTransport() {
            Event event = activeEvent();
            register(event, false);
            event.excuseRegistration(memberId, ExcuseReason.of("Nemoc"), AFTER_DEADLINE);

            event.withdrawExcuse(memberId, AFTER_DEADLINE);

            assertThat(registration(event).transportRequest()).isEmpty();
        }

        @Test
        @DisplayName("is kept by ORIS synchronisation of an existing registration")
        void keptByOrisSync() {
            Event event = EventTestDataBuilder.anEvent()
                    .withDate(EVENT_DATE)
                    .withTransportMode(TransportMode.CLUB_BUS)
                    .withCategories(java.util.List.of(com.klabis.events.EventCategory.createFromOris("101", "M21")))
                    .buildPublished();
            event.registerMember(memberId, EventRegisterCommandBuilder.builder()
                    .siCardNumber("123456").categoryId(event.getCategories().get(0).id())
                    .transport(new com.klabis.events.domain.TransportChoice.WantsTransport()).build());

            setNow(LATER);
            event.syncRegistrationFromOris(memberId, EventSyncRegistrationFromOrisBuilder.builder()
                    .categoryOrisId("101").siCardNumber(SiCardNumber.of("654321")).build());

            assertThat(requestedAt(event)).isEqualTo(Instant.parse(REGISTERED));
        }

        @Test
        @DisplayName("is absent for a registration taken over from ORIS")
        void absentForOrisCreatedRegistration() {
            Event event = EventTestDataBuilder.anEvent()
                    .withDate(EVENT_DATE)
                    .withTransportMode(TransportMode.CLUB_BUS)
                    .withCategories(java.util.List.of(com.klabis.events.EventCategory.createFromOris("101", "M21")))
                    .buildPublished();

            event.syncRegistrationFromOris(memberId, EventSyncRegistrationFromOrisBuilder.builder()
                    .categoryOrisId("101").build());

            assertThat(registration(event).transportRequest()).isEmpty();
        }
    }

    @Nested
    @FixedApplicationClock(REGISTERED)
    @DisplayName("seating")
    class Seating {

        private final MemberId a = new MemberId(UUID.randomUUID());
        private final MemberId b = new MemberId(UUID.randomUUID());
        private final MemberId c = new MemberId(UUID.randomUUID());
        private final MemberId d = new MemberId(UUID.randomUUID());

        private Event busEvent(Capacity capacity) {
            Event event = Event.create(createCommand(TransportOffer.of(TransportMode.CLUB_BUS, capacity)));
            event.publish();
            return event;
        }

        private void registerAt(Event event, MemberId member, Instant at, boolean wantsTransport) {
            setNow(at);
            event.registerMember(member, EventRegisterCommandBuilder.builder()
                    .siCardNumber("123456").transport(wantsTransport
                        ? new com.klabis.events.domain.TransportChoice.WantsTransport()
                        : new com.klabis.events.domain.TransportChoice.NoTransport()).build());
        }

        private void registerInOrder(Event event, MemberId... members) {
            Instant at = Instant.parse(REGISTERED);
            for (MemberId member : members) {
                registerAt(event, member, at, true);
                at = at.plusSeconds(60);
            }
        }

        private Optional<AllocationStatus> status(Event event, MemberId member) {
            return event.transportSeating().statusOf(event.findRegistration(member).orElseThrow().id());
        }

        private void assertStatuses(Event event, AllocationStatus forA, AllocationStatus forB,
                                    AllocationStatus forC, AllocationStatus forD) {
            assertThat(status(event, a)).contains(forA);
            assertThat(status(event, b)).contains(forB);
            assertThat(status(event, c)).contains(forC);
            assertThat(status(event, d)).contains(forD);
        }

        private void updateCapacity(Event event, Capacity capacity) {
            event.update(EventUpdateEventBuilder.builder(Event.UpdateEvent.from(event))
                    .transportOffer(event.getTransportOffer().withBusCapacity(capacity)).build());
        }

        private final Capacity two = Capacity.limited(2, Substitutes.limited(1));

        @Test
        @DisplayName("gives seats in the order members asked for transport")
        void seatsInOrderOfRequests() {
            Event event = busEvent(two);

            registerInOrder(event, a, b, c, d);

            assertStatuses(event, AllocationStatus.PLACE, AllocationStatus.PLACE,
                    AllocationStatus.SUBSTITUTE, AllocationStatus.NONE);
            assertThat(event.transportSeating().placesTaken()).isEqualTo(2);
            assertThat(event.transportSeating().substitutesWaiting()).isEqualTo(1);
            assertThat(event.sharedTransportCount()).isEqualTo(2);
        }

        @Test
        @DisplayName("lists registrations in the order of requests, skipping members without a seat request")
        void orderListsRegistrationsInRequestOrder() {
            Event event = busEvent(two);
            registerAt(event, d, Instant.parse(REGISTERED), true);
            registerAt(event, a, Instant.parse(REGISTERED).plusSeconds(60), false);
            registerAt(event, b, Instant.parse(REGISTERED).plusSeconds(120), true);

            assertThat(event.transportSeating().requesters())
                    .extracting(SharedServiceView.Requester::registration)
                    .containsExactly(
                            event.findRegistration(d).orElseThrow(),
                            event.findRegistration(b).orElseThrow());
            assertThat(Event.create(createCommand(TransportOffer.none())).transportSeating().requesters()).isEmpty();
        }

        @Test
        @DisplayName("does not block registering with transport when capacity is used up")
        void registrationNotBlocked() {
            Event event = busEvent(Capacity.limited(1, Substitutes.none()));
            registerInOrder(event, a);

            registerAt(event, b, Instant.parse(REGISTERED).plusSeconds(60), true);

            assertThat(event.findRegistration(b)).isPresent();
            assertThat(status(event, b)).contains(AllocationStatus.NONE);
        }

        @Test
        @DisplayName("skips members who did not ask for transport")
        void withoutRequestSkipped() {
            Event event = busEvent(two);
            registerAt(event, a, Instant.parse(REGISTERED), false);
            registerAt(event, b, Instant.parse(REGISTERED).plusSeconds(60), true);

            assertThat(status(event, a)).isEmpty();
            assertThat(status(event, b)).contains(AllocationStatus.PLACE);
        }

        @Test
        @DisplayName("moves a substitute up when a member with a seat unticks transport")
        void substituteMovesUpOnUntick() {
            Event event = busEvent(two);
            registerInOrder(event, a, b, c);

            setNow(LATER);
            event.editRegistration(a, EventEditRegistrationCommandBuilder.builder()
                    .siCardNumber(SiCardNumber.of("123456")).transport(new com.klabis.events.domain.TransportChoice.NoTransport()).build());

            assertThat(status(event, a)).isEmpty();
            assertThat(status(event, c)).contains(AllocationStatus.PLACE);
        }

        @Test
        @DisplayName("moves a substitute up when a member with a seat unregisters")
        void substituteMovesUpOnUnregister() {
            Event event = busEvent(two);
            registerInOrder(event, a, b, c);

            event.unregisterMember(new Event.UnregisterMember(a));

            assertThat(status(event, c)).contains(AllocationStatus.PLACE);
        }

        @Test
        @DisplayName("moves a substitute up when a member with a seat is excused, and does not count the excused")
        void substituteMovesUpOnExcuse() {
            Event event = busEvent(two);
            registerInOrder(event, a, b, c);

            event.excuseRegistration(a, ExcuseReason.of("Nemoc"), AFTER_DEADLINE);

            assertThat(status(event, c)).contains(AllocationStatus.PLACE);
            assertThat(status(event, a)).isEmpty();
            assertThat(event.transportSeating().placesTaken()).isEqualTo(2);
        }

        @Test
        @DisplayName("puts a member whose excuse is withdrawn at the end")
        void withdrawnExcuseGoesToEnd() {
            Event event = busEvent(two);
            registerInOrder(event, a, b, c);
            event.excuseRegistration(a, ExcuseReason.of("Nemoc"), AFTER_DEADLINE);
            assertThat(status(event, b)).contains(AllocationStatus.PLACE);
            assertThat(status(event, c)).contains(AllocationStatus.PLACE);

            setNow(EVEN_LATER);
            event.withdrawExcuse(a, AFTER_DEADLINE);

            assertThat(status(event, b)).contains(AllocationStatus.PLACE);
            assertThat(status(event, c)).contains(AllocationStatus.PLACE);
            assertThat(status(event, a)).contains(AllocationStatus.SUBSTITUTE);
        }

        @Test
        @DisplayName("moves members up when the capacity grows")
        void capacityGrows() {
            Event event = busEvent(two);
            registerInOrder(event, a, b, c, d);

            updateCapacity(event, Capacity.limited(3, Substitutes.limited(1)));

            assertStatuses(event, AllocationStatus.PLACE, AllocationStatus.PLACE,
                    AllocationStatus.PLACE, AllocationStatus.SUBSTITUTE);
        }

        @Test
        @DisplayName("moves members down when the capacity shrinks")
        void capacityShrinks() {
            Event event = busEvent(two);
            registerInOrder(event, a, b, c);

            updateCapacity(event, Capacity.limited(1, Substitutes.none()));

            assertThat(status(event, b)).contains(AllocationStatus.NONE);
            assertThat(status(event, c)).contains(AllocationStatus.NONE);
        }

        @Test
        @DisplayName("puts a member who unticks and ticks transport again at the end")
        void reTickGoesToEnd() {
            Event event = busEvent(two);
            registerInOrder(event, a, b, c);
            EventEditRegistrationCommandBuilder editA = EventEditRegistrationCommandBuilder.builder()
                    .siCardNumber(SiCardNumber.of("123456"));

            setNow(LATER);
            event.editRegistration(a, editA.transport(new com.klabis.events.domain.TransportChoice.NoTransport()).build());
            setNow(EVEN_LATER);
            event.editRegistration(a, editA.transport(new com.klabis.events.domain.TransportChoice.WantsTransport()).build());

            assertThat(status(event, b)).contains(AllocationStatus.PLACE);
            assertThat(status(event, c)).contains(AllocationStatus.PLACE);
            assertThat(status(event, a)).contains(AllocationStatus.SUBSTITUTE);
        }

        @Test
        @DisplayName("gives everybody a seat and nobody a substitute position when the bus has no capacity limit")
        void unlimitedCapacity() {
            Event event = busEvent(Capacity.unlimited());

            registerInOrder(event, a, b, c, d);

            assertStatuses(event, AllocationStatus.PLACE, AllocationStatus.PLACE,
                    AllocationStatus.PLACE, AllocationStatus.PLACE);
            assertThat(event.transportSeating().placesTaken()).isEqualTo(4);
            assertThat(event.sharedTransportCount()).isEqualTo(4);
            assertThat(event.transportSeating().substitutesWaiting()).isZero();
        }

        @Test
        @DisplayName("is empty while the event has no bus and is restored when the bus comes back")
        void emptyWithoutBus() {
            Event event = busEvent(two);
            registerInOrder(event, a, b, c);

            event.update(EventUpdateEventBuilder.builder(Event.UpdateEvent.from(event))
                    .transportOffer(event.getTransportOffer().withMode(TransportMode.NONE)).build());
            assertThat(status(event, a)).isEmpty();
            assertThat(event.transportSeating().placesTaken()).isZero();

            event.update(EventUpdateEventBuilder.builder(Event.UpdateEvent.from(event))
                    .transportOffer(event.getTransportOffer().withMode(TransportMode.CLUB_BUS)).build());
            assertThat(status(event, c)).contains(AllocationStatus.SUBSTITUTE);
        }
    }
}
