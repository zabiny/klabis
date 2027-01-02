package com.klabis.events.infrastructure.jdbc;

import com.klabis.common.domain.AuditMetadata;
import com.klabis.events.EventId;
import com.klabis.events.EventTypeId;
import com.klabis.members.MemberId;
import com.klabis.events.WebsiteUrl;
import com.klabis.events.domain.AccommodationOffer;
import com.klabis.events.domain.Capacity;
import com.klabis.events.domain.Event;
import com.klabis.events.EventCategory;
import com.klabis.events.domain.EventRanking;
import com.klabis.events.domain.EventStatus;
import com.klabis.common.domain.Money;
import com.klabis.events.domain.RegistrationDeadlines;
import com.klabis.events.domain.SiPolicy;
import com.klabis.events.domain.SiUsage;
import com.klabis.events.domain.TransportMode;
import com.klabis.events.domain.TransportOffer;
import org.springframework.data.annotation.*;
import org.springframework.data.domain.Persistable;
import org.springframework.data.relational.core.mapping.Column;
import org.springframework.data.relational.core.mapping.MappedCollection;
import org.springframework.data.relational.core.mapping.Table;
import org.springframework.util.Assert;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Currency;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Memento pattern implementation for Event aggregate persistence.
 * <p>
 * This class acts as a bridge between the pure domain {@link Event} entity
 * and Spring Data JDBC persistence. It contains:
 * <ul>
 *   <li>All JDBC annotations for persistence</li>
 *   <li>Flat primitive fields matching the database schema</li>
 *   <li>Conversion methods to/from Event</li>
 *   <li>Domain event delegation for Spring Modulith</li>
 * </ul>
 * <p>
 * The Event entity remains a pure domain object without Spring annotations,
 * while this memento handles all infrastructure concerns.
 */
@Table(schema = "events", value = "events")
class EventMemento implements Persistable<UUID> {

    @Id
    @Column("id")
    private UUID id;

    @Column("name")
    private String name;

    @Column("event_date")
    private LocalDate eventDate;

    @Column("location")
    private String location;

    @Column("member_info")
    private String memberInfo;

    @Column("organizer")
    private String organizer;

    @Column("website_url")
    private String websiteUrl;

    // Coordinators as ordered Map: key=position (insertion order), value=coordinator row
    @MappedCollection(idColumn = "event_id", keyColumn = "position")
    private Map<Integer, EventCoordinatorMemento> coordinators = new LinkedHashMap<>();

    @Column("status")
    private String status;

    @Column("registration_deadline")
    private LocalDate registrationDeadline;

    @Column("registration_deadline_2")
    private LocalDate registrationDeadline2;

    @Column("registration_deadline_3")
    private LocalDate registrationDeadline3;

    // Race categories are part of the aggregate; category id is the primary key, so renaming
    // a category (or leaving its id unchanged across an update) preserves its identity.
    @MappedCollection(idColumn = "event_id")
    private Set<EventCategoryMemento> categories = new HashSet<>();

    @Column("cancellation_reason")
    private String cancellationReason;

    @Column("event_type_id")
    private UUID eventTypeId;

    @Column("level_id")
    private Integer levelId;

    @Column("level_short_name")
    private String levelShortName;

    @Column("level_name")
    private String levelName;

    @Column("base_entry_fee_amount")
    private BigDecimal baseEntryFeeAmount;

    @Column("base_entry_fee_currency")
    private String baseEntryFeeCurrency;

    @Column("transport_mode")
    private String transportMode;

    @Column("bus_capacity")
    private Integer busCapacity;

    @Column("bus_substitutes")
    private Integer busSubstitutes;

    @Column("shared_accommodation_enabled")
    private boolean sharedAccommodationEnabled;

    @Column("accommodation_capacity")
    private Integer accommodationCapacity;

    @Column("accommodation_substitutes")
    private Integer accommodationSubstitutes;

    @Column("si_usage")
    private String siUsage;

    @Column("si_rental_allowed")
    private boolean siRentalAllowed;

    // Registrations are part of the aggregate
    // Using Set instead of List to avoid needing a position/key column
    @MappedCollection(idColumn = "event_id")
    private Set<EventRegistrationMemento> registrations = new HashSet<>();

    @MappedCollection(idColumn = "event_id")
    private Set<EventCarMemento> cars = new HashSet<>();

    // Audit fields
    @CreatedDate
    @Column("created_at")
    private Instant createdAt;

    @CreatedBy
    @Column("created_by")
    private String createdBy;

    @LastModifiedDate
    @Column("modified_at")
    private Instant lastModifiedAt;

    @LastModifiedBy
    @Column("modified_by")
    private String lastModifiedBy;

    @Version
    @Column("version")
    private Long version;

    // Transient reference to Event for domain event delegation
    @Transient
    private Event event;

    // Transient flag for Persistable<UUID>
    @Transient
    private boolean isNew = true;

    /**
     * Default constructor required by Spring Data JDBC.
     */
    protected EventMemento() {
    }

    /**
     * Creates an EventMemento from an Event entity (for save operations).
     *
     * @param event the Event entity to convert
     * @return a new EventMemento with all fields copied from the Event
     */
    static EventMemento from(Event event) {
        Assert.notNull(event, "Event must not be null");

        EventMemento memento = new EventMemento();

        copyBasicEventInfo(event, memento);
        copyRegistrations(event, memento);
        memento.cars = event.getCars().stream().map(EventCarMemento::from)
                .collect(java.util.stream.Collectors.toSet());
        copyAuditMetadata(event, memento);

        // Store reference for domain events
        memento.event = event;

        // Set isNew flag based on whether event has audit metadata
        // New events (no audit metadata yet) -> INSERT (isNew = true)
        // Existing events (have audit metadata) -> UPDATE (isNew = false)
        memento.isNew = (event.getAuditMetadata() == null);

        return memento;
    }

    /**
     * Copies basic event information from Event to memento.
     */
    private static void copyBasicEventInfo(Event event, EventMemento memento) {
        memento.id = event.getId() != null ? event.getId().value() : null;
        memento.name = event.getName();
        memento.eventDate = event.getEventDate();
        memento.location = event.getLocation();
        memento.memberInfo = event.getMemberInfo().orElse(null);
        memento.organizer = event.getOrganizer();
        memento.websiteUrl = event.getWebsiteUrl() != null ? event.getWebsiteUrl().value() : null;
        memento.coordinators = toCoordinatorMap(event.getCoordinators());
        RegistrationDeadlines rd = event.getRegistrationDeadlines();
        memento.registrationDeadline = rd.deadline1().orElse(null);
        memento.registrationDeadline2 = rd.deadline2().orElse(null);
        memento.registrationDeadline3 = rd.deadline3().orElse(null);
        memento.status = event.getStatus().name();
        memento.categories = event.getCategories().stream()
                .map(EventCategoryMemento::from)
                .collect(java.util.stream.Collectors.toSet());
        memento.cancellationReason = event.getCancellationReason().orElse(null);
        memento.eventTypeId = event.getEventTypeId().map(EventTypeId::value).orElse(null);

        EventRanking ranking = event.getRanking();
        if (ranking != null) {
            memento.levelId = ranking.levelId();
            memento.levelShortName = ranking.shortName();
            memento.levelName = ranking.name();
        }

        Money baseEntryFee = event.getBaseEntryFee();
        if (baseEntryFee != null) {
            memento.baseEntryFeeAmount = baseEntryFee.amount();
            memento.baseEntryFeeCurrency = baseEntryFee.currency().getCurrencyCode();
        }

        memento.transportMode = event.getTransportOffer().mode().name();
        memento.busCapacity = event.getTransportOffer().busCapacity().placesOrNull();
        memento.busSubstitutes = event.getTransportOffer().busCapacity().substitutesOrNull();
        memento.sharedAccommodationEnabled = event.isSharedAccommodationEnabled();
        memento.accommodationCapacity = event.accommodationOffer().capacity().placesOrNull();
        memento.accommodationSubstitutes = event.accommodationOffer().capacity().substitutesOrNull();
        memento.siUsage = event.getSiPolicy().usage().name();
        memento.siRentalAllowed = event.getSiPolicy().rentalAllowed();
    }

    /**
     * Copies event registrations from Event to memento.
     */
    private static void copyRegistrations(Event event, EventMemento memento) {
        memento.registrations = event.getRegistrations().stream()
                .map(EventRegistrationMemento::from)
                .collect(java.util.stream.Collectors.toSet());
    }

    /**
     * Copies audit metadata from Event to memento.
     */
    private static void copyAuditMetadata(Event event, EventMemento memento) {
        memento.createdAt = event.getCreatedAt();
        memento.createdBy = event.getCreatedBy();
        memento.lastModifiedAt = event.getLastModifiedAt();
        memento.lastModifiedBy = event.getLastModifiedBy();
        memento.version = event.getVersion();
    }

    /**
     * Converts this EventMemento to an Event entity (for load operations).
     *
     * @return a reconstituted Event entity
     */
    Event toEvent() {
        EventId eventId = new EventId(this.id);
        WebsiteUrl websiteUrlObj = this.websiteUrl != null ? new WebsiteUrl(this.websiteUrl) : null;
        // Reconstruct LinkedHashSet ordered by the position column (sort entries by key)
        LinkedHashSet<MemberId> coordinators = this.coordinators.entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .map(e -> e.getValue().toMemberId())
                .collect(java.util.stream.Collectors.toCollection(LinkedHashSet::new));
        EventStatus eventStatus = EventStatus.valueOf(this.status);

        List<EventCategory> categoriesList = this.categories.stream()
                .map(EventCategoryMemento::toEventCategory)
                .toList();

        RegistrationDeadlines deadlines = RegistrationDeadlines.of(
                this.registrationDeadline,
                this.registrationDeadline2,
                this.registrationDeadline3);

        EventTypeId eventTypeIdObj = this.eventTypeId != null ? new EventTypeId(this.eventTypeId) : null;

        EventRanking ranking = this.levelId != null
                ? EventRanking.of(this.levelId, this.levelShortName, this.levelName)
                : null;

        Money baseEntryFee = this.baseEntryFeeAmount != null
                ? Money.of(this.baseEntryFeeAmount, Currency.getInstance(this.baseEntryFeeCurrency))
                : null;

        return Event.reconstruct(
                eventId,
                this.name,
                this.eventDate,
                this.location,
                this.organizer,
                websiteUrlObj,
                coordinators,
                eventTypeIdObj,
                deadlines,
                eventStatus,
                this.cancellationReason,
                categoriesList,
                ranking,
                baseEntryFee,
                TransportOffer.of(TransportMode.valueOf(this.transportMode),
                        Capacity.ofNullable(this.busCapacity, this.busSubstitutes)),
                new AccommodationOffer(this.sharedAccommodationEnabled,
                        Capacity.ofNullable(this.accommodationCapacity, this.accommodationSubstitutes)),
                SiPolicy.of(SiUsage.valueOf(this.siUsage), this.siRentalAllowed),
                this.memberInfo,
                registrations.stream().map(EventRegistrationMemento::toEventRegistration).toList(),
                cars.stream().map(EventCarMemento::toCar).toList(),
                new AuditMetadata(
                        this.createdAt,
                        this.createdBy,
                        this.lastModifiedAt,
                        this.lastModifiedBy,
                        this.version)
        );
    }

    /**
     * Delegates domain events from the underlying Event entity.
     * This enables Spring Modulith's transactional outbox pattern for event publication.
     *
     * @return list of domain events to publish
     */
    @org.springframework.data.domain.DomainEvents
    List<Object> domainEvents() {
        return event != null ? event.getDomainEvents() : List.of();
    }

    /**
     * Clears domain events after publication.
     * Called by Spring Data after events have been published.
     */
    @org.springframework.data.domain.AfterDomainEventPublication
    void clearDomainEvents() {
        if (event != null) {
            event.clearDomainEvents();
        }
    }

    /**
     * Converts the ordered coordinator collection to a position-keyed map for persistence.
     * Position is zero-based and reflects the LinkedHashSet iteration (insertion) order.
     */
    private static Map<Integer, EventCoordinatorMemento> toCoordinatorMap(java.util.Collection<MemberId> coordinators) {
        Map<Integer, EventCoordinatorMemento> map = new LinkedHashMap<>();
        int position = 0;
        for (MemberId memberId : coordinators) {
            map.put(position++, EventCoordinatorMemento.of(memberId));
        }
        return map;
    }

    // Persistable<UUID> methods
    @Override
    public UUID getId() {
        return id;
    }

    @Override
    public boolean isNew() {
        return isNew;
    }

}
