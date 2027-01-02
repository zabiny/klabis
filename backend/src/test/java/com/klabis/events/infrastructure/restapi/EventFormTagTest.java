package com.klabis.events.infrastructure.restapi;

import com.klabis.common.FixedApplicationClock;
import com.klabis.common.domain.Money;
import com.klabis.common.mvc.etag.EntityTag;
import com.klabis.common.mvc.etag.Fingerprint;
import com.klabis.events.EventCategory;
import com.klabis.events.EventCategoryId;
import com.klabis.events.EventCategoryUpdate;
import com.klabis.events.EventId;
import com.klabis.events.EventTypeId;
import com.klabis.events.WebsiteUrl;
import com.klabis.events.domain.AccommodationOffer;
import com.klabis.events.domain.AllowedRegistrationWindow;
import com.klabis.events.domain.Capacity;
import com.klabis.events.domain.CarSeats;
import com.klabis.events.domain.Event;
import com.klabis.events.domain.EventRanking;
import com.klabis.events.domain.EventRegisterCommandBuilder;
import com.klabis.events.domain.EventStatus;
import com.klabis.events.domain.EventUpdateEventBuilder;
import com.klabis.events.domain.ExcuseReason;
import com.klabis.events.domain.RegistrationDeadlines;
import com.klabis.events.domain.SiPolicy;
import com.klabis.events.domain.SiUsage;
import com.klabis.events.domain.Substitutes;
import com.klabis.events.domain.TransportChoice;
import com.klabis.events.domain.TransportMode;
import com.klabis.events.domain.TransportOffer;
import com.klabis.members.MemberId;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.lang.reflect.RecordComponent;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.UUID;
import java.util.function.UnaryOperator;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;

@DisplayName("Fingerprint of the values of the event edit form")
@FixedApplicationClock("2026-06-10T10:00:00Z")
class EventFormTagTest {

    private static final LocalDate EVENT_DATE = LocalDate.of(2026, 7, 1);
    private static final EventCategory MEN = new EventCategory(new EventCategoryId(UUID.randomUUID()), "1", "H21",
            Money.ofCzk(new BigDecimal("100")));
    private static final EventCategory WOMEN = new EventCategory(new EventCategoryId(UUID.randomUUID()), "2", "D21", null);
    private static final MemberId FIRST = new MemberId(UUID.randomUUID());
    private static final MemberId SECOND = new MemberId(UUID.randomUUID());
    private static final EventId EVENT_ID = EventId.generate();

    private final Event event = anEvent(List.of(MEN, WOMEN), List.of(FIRST, SECOND));

    private static Event anEvent(List<EventCategory> categories, List<MemberId> coordinators) {
        return Event.reconstruct(EVENT_ID, "Race", EVENT_DATE, "Forest", "ZBM", new WebsiteUrl("https://race.example"),
                new LinkedHashSet<>(coordinators), null, RegistrationDeadlines.single(LocalDate.of(2026, 6, 20)),
                EventStatus.DRAFT, null, categories, null, null,
                TransportOffer.of(TransportMode.CARPOOL), new AccommodationOffer(true, Capacity.unlimited()),
                new SiPolicy(SiUsage.OPTIONAL, true), null, new ArrayList<>(), new ArrayList<>(), null);
    }

    private static String fingerprint(Event event) {
        return EventFormTag.of(event).headerValue();
    }

    static Stream<Arguments> formValues() {
        return Stream.of(
                value("name", b -> b.name("Other race")),
                value("eventDate", b -> b.eventDate(EVENT_DATE.plusDays(1))),
                value("location", b -> b.location("Hill")),
                value("location", b -> b.location(null)),
                value("organizer", b -> b.organizer("OOB")),
                value("websiteUrl", b -> b.websiteUrl("https://other.example")),
                value("coordinators", b -> b.coordinators(new LinkedHashSet<>(List.of(FIRST)))),
                value("eventTypeId", b -> b.eventTypeId(EventTypeId.generate())),
                value("registrationDeadlines", b -> b.registrationDeadlines(
                        RegistrationDeadlines.single(LocalDate.of(2026, 6, 21)))),
                value("registrationDeadlines", b -> b.registrationDeadlines(
                        RegistrationDeadlines.of(LocalDate.of(2026, 6, 20), LocalDate.of(2026, 6, 25), null))),
                value("categoryChanges", b -> b.categoryChanges(List.of(
                        category(MEN, "H20", MEN.feeOverride()), category(WOMEN, "D21", null)))),
                value("categoryChanges", b -> b.categoryChanges(List.of(
                        category(MEN, "H21", Money.ofCzk(new BigDecimal("120"))), category(WOMEN, "D21", null)))),
                value("categoryChanges", b -> b.categoryChanges(List.of(category(MEN, "H21", MEN.feeOverride())))),
                value("ranking", b -> b.ranking(EventRanking.of(1, "A", "National"))),
                value("baseEntryFee", b -> b.baseEntryFee(Money.ofCzk(new BigDecimal("150")))),
                value("transportOffer", b -> b.transportOffer(TransportOffer.of(TransportMode.CLUB_BUS))),
                value("transportOffer", b -> b.transportOffer(TransportOffer.of(TransportMode.CARPOOL,
                        Capacity.limited(8, Substitutes.unlimited())))),
                value("sharedAccommodationEnabled", b -> b.sharedAccommodationEnabled(false)),
                value("accommodationCapacity", b -> b.accommodationCapacity(
                        Capacity.limited(8, Substitutes.unlimited()))),
                value("accommodationCapacity", b -> b.accommodationCapacity(
                        Capacity.limited(8, Substitutes.limited(2)))),
                value("siPolicy", b -> b.siPolicy(new SiPolicy(SiUsage.REQUIRED, true))),
                value("siPolicy", b -> b.siPolicy(new SiPolicy(SiUsage.OPTIONAL, false))),
                value("memberInfo", b -> b.memberInfo("Bring a map")));
    }

    private static EventCategoryUpdate category(EventCategory category, String name, Money fee) {
        return new EventCategoryUpdate(category.id(), name, fee);
    }

    private static Arguments value(String field, UnaryOperator<EventUpdateEventBuilder> change) {
        return argumentSet(field + " " + UUID.randomUUID(), field, change);
    }

    @ParameterizedTest
    @MethodSource("formValues")
    @DisplayName("changes with each value of the form")
    void changesWithEachValue(String field, UnaryOperator<EventUpdateEventBuilder> change) {
        var changed = change.apply(EventUpdateEventBuilder.builder(Event.UpdateEvent.from(event))).build();

        assertThat(EventFormTag.of(changed).headerValue()).as(field).isNotEqualTo(fingerprint(event));
    }

    @Test
    @DisplayName("has a tested change for every field of the update command")
    void everyFieldIsCovered() {
        assertThat(formValues().map(arguments -> (String) arguments.get()[0]).distinct())
                .containsExactlyInAnyOrderElementsOf(Arrays.stream(Event.UpdateEvent.class.getRecordComponents())
                        .map(RecordComponent::getName)
                        .toList());
    }

    @Test
    @DisplayName("does not depend on the order of coordinators and categories")
    void orderDoesNotMatter() {
        assertThat(fingerprint(anEvent(List.of(WOMEN, MEN), List.of(SECOND, FIRST))))
                .matches("\"[0-9a-f]{64}\"")
                .isEqualTo(fingerprint(event));
    }

    @Test
    @DisplayName("does not depend on the ids of categories when ordering those with different names")
    void categoriesAreOrderedByName() {
        var first = new EventCategory(new EventCategoryId(new UUID(0, 1)), null, "H21", null);
        var last = new EventCategory(new EventCategoryId(new UUID(0, 2)), null, "D21", null);
        var values = Event.UpdateEvent.from(event);
        var byName = EventUpdateEventBuilder.builder(values)
                .categoryChanges(List.of(category(last, "D21", null), category(first, "H21", null))).build();
        var byId = EventUpdateEventBuilder.builder(values)
                .categoryChanges(List.of(category(first, "H21", null), category(last, "D21", null))).build();

        assertThat(EventFormTag.of(byName)).isEqualTo(EventFormTag.of(byId))
                .isEqualTo(EntityTag.of(Fingerprint.of(byName)));
    }

    @Test
    @DisplayName("does not depend on the order of categories of the same name")
    void categoriesOfTheSameNameHaveAStableOrder() {
        var synced = new EventCategory(new EventCategoryId(UUID.randomUUID()), "7", "H21", null);
        var manual = new EventCategory(new EventCategoryId(UUID.randomUUID()), null, "H21", null);

        assertThat(fingerprint(anEvent(List.of(synced, manual), List.of())))
                .isEqualTo(fingerprint(anEvent(List.of(manual, synced), List.of())));
    }

    static Stream<Arguments> orisValues() {
        var same = new Event.SyncFromOris("Race", EVENT_DATE, "Forest", "ZBM",
                new WebsiteUrl("https://race.example"), RegistrationDeadlines.single(LocalDate.of(2026, 6, 20)),
                List.of(MEN, WOMEN), null, null);
        return Stream.of(
                argumentSet("name", new Event.SyncFromOris("Other", same.eventDate(), same.location(),
                        same.organizer(), same.websiteUrl(), same.registrationDeadlines(), same.categories(), null, null)),
                argumentSet("date", new Event.SyncFromOris(same.name(), EVENT_DATE.plusDays(1), same.location(),
                        same.organizer(), same.websiteUrl(), same.registrationDeadlines(), same.categories(), null, null)),
                argumentSet("location", new Event.SyncFromOris(same.name(), same.eventDate(), "Hill",
                        same.organizer(), same.websiteUrl(), same.registrationDeadlines(), same.categories(), null, null)),
                argumentSet("organizer", new Event.SyncFromOris(same.name(), same.eventDate(), same.location(),
                        "OOB", same.websiteUrl(), same.registrationDeadlines(), same.categories(), null, null)),
                argumentSet("website", new Event.SyncFromOris(same.name(), same.eventDate(), same.location(),
                        same.organizer(), null, same.registrationDeadlines(), same.categories(), null, null)),
                argumentSet("deadlines", new Event.SyncFromOris(same.name(), same.eventDate(), same.location(),
                        same.organizer(), same.websiteUrl(), RegistrationDeadlines.none(), same.categories(), null, null)),
                argumentSet("categories", new Event.SyncFromOris(same.name(), same.eventDate(), same.location(),
                        same.organizer(), same.websiteUrl(), same.registrationDeadlines(), List.of(MEN), null, null)),
                argumentSet("ranking", new Event.SyncFromOris(same.name(), same.eventDate(), same.location(),
                        same.organizer(), same.websiteUrl(), same.registrationDeadlines(), same.categories(),
                        EventRanking.of(1, "A", "National"), null)),
                argumentSet("base entry fee", new Event.SyncFromOris(same.name(), same.eventDate(), same.location(),
                        same.organizer(), same.websiteUrl(), same.registrationDeadlines(), same.categories(), null,
                        Money.ofCzk(BigDecimal.TEN))));
    }

    @ParameterizedTest
    @MethodSource("orisValues")
    @DisplayName("changes with each value taken over from ORIS")
    void changesWithValuesFromOris(Event.SyncFromOris fromOris) {
        String before = fingerprint(event);

        event.syncFromOris(fromOris);

        assertThat(fingerprint(event)).isNotEqualTo(before);
    }

    @Test
    @DisplayName("changes with the event type assigned from ORIS")
    void changesWithTheTypeFromOris() {
        String before = fingerprint(event);

        event.applyAutoMappedEventType(EventTypeId.generate());

        assertThat(fingerprint(event)).isNotEqualTo(before);
    }

    @Test
    @DisplayName("does not change with publishing, registrations, cars, excuses or cancellation")
    void changesOutsideOfTheFormDoNotMatter() {
        String before = fingerprint(event);
        var member = new MemberId(UUID.randomUUID());

        event.publish();
        event.registerMember(member, EventRegisterCommandBuilder.builder()
                .siCardNumber("123456").categoryId(MEN.id()).transport(new TransportChoice.WantsTransport())
                .wantsSharedAccommodation(true).build(), AllowedRegistrationWindow.REGULAR, member.toUserId());
        var driver = new MemberId(UUID.randomUUID());
        event.registerMember(driver, EventRegisterCommandBuilder.builder()
                .siCardNumber("654321").categoryId(WOMEN.id()).transport(new TransportChoice.OffersCar(new CarSeats(3)))
                .wantsSharedAccommodation(false).build(), AllowedRegistrationWindow.REGULAR, driver.toUserId());
        event.seatPassenger(event.getCars().getFirst().id(), member);
        event.excuseRegistration(member, ExcuseReason.of("ill"), EVENT_DATE.minusDays(1));
        event.cancel();

        assertThat(fingerprint(event)).isEqualTo(before);
    }
}
