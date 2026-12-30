package com.klabis.events.domain;

import com.klabis.common.domain.Money;
import com.klabis.common.ApplicationClock;
import com.klabis.common.domain.AuditMetadata;
import com.klabis.common.domain.KlabisAggregateRoot;
import com.klabis.common.exceptions.BusinessRuleViolationException;
import com.klabis.common.users.UserId;
import org.jspecify.annotations.Nullable;
import com.klabis.events.*;
import com.klabis.members.MemberId;
import io.soabase.recordbuilder.core.RecordBuilder;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.hibernate.validator.constraints.URL;
import org.jmolecules.ddd.annotation.AggregateRoot;
import org.jmolecules.ddd.annotation.Association;
import org.jmolecules.ddd.annotation.Identity;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.util.StringUtils;
/**
 * Event aggregate root.
 * <p>
 * Represents an orienteering event with details about name, date, location, and coordinator.
 * This is the aggregate root for the Events bounded context.
 * <p>
 * Business invariants:
 * - Name, event date, and organizer are required
 * - Location is optional; null means the location is not known
 * - Website URL and event coordinator are optional
 * - Events start in DRAFT status
 * - Status transitions follow defined lifecycle rules
 * - Updates only allowed in DRAFT and ACTIVE status
 *
 * <p>Persistence:
 * - This aggregate root is a pure domain object without Spring Data JDBC annotations
 * - ID is stored as UUID in database, exposed as EventId value object in domain
 * - Value objects are maintained as fields for domain logic
 * - Domain events are published via Spring Modulith's transactional outbox pattern
 */
@AggregateRoot
public class Event extends KlabisAggregateRoot<Event, EventId> {

    @Identity
    private final EventId id;

    // Event details
    private String name;
    private LocalDate eventDate;
    private String location;
    private String organizer;
    private WebsiteUrl websiteUrl;
    @Association
    private LinkedHashSet<MemberId> coordinators;
    @Association
    private EventTypeId eventTypeId;
    private RegistrationDeadlines registrationDeadlines;
    private EventStatus status;
    private String cancellationReason;
    private List<EventCategory> categories = new ArrayList<>();
    private EventRanking ranking;
    private Money baseEntryFee;
    private final EventTransport transport;
    private AccommodationOffer accommodation;
    private SiPolicy siPolicy;
    private String memberInfo;

    // Event registrations
    private final List<EventRegistration> registrations = new ArrayList<>();

    private CapacityState capacityBaseline = CapacityState.none();

    // ========== Nested Command Records ==========

    @RecordBuilder
    public record CreateEvent(
            @NotBlank(message = "Název akce je povinný")
            @Size(max = 100, message = "Název akce nesmí být delší než 100 znaků")
            String name,

            @NotNull(message = "Datum akce je povinné")
            LocalDate eventDate,

            @Size(max = 100, message = "Místo konání nesmí být delší než 100 znaků")
            String location,

            @NotBlank(message = "Pořadatel akce je povinný")
            @Size(max = 10, message = "Zkratka pořadatele nesmí být delší než 10 znaků")
            String organizer,

            @URL(message = "Adresa webu musí být platná")
            String websiteUrl,

            LinkedHashSet<MemberId> coordinators,
            EventTypeId eventTypeId,
            RegistrationDeadlines registrationDeadlines,
            List<EventCategory> categories,
            @Nullable TransportOffer transportOffer,
            Boolean sharedAccommodationEnabled,
            @Nullable Capacity accommodationCapacity,
            SiPolicy siPolicy,

            @Size(max = 2000, message = "Informace pro členy nesmí být delší než 2000 znaků")
            String memberInfo,
            @Nullable Money baseEntryFee
    ) {
        public CreateEvent(String name, LocalDate eventDate, String location, String organizer, String websiteUrl,
                           LinkedHashSet<MemberId> coordinators, EventTypeId eventTypeId,
                           RegistrationDeadlines registrationDeadlines, List<EventCategory> categories) {
            this(name, eventDate, location, organizer, websiteUrl, coordinators, eventTypeId, registrationDeadlines,
                    categories, null, false, null, null, null, null);
        }
    }

    @RecordBuilder
    public record UpdateEvent(
            @NotBlank(message = "Název akce je povinný")
            @Size(max = 100, message = "Název akce nesmí být delší než 100 znaků")
            String name,

            @NotNull(message = "Datum akce je povinné")
            LocalDate eventDate,

            @Size(max = 100, message = "Místo konání nesmí být delší než 100 znaků")
            String location,

            @NotBlank(message = "Pořadatel akce je povinný")
            @Size(max = 10, message = "Zkratka pořadatele nesmí být delší než 10 znaků")
            String organizer,

            @URL(message = "Adresa webu musí být platná")
            String websiteUrl,

            LinkedHashSet<MemberId> coordinators,
            EventTypeId eventTypeId,

            RegistrationDeadlines registrationDeadlines,
            List<EventCategoryUpdate> categoryChanges,
            EventRanking ranking,
            Money baseEntryFee,
            @Nullable TransportOffer transportOffer,
            Boolean sharedAccommodationEnabled,
            @Nullable Capacity accommodationCapacity,
            SiPolicy siPolicy,

            @Size(max = 2000, message = "Informace pro členy nesmí být delší než 2000 znaků")
            String memberInfo
    ) {
        public static UpdateEvent from(Event event) {
            return new UpdateEvent(
                    event.name,
                    event.eventDate,
                    event.location,
                    event.organizer,
                    event.websiteUrl != null ? event.websiteUrl.value() : null,
                    new LinkedHashSet<>(event.coordinators),
                    event.eventTypeId,
                    event.registrationDeadlines,
                    event.categories.stream()
                            .map(c -> new EventCategoryUpdate(c.id(), c.name(), c.feeOverride()))
                            .toList(),
                    event.ranking,
                    event.baseEntryFee,
                    event.transport.offer(),
                    event.accommodation.enabled(),
                    event.accommodation.capacity(),
                    event.siPolicy,
                    event.memberInfo
            );
        }
    }

    @RecordBuilder
    public record CreateEventFromOris(
            String name,
            LocalDate eventDate,
            String location,
            String organizer,
            WebsiteUrl websiteUrl,
            RegistrationDeadlines registrationDeadlines,
            List<EventCategory> categories,
            EventRanking ranking,
            Money baseEntryFee
    ) {
    }

    @RecordBuilder
    public record RegisterCommand(
            String siCardNumber,
            EventCategoryId categoryId,
            boolean wantsSharedTransport,
            boolean wantsSharedAccommodation,
            RegistrationNote internalNote,
            RegistrationNote orisNote,
            boolean wantsToRentSi,
            @Nullable CarSeats offeredCarSeats
    ) {
        public RegisterCommand(String siCardNumber, EventCategoryId categoryId, boolean wantsSharedTransport,
                               boolean wantsSharedAccommodation, RegistrationNote internalNote,
                               RegistrationNote orisNote, boolean wantsToRentSi) {
            this(siCardNumber, categoryId, wantsSharedTransport, wantsSharedAccommodation, internalNote, orisNote,
                    wantsToRentSi, null);
        }
    }

    @RecordBuilder
    public record ImportCommand(
            @jakarta.validation.constraints.Positive(message = "ORIS ID akce musí být kladné číslo")
            int orisId
    ) {
    }

    @RecordBuilder
    public record UnregisterMember(
            MemberId memberId,
            @Nullable UserId actor,
            @Nullable String reason
    ) {
        public UnregisterMember(MemberId memberId) {
            this(memberId, null, null);
        }
    }

    @RecordBuilder
    public record SyncFromOris(
            String name,
            LocalDate eventDate,
            String location,
            String organizer,
            WebsiteUrl websiteUrl,
            RegistrationDeadlines registrationDeadlines,
            List<EventCategory> categories,
            EventRanking ranking,
            Money baseEntryFee
    ) {
    }

    @RecordBuilder
    public record SyncRegistrationFromOris(
            String categoryOrisId,
            SiCardNumber siCardNumber,
            boolean wantsToRentSi,
            RegistrationNote orisNote,
            Instant registeredAt
    ) {}

    @RecordBuilder
    public record CancelEvent(
            @Size(max = 500, message = "Důvod zrušení nesmí být delší než 500 znaků")
            String cancellationReason
    ) {
        public CancelEvent {
            if (cancellationReason != null && cancellationReason.length() > 500) {
                throw new IllegalArgumentException("Cancellation reason must not exceed 500 characters");
            }
        }

        public static CancelEvent withoutReason() {
            return new CancelEvent(null);
        }

        public Optional<String> reason() {
            return Optional.ofNullable(cancellationReason);
        }
    }

    @RecordBuilder
    public record EditRegistrationCommand(
            SiCardNumber siCardNumber,
            EventCategoryId categoryId,
            boolean wantsSharedTransport,
            boolean wantsSharedAccommodation,
            RegistrationNote internalNote,
            RegistrationNote orisNote,
            boolean wantsToRentSi,
            @Nullable CarSeats offeredCarSeats
    ) {
        public EditRegistrationCommand(SiCardNumber siCardNumber, EventCategoryId categoryId,
                                       boolean wantsSharedTransport, boolean wantsSharedAccommodation,
                                       RegistrationNote internalNote, RegistrationNote orisNote,
                                       boolean wantsToRentSi) {
            this(siCardNumber, categoryId, wantsSharedTransport, wantsSharedAccommodation, internalNote, orisNote,
                    wantsToRentSi, null);
        }
    }

    /**
     * Private constructor for creating new Event instances.
     * <p>
     * This constructor is used by the static factory methods (create, reconstruct)
     * to ensure business invariants are validated during construction.
     */
    private Event(
            EventId id,
            String name,
            LocalDate eventDate,
            String location,
            String organizer,
            WebsiteUrl websiteUrl,
            LinkedHashSet<MemberId> coordinators,
            EventTypeId eventTypeId,
            RegistrationDeadlines registrationDeadlines,
            EventStatus status,
            String cancellationReason,
            List<EventCategory> categories,
            EventRanking ranking,
            Money baseEntryFee,
            TransportOffer transportOffer,
            AccommodationOffer accommodationOffer,
            SiPolicy siPolicy,
            String memberInfo,
            AuditMetadata auditMetadata) {

        this.id = id;
        this.name = name;
        this.eventDate = eventDate;
        this.location = location;
        this.organizer = organizer;
        this.websiteUrl = websiteUrl;
        this.coordinators = coordinators != null ? new LinkedHashSet<>(coordinators) : new LinkedHashSet<>();
        this.eventTypeId = eventTypeId;
        this.registrationDeadlines = registrationDeadlines != null ? registrationDeadlines : RegistrationDeadlines.none();
        this.status = status;
        this.cancellationReason = cancellationReason;
        this.categories = categories != null ? new ArrayList<>(categories) : new ArrayList<>();
        this.ranking = ranking;
        this.baseEntryFee = baseEntryFee;
        this.transport = new EventTransport(id, transportOffer);
        this.accommodation = accommodationOffer;
        this.siPolicy = siPolicy;
        this.memberInfo = StringUtils.hasText(memberInfo) ? memberInfo : null;
        updateAuditMetadata(auditMetadata);
    }

    /**
     * Factory method for reconstructing Event from persistence layer.
     * This bypasses validation since the data was already validated when originally stored.
     * <p>
     * This method is public only for infrastructure/persistence layer usage.
     * Use {@link #create(CreateEvent)} for creating new events.
     *
     * @param id                 event's unique identifier
     * @param name               event name
     * @param eventDate          event date
     * @param location           event location
     * @param organizer          event organizer
     * @param websiteUrl         event website URL (may be null)
     * @param coordinators       event coordinators (may be empty)
     * @param status             event status
     * @return reconstructed Event instance
     */
    public static Event reconstruct(
            EventId id,
            String name,
            LocalDate eventDate,
            String location,
            String organizer,
            WebsiteUrl websiteUrl,
            LinkedHashSet<MemberId> coordinators,
            EventTypeId eventTypeId,
            RegistrationDeadlines registrationDeadlines,
            EventStatus status,
            String cancellationReason,
            List<EventCategory> categories,
            EventRanking ranking,
            Money baseEntryFee,
            TransportOffer transportOffer,
            AccommodationOffer accommodationOffer,
            SiPolicy siPolicy,
            String memberInfo,
            List<EventRegistration> registrations,
            AuditMetadata auditMetadata) {
        return reconstruct(id, name, eventDate, location, organizer, websiteUrl, coordinators, eventTypeId,
                registrationDeadlines, status, cancellationReason, categories, ranking, baseEntryFee, transportOffer,
                accommodationOffer, siPolicy, memberInfo, registrations, List.of(), auditMetadata);
    }

    public static Event reconstruct(
            EventId id,
            String name,
            LocalDate eventDate,
            String location,
            String organizer,
            WebsiteUrl websiteUrl,
            LinkedHashSet<MemberId> coordinators,
            EventTypeId eventTypeId,
            RegistrationDeadlines registrationDeadlines,
            EventStatus status,
            String cancellationReason,
            List<EventCategory> categories,
            EventRanking ranking,
            Money baseEntryFee,
            TransportOffer transportOffer,
            AccommodationOffer accommodationOffer,
            SiPolicy siPolicy,
            String memberInfo,
            List<EventRegistration> registrations,
            List<Car> cars,
            AuditMetadata auditMetadata) {

        Event event = new Event(
                id,
                name,
                eventDate,
                location,
                organizer,
                websiteUrl,
                coordinators,
                eventTypeId,
                registrationDeadlines,
                status,
                cancellationReason,
                categories,
                ranking,
                baseEntryFee,
                transportOffer,
                accommodationOffer,
                siPolicy,
                memberInfo,
                auditMetadata
        );
        event.registrations.addAll(registrations);
        event.transport.restoreCars(cars);
        event.capacityBaseline = event.capacityState();
        return event;
    }

    /**
     * Static factory method to create a new Event.
     * <p>
     * Creates a new event in DRAFT status with a generated ID.
     * The event must be published using {@link #publish()} to make it ACTIVE.
     *
     * @param command event creation command with all required and optional fields
     * @return new Event instance in DRAFT status
     * @throws IllegalArgumentException if business rules are violated
     */
    public static Event create(CreateEvent command) {
        validateName(command.name());
        validateEventDate(command.eventDate());
        validateOrganizer(command.organizer());
        RegistrationDeadlines deadlines = command.registrationDeadlines() != null
                ? command.registrationDeadlines() : RegistrationDeadlines.none();
        validateDeadlinesAgainstEventDate(deadlines, command.eventDate());
        validateCategories(command.categories());

        Event event = new Event(
                EventId.generate(),
                command.name(),
                command.eventDate(),
                command.location(),
                command.organizer(),
                command.websiteUrl() != null ? WebsiteUrl.of(command.websiteUrl()) : null,
                command.coordinators(),
                command.eventTypeId(),
                deadlines,
                EventStatus.DRAFT,
                null,
                command.categories(),
                null,
                command.baseEntryFee(),
                orNone(command.transportOffer()),
                new AccommodationOffer(Boolean.TRUE.equals(command.sharedAccommodationEnabled()),
                        command.accommodationCapacity() != null ? command.accommodationCapacity() : Capacity.unlimited()),
                command.siPolicy() != null ? command.siPolicy() : SiPolicy.defaultPolicy(),
                command.memberInfo(),
                null
        );

        return event;
    }

    /**
     * Factory method to create an Event imported from ORIS.
     * <p>
     * Creates a new event in DRAFT status with data sourced from the ORIS orienteering system.
     *
     * @param command event creation command with all ORIS-sourced fields
     * @return new Event instance in DRAFT status
     */
    public static Event createFromOris(CreateEventFromOris command) {
        validateName(command.name());
        validateEventDate(command.eventDate());
        validateOrganizer(command.organizer());
        RegistrationDeadlines deadlines = command.registrationDeadlines() != null
                ? command.registrationDeadlines() : RegistrationDeadlines.none();
        validateDeadlinesAgainstEventDate(deadlines, command.eventDate());
        validateCategories(command.categories());

        Event event = new Event(
                EventId.generate(),
                command.name(),
                command.eventDate(),
                command.location(),
                command.organizer(),
                command.websiteUrl(),
                new LinkedHashSet<>(),
                null,
                deadlines,
                EventStatus.DRAFT,
                null,
                command.categories(),
                command.ranking(),
                command.baseEntryFee(),
                TransportOffer.none(),
                AccommodationOffer.none(),
                SiPolicy.defaultPolicy(),
                null,
                null
        );

        return event;
    }

    // ========== Validation Methods ==========

    private static TransportOffer orNone(@Nullable TransportOffer offer) {
        return offer != null ? offer : TransportOffer.none();
    }

    private static void validateName(String name) {
        if (name == null || name.trim().isBlank()) {
            throw new IllegalArgumentException("Event name is required");
        }
    }

    private static void validateEventDate(LocalDate eventDate) {
        if (eventDate == null) {
            throw new IllegalArgumentException("eventDate is required");
        }
    }

    private static void validateOrganizer(String organizer) {
        if (organizer == null || organizer.trim().isBlank()) {
            throw new IllegalArgumentException("Event organizer is required");
        }
    }

    private static void validateCategories(List<EventCategory> categories) {
        if (categories == null || categories.isEmpty()) {
            return;
        }
        Set<String> seenNames = new HashSet<>();
        Set<String> seenOrisIds = new HashSet<>();
        for (EventCategory category : categories) {
            if (!seenNames.add(category.name())) {
                throw new DuplicateCategoryNameException(category.name());
            }
            if (category.orisId() != null && !seenOrisIds.add(category.orisId())) {
                throw new DuplicateCategoryOrisIdException();
            }
        }
    }

    private static void validateDeadlinesAgainstEventDate(RegistrationDeadlines deadlines, LocalDate eventDate) {
        if (deadlines == null || eventDate == null) {
            return;
        }
        deadlines.last().ifPresent(last -> {
            if (last.isAfter(eventDate)) {
                throw new RegistrationDeadlineAfterEventDateException();
            }
        });
    }

    // ========== Getters ==========

    @Override
    public EventId getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public LocalDate getEventDate() {
        return eventDate;
    }

    public String getLocation() {
        return location;
    }

    public Optional<String> getMemberInfo() {
        return Optional.ofNullable(memberInfo);
    }

    public String getOrganizer() {
        return organizer;
    }

    public WebsiteUrl getWebsiteUrl() {
        return websiteUrl;
    }

    public Set<MemberId> getCoordinators() {
        return Collections.unmodifiableSet(coordinators);
    }

    public boolean isCoordinator(MemberId memberId) {
        return coordinators.contains(memberId);
    }

    public Optional<EventTypeId> getEventTypeId() {
        return Optional.ofNullable(eventTypeId);
    }

    public RegistrationDeadlines getRegistrationDeadlines() {
        return registrationDeadlines;
    }

    public EventStatus getStatus() {
        return status;
    }

    public List<EventCategory> getCategories() {
        return Collections.unmodifiableList(categories);
    }

    public Optional<String> getCancellationReason() {
        return Optional.ofNullable(cancellationReason);
    }

    public EventRanking getRanking() {
        return ranking;
    }

    public Money getBaseEntryFee() {
        return baseEntryFee;
    }

    public SiPolicy getSiPolicy() {
        return siPolicy;
    }

    public TransportOffer getTransportOffer() {
        return transport.offer();
    }

    public AccommodationOffer accommodationOffer() {
        return accommodation;
    }

    public boolean isSharedAccommodationEnabled() {
        return accommodation.enabled();
    }

    // ========== Domain Methods ==========

    /**
     * Publishes the event, transitioning it from DRAFT to ACTIVE status.
     * <p>
     * Business rule: Only DRAFT events can be published.
     *
     * @throws IllegalStateException if transition is not allowed
     */
    public void publish() {
        status.validateTransition(EventStatus.ACTIVE);
        this.status = EventStatus.ACTIVE;

        // Register domain event
        registerEvent(EventPublishedEvent.fromAggregate(this));
    }

    /**
     * Cancels the event, transitioning it to CANCELLED status.
     * <p>
     * Business rule: Only DRAFT and ACTIVE events can be cancelled.
     * An optional cancellation reason (max 500 chars) may be provided to communicate context to members.
     *
     * @param command cancel command with optional reason
     * @throws IllegalStateException if transition is not allowed
     */
    public void cancel(CancelEvent command) {
        status.validateTransition(EventStatus.CANCELLED);
        this.status = EventStatus.CANCELLED;
        this.cancellationReason = command.cancellationReason();

        // Register domain event
        registerEvent(EventCancelledEvent.fromAggregate(this));
    }

    /**
     * Cancels the event without a reason. Convenience overload.
     */
    public void cancel() {
        cancel(CancelEvent.withoutReason());
    }

    /**
     * Finishes the event, transitioning it from ACTIVE to FINISHED status.
     * <p>
     * Business rule: Only ACTIVE events can be finished.
     *
     * @throws IllegalStateException if transition is not allowed
     */
    public void finish() {
        status.validateTransition(EventStatus.FINISHED);
        this.status = EventStatus.FINISHED;

        // Register domain event
        registerEvent(EventFinishedEvent.fromAggregate(this));
    }

    /**
     * Updates event details.
     * <p>
     * Business rule: Events can only be updated in DRAFT or ACTIVE status.
     * Updates are forbidden for FINISHED and CANCELLED events.
     *
     * @param command update command with all required and optional fields
     * @throws IllegalStateException    if event is in FINISHED or CANCELLED status
     * @throws IllegalArgumentException if validation fails
     */
    public void update(UpdateEvent command) {
        // Resolved before the status guards so a request that is both invalid and rejected for
        // its status keeps the category error.
        List<EventCategory> resolvedCategories = resolveCategories(command.categoryChanges());

        if (status == EventStatus.FINISHED) {
            throw EventNotUpdatableException.finished();
        }
        if (status == EventStatus.CANCELLED) {
            throw EventNotUpdatableException.cancelled();
        }

        validateName(command.name());
        validateEventDate(command.eventDate());
        validateOrganizer(command.organizer());
        RegistrationDeadlines deadlines = command.registrationDeadlines() != null
                ? command.registrationDeadlines() : RegistrationDeadlines.none();
        validateDeadlinesAgainstEventDate(deadlines, command.eventDate());
        validateCategories(resolvedCategories);

        this.name = command.name();
        this.eventDate = command.eventDate();
        this.location = command.location();
        this.organizer = command.organizer();
        this.websiteUrl = command.websiteUrl() != null ? WebsiteUrl.of(command.websiteUrl()) : null;
        this.coordinators = command.coordinators() != null ? new LinkedHashSet<>(command.coordinators()) : new LinkedHashSet<>();
        this.eventTypeId = command.eventTypeId();
        this.registrationDeadlines = deadlines;
        this.categories = resolvedCategories;
        this.ranking = command.ranking();
        this.baseEntryFee = command.baseEntryFee();
        this.transport.changeOffer(orNone(command.transportOffer()));
        this.accommodation = new AccommodationOffer(Boolean.TRUE.equals(command.sharedAccommodationEnabled()),
                command.accommodationCapacity() != null ? command.accommodationCapacity() : accommodation.capacity());
        // An absent policy means "unchanged", like the PATCH null semantics of siUsage.
        if (command.siPolicy() != null) {
            this.siPolicy = command.siPolicy();
        }
        this.memberInfo = StringUtils.hasText(command.memberInfo()) ? command.memberInfo() : null;

        registerEvent(EventUpdatedEvent.fromAggregate(this, UpdateOrigin.MANUAL));
    }

    /**
     * Syncs event data from ORIS, overwriting all relevant fields.
     * <p>
     * Allowed in any status, including FINISHED and CANCELLED: the synchronisation
     * engine retires the pairing for those the moment the event reaches the end of
     * its life (see {@code EventsSyncListener}), so a scheduled pass never reaches
     * this method for them — the only way it does is a manager deliberately
     * reactivating the pairing by importing the same ORIS event again. Reactivation resumes synchronisation
     * of data only; it does not reopen the
     * event, so a FINISHED or CANCELLED event keeps its status.
     * <p>
     * Whether an event should be synced from ORIS at all is decided by the {@code sync}
     * module's enrolment (a {@code SyncRecord} pairing) before this method is ever
     * invoked — see {@code EventSynchronization.applyToLocal}.
     *
     * @param command sync command with all ORIS-sourced fields
     */
    public void syncFromOris(SyncFromOris command) {
        validateCategories(command.categories());

        this.name = command.name();
        this.eventDate = command.eventDate();
        this.location = command.location();
        this.organizer = command.organizer();
        this.websiteUrl = command.websiteUrl();
        this.registrationDeadlines = command.registrationDeadlines() != null
                ? command.registrationDeadlines() : RegistrationDeadlines.none();
        this.categories = mergeCategoriesFromOris(command.categories());
        this.ranking = command.ranking();
        this.baseEntryFee = command.baseEntryFee();

        registerEvent(EventUpdatedEvent.fromAggregate(this, UpdateOrigin.SYNCHRONISATION));
    }

    /**
     * A change naming an id updates that category and keeps its {@code orisId}; a change without an
     * id adds a category; a current category no change names is dropped. An id that names no current
     * category is rejected.
     */
    private List<EventCategory> resolveCategories(List<EventCategoryUpdate> categoryChanges) {
        List<EventCategoryUpdate> changes = categoryChanges != null ? categoryChanges : List.of();

        List<EventCategory> resolved = new ArrayList<>();
        for (EventCategoryUpdate change : changes) {
            if (change.id() == null) {
                resolved.add(EventCategory.create(change.name(), change.fee()));
            } else {
                resolved.add(findCategory(change.id())
                        .orElseThrow(() -> new UnknownEventCategoryException(change.id()))
                        .renamed(change.name(), change.fee()));
            }
        }
        return resolved;
    }

    /**
     * Merges incoming ORIS categories with the event's current categories, matching by {@code orisId}.
     * <p>
     * A match keeps the existing category's local id (so registrations stay attached) and adopts the
     * incoming name. Categories with {@code orisId == null} were added manually and are never touched by
     * a sync — they are not part of the ORIS source, so ORIS cannot decide to remove them. Existing
     * ORIS-origin categories whose {@code orisId} is absent from the incoming data are dropped.
     */
    private List<EventCategory> mergeCategoriesFromOris(List<EventCategory> incomingCategories) {
        List<EventCategory> incoming = incomingCategories != null ? incomingCategories : List.of();
        Map<String, EventCategory> existingByOrisId = this.categories.stream()
                .filter(c -> c.orisId() != null)
                .collect(Collectors.toMap(EventCategory::orisId, c -> c));

        List<EventCategory> merged = new ArrayList<>();
        for (EventCategory incomingCategory : incoming) {
            EventCategory existing = existingByOrisId.get(incomingCategory.orisId());
            if (existing != null) {
                merged.add(existing.renamed(incomingCategory.name(), existing.feeOverride()));
            } else {
                merged.add(incomingCategory);
            }
        }

        this.categories.stream()
                .filter(c -> c.orisId() == null)
                .forEach(merged::add);

        return merged;
    }

    /**
     * Fills in the event type from ORIS auto-mapping only when no type has been set yet.
     * Preserves any type already present — whether set automatically on a previous sync or manually by a user.
     */
    public void applyAutoMappedEventType(EventTypeId resolvedTypeId) {
        if (this.eventTypeId == null && resolvedTypeId != null) {
            this.eventTypeId = resolvedTypeId;
        }
    }

    /**
     * Returns true when registrations are open: the event is ACTIVE, the event date is strictly in the future,
     * and the registration deadline (if set) has not passed.
     */
    public boolean areRegistrationsOpen() {
        return areRegistrationsOpen(AllowedRegistrationWindow.REGULAR);
    }

    public boolean areRegistrationsOpen(AllowedRegistrationWindow window) {
        return registrationsOpenViolation(window).isEmpty();
    }

    // ========== Registration Methods ==========

    /**
     * Register a member for this event.
     * <p>
     * Business rules:
     * - Registration is only allowed for ACTIVE events with open registration window
     * - Member cannot be registered twice for the same event (domain invariant)
     * - When event has categories, a category MUST be provided and MUST be in the event's category list
     * - When event has no categories, category is ignored
     *
     * @param memberId     member's user ID (required)
     * @param command      registration data; category is required when event has categories, ignored otherwise
     * @throws BusinessRuleViolationException    if registrations are not open or category validation fails
     * @throws DuplicateRegistrationException    if member is already registered
     */
    public void registerMember(MemberId memberId, RegisterCommand command) {
        registerMember(memberId, command, AllowedRegistrationWindow.REGULAR);
    }

    public void registerMember(MemberId memberId, RegisterCommand command, AllowedRegistrationWindow window) {
        registerMember(memberId, command, window, null);
    }

    public void registerMember(MemberId memberId, RegisterCommand command, AllowedRegistrationWindow window,
                               @Nullable UserId actor) {
        assertRegistrationsOpen(window);

        if (findRegistration(memberId).isPresent()) {
            throw new DuplicateRegistrationException(memberId, this.id, this.name);
        }
        UserId driver = new UserId(memberId.uuid());
        Optional<Car> ownCar = transport.carOf(driver);
        if (command.offeredCarSeats() != null) {
            if (!driver.equals(actor)) {
                throw CarpoolNotAllowedException.onlyOwnRegistration();
            }
            if (ownCar.isEmpty()) {
                transport.offerViolation(driver, registrations).ifPresent(violation -> {
                    throw violation;
                });
            } else if (!transport.offer().allowsCars()) {
                throw CarpoolNotAllowedException.modeWithoutCars();
            }
        }

        // Values the policy does not offer are not taken, so they are not even parsed.
        SiCardNumber siCardNumber = siPolicy.usage() != SiUsage.NOT_USED && StringUtils.hasText(command.siCardNumber())
                ? SiCardNumber.of(command.siCardNumber()) : null;
        siPolicy.validate(siCardNumber, command.wantsToRentSi());
        boolean wantsToRentSi = siPolicy.rentalAllowed() && command.wantsToRentSi();

        EventRegistration registration = EventRegistration.create(
                new EventRegistration.CreateEventRegistration(memberId, siCardNumber,
                        resolveCategoryId(command.categoryId()),
                        transport.offer().offersTransport() && command.wantsSharedTransport()
                                && command.offeredCarSeats() == null && ownCar.isEmpty(),
                        accommodation.enabled() && command.wantsSharedAccommodation(),
                        command.internalNote(), command.orisNote(), wantsToRentSi));
        registrations.add(registration);
        if (command.offeredCarSeats() != null) {
            ownCar.ifPresentOrElse(
                    car -> transport.changeCar(car.id(), command.offeredCarSeats(), car.note(), registrations),
                    () -> transport.offerCar(driver, command.offeredCarSeats(), null, registrations));
        }

        registerEvent(MemberRegisteredForEventEvent.fromAggregate(this, memberId, UpdateOrigin.MANUAL, actor));
    }

    /**
     * Brings a registration in from ORIS, creating it or - when the member already has one - taking the ORIS values
     * over (category, SI card, SI rental, ORIS note) while keeping the Klabis registration time, internal note and
     * shared-service choices. Idempotent, as the synchronisation engine requires of a local write.
     * <p>
     * ORIS is the fact, so neither the registration window, the SI policy nor any sanction is checked here -
     * validation belongs to Klabis input.
     *
     * @throws OrisCategoryNotYetSynchronisedException if the entry's class is not among the event's categories yet
     */
    public void syncRegistrationFromOris(MemberId memberId, SyncRegistrationFromOris command) {
        EventCategoryId categoryId = resolveCategoryIdByOrisId(command.categoryOrisId());

        Optional<EventRegistration> existing = findRegistration(memberId);
        if (existing.isEmpty()) {
            registrations.add(EventRegistration.create(
                    new EventRegistration.CreateEventRegistration(memberId, command.siCardNumber(), categoryId,
                            false, false, null, command.orisNote(), command.wantsToRentSi()),
                    command.registeredAt()));
            registerEvent(MemberRegisteredForEventEvent.fromAggregate(this, memberId, UpdateOrigin.SYNCHRONISATION, null));
            return;
        }

        EventRegistration current = existing.get();
        EventRegistration updated = current.withOrisValues(EventEditRegistrationCommandBuilder.builder()
                .siCardNumber(command.siCardNumber())
                .categoryId(categoryId)
                .wantsSharedTransport(current.wantsSharedTransport())
                .wantsSharedAccommodation(current.wantsSharedAccommodation())
                .internalNote(current.internalNote())
                .orisNote(command.orisNote())
                .wantsToRentSi(command.wantsToRentSi())
                .build());
        registrations.remove(current);
        registrations.add(updated);
        registerEvent(RegistrationEditedEvent.fromAggregate(this, memberId, UpdateOrigin.SYNCHRONISATION));
    }

    /**
     * ORIS no longer lists the member's entry: the registration is kept and only marked, so nothing the member or the
     * club recorded is lost. A no-op for a member without a registration or one already marked.
     */
    public void markRegistrationMissingInOris(MemberId memberId) {
        findRegistration(memberId).filter(registration -> !registration.missingInOris()).ifPresent(current -> {
            registrations.remove(current);
            registrations.add(current.markedMissingInOris());
        });
    }

    private EventCategoryId resolveCategoryIdByOrisId(String categoryOrisId) {
        if (categoryOrisId == null && categories.isEmpty()) {
            return null;
        }
        return categories.stream()
                .filter(c -> c.orisId() != null && c.orisId().equals(categoryOrisId))
                .map(EventCategory::id)
                .findFirst()
                .orElseThrow(() -> new OrisCategoryNotYetSynchronisedException(this.id, categoryOrisId));
    }

    private EventCategoryId resolveCategoryId(EventCategoryId categoryId) {
        if (categories.isEmpty()) {
            return null;
        }
        if (categoryId == null) {
            throw new CategoryRequiredException();
        }
        boolean isKnownCategory = categories.stream().anyMatch(c -> c.id().equals(categoryId));
        if (!isKnownCategory) {
            throw new CategoryNotAvailableException();
        }
        return categoryId;
    }

    /**
     * Unregister a member from this event.
     * <p>
     * Business rule: Unregistration is only allowed when registrations are open.
     *
     * @param command unregister command containing the member ID
     * @throws BusinessRuleViolationException    if registrations are not open
     * @throws RegistrationNotFoundException     if member is not registered
     */
    public void unregisterMember(UnregisterMember command) {
        unregisterMember(command, AllowedRegistrationWindow.REGULAR);
    }

    public void unregisterMember(UnregisterMember command, AllowedRegistrationWindow window) {
        assertRegistrationsOpen(window);

        EventRegistration registration = findRegistration(command.memberId())
                .orElseThrow(() -> new RegistrationNotFoundException(command.memberId(), this.id));

        registrations.remove(registration);
        transport.releaseCarOf(new UserId(command.memberId().uuid()), registrations);

        registerEvent(MemberUnregisteredFromEventEvent.fromAggregate(this, command.memberId(), UpdateOrigin.MANUAL,
                command.actor(), command.reason()));
    }

    public void editRegistration(MemberId memberId, EditRegistrationCommand command) {
        editRegistration(memberId, command, AllowedRegistrationWindow.REGULAR);
    }

    public void editRegistration(MemberId memberId, EditRegistrationCommand command, AllowedRegistrationWindow window) {
        editRegistration(memberId, command, window, null);
    }

    /**
     * @param actor who edits; a car is offered, changed or cancelled only by the member themself, an edit by
     *              anybody else leaves the member's car and transport choice alone
     */
    public void editRegistration(MemberId memberId, EditRegistrationCommand command, AllowedRegistrationWindow window,
                                 @Nullable UserId actor) {
        assertRegistrationsOpen(window);

        EventRegistration current = findRegistration(memberId)
                .orElseThrow(() -> new RegistrationNotFoundException(memberId, this.id));

        EventCategoryId resolvedCategoryId = resolveCategoryId(command.categoryId());
        UserId driver = new UserId(memberId.uuid());
        boolean own = driver.equals(actor);
        boolean carsVisible = transport.offer().allowsCars();
        Optional<Car> ownCar = transport.carOf(driver);
        if (command.offeredCarSeats() != null && !own && ownCar.isEmpty()) {
            throw CarpoolNotAllowedException.onlyOwnRegistration();
        }
        boolean keepsCar = ownCar.isPresent() && (!own || !carsVisible);
        boolean offersCar = !keepsCar && command.offeredCarSeats() != null;
        boolean wantsSharedTransport;
        if (keepsCar) {
            wantsSharedTransport = current.wantsSharedTransport();
        } else if (offersCar) {
            wantsSharedTransport = false;
        } else {
            wantsSharedTransport = transport.offer().mode() != TransportMode.NONE
                    ? command.wantsSharedTransport() : current.wantsSharedTransport();
        }
        boolean wantsSharedAccommodation = accommodation.enabled() ? command.wantsSharedAccommodation()
                : current.wantsSharedAccommodation();

        // Values the policy does not offer keep their current value, like the shared-service offers.
        SiCardNumber siCardNumber = siPolicy.usage() == SiUsage.NOT_USED ? current.siCardNumber()
                : command.siCardNumber();
        boolean wantsToRentSi = siPolicy.rentalAllowed() ? command.wantsToRentSi() : current.wantsToRentSi();
        // A rental flag kept because rental is not offered must not block the edit.
        siPolicy.validate(siCardNumber, siPolicy.rentalAllowed() && wantsToRentSi);

        EventRegistration updated = current.withChanges(EventEditRegistrationCommandBuilder.builder(command)
                .siCardNumber(siCardNumber)
                .wantsToRentSi(wantsToRentSi)
                .categoryId(resolvedCategoryId)
                .wantsSharedTransport(wantsSharedTransport)
                .wantsSharedAccommodation(wantsSharedAccommodation)
                .build());

        registrations.remove(current);
        registrations.add(updated);

        if (offersCar) {
            CarSeats seats = command.offeredCarSeats();
            if (ownCar.isPresent()) {
                transport.changeCar(ownCar.get().id(), seats, ownCar.get().note(), registrations);
            } else {
                transport.offerCar(driver, seats, null, registrations);
            }
        } else if (!keepsCar && ownCar.isPresent()) {
            transport.cancelCar(ownCar.get().id(), registrations);
        }

        registerEvent(RegistrationEditedEvent.fromAggregate(this, memberId, UpdateOrigin.MANUAL));
    }

    public void excuseRegistration(MemberId memberId, ExcuseReason reason, LocalDate today) {
        assertExcuseWindowOpen(today);
        EventRegistration current = findRegistration(memberId)
                .orElseThrow(() -> new RegistrationNotFoundException(memberId, this.id));

        registrations.remove(current);
        registrations.add(current.excused(new Excuse(reason, ApplicationClock.instant())));
        transport.releaseCarOf(new UserId(memberId.uuid()), registrations);
    }

    public void withdrawExcuse(MemberId memberId, LocalDate today) {
        assertExcuseWindowOpen(today);
        EventRegistration current = findRegistration(memberId)
                .orElseThrow(() -> new RegistrationNotFoundException(memberId, this.id));

        registrations.remove(current);
        registrations.add(current.withoutExcuse());
    }

    public void markPresence(MemberId memberId, boolean present, LocalDate today) {
        presenceWindowViolation(today).ifPresent(violation -> {
            throw violation;
        });
        EventRegistration current = findRegistration(memberId)
                .orElseThrow(() -> new RegistrationNotFoundException(memberId, this.id));
        if (current.isExcused()) {
            throw PresenceNotAllowedException.excusedRegistration();
        }

        registrations.remove(current);
        registrations.add(current.withPresence(present));
    }

    /**
     * The roll-call is taken on the event day and stays correctable after it, also once the event is finished.
     */
    public boolean isRollCallOpen(LocalDate today) {
        return presenceWindowViolation(today).isEmpty();
    }

    /**
     * Same as {@link #isRollCallOpen(LocalDate)} evaluated on the application's today.
     */
    public boolean isRollCallOpen() {
        return isRollCallOpen(ApplicationClock.today());
    }

    private Optional<PresenceNotAllowedException> presenceWindowViolation(LocalDate today) {
        if (status != EventStatus.ACTIVE && status != EventStatus.FINISHED) {
            return Optional.of(PresenceNotAllowedException.eventNotActive());
        }
        if (today.isBefore(eventDate)) {
            return Optional.of(PresenceNotAllowedException.beforeEventDate());
        }
        return Optional.empty();
    }

    /**
     * Derived from the registrations, so that unchecking the last present member makes everyone count as
     * attended again.
     */
    public boolean isRollCallUsed() {
        return registrations.stream().anyMatch(EventRegistration::present);
    }

    public ParticipationState participationOf(MemberId memberId) {
        EventRegistration registration = findRegistration(memberId)
                .orElseThrow(() -> new RegistrationNotFoundException(memberId, this.id));
        if (registration.isExcused()) {
            return ParticipationState.EXCUSED;
        }
        if (registration.present()) {
            return ParticipationState.PRESENT;
        }
        return isRollCallUsed() ? ParticipationState.ABSENT : ParticipationState.ATTENDED_UNRECORDED;
    }

    /**
     * An excuse replaces unregistering once registrations have closed, and stays possible through the event day.
     */
    public boolean isExcuseWindowOpen(LocalDate today) {
        return excuseWindowViolation(today).isEmpty();
    }

    private void assertExcuseWindowOpen(LocalDate today) {
        excuseWindowViolation(today).ifPresent(violation -> {
            throw violation;
        });
    }

    private Optional<ExcuseNotAllowedException> excuseWindowViolation(LocalDate today) {
        if (status != EventStatus.ACTIVE) {
            return Optional.of(ExcuseNotAllowedException.eventNotActive());
        }
        if (today.isAfter(eventDate)) {
            return Optional.of(ExcuseNotAllowedException.afterEventDate());
        }
        if (registrationDeadlines.registrationsOpen(today) && today.isBefore(eventDate)) {
            return Optional.of(ExcuseNotAllowedException.beforeDeadline());
        }
        return Optional.empty();
    }

    private void assertRegistrationsOpen(AllowedRegistrationWindow window) {
        registrationsOpenViolation(window).ifPresent(violation -> {
            throw violation;
        });
    }

    private Optional<RegistrationNotOpenException> registrationsOpenViolation(AllowedRegistrationWindow window) {
        if (status != EventStatus.ACTIVE) {
            return Optional.of(RegistrationNotOpenException.eventNotActive());
        }
        LocalDate today = ApplicationClock.today();
        if (window == AllowedRegistrationWindow.REGULAR && !registrationDeadlines.registrationsOpen(today)) {
            return Optional.of(RegistrationNotOpenException.deadlinePassed());
        }
        if (!today.isBefore(eventDate)) {
            return Optional.of(RegistrationNotOpenException.eventStarted());
        }
        return Optional.empty();
    }

    /**
     * Find a registration by member ID.
     *
     * @param memberId member's user ID
     * @return Optional containing the registration if found, empty otherwise
     */
    public Optional<EventRegistration> findRegistration(MemberId memberId) {
        return registrations.stream()
                .filter(r -> r.memberId().equals(memberId))
                .findFirst();
    }

    /**
     * Get all registrations for this event.
     *
     * @return unmodifiable list of registrations
     */
    public List<EventRegistration> getRegistrations() {
        return Collections.unmodifiableList(registrations);
    }

    public List<Car> getCars() {
        return transport.cars();
    }

    public Optional<Car> findCar(CarId carId) {
        return transport.findCar(carId);
    }

    /**
     * Cars and seating can be changed on an ACTIVE event up to and including the day before the event date,
     * whatever the registration deadlines say.
     */
    public boolean isCarpoolOpen() {
        return carpoolWindowViolation().isEmpty();
    }

    public boolean canOfferCar(UserId user) {
        return carpoolWindowViolation().isEmpty() && transport.offerViolation(user, registrations).isEmpty();
    }

    public Car offerCar(UserId driver, CarSeats seats, @Nullable String note) {
        assertCarpoolOpen();
        return transport.offerCar(driver, seats, note, registrations);
    }

    public void changeCar(CarId carId, CarSeats seats, @Nullable String note) {
        assertCarpoolOpen();
        transport.changeCar(carId, seats, note, registrations);
    }

    public void cancelCar(CarId carId) {
        assertCarpoolOpen();
        transport.cancelCar(carId, registrations);
    }

    public void seatPassenger(CarId carId, MemberId memberId) {
        assertCarpoolOpen();
        transport.seatPassenger(carId, memberId, registrations);
    }

    public void unseatPassenger(CarId carId, MemberId memberId) {
        assertCarpoolOpen();
        transport.unseatPassenger(carId, memberId, registrations);
    }

    private void assertCarpoolOpen() {
        carpoolWindowViolation().ifPresent(violation -> {
            throw violation;
        });
    }

    private Optional<CarpoolNotAllowedException> carpoolWindowViolation() {
        if (status != EventStatus.ACTIVE) {
            return Optional.of(CarpoolNotAllowedException.eventNotActive());
        }
        if (!ApplicationClock.today().isBefore(eventDate)) {
            return Optional.of(CarpoolNotAllowedException.eventStarted());
        }
        return Optional.empty();
    }

    /**
     * Seat status of every member who asked for transport, derived from the registrations and the bus capacity.
     */
    public TransportSeating transportSeating() {
        return transport.seating(registrations);
    }

    /**
     * Number of members who have a seat on the bus: all registered, not excused members who asked for transport
     * when the capacity is unlimited, the places taken otherwise. Zero while the event has no bus.
     */
    public long sharedTransportCount() {
        return transportSeating().placesTaken();
    }

    /**
     * Bed status of every member who asked for shared accommodation, derived from the registrations and the
     * accommodation capacity. Empty while the offer is off.
     */
    public SharedServices sharedServices() {
        return new SharedServices(transportSeating(), accommodationAllocation());
    }

    public AccommodationAllocation accommodationAllocation() {
        return accommodation.allocate(registrations);
    }

    /**
     * Limits reached now. Only an ACTIVE event can have a reached limit; a hidden offer is never reached.
     */
    public CapacityState capacityState() {
        if (status != EventStatus.ACTIVE) {
            return CapacityState.none();
        }
        return new CapacityState(transport.limitReached(registrations), accommodation.limitReached(registrations));
    }

    /**
     * Registered events plus {@link EventCapacityReached} for every limit that turned from not reached to reached
     * since the event was loaded.
     */
    @Override
    public List<Object> getDomainEvents() {
        List<Object> events = new ArrayList<>(super.getDomainEvents());
        CapacityState current = capacityState();
        if (current.transportReached() && !capacityBaseline.transportReached()) {
            events.add(EventCapacityReached.fromAggregate(this, EventCapacityReached.Kind.TRANSPORT));
        }
        if (current.accommodationReached() && !capacityBaseline.accommodationReached()) {
            events.add(EventCapacityReached.fromAggregate(this, EventCapacityReached.Kind.ACCOMMODATION));
        }
        return List.copyOf(events);
    }

    @Override
    public void clearDomainEvents() {
        super.clearDomainEvents();
        capacityBaseline = capacityState();
    }

    /**
     * Look up a category by id among this event's current categories.
     * <p>
     * Returns empty when {@code categoryId} is null or no longer present on the event — this is the
     * orphaned-registration case: the id stays on the registration, but the category was removed.
     *
     * @param categoryId category id to resolve, may be null
     * @return the matching category, or empty if not found
     */
    public Optional<EventCategory> findCategory(EventCategoryId categoryId) {
        if (categoryId == null) {
            return Optional.empty();
        }
        return categories.stream().filter(c -> c.id().equals(categoryId)).findFirst();
    }

    @Override
    public String toString() {
        return "Event{" +
               "id=" + id +
               ", name='" + name + '\'' +
               ", eventDate=" + eventDate +
               ", location='" + location + '\'' +
               ", organizer='" + organizer + '\'' +
               ", status=" + status +
               '}';
    }
}
