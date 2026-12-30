package com.klabis.events.domain;

import com.klabis.events.EventTestDataBuilder;
import com.klabis.members.MemberId;
import com.klabis.events.EventId;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("TransportSeating")
class TransportSeatingTest {

    private static final Instant NOW = Instant.parse("2026-06-01T10:00:00Z");

    private static TransportSeating seating(Capacity capacity) {
        return new TransportSeating(CapacityAllocation.of(capacity, List.of()));
    }

    @Test
    @DisplayName("exposes the capacity, unlimited without a bus")
    void exposesCapacity() {
        assertThat(seating(Capacity.limited(3, Substitutes.none())).capacity())
                .isEqualTo(Capacity.limited(3, Substitutes.none()));
        assertThat(TransportSeating.empty().capacity()).isEqualTo(Capacity.unlimited());
    }

    @Nested
    @DisplayName("statuses and totals per mode")
    class StatusesAndTotals {

        private final Capacity bus = Capacity.limited(1, Substitutes.limited(1));

        private EventRegistration wanting(int minutesAfterStart) {
            return EventTestDataBuilder.aRegistrationRequestingTransport(new MemberId(UUID.randomUUID()),
                    NOW.plusSeconds(60L * minutesAfterStart));
        }

        private TransportSeating seating(TransportMode mode, Capacity capacity, EventRegistration... registrations) {
            return new EventTransport(new EventId(UUID.randomUUID()), TransportOffer.of(mode, capacity))
                    .seating(List.of(registrations));
        }

        @Test
        @DisplayName("CLUB_BUS gives bus statuses and counts the seats")
        void clubBus() {
            EventRegistration a = wanting(0), b = wanting(1), c = wanting(2);

            TransportSeating seating = seating(TransportMode.CLUB_BUS, bus, a, b, c);

            assertThat(seating.statusOf(a.id())).contains(AllocationStatus.PLACE);
            assertThat(seating.statusOf(b.id())).contains(AllocationStatus.SUBSTITUTE);
            assertThat(seating.statusOf(c.id())).contains(AllocationStatus.NONE);
            assertThat(seating.totals()).isEqualTo(new ServiceTotals(1, 1, 1, 3, 0, 2));
        }

        @Test
        @DisplayName("COMBINED behaves as CLUB_BUS without cars")
        void combined() {
            EventRegistration a = wanting(0), b = wanting(1);

            TransportSeating seating = seating(TransportMode.COMBINED, bus, a, b);

            assertThat(seating.statusOf(a.id())).contains(AllocationStatus.PLACE);
            assertThat(seating.statusOf(b.id())).contains(AllocationStatus.SUBSTITUTE);
            assertThat(seating.totals()).isEqualTo(new ServiceTotals(1, 1, 1, 2, 0, 1));
        }

        @Test
        @DisplayName("CARPOOL leaves every member who wants transport not seated and has no seats")
        void carpool() {
            EventRegistration a = wanting(0), b = wanting(1);

            TransportSeating seating = seating(TransportMode.CARPOOL, bus, a, b);

            assertThat(seating.statusOf(a.id())).contains(AllocationStatus.NONE);
            assertThat(seating.statusOf(b.id())).contains(AllocationStatus.NONE);
            assertThat(seating.totals()).isEqualTo(new ServiceTotals(0, 0, 0, 2, 0, 2));
        }

        @Test
        @DisplayName("CARPOOL without anybody has zero seats of zero")
        void carpoolWithoutMembers() {
            assertThat(seating(TransportMode.CARPOOL, Capacity.unlimited()).totals())
                    .isEqualTo(new ServiceTotals(0, 0, 0, 0, 0, 0));
        }

        @Test
        @DisplayName("an unlimited bus misses no seats and seats everybody")
        void unlimitedBus() {
            EventRegistration a = wanting(0), b = wanting(1);

            TransportSeating seating = seating(TransportMode.COMBINED, Capacity.unlimited(), a, b);

            assertThat(seating.statusOf(a.id())).contains(AllocationStatus.PLACE);
            assertThat(seating.totals()).isEqualTo(new ServiceTotals(2, null, 0, 2, null, 0));
        }

        @Test
        @DisplayName("excused members and members without a request are not listed")
        void excludesExcusedAndNotWanting() {
            EventRegistration excused = EventTestDataBuilder.aRegistrationRequestingTransport(
                    new MemberId(UUID.randomUUID()), NOW, new Excuse(ExcuseReason.of("Nemoc"), NOW));
            EventRegistration notWanting = EventTestDataBuilder.aRegistration(new MemberId(UUID.randomUUID()),
                    SiCardNumber.of("1234"), null, NOW);

            TransportSeating seating = seating(TransportMode.CARPOOL, Capacity.unlimited(), excused, notWanting);

            assertThat(seating.statusOf(excused.id())).isEmpty();
            assertThat(seating.statusOf(notWanting.id())).isEmpty();
            assertThat(seating.totals().missing()).isZero();
        }

        @Test
        @DisplayName("without transport there is nothing to list")
        void noTransport() {
            EventRegistration a = wanting(0);

            TransportSeating seating = seating(TransportMode.NONE, bus, a);

            assertThat(seating.statusOf(a.id())).isEmpty();
            assertThat(seating.totals()).isEqualTo(new ServiceTotals(0, 0, 0, 0, 0, 0));
        }
    }
}
