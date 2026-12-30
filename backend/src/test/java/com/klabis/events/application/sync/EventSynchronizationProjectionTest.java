package com.klabis.events.application.sync;

import com.klabis.common.domain.Money;
import com.klabis.events.EventCategory;
import com.klabis.events.EventCategoryUpdate;
import com.klabis.events.EventId;
import com.klabis.events.EventTypeId;
import com.klabis.events.WebsiteUrl;
import com.klabis.events.application.EventManagementPort;
import com.klabis.events.domain.*;
import com.klabis.sync.infrastructure.SyncProjectionCodec;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Currency;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("EventSynchronization — local projection")
class EventSynchronizationProjectionTest {

    private static OrisEventProjection fromEvent(Event event) {
        EventManagementPort eventManagementPort = mock(EventManagementPort.class);
        EventId eventId = EventId.generate();
        when(eventManagementPort.getEvent(eventId, true)).thenReturn(event);
        return (OrisEventProjection) new EventSynchronization(eventManagementPort, null, null, null, null)
                .readLocal(eventId.value().toString());
    }

    @Test
    void memberInfoDoesNotAffectProjection() {
        Event event = Event.createFromOris(EventCreateEventFromOrisBuilder.builder()
                .name("Spring Sprint")
                .eventDate(LocalDate.of(2026, 5, 1))
                .organizer("OOB")
                .build());
        OrisEventProjection before = fromEvent(event);

        event.update(EventUpdateEventBuilder.builder(Event.UpdateEvent.from(event))
                .memberInfo("Sraz v 8:00").build());

        assertThat(fromEvent(event)).isEqualTo(before);
    }

    @Test
    @DisplayName("a category fee override, which is Klabis-owned, does not affect the projection")
    void categoryFeeOverrideDoesNotAffectProjection() {
        Event event = Event.createFromOris(EventCreateEventFromOrisBuilder.builder()
                .name("Spring Sprint")
                .eventDate(LocalDate.of(2026, 5, 1))
                .organizer("OOB")
                .categories(List.of(EventCategory.createFromOris("101", "M21")))
                .build());
        OrisEventProjection before = fromEvent(event);
        EventCategory m21 = event.getCategories().getFirst();

        event.update(EventUpdateEventBuilder.builder(Event.UpdateEvent.from(event))
                .categoryChanges(List.of(new EventCategoryUpdate(m21.id(), m21.name(), Money.ofCzk(new BigDecimal("500")))))
                .build());

        assertThat(event.getCategories().getFirst().feeOverride()).isEqualTo(Money.ofCzk(new BigDecimal("500")));
        assertThat(fromEvent(event)).isEqualTo(before);
    }

    @Test
    @DisplayName("the SI policy, which is Klabis-owned, does not affect the projection")
    void siPolicyDoesNotAffectProjection() {
        Event event = Event.createFromOris(EventCreateEventFromOrisBuilder.builder()
                .name("Spring Sprint")
                .eventDate(LocalDate.of(2026, 5, 1))
                .organizer("OOB")
                .build());
        OrisEventProjection before = fromEvent(event);

        event.update(EventUpdateEventBuilder.builder(Event.UpdateEvent.from(event))
                .siPolicy(SiPolicy.of(SiUsage.OPTIONAL, false)).build());

        assertThat(event.getSiPolicy()).isEqualTo(SiPolicy.of(SiUsage.OPTIONAL, false));
        assertThat(fromEvent(event)).isEqualTo(before);
    }

    @Test
    @DisplayName("maps an Event's ORIS-owned fields into the projection")
    void fromEvent_mapsOrisOwnedFields() {
        Event event = Event.createFromOris(EventCreateEventFromOrisBuilder.builder()
                .name("Spring Sprint")
                .eventDate(LocalDate.of(2026, 5, 1))
                .location("Brno Park")
                .organizer("OOB")
                .websiteUrl(WebsiteUrl.of("https://oris.ceskyorientak.cz/Zavod?id=1234"))
                .registrationDeadlines(RegistrationDeadlines.of(
                        LocalDate.of(2026, 4, 1), LocalDate.of(2026, 4, 15), null))
                .categories(List.of(EventCategory.createFromOris("101", "M21")))
                .ranking(EventRanking.of(1, "A", "Mistrovství republiky"))
                .baseEntryFee(Money.of(new BigDecimal("100.00"), Currency.getInstance("CZK")))
                .build());

        OrisEventProjection projection = fromEvent(event);

        assertThat(projection.name()).isEqualTo("Spring Sprint");
        assertThat(projection.eventDate()).isEqualTo(LocalDate.of(2026, 5, 1));
        assertThat(projection.location()).isEqualTo("Brno Park");
        assertThat(projection.organizer()).isEqualTo("OOB");
        assertThat(projection.websiteUrl()).isEqualTo("https://oris.ceskyorientak.cz/Zavod?id=1234");
        assertThat(projection.registrationDeadline1()).isEqualTo(LocalDate.of(2026, 4, 1));
        assertThat(projection.registrationDeadline2()).isEqualTo(LocalDate.of(2026, 4, 15));
        assertThat(projection.registrationDeadline3()).isNull();
        assertThat(projection.categories()).containsExactly(new OrisEventProjection.Category("101", "M21"));
        assertThat(projection.rankingLevelId()).isEqualTo(1);
        assertThat(projection.rankingShortName()).isEqualTo("A");
        assertThat(projection.rankingName()).isEqualTo("Mistrovství republiky");
        assertThat(projection.baseEntryFeeAmount()).isEqualByComparingTo("100.00");
        assertThat(projection.baseEntryFeeCurrency()).isEqualTo("CZK");
    }

    @Test
    @DisplayName("omits manually added categories, which are Klabis-owned")
    void fromEvent_omitsManuallyAddedCategories() {
        Event event = Event.createFromOris(EventCreateEventFromOrisBuilder.builder()
                .name("Spring Sprint")
                .eventDate(LocalDate.of(2026, 5, 1))
                .location("Brno Park")
                .organizer("OOB")
                .websiteUrl(WebsiteUrl.of("https://oris.ceskyorientak.cz/Zavod?id=1234"))
                .categories(List.of(
                        EventCategory.createFromOris("101", "M21"),
                        EventCategory.create("Custom category")))
                .build());

        OrisEventProjection projection = fromEvent(event);

        assertThat(projection.categories()).containsExactly(new OrisEventProjection.Category("101", "M21"));
    }

    @Test
    @DisplayName("mapping the Event side and the ORIS side of equal data hashes equally")
    void fromEvent_andFromOrisFields_withEqualData_hashEqually() {
        Event event = Event.createFromOris(EventCreateEventFromOrisBuilder.builder()
                .name("Spring Sprint")
                .eventDate(LocalDate.of(2026, 5, 1))
                .location("Brno Park")
                .organizer("OOB")
                .websiteUrl(WebsiteUrl.of("https://oris.ceskyorientak.cz/Zavod?id=1234"))
                .registrationDeadlines(RegistrationDeadlines.of(
                        LocalDate.of(2026, 4, 1), null, null))
                .categories(List.of(EventCategory.createFromOris("101", "M21")))
                .ranking(EventRanking.of(1, "A", "Mistrovství republiky"))
                .baseEntryFee(Money.of(new BigDecimal("100"), Currency.getInstance("CZK")))
                .build());

        OrisEventProjection fromOrisSide = new OrisEventProjection(
                "Spring Sprint", LocalDate.of(2026, 5, 1), "Brno Park", "OOB",
                "https://oris.ceskyorientak.cz/Zavod?id=1234",
                LocalDate.of(2026, 4, 1), null, null,
                List.of(new OrisEventProjection.Category("101", "M21")),
                1, "A", "Mistrovství republiky",
                new BigDecimal("100"), "CZK", null, 1234);

        OrisEventProjection fromEventSide = fromEvent(event);

        assertThat(SyncProjectionCodec.hash(fromEventSide)).isEqualTo(SyncProjectionCodec.hash(fromOrisSide));
    }

    @Test
    @DisplayName("a changed field on either side hashes differently")
    void fromEvent_andFromOrisFields_withDifferentData_hashDifferently() {
        Event event = Event.createFromOris(EventCreateEventFromOrisBuilder.builder()
                .name("Spring Sprint")
                .eventDate(LocalDate.of(2026, 5, 1))
                .location("Brno Park")
                .organizer("OOB")
                .websiteUrl(WebsiteUrl.of("https://oris.ceskyorientak.cz/Zavod?id=1234"))
                .baseEntryFee(Money.of(new BigDecimal("100"), Currency.getInstance("CZK")))
                .build());

        OrisEventProjection fromOrisSide = new OrisEventProjection(
                "Spring Sprint", LocalDate.of(2026, 5, 1), "Brno Park", "OOB",
                "https://oris.ceskyorientak.cz/Zavod?id=1234",
                null, null, null, List.of(), null, null, null,
                new BigDecimal("150"), "CZK", null, 1234);

        OrisEventProjection fromEventSide = fromEvent(event);

        assertThat(SyncProjectionCodec.hash(fromEventSide)).isNotEqualTo(SyncProjectionCodec.hash(fromOrisSide));
    }

    private static OrisEventProjection orisSide(EventTypeId resolvedEventTypeId, int orisId) {
        return new OrisEventProjection(
                "Spring Sprint", LocalDate.of(2026, 5, 1), "Brno Park", "OOB",
                "https://oris.ceskyorientak.cz/Zavod?id=1234",
                null, null, null, List.of(), null, null, null, null, null, resolvedEventTypeId, orisId);
    }

    @Test
    @DisplayName("resolvedEventTypeId is Klabis-owned and never affects the hash")
    void resolvedEventTypeId_isExcludedFromHash() {
        OrisEventProjection withoutResolvedType = orisSide(null, 1234);
        OrisEventProjection withResolvedType = orisSide(new EventTypeId(UUID.randomUUID()), 1234);

        assertThat(SyncProjectionCodec.hash(withoutResolvedType)).isEqualTo(SyncProjectionCodec.hash(withResolvedType));
    }

    @Test
    @DisplayName("orisId is Klabis-owned pairing identity, not a synchronised field, and never affects the hash")
    void orisId_isExcludedFromHash() {
        OrisEventProjection withOneOrisId = orisSide(null, 1234);
        OrisEventProjection withAnotherOrisId = orisSide(null, 5678);

        assertThat(SyncProjectionCodec.hash(withOneOrisId)).isEqualTo(SyncProjectionCodec.hash(withAnotherOrisId));
    }
}
