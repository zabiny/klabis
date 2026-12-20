package com.klabis.events.domain;

import com.klabis.common.ApplicationClock;
import com.klabis.common.FixedApplicationClock;
import com.klabis.events.EventTestDataBuilder;
import com.klabis.members.MemberId;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Event shared accommodation")
@FixedApplicationClock(EventAccommodationTest.REGISTERED)
class EventAccommodationTest {

    static final String REGISTERED = "2026-06-01T10:00:00Z";
    private static final Instant REGISTERED_AT = Instant.parse(REGISTERED);
    private static final Instant LATER = Instant.parse("2026-06-02T10:00:00Z");
    private static final Instant EVEN_LATER = Instant.parse("2026-06-03T10:00:00Z");
    private static final LocalDate EVENT_DATE = LocalDate.of(2026, 7, 1);
    private static final LocalDate DEADLINE = LocalDate.of(2026, 6, 5);
    private static final LocalDate AFTER_DEADLINE = LocalDate.of(2026, 6, 10);

    private final MemberId memberId = new MemberId(UUID.randomUUID());

    private static void setNow(Instant now) {
        ApplicationClock.useSource(Clock.fixed(now, ZoneOffset.UTC));
    }

    private static Event activeEvent() {
        return EventTestDataBuilder.anEvent().withDate(EVENT_DATE).withRegistrationDeadline(DEADLINE)
                .withSharedAccommodationEnabled(true).buildPublished();
    }

    private void register(Event event, boolean wantsAccommodation) {
        event.registerMember(memberId, EventRegisterCommandBuilder.builder()
                .siCardNumber("123456").wantsSharedAccommodation(wantsAccommodation).build());
    }

    private void edit(Event event, boolean wantsAccommodation, String orisNote) {
        event.editRegistration(memberId, EventEditRegistrationCommandBuilder.builder()
                .siCardNumber(SiCardNumber.of("123456"))
                .wantsSharedAccommodation(wantsAccommodation)
                .orisNote(RegistrationNote.ofNullable(orisNote))
                .build());
    }

    private EventRegistration registration(Event event) {
        return event.findRegistration(memberId).orElseThrow();
    }

    private Instant requestedAt(Event event) {
        return registration(event).accommodationRequest().orElseThrow().requestedAt();
    }

    private void setOffer(Event event, boolean enabled) {
        event.update(EventUpdateEventBuilder.builder(Event.UpdateEvent.from(event))
                .sharedAccommodationEnabled(enabled).build());
    }

    @Nested
    @DisplayName("accommodation offer")
    class Offer {

        @Test
        @DisplayName("is off with unlimited capacity by default")
        void offByDefault() {
            Event event = EventTestDataBuilder.anEvent().buildPublished();

            assertThat(event.accommodationOffer()).isEqualTo(new AccommodationOffer(false, Capacity.unlimited()));
            assertThat(event.isSharedAccommodationEnabled()).isFalse();
        }

        @Test
        @DisplayName("can be turned on and off by an update")
        void switchedByUpdate() {
            Event event = activeEvent();
            assertThat(event.isSharedAccommodationEnabled()).isTrue();

            setOffer(event, false);

            assertThat(event.accommodationOffer().enabled()).isFalse();
        }

        @Test
        @DisplayName("keeps its capacity when switched off")
        void keepsCapacity() {
            AccommodationOffer offer = new AccommodationOffer(true, Capacity.limited(5, Substitutes.none()));

            assertThat(offer.withEnabled(false).capacity()).isEqualTo(Capacity.limited(5, Substitutes.none()));
            assertThat(offer.withEnabled(false).withEnabled(true)).isEqualTo(offer);
        }
    }

    @Nested
    @DisplayName("accommodation capacity")
    class AccommodationCapacity {

        private final Capacity twentyWithThree = Capacity.limited(20, Substitutes.limited(3));

        private Event.CreateEvent createCommand(Capacity capacity) {
            return EventCreateEventBuilder.builder().name("Race").eventDate(EVENT_DATE).organizer("OOB")
                    .sharedAccommodationEnabled(true).accommodationCapacity(capacity).build();
        }

        private void setCapacity(Event event, Capacity capacity) {
            event.update(EventUpdateEventBuilder.builder(Event.UpdateEvent.from(event))
                    .accommodationCapacity(capacity).build());
        }

        @Test
        @DisplayName("is set when the event is created")
        void setOnCreate() {
            Event event = Event.create(createCommand(twentyWithThree));

            assertThat(event.accommodationOffer()).isEqualTo(new AccommodationOffer(true, twentyWithThree));
        }

        @Test
        @DisplayName("is unlimited when the event is created without it")
        void unlimitedByDefaultOnCreate() {
            Event event = Event.create(createCommand(null));

            assertThat(event.accommodationOffer().capacity()).isEqualTo(Capacity.unlimited());
        }

        @Test
        @DisplayName("can be changed while the event is DRAFT")
        void changedInDraft() {
            Event event = Event.create(createCommand(Capacity.unlimited()));

            setCapacity(event, twentyWithThree);

            assertThat(event.accommodationOffer().capacity()).isEqualTo(twentyWithThree);
        }

        @Test
        @DisplayName("can be changed while the event is ACTIVE")
        void changedInActive() {
            Event event = activeEvent();

            setCapacity(event, twentyWithThree);

            assertThat(event.accommodationOffer().capacity()).isEqualTo(twentyWithThree);
        }

        @Test
        @DisplayName("can be cleared to unlimited")
        void cleared() {
            Event event = Event.create(createCommand(twentyWithThree));

            setCapacity(event, Capacity.unlimited());

            assertThat(event.accommodationOffer().capacity()).isEqualTo(Capacity.unlimited());
        }

        @Test
        @DisplayName("is unchanged when an update does not mention it")
        void unchangedWhenNotMentioned() {
            Event event = Event.create(createCommand(twentyWithThree));

            event.update(EventUpdateEventBuilder.builder(Event.UpdateEvent.from(event))
                    .accommodationCapacity(null).build());

            assertThat(event.accommodationOffer().capacity()).isEqualTo(twentyWithThree);
        }

        @Test
        @DisplayName("is kept while the offer is switched off and on again")
        void keptWhileOfferOff() {
            Event event = Event.create(createCommand(twentyWithThree));

            setOffer(event, false);
            assertThat(event.accommodationOffer().capacity()).isEqualTo(twentyWithThree);
            setOffer(event, true);

            assertThat(event.accommodationOffer()).isEqualTo(new AccommodationOffer(true, twentyWithThree));
        }

        @Test
        @DisplayName("cannot be changed on a FINISHED event")
        void notChangedWhenFinished() {
            Event event = activeEvent();
            event.finish();

            org.assertj.core.api.Assertions.assertThatThrownBy(() -> setCapacity(event, twentyWithThree))
                    .isInstanceOf(EventNotUpdatableException.class);
        }

        @Test
        @DisplayName("cannot be changed on a CANCELLED event")
        void notChangedWhenCancelled() {
            Event event = activeEvent();
            event.cancel();

            org.assertj.core.api.Assertions.assertThatThrownBy(() -> setCapacity(event, twentyWithThree))
                    .isInstanceOf(EventNotUpdatableException.class);
        }
    }

    @Nested
    @FixedApplicationClock(REGISTERED)
    @DisplayName("accommodation request time")
    class RequestTime {

        @Test
        @DisplayName("is the registration time when the member registers with accommodation")
        void registrationTimeOnRegister() {
            Event event = activeEvent();

            register(event, true);

            assertThat(registration(event).wantsSharedAccommodation()).isTrue();
            assertThat(requestedAt(event)).isEqualTo(registration(event).registeredAt());
            assertThat(requestedAt(event)).isEqualTo(Instant.parse(REGISTERED));
        }

        @Test
        @DisplayName("is absent when the member registers without accommodation")
        void absentWithoutAccommodation() {
            Event event = activeEvent();

            register(event, false);

            assertThat(registration(event).wantsSharedAccommodation()).isFalse();
            assertThat(registration(event).accommodationRequest()).isEmpty();
        }

        @Test
        @DisplayName("is the time of the edit when accommodation becomes chosen")
        void nowWhenChosenInEdit() {
            Event event = activeEvent();
            register(event, false);

            setNow(LATER);
            edit(event, true, null);

            assertThat(requestedAt(event)).isEqualTo(LATER);
            assertThat(registration(event).registeredAt()).isEqualTo(Instant.parse(REGISTERED));
        }

        @Test
        @DisplayName("is removed when accommodation is no longer chosen")
        void removedWhenUnchosen() {
            Event event = activeEvent();
            register(event, true);

            edit(event, false, null);

            assertThat(registration(event).accommodationRequest()).isEmpty();
        }

        @Test
        @DisplayName("is new when accommodation is unchosen and chosen again")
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
        @DisplayName("is kept while the offer is off and an edit carries no choice")
        void keptWhileOfferIsOff() {
            Event event = activeEvent();
            register(event, true);
            setOffer(event, false);

            setNow(LATER);
            edit(event, false, null);

            assertThat(requestedAt(event)).isEqualTo(Instant.parse(REGISTERED));
        }

        @Test
        @DisplayName("keeps its time when the offer is switched off and on again")
        void keptAcrossOfferSwitch() {
            Event event = activeEvent();
            register(event, true);

            setOffer(event, false);
            assertThat(registration(event).wantsSharedAccommodation()).isTrue();
            setOffer(event, true);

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
        @DisplayName("is the time the excuse is withdrawn")
        void nowWhenExcuseWithdrawn() {
            Event event = activeEvent();
            register(event, true);
            event.excuseRegistration(memberId, ExcuseReason.of("Nemoc"), AFTER_DEADLINE);

            setNow(LATER);
            event.withdrawExcuse(memberId, AFTER_DEADLINE);

            assertThat(requestedAt(event)).isEqualTo(LATER);
        }

        @Test
        @DisplayName("stays absent when an excuse is withdrawn from a registration without accommodation")
        void absentAfterExcuseWithdrawnWithoutAccommodation() {
            Event event = activeEvent();
            register(event, false);
            event.excuseRegistration(memberId, ExcuseReason.of("Nemoc"), AFTER_DEADLINE);

            event.withdrawExcuse(memberId, AFTER_DEADLINE);

            assertThat(registration(event).accommodationRequest()).isEmpty();
        }

        @Test
        @DisplayName("is kept by ORIS synchronisation of an existing registration")
        void keptByOrisSync() {
            Event event = EventTestDataBuilder.anEvent()
                    .withDate(EVENT_DATE)
                    .withSharedAccommodationEnabled(true)
                    .withCategories(java.util.List.of(com.klabis.events.EventCategory.createFromOris("101", "M21")))
                    .buildPublished();
            event.registerMember(memberId, EventRegisterCommandBuilder.builder()
                    .siCardNumber("123456").categoryId(event.getCategories().get(0).id())
                    .wantsSharedAccommodation(true).build());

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
                    .withSharedAccommodationEnabled(true)
                    .withCategories(java.util.List.of(com.klabis.events.EventCategory.createFromOris("101", "M21")))
                    .buildPublished();

            event.syncRegistrationFromOris(memberId, EventSyncRegistrationFromOrisBuilder.builder()
                    .categoryOrisId("101").build());

            assertThat(registration(event).accommodationRequest()).isEmpty();
        }
    }

    @Nested
    @FixedApplicationClock(REGISTERED)
    @DisplayName("bed status")
    class BedStatus {

        private final Capacity twoWithOne = Capacity.limited(2, Substitutes.limited(1));

        private Event eventWith(Capacity capacity) {
            Event event = activeEvent();
            event.update(EventUpdateEventBuilder.builder(Event.UpdateEvent.from(event))
                    .accommodationCapacity(capacity).build());
            return event;
        }

        private MemberId registerAt(Event event, Instant at, boolean wantsAccommodation) {
            setNow(at);
            MemberId member = new MemberId(UUID.randomUUID());
            event.registerMember(member, EventRegisterCommandBuilder.builder()
                    .siCardNumber("123456").wantsSharedAccommodation(wantsAccommodation).build());
            return member;
        }

        private AllocationStatus statusOf(Event event, MemberId member) {
            return event.accommodationAllocation().statusOf(event.findRegistration(member).orElseThrow().id())
                    .orElseThrow();
        }

        @Test
        @DisplayName("gives beds, then substitute positions, then nothing in the order members asked")
        void orderedByRequestTime() {
            Event event = eventWith(twoWithOne);
            MemberId first = registerAt(event, REGISTERED_AT, true);
            MemberId second = registerAt(event, LATER, true);
            MemberId third = registerAt(event, EVEN_LATER, true);
            MemberId fourth = registerAt(event, EVEN_LATER.plusSeconds(60), true);

            assertThat(statusOf(event, first)).isEqualTo(AllocationStatus.PLACE);
            assertThat(statusOf(event, second)).isEqualTo(AllocationStatus.PLACE);
            assertThat(statusOf(event, third)).isEqualTo(AllocationStatus.SUBSTITUTE);
            assertThat(statusOf(event, fourth)).isEqualTo(AllocationStatus.NONE);
            assertThat(event.accommodationAllocation().placesTaken()).isEqualTo(2);
            assertThat(event.accommodationAllocation().substitutesWaiting()).isEqualTo(1);
        }

        @Test
        @DisplayName("is not given to members who did not ask for accommodation")
        void absentWithoutRequest() {
            Event event = eventWith(twoWithOne);
            MemberId member = registerAt(event, REGISTERED_AT, false);

            assertThat(event.accommodationAllocation().statusOf(event.findRegistration(member).orElseThrow().id()))
                    .isEmpty();
        }

        @Test
        @DisplayName("skips excused members and promotes the next one")
        void excusedSkipped() {
            Event event = eventWith(Capacity.limited(1, Substitutes.none()));
            MemberId first = registerAt(event, REGISTERED_AT, true);
            MemberId second = registerAt(event, LATER, true);

            event.excuseRegistration(first, ExcuseReason.of("Nemoc"), AFTER_DEADLINE);

            assertThat(statusOf(event, second)).isEqualTo(AllocationStatus.PLACE);
            assertThat(event.accommodationAllocation().statusOf(event.findRegistration(first).orElseThrow().id()))
                    .isEmpty();
        }

        @Test
        @DisplayName("puts a member whose excuse was withdrawn at the end")
        void withdrawnExcuseGoesLast() {
            Event event = eventWith(twoWithOne);
            MemberId a = registerAt(event, REGISTERED_AT, true);
            MemberId b = registerAt(event, LATER, true);
            MemberId c = registerAt(event, EVEN_LATER, true);
            event.excuseRegistration(a, ExcuseReason.of("Nemoc"), AFTER_DEADLINE);

            setNow(EVEN_LATER.plusSeconds(60));
            event.withdrawExcuse(a, AFTER_DEADLINE);

            assertThat(statusOf(event, b)).isEqualTo(AllocationStatus.PLACE);
            assertThat(statusOf(event, c)).isEqualTo(AllocationStatus.PLACE);
            assertThat(statusOf(event, a)).isEqualTo(AllocationStatus.SUBSTITUTE);
        }

        @Test
        @DisplayName("gives everybody a bed without a capacity")
        void unlimitedGivesBeds() {
            Event event = eventWith(Capacity.unlimited());
            MemberId first = registerAt(event, REGISTERED_AT, true);
            MemberId second = registerAt(event, LATER, true);

            assertThat(statusOf(event, first)).isEqualTo(AllocationStatus.PLACE);
            assertThat(statusOf(event, second)).isEqualTo(AllocationStatus.PLACE);
            assertThat(event.accommodationAllocation().placesTaken()).isEqualTo(2);
            assertThat(event.accommodationAllocation().capacity().isLimited()).isFalse();
        }

        @Test
        @DisplayName("is hidden while the offer is off and returns when it is on again")
        void hiddenWhileOfferOff() {
            Event event = eventWith(twoWithOne);
            MemberId member = registerAt(event, REGISTERED_AT, true);

            setOffer(event, false);
            assertThat(event.accommodationAllocation().statusOf(event.findRegistration(member).orElseThrow().id()))
                    .isEmpty();
            assertThat(event.accommodationAllocation().placesTaken()).isZero();

            setOffer(event, true);
            assertThat(statusOf(event, member)).isEqualTo(AllocationStatus.PLACE);
        }

        @Test
        @DisplayName("has a prospective hint with free beds and the status a new request would get")
        void prospectiveHint() {
            Event event = eventWith(twoWithOne);
            registerAt(event, REGISTERED_AT, true);

            assertThat(event.accommodationAllocation().prospectiveHint())
                    .contains(new ServiceHint(1, AllocationStatus.PLACE));

            registerAt(event, LATER, true);
            assertThat(event.accommodationAllocation().prospectiveHint())
                    .contains(new ServiceHint(0, AllocationStatus.SUBSTITUTE));

            registerAt(event, EVEN_LATER, true);
            assertThat(event.accommodationAllocation().prospectiveHint())
                    .contains(new ServiceHint(0, AllocationStatus.NONE));
        }

        @Test
        @DisplayName("has no prospective hint without a capacity or while the offer is off")
        void noHintWithoutCapacity() {
            Event unlimited = eventWith(Capacity.unlimited());
            assertThat(unlimited.accommodationAllocation().prospectiveHint()).isEmpty();

            Event hidden = eventWith(twoWithOne);
            setOffer(hidden, false);
            assertThat(hidden.accommodationAllocation().prospectiveHint()).isEmpty();
        }
    }
}
