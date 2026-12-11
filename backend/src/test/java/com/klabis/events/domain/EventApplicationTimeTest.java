package com.klabis.events.domain;

import com.klabis.common.FixedApplicationClock;
import com.klabis.events.EventTestDataBuilder;
import com.klabis.members.MemberId;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The rules that read "now" themselves (registration deadline, registration and excuse timestamps) must follow
 * the application time, so a test can pin them to a date far away from the real one.
 */
@DisplayName("Event application time")
@FixedApplicationClock("2020-05-15T10:00:00Z")
class EventApplicationTimeTest {

    private static final LocalDate PINNED_TODAY = LocalDate.of(2020, 5, 15);
    private static final Instant PINNED_NOW = Instant.parse("2020-05-15T10:00:00Z");

    private final MemberId memberId = new MemberId(UUID.randomUUID());

    private static Event.RegisterCommand registerCommand() {
        return EventRegisterCommandBuilder.builder().siCardNumber("123456").build();
    }

    @Test
    @DisplayName("evaluates the registration deadline against the application date")
    void evaluatesRegistrationDeadlineAgainstApplicationDate() {
        Event openOnDeadlineDay = EventTestDataBuilder.anEvent()
                .withDate(PINNED_TODAY.plusDays(10))
                .withRegistrationDeadline(PINNED_TODAY)
                .buildPublished();
        Event closedSinceYesterday = EventTestDataBuilder.anEvent()
                .withDate(PINNED_TODAY.plusDays(10))
                .withRegistrationDeadline(PINNED_TODAY.minusDays(1))
                .buildPublished();

        assertThat(openOnDeadlineDay.areRegistrationsOpen()).isTrue();
        assertThat(closedSinceYesterday.areRegistrationsOpen()).isFalse();
    }

    @Test
    @DisplayName("registers a member while the application date is still before the deadline")
    void registersMemberAgainstApplicationDate() {
        Event event = EventTestDataBuilder.anEvent()
                .withDate(PINNED_TODAY.plusDays(10))
                .withRegistrationDeadline(PINNED_TODAY.plusDays(1))
                .buildPublished();

        event.registerMember(memberId, registerCommand());

        assertThat(event.findRegistration(memberId)).isPresent();
    }

    @Test
    @DisplayName("refuses registration once the application date is past the deadline")
    void refusesRegistrationPastDeadline() {
        Event event = EventTestDataBuilder.anEvent()
                .withDate(PINNED_TODAY.plusDays(10))
                .withRegistrationDeadline(PINNED_TODAY.minusDays(1))
                .buildPublished();

        assertThatThrownBy(() -> event.registerMember(memberId, registerCommand()))
                .isInstanceOf(RegistrationNotOpenException.class);
    }

    @Test
    @DisplayName("stamps the excuse with the application instant")
    void stampsExcuseWithApplicationInstant() {
        Event event = EventTestDataBuilder.anEvent()
                .withDate(PINNED_TODAY.plusDays(1))
                .withRegistrationDeadline(PINNED_TODAY.minusDays(2))
                .addRegistration(EventTestDataBuilder.aRegistration(memberId, SiCardNumber.of("123456")))
                .buildPublished();

        event.excuseRegistration(memberId, ExcuseReason.of("Nemoc"), PINNED_TODAY);

        assertThat(event.findRegistration(memberId).orElseThrow().excuse().excusedAt()).isEqualTo(PINNED_NOW);
    }

    @Test
    @DisplayName("stamps a new registration with the application instant")
    void stampsRegistrationWithApplicationInstant() {
        EventRegistration registration = EventRegistration.create(
                EventRegistrationCreateEventRegistrationBuilder.builder()
                        .memberId(memberId)
                        .siCardNumber(SiCardNumber.of("123456"))
                        .build());

        assertThat(registration.registeredAt()).isEqualTo(PINNED_NOW);
    }
}
