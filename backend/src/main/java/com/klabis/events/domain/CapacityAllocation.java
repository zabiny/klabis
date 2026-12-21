package com.klabis.events.domain;

import org.jmolecules.ddd.annotation.ValueObject;
import org.jspecify.annotations.Nullable;
import org.springframework.util.Assert;

import java.time.Instant;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Generic rule that distributes places of a {@link Capacity} among {@link ServiceRequest}s: requests are
 * ordered by the time of the request, ties by the registration time, then by the registration id (a stable
 * order); the first ones get a place, the following ones substitute positions, the rest none. An unlimited
 * capacity gives everybody a place.
 */
@ValueObject
public final class CapacityAllocation {

    /**
     * One request to allocate. The registration id and time are needed to order requests made at the same time.
     */
    record Entry(UUID registrationId, Instant registeredAt, ServiceRequest request) {

        Entry {
            Assert.notNull(registrationId, "registrationId is required");
            Assert.notNull(registeredAt, "registeredAt is required");
            Assert.notNull(request, "request is required");
        }
    }

    private static final Comparator<Entry> ORDER = Comparator
            .<Entry, Instant>comparing(entry -> entry.request().requestedAt())
            .thenComparing(Entry::registeredAt)
            .thenComparing(Entry::registrationId);

    private static final CapacityAllocation EMPTY = new CapacityAllocation(null, new LinkedHashMap<>());

    private final @Nullable Capacity capacity;
    private final Map<UUID, AllocationStatus> statuses;

    private CapacityAllocation(@Nullable Capacity capacity, Map<UUID, AllocationStatus> statuses) {
        this.capacity = capacity;
        this.statuses = statuses;
    }

    static CapacityAllocation empty() {
        return EMPTY;
    }

    static CapacityAllocation of(Capacity capacity, Collection<Entry> entries) {
        Assert.notNull(capacity, "capacity is required");
        List<Entry> ordered = entries.stream().sorted(ORDER).toList();
        Map<UUID, AllocationStatus> statuses = new LinkedHashMap<>();
        for (int position = 0; position < ordered.size(); position++) {
            statuses.put(ordered.get(position).registrationId(), statusAt(capacity, position));
        }
        return new CapacityAllocation(capacity, statuses);
    }

    /**
     * Requests ordered as usual against no places at all: nobody gets a place or a substitute position.
     */
    static CapacityAllocation withoutPlaces(Collection<Entry> entries) {
        Map<UUID, AllocationStatus> statuses = new LinkedHashMap<>();
        entries.stream().sorted(ORDER).forEach(entry -> statuses.put(entry.registrationId(), AllocationStatus.NONE));
        return new CapacityAllocation(null, statuses);
    }

    private static AllocationStatus statusAt(Capacity capacity, int position) {
        return switch (capacity) {
            case Capacity.Unlimited ignored -> AllocationStatus.PLACE;
            case Capacity.Limited limited -> statusAt(limited, position);
        };
    }

    private static AllocationStatus statusAt(Capacity.Limited capacity, int position) {
        if (position < capacity.places()) {
            return AllocationStatus.PLACE;
        }
        return switch (capacity.substitutes()) {
            case Substitutes.Unlimited ignored -> AllocationStatus.SUBSTITUTE;
            case Substitutes.Limited substitutes ->
                    position < capacity.places() + substitutes.count() ? AllocationStatus.SUBSTITUTE : AllocationStatus.NONE;
        };
    }

    public Capacity capacity() {
        return capacity == null ? Capacity.unlimited() : capacity;
    }

    public Optional<AllocationStatus> statusOf(UUID registrationId) {
        return Optional.ofNullable(statuses.get(registrationId));
    }

    /**
     * What a member would get by asking now, as if the request were appended at the end of the order.
     * Empty when there is nothing to tell: an empty allocation or an unlimited capacity.
     */
    public Optional<ServiceHint> prospectiveHint() {
        if (!(capacity instanceof Capacity.Limited limited)) {
            return Optional.empty();
        }
        return Optional.of(new ServiceHint(free(), statusAt(limited, statuses.size())));
    }

    /**
     * Registration ids in the order of allocation.
     */
    public List<UUID> order() {
        return List.copyOf(statuses.keySet());
    }

    public int placesTaken() {
        return count(AllocationStatus.PLACE);
    }

    public int substitutesWaiting() {
        return count(AllocationStatus.SUBSTITUTE);
    }

    /**
     * Requests in the allocation, whatever their status.
     */
    public int interested() {
        return statuses.size();
    }

    /**
     * Places still free; 0 with an unlimited capacity.
     */
    public int free() {
        return capacity instanceof Capacity.Limited limited ? Math.max(0, limited.places() - placesTaken()) : 0;
    }

    /**
     * Requests exceeding all places, never below 0; 0 with an unlimited capacity.
     */
    public int missing() {
        return capacity instanceof Capacity.Limited limited ? Math.max(0, interested() - limited.places()) : 0;
    }

    private int count(AllocationStatus status) {
        return (int) statuses.values().stream().filter(status::equals).count();
    }
}
