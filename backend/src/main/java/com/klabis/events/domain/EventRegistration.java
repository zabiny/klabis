package com.klabis.events.domain;

import com.klabis.common.ApplicationClock;
import com.klabis.events.EventCategoryId;
import com.klabis.members.MemberId;
import io.soabase.recordbuilder.core.RecordBuilder;
import org.jmolecules.ddd.annotation.Association;
import org.jmolecules.ddd.annotation.ValueObject;

import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Value Object representing a member's registration for an event.
 * <p>
 * This represents the association between a member and an event,
 * capturing the SI card number they will use for the event.
 * <p>
 * Business rules:
 * - Each registration has a unique ID
 * - memberId is required; siCardNumber is optional (the event's SI policy decides when it is needed)
 * - Registration timestamp is automatically set at creation
 * - Equality is based solely on registration ID
 */
@ValueObject
public class EventRegistration {

    @RecordBuilder
    public record CreateEventRegistration(
            MemberId memberId,
            SiCardNumber siCardNumber,
            EventCategoryId categoryId,
            boolean wantsSharedTransport,
            boolean wantsSharedAccommodation,
            RegistrationNote internalNote,
            RegistrationNote orisNote,
            boolean wantsToRentSi
    ) {}

    private final UUID id;
    @Association
    private final MemberId memberId;
    private final SiCardNumber siCardNumber;
    private final EventCategoryId categoryId;
    private final Instant registeredAt;
    @Nullable
    private final TransportRequest transportRequest;
    @Nullable
    private final AccommodationRequest accommodationRequest;
    private final RegistrationNote internalNote;
    private final RegistrationNote orisNote;
    private final boolean wantsToRentSi;
    private final boolean missingInOris;
    private final Excuse excuse;
    private final boolean present;

    /**
     * Private constructor for creating EventRegistration instances.
     *
     * @param id           unique registration identifier
     * @param memberId     member's user ID
     * @param siCardNumber SI card number for this registration; absent when the member gave none
     * @param categoryId   selected race category id (may be null when event has no categories, or orphaned
     *                     when the category was later removed from the event)
     * @param registeredAt timestamp when registration was created
     */
    private EventRegistration(UUID id, MemberId memberId, SiCardNumber siCardNumber, EventCategoryId categoryId,
                              Instant registeredAt, @Nullable TransportRequest transportRequest,
                              @Nullable AccommodationRequest accommodationRequest, RegistrationNote internalNote, RegistrationNote orisNote,
                              boolean wantsToRentSi, boolean missingInOris, Excuse excuse, boolean present) {
        this.id = id;
        this.memberId = memberId;
        this.siCardNumber = siCardNumber;
        this.categoryId = categoryId;
        this.registeredAt = registeredAt;
        this.transportRequest = transportRequest;
        this.accommodationRequest = accommodationRequest;
        this.internalNote = internalNote;
        this.orisNote = orisNote;
        this.wantsToRentSi = wantsToRentSi;
        this.missingInOris = missingInOris;
        this.excuse = excuse;
        this.present = present;
    }

    /**
     * Static factory method to create a new EventRegistration.
     * <p>
     * Generates a unique ID and sets the registration timestamp automatically.
     *
     * @param command creation command with memberId (required) and optional siCardNumber
     * @return new EventRegistration instance
     * @throws IllegalArgumentException if validation fails
     */
    public static EventRegistration create(CreateEventRegistration command) {
        return create(command, null);
    }

    /**
     * @param registeredAt registration time to keep (e.g. taken over from ORIS); {@code null} means now
     */
    public static EventRegistration create(CreateEventRegistration command, Instant registeredAt) {
        if (command.memberId() == null) {
            throw new IllegalArgumentException("memberId is required");
        }

        Instant registrationTime = registeredAt != null ? registeredAt : ApplicationClock.instant();
        return new EventRegistration(
                UUID.randomUUID(),
                command.memberId(),
                command.siCardNumber(),
                command.categoryId(),
                registrationTime,
                command.wantsSharedTransport() ? new TransportRequest(registrationTime) : null,
                command.wantsSharedAccommodation() ? new AccommodationRequest(registrationTime) : null,
                command.internalNote(),
                command.orisNote(),
                command.wantsToRentSi(),
                false,
                null,
                false
        );
    }

    /**
     * Factory method for reconstructing EventRegistration from persistence layer.
     * <p>
     * This bypasses validation since the data was already validated when originally stored.
     * The transport request is not derived from {@code data}: the overloads without one reconstruct a registration
     * that did not ask for transport.
     */
    public static EventRegistration reconstruct(UUID id, Instant registeredAt, CreateEventRegistration data,
                                                boolean missingInOris) {
        return reconstruct(id, registeredAt, data, missingInOris, null, false);
    }

    public static EventRegistration reconstruct(UUID id, Instant registeredAt, CreateEventRegistration data,
                                                boolean missingInOris, Excuse excuse, boolean present) {
        return reconstruct(id, registeredAt, data, null, missingInOris, excuse, present);
    }

    /**
     * The accommodation request is derived from {@code data}: a registration that wanted accommodation asked at the
     * registration time. Persistence passes the stored request through the overload below.
     */
    public static EventRegistration reconstruct(UUID id, Instant registeredAt, CreateEventRegistration data,
                                                @Nullable TransportRequest transportRequest, boolean missingInOris,
                                                Excuse excuse, boolean present) {
        return reconstruct(id, registeredAt, data, transportRequest,
                data.wantsSharedAccommodation() ? new AccommodationRequest(registeredAt) : null,
                missingInOris, excuse, present);
    }

    public static EventRegistration reconstruct(UUID id, Instant registeredAt, CreateEventRegistration data,
                                                @Nullable TransportRequest transportRequest,
                                                @Nullable AccommodationRequest accommodationRequest,
                                                boolean missingInOris, Excuse excuse, boolean present) {
        return new EventRegistration(id, data.memberId(), data.siCardNumber(), data.categoryId(), registeredAt,
                transportRequest, accommodationRequest, data.internalNote(), data.orisNote(),
                data.wantsToRentSi(), missingInOris, excuse, present);
    }

    /**
     * A shared-service request keeps its time while the saved choice does not change; choosing the service starts a
     * new request now, so re-requesting goes to the end of the order.
     */
    public EventRegistration withChanges(Event.EditRegistrationCommand changes) {
        return copy(changes.siCardNumber(), changes.categoryId(), transportRequestAfter(changes.wantsSharedTransport()),
                accommodationRequestAfter(changes.wantsSharedAccommodation()), changes.internalNote(), changes.orisNote(),
                changes.wantsToRentSi(), this.missingInOris);
    }

    private @Nullable TransportRequest transportRequestAfter(boolean wantsSharedTransport) {
        if (!wantsSharedTransport) {
            return null;
        }
        return transportRequest != null ? transportRequest : TransportRequest.now();
    }

    private @Nullable AccommodationRequest accommodationRequestAfter(boolean wantsSharedAccommodation) {
        if (!wantsSharedAccommodation) {
            return null;
        }
        return accommodationRequest != null ? accommodationRequest : AccommodationRequest.now();
    }

    /**
     * Takes values over from ORIS: clears the "missing in ORIS" mark, which {@link #withChanges} would keep.
     */
    EventRegistration withOrisValues(Event.EditRegistrationCommand changes) {
        return withChanges(changes).withMissingInOris(false);
    }

    EventRegistration withTransportRequest(@Nullable TransportRequest transportRequest) {
        return copy(siCardNumber, categoryId, transportRequest, accommodationRequest, internalNote, orisNote,
                wantsToRentSi, missingInOris);
    }

    EventRegistration markedMissingInOris() {
        return withMissingInOris(true);
    }

    private EventRegistration withMissingInOris(boolean missingInOris) {
        return copy(siCardNumber, categoryId, transportRequest, accommodationRequest, internalNote, orisNote,
                wantsToRentSi, missingInOris);
    }

    /**
     * An excused registration is never present, so the presence mark is dropped, and never seated in a car.
     */
    EventRegistration excused(Excuse excuse) {
        return new EventRegistration(id, memberId, siCardNumber, categoryId, registeredAt,
                transportRequest != null ? transportRequest.withoutCar() : null,
                accommodationRequest, internalNote, orisNote, wantsToRentSi, missingInOris, excuse, false);
    }

    /**
     * Shared-service requests start over at the moment the excuse is withdrawn, so the member goes to the end of the
     * order.
     */
    EventRegistration withoutExcuse() {
        return new EventRegistration(id, memberId, siCardNumber, categoryId, registeredAt,
                transportRequest != null ? TransportRequest.now() : null,
                accommodationRequest != null ? AccommodationRequest.now() : null,
                internalNote, orisNote, wantsToRentSi, missingInOris, null, present);
    }

    EventRegistration withPresence(boolean present) {
        return new EventRegistration(id, memberId, siCardNumber, categoryId, registeredAt, transportRequest,
                accommodationRequest, internalNote, orisNote, wantsToRentSi, missingInOris, excuse, present);
    }

    private EventRegistration copy(SiCardNumber siCardNumber, EventCategoryId categoryId,
                                   @Nullable TransportRequest transportRequest,
                                   @Nullable AccommodationRequest accommodationRequest, RegistrationNote internalNote,
                                   RegistrationNote orisNote, boolean wantsToRentSi, boolean missingInOris) {
        return new EventRegistration(id, memberId, siCardNumber, categoryId, registeredAt, transportRequest,
                accommodationRequest, internalNote, orisNote, wantsToRentSi, missingInOris, excuse, present);
    }

    // ========== Getters ==========

    public UUID id() {
        return id;
    }

    public MemberId memberId() {
        return memberId;
    }

    public SiCardNumber siCardNumber() {
        return siCardNumber;
    }

    public EventCategoryId categoryId() {
        return categoryId;
    }

    public Instant registeredAt() {
        return registeredAt;
    }

    public Optional<TransportRequest> transportRequest() {
        return Optional.ofNullable(transportRequest);
    }

    public boolean wantsSharedTransport() {
        return transportRequest != null;
    }

    public Optional<AccommodationRequest> accommodationRequest() {
        return Optional.ofNullable(accommodationRequest);
    }

    public boolean wantsSharedAccommodation() {
        return accommodationRequest != null;
    }

    public RegistrationNote internalNote() {
        return internalNote;
    }

    public RegistrationNote orisNote() {
        return orisNote;
    }

    public boolean wantsToRentSi() {
        return wantsToRentSi;
    }

    public boolean missingInOris() {
        return missingInOris;
    }

    public boolean isExcused() {
        return excuse != null;
    }

    public Excuse excuse() {
        return excuse;
    }

    public boolean present() {
        return present;
    }

    // ========== Object Methods ==========

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        EventRegistration that = (EventRegistration) o;
        return Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }

    @Override
    public String toString() {
        return "EventRegistration{" +
               "id=" + id +
               ", memberId=" + memberId +
               ", siCardNumber=" + siCardNumber +
               ", categoryId=" + categoryId +
               ", registeredAt=" + registeredAt +
               ", transportRequest=" + transportRequest +
               ", accommodationRequest=" + accommodationRequest +
               ", wantsToRentSi=" + wantsToRentSi +
               '}';
    }
}
