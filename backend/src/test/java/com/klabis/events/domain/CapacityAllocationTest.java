package com.klabis.events.domain;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("CapacityAllocation")
class CapacityAllocationTest {

    private static final Instant T0 = Instant.parse("2026-06-01T10:00:00Z");
    private static final UUID LOW_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID HIGH_ID = UUID.fromString("00000000-0000-0000-0000-000000000002");

    private static CapacityAllocation.Entry entry(UUID id, Instant registeredAt, Instant requestedAt) {
        return new CapacityAllocation.Entry(id, registeredAt, () -> requestedAt);
    }

    private static CapacityAllocation.Entry entryAt(UUID id, int minutes) {
        return entry(id, T0, T0.plusSeconds(minutes * 60L));
    }

    private static List<CapacityAllocation.Entry> fourInOrder(UUID a, UUID b, UUID c, UUID d) {
        return List.of(entryAt(d, 4), entryAt(b, 2), entryAt(a, 1), entryAt(c, 3));
    }

    @Test
    @DisplayName("gives places, then substitute positions, then none, in the order of requests")
    void ordersByRequestTime() {
        UUID a = UUID.randomUUID(), b = UUID.randomUUID(), c = UUID.randomUUID(), d = UUID.randomUUID();

        CapacityAllocation allocation = CapacityAllocation.of(
                Capacity.limited(2, Substitutes.limited(1)), fourInOrder(a, b, c, d));

        assertThat(allocation.order()).containsExactly(a, b, c, d);
        assertThat(allocation.statusOf(a)).contains(AllocationStatus.PLACE);
        assertThat(allocation.statusOf(b)).contains(AllocationStatus.PLACE);
        assertThat(allocation.statusOf(c)).contains(AllocationStatus.SUBSTITUTE);
        assertThat(allocation.statusOf(d)).contains(AllocationStatus.NONE);
        assertThat(allocation.placesTaken()).isEqualTo(2);
        assertThat(allocation.substitutesWaiting()).isEqualTo(1);
    }

    @Test
    @DisplayName("gives nobody a substitute position when there are no substitutes")
    void noSubstitutes() {
        UUID a = UUID.randomUUID(), b = UUID.randomUUID();

        CapacityAllocation allocation = CapacityAllocation.of(
                Capacity.limited(1, Substitutes.none()), List.of(entryAt(a, 1), entryAt(b, 2)));

        assertThat(allocation.statusOf(a)).contains(AllocationStatus.PLACE);
        assertThat(allocation.statusOf(b)).contains(AllocationStatus.NONE);
        assertThat(allocation.substitutesWaiting()).isZero();
    }

    @Test
    @DisplayName("makes everybody after the places a substitute when substitutes are unlimited")
    void unlimitedSubstitutes() {
        UUID a = UUID.randomUUID(), b = UUID.randomUUID(), c = UUID.randomUUID();

        CapacityAllocation allocation = CapacityAllocation.of(
                Capacity.limited(1, Substitutes.unlimited()), List.of(entryAt(a, 1), entryAt(b, 2), entryAt(c, 3)));

        assertThat(allocation.statusOf(b)).contains(AllocationStatus.SUBSTITUTE);
        assertThat(allocation.statusOf(c)).contains(AllocationStatus.SUBSTITUTE);
        assertThat(allocation.substitutesWaiting()).isEqualTo(2);
    }

    @Test
    @DisplayName("gives everybody a place when the capacity is unlimited")
    void unlimitedCapacity() {
        UUID a = UUID.randomUUID(), b = UUID.randomUUID(), c = UUID.randomUUID(), d = UUID.randomUUID();

        CapacityAllocation allocation = CapacityAllocation.of(Capacity.unlimited(), fourInOrder(a, b, c, d));

        assertThat(List.of(a, b, c, d)).allSatisfy(id -> assertThat(allocation.statusOf(id)).contains(AllocationStatus.PLACE));
        assertThat(allocation.placesTaken()).isEqualTo(4);
        assertThat(allocation.substitutesWaiting()).isZero();
    }

    @Test
    @DisplayName("breaks a tie of request time by registration time")
    void tieBrokenByRegistrationTime() {
        Instant requested = T0.plusSeconds(600);

        CapacityAllocation allocation = CapacityAllocation.of(Capacity.limited(1, Substitutes.none()), List.of(
                entry(LOW_ID, T0.plusSeconds(10), requested),
                entry(HIGH_ID, T0, requested)));

        assertThat(allocation.order()).containsExactly(HIGH_ID, LOW_ID);
    }

    @Test
    @DisplayName("breaks a tie of request and registration time by registration id")
    void tieBrokenById() {
        CapacityAllocation allocation = CapacityAllocation.of(Capacity.limited(1, Substitutes.none()), List.of(
                entry(HIGH_ID, T0, T0),
                entry(LOW_ID, T0, T0)));

        assertThat(allocation.order()).containsExactly(LOW_ID, HIGH_ID);
        assertThat(allocation.statusOf(LOW_ID)).contains(AllocationStatus.PLACE);
        assertThat(allocation.statusOf(HIGH_ID)).contains(AllocationStatus.NONE);
    }

    @Test
    @DisplayName("has no status for a registration that is not in the order")
    void unknownRegistration() {
        CapacityAllocation allocation = CapacityAllocation.of(Capacity.unlimited(), List.of(entryAt(LOW_ID, 1)));

        assertThat(allocation.statusOf(HIGH_ID)).isEmpty();
    }

    @Test
    @DisplayName("is empty without requests")
    void empty() {
        assertThat(CapacityAllocation.of(Capacity.limited(2, Substitutes.none()), List.of()).placesTaken()).isZero();
        assertThat(CapacityAllocation.empty().order()).isEmpty();
        assertThat(CapacityAllocation.empty().substitutesWaiting()).isZero();
    }

    @Test
    @DisplayName("requires capacity and complete entries")
    void requiredInput() {
        assertThatThrownBy(() -> CapacityAllocation.of(null, List.of())).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new CapacityAllocation.Entry(null, T0, () -> T0)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new CapacityAllocation.Entry(LOW_ID, null, () -> T0)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new CapacityAllocation.Entry(LOW_ID, T0, null)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("hints the free places and a place while the capacity is not used up")
    void hintsFreePlaces() {
        CapacityAllocation allocation = CapacityAllocation.of(
                Capacity.limited(3, Substitutes.limited(1)), List.of(entryAt(UUID.randomUUID(), 1)));

        assertThat(allocation.prospectiveHint()).contains(new ServiceHint(2, AllocationStatus.PLACE));
    }

    @Test
    @DisplayName("hints a substitute position when the places are used up and substitutes remain")
    void hintsSubstitute() {
        CapacityAllocation allocation = CapacityAllocation.of(
                Capacity.limited(1, Substitutes.limited(2)), List.of(entryAt(UUID.randomUUID(), 1), entryAt(UUID.randomUUID(), 2)));

        assertThat(allocation.prospectiveHint()).contains(new ServiceHint(0, AllocationStatus.SUBSTITUTE));
    }

    @Test
    @DisplayName("hints no capacity when places and substitutes are used up")
    void hintsNone() {
        CapacityAllocation allocation = CapacityAllocation.of(
                Capacity.limited(1, Substitutes.limited(1)), List.of(entryAt(UUID.randomUUID(), 1), entryAt(UUID.randomUUID(), 2)));

        assertThat(allocation.prospectiveHint()).contains(new ServiceHint(0, AllocationStatus.NONE));
    }

    @Test
    @DisplayName("hints a substitute position forever with unlimited substitutes")
    void hintsSubstituteWithUnlimitedSubstitutes() {
        CapacityAllocation allocation = CapacityAllocation.of(
                Capacity.limited(1, Substitutes.unlimited()),
                List.of(entryAt(UUID.randomUUID(), 1), entryAt(UUID.randomUUID(), 2), entryAt(UUID.randomUUID(), 3)));

        assertThat(allocation.prospectiveHint()).contains(new ServiceHint(0, AllocationStatus.SUBSTITUTE));
    }

    @Test
    @DisplayName("has no hint without a capacity limit or without an allocation")
    void hintsNothingWithoutLimit() {
        assertThat(CapacityAllocation.of(Capacity.unlimited(), List.of(entryAt(UUID.randomUUID(), 1))).prospectiveHint()).isEmpty();
        assertThat(CapacityAllocation.empty().prospectiveHint()).isEmpty();
    }

    @Test
    @DisplayName("reports free places and missing places against a limited capacity")
    void freeAndMissing() {
        UUID a = UUID.randomUUID(), b = UUID.randomUUID(), c = UUID.randomUUID();

        CapacityAllocation spare = CapacityAllocation.of(Capacity.limited(5, Substitutes.none()), List.of(entryAt(a, 1)));
        CapacityAllocation over = CapacityAllocation.of(
                Capacity.limited(1, Substitutes.limited(1)), List.of(entryAt(a, 1), entryAt(b, 2), entryAt(c, 3)));

        assertThat(spare.free()).isEqualTo(4);
        assertThat(spare.missing()).isZero();
        assertThat(over.free()).isZero();
        assertThat(over.missing()).isEqualTo(2);
        assertThat(over.interested()).isEqualTo(3);
    }

    @Test
    @DisplayName("has no free and no missing places with an unlimited capacity or without an allocation")
    void freeAndMissingWithoutLimit() {
        CapacityAllocation unlimited = CapacityAllocation.of(Capacity.unlimited(), List.of(entryAt(UUID.randomUUID(), 1)));

        assertThat(unlimited.free()).isZero();
        assertThat(unlimited.missing()).isZero();
        assertThat(CapacityAllocation.empty().free()).isZero();
        assertThat(CapacityAllocation.empty().missing()).isZero();
        assertThat(CapacityAllocation.empty().interested()).isZero();
    }
}
