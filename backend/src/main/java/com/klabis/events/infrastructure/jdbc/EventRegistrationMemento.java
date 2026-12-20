package com.klabis.events.infrastructure.jdbc;

import com.klabis.events.EventCategoryId;
import com.klabis.events.domain.EventRegistration;
import com.klabis.events.domain.Excuse;
import com.klabis.events.domain.ExcuseReason;
import com.klabis.events.domain.EventRegistrationCreateEventRegistrationBuilder;
import com.klabis.events.domain.RegistrationNote;
import com.klabis.members.MemberId;
import com.klabis.events.domain.SiCardNumber;
import com.klabis.events.domain.CarId;
import com.klabis.events.domain.TransportRequest;
import com.klabis.events.domain.AccommodationRequest;
import org.springframework.data.relational.core.mapping.Column;
import org.springframework.data.relational.core.mapping.Table;
import org.springframework.util.Assert;

import java.time.Instant;
import java.util.UUID;

/**
 * Memento for EventRegistration entity persistence.
 * <p>
 * Represents a row in the event_registrations table as part of the Event aggregate.
 * This class handles the conversion between the domain EventRegistration entity
 * and the database representation.
 */
@Table(schema = "events", value = "event_registrations")
class EventRegistrationMemento {

    @Column("id")
    private UUID id;

    // event_id is managed by @MappedCollection in EventMemento
    // Spring Data JDBC automatically sets it

    @Column("member_id")
    private UUID memberId;

    @Column("si_card_number")
    private String siCardNumber;

    @Column("category_id")
    private UUID categoryId;

    @Column("registered_at")
    private Instant registeredAt;

    @Column("transport_requested_at")
    private Instant transportRequestedAt;

    @Column("transport_car_id")
    private UUID transportCarId;

    @Column("accommodation_requested_at")
    private Instant accommodationRequestedAt;

    @Column("wants_to_rent_si")
    private boolean wantsToRentSi;

    @Column("internal_note")
    private String internalNote;

    @Column("oris_note")
    private String orisNote;

    @Column("missing_in_oris")
    private boolean missingInOris;

    @Column("excuse_reason")
    private String excuseReason;

    @Column("excused_at")
    private Instant excusedAt;

    @Column("present")
    private boolean present;

    /**
     * Default constructor required by Spring Data JDBC.
     */
    protected EventRegistrationMemento() {
    }

    /**
     * Creates an EventRegistrationMemento from an EventRegistration entity.
     *
     * @param registration the EventRegistration entity to convert
     * @return a new EventRegistrationMemento
     */
    static EventRegistrationMemento from(EventRegistration registration) {
        Assert.notNull(registration, "EventRegistration must not be null");

        EventRegistrationMemento memento = new EventRegistrationMemento();
        memento.id = registration.id();
        memento.memberId = registration.memberId().uuid();
        memento.siCardNumber = registration.siCardNumber() != null ? registration.siCardNumber().value() : null;
        memento.wantsToRentSi = registration.wantsToRentSi();
        memento.categoryId = registration.categoryId() != null ? registration.categoryId().value() : null;
        memento.registeredAt = registration.registeredAt();
        memento.transportRequestedAt = registration.transportRequest().map(TransportRequest::requestedAt).orElse(null);
        memento.transportCarId = registration.transportRequest()
                .map(TransportRequest::carId).map(CarId::value).orElse(null);
        memento.accommodationRequestedAt = registration.accommodationRequest()
                .map(AccommodationRequest::requestedAt).orElse(null);
        memento.internalNote = RegistrationNote.textOrNull(registration.internalNote());
        memento.orisNote = RegistrationNote.textOrNull(registration.orisNote());
        memento.missingInOris = registration.missingInOris();
        memento.excuseReason = registration.excuse() != null ? registration.excuse().reason().value() : null;
        memento.excusedAt = registration.excuse() != null ? registration.excuse().excusedAt() : null;
        memento.present = registration.present();

        return memento;
    }

    /**
     * Converts this EventRegistrationMemento to an EventRegistration entity.
     *
     * @return a reconstituted EventRegistration entity
     */
    EventRegistration toEventRegistration() {
        return EventRegistration.reconstruct(this.id, this.registeredAt,
                EventRegistrationCreateEventRegistrationBuilder.builder()
                        .memberId(new MemberId(this.memberId))
                        .siCardNumber(this.siCardNumber != null ? new SiCardNumber(this.siCardNumber) : null)
                        .wantsToRentSi(this.wantsToRentSi)
                        .categoryId(this.categoryId != null ? new EventCategoryId(this.categoryId) : null)
                        .internalNote(RegistrationNote.ofNullable(this.internalNote))
                        .orisNote(RegistrationNote.ofNullable(this.orisNote))
                        .build(),
                this.transportRequestedAt != null ? new TransportRequest(this.transportRequestedAt,
                        this.transportCarId != null ? new CarId(this.transportCarId) : null) : null,
                this.accommodationRequestedAt != null ? new AccommodationRequest(this.accommodationRequestedAt) : null,
                this.missingInOris,
                this.excuseReason != null ? new Excuse(ExcuseReason.of(this.excuseReason), this.excusedAt) : null,
                this.present);
    }

    // Package-private getters for Spring Data JDBC
    UUID getId() {
        return id;
    }

    UUID getMemberId() {
        return memberId;
    }

    String getSiCardNumber() {
        return siCardNumber;
    }

    UUID getCategoryId() {
        return categoryId;
    }

    Instant getRegisteredAt() {
        return registeredAt;
    }

    Instant getTransportRequestedAt() {
        return transportRequestedAt;
    }

    Instant getAccommodationRequestedAt() {
        return accommodationRequestedAt;
    }

    boolean isWantsToRentSi() {
        return wantsToRentSi;
    }

    boolean isMissingInOris() {
        return missingInOris;
    }

    String getExcuseReason() {
        return excuseReason;
    }

    Instant getExcusedAt() {
        return excusedAt;
    }

    boolean isPresent() {
        return present;
    }
}
