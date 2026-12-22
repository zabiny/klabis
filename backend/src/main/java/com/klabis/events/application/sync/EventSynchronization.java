package com.klabis.events.application.sync;

import com.klabis.common.OrisIntegrationComponent;
import com.klabis.events.DisciplineId;
import com.klabis.events.EventCategory;
import com.klabis.events.EventId;
import com.klabis.events.EventTypeId;
import com.klabis.events.WebsiteUrl;
import com.klabis.events.application.EventManagementPort;
import com.klabis.events.application.EventNotFoundException;
import com.klabis.events.domain.Event;
import com.klabis.events.domain.EventCreateEventFromOrisBuilder;
import com.klabis.events.domain.EventRanking;
import com.klabis.events.domain.EventRepository;
import com.klabis.events.domain.EventSyncFromOrisBuilder;
import com.klabis.events.domain.EventType;
import com.klabis.events.domain.EventTypeRepository;
import com.klabis.common.domain.Money;
import com.klabis.events.domain.RegistrationDeadlines;
import com.klabis.sync.application.SyncPairingLookup;
import com.klabis.sync.domain.ExternalSystem;
import com.klabis.sync.domain.ExternalVersionToken;
import com.klabis.sync.domain.SyncCapabilities;
import com.klabis.sync.domain.SyncEntityType;
import com.klabis.sync.domain.SyncProjection;
import com.klabis.sync.domain.SyncedEntityReference;
import com.klabis.sync.domain.SynchronizationAdapter;
import org.jmolecules.architecture.hexagonal.Application;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Currency;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * The ORIS event {@link SynchronizationAdapter}: inward-only, creating the local side but never
 * writing outward. ORIS event data is public and Klabis has no way to push event changes back to ORIS, so a local
 * edit to an ORIS-owned field always surfaces as a conflict rather than being silently overwritten or sent onward.
 * <p>
 * Owns the local side and the Klabis decisions about ORIS data (organizer fallback, base entry fee as the
 * maximum class fee, event type through the paired discipline, deadline validation); ORIS itself is read through
 * {@link OrisEventSource}.
 * <p>
 * {@link #readExternal} resolves the event type once and carries it on the returned
 * {@link OrisEventProjection#resolvedEventTypeId()}, so {@link #applyToLocal} reads it straight off the projection
 * it was given: no second ORIS read and no state shared between records.
 */
@OrisIntegrationComponent
@Application
class EventSynchronization implements SynchronizationAdapter {

    private static final Logger log = LoggerFactory.getLogger(EventSynchronization.class);

    private static final String UNKNOWN_ORGANIZER = "---";

    private static final SyncCapabilities CAPABILITIES =
            SyncCapabilities.pullOnlyCreating();

    private final EventManagementPort eventManagementPort;
    private final OrisEventSource orisEventSource;
    private final EventRepository eventRepository;
    private final EventTypeRepository eventTypeRepository;
    private final SyncPairingLookup pairingLookup;

    EventSynchronization(EventManagementPort eventManagementPort,
                         OrisEventSource orisEventSource,
                         EventRepository eventRepository,
                         EventTypeRepository eventTypeRepository,
                         SyncPairingLookup pairingLookup) {
        this.eventManagementPort = eventManagementPort;
        this.orisEventSource = orisEventSource;
        this.eventRepository = eventRepository;
        this.eventTypeRepository = eventTypeRepository;
        this.pairingLookup = pairingLookup;
    }

    @Override
    public SyncEntityType entityType() {
        return SyncEntityType.EVENT;
    }

    @Override
    public ExternalSystem system() {
        return ExternalSystem.ORIS;
    }

    @Override
    public SyncCapabilities capabilities() {
        return CAPABILITIES;
    }

    @Override
    public Class<? extends SyncProjection> projectionType() {
        return OrisEventProjection.class;
    }

    @Override
    public SyncProjection readLocal(String entityId) {
        Event event = eventManagementPort.getEvent(toEventId(entityId), true);
        return localProjection(event);
    }

    @Override
    public SyncProjection readExternal(String externalId) {
        OrisEventData data = orisEventSource.read(toOrisId(externalId));
        return externalProjection(data, resolveEventType(data.disciplineId()));
    }

    /**
     * Always empty: {@code oris-client} offers no cheap per-event or per-list version
     * signal today. {@code getEventList} returns no version field, and
     * {@code EventDetails.version()} is only available after the full read this token
     * exists to avoid — reading it would not save anything. The engine falls back to a
     * full read on every pass, as it does for any adapter without a token.
     */
    @Override
    public Optional<ExternalVersionToken> externalVersion(String externalId) {
        return Optional.empty();
    }

    @Override
    @Transactional
    public void applyToLocal(String entityId, SyncProjection projection) {
        EventId eventId = toEventId(entityId);
        OrisEventProjection orisProjection = (OrisEventProjection) projection;

        Event event = eventRepository.findById(eventId)
                .orElseThrow(() -> new EventNotFoundException(eventId));

        List<EventCategory> categories = toEventCategories(orisProjection);

        warnIfSyncRemovesCategoriesWithRegistrations(event, categories);

        event.syncFromOris(buildSyncFromOris(orisProjection, categories));

        event.applyAutoMappedEventType(orisProjection.resolvedEventTypeId());

        eventRepository.save(event);
    }

    private static Event.SyncFromOris buildSyncFromOris(
            OrisEventProjection orisProjection, List<EventCategory> categories) {
        return EventSyncFromOrisBuilder.builder()
                .name(orisProjection.name())
                .eventDate(orisProjection.eventDate())
                .location(orisProjection.location())
                .organizer(orisProjection.organizer())
                .websiteUrl(orisProjection.websiteUrl() != null ? WebsiteUrl.of(orisProjection.websiteUrl()) : null)
                .registrationDeadlines(deadlinesOf(orisProjection))
                .categories(categories)
                .ranking(rankingOf(orisProjection))
                .baseEntryFee(baseEntryFeeOf(orisProjection))
                .build();
    }

    private static List<EventCategory> toEventCategories(OrisEventProjection orisProjection) {
        return orisProjection.categories().stream()
                .map(category -> EventCategory.createFromOris(category.orisId(), category.name()))
                .toList();
    }

    /**
     * Logs when an inward ORIS sync would drop categories that still carry
     * registrations — the only diagnostic on this path, otherwise an event silently
     * drops a category that had registrations.
     */
    private void warnIfSyncRemovesCategoriesWithRegistrations(Event event, List<EventCategory> incomingCategories) {
        if (event.getRegistrations().isEmpty()) {
            return;
        }
        Set<String> incomingOrisIds = incomingCategories.stream()
                .map(EventCategory::orisId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<String, Long> affectedCounts = event.getRegistrations().stream()
                .filter(r -> r.categoryId() != null)
                .map(r -> event.findCategory(r.categoryId()).orElse(null))
                .filter(category -> category != null && category.orisId() != null && !incomingOrisIds.contains(category.orisId()))
                .collect(Collectors.groupingBy(EventCategory::name, Collectors.counting()));
        if (!affectedCounts.isEmpty()) {
            log.warn("ORIS sync for event {} will remove categories that have existing registrations: {}",
                    event.getId(), affectedCounts);
        }
    }

    /**
     * Builds a new {@link Event} from the ORIS projection {@code readExternal} already
     * produced, applies the auto-mapped event type, and saves it — the "no pairing"
     * branch of {@code pullAndEnroll}. {@code orisId} and {@code resolvedEventTypeId}
     * travel on the projection itself because the engine hands this method only the
     * projection, not the external id.
     */
    @Override
    @Transactional
    public String createLocal(SyncProjection projection) {
        OrisEventProjection orisProjection = (OrisEventProjection) projection;

        Event event = Event.createFromOris(buildCreateFromOris(orisProjection));

        event.applyAutoMappedEventType(orisProjection.resolvedEventTypeId());

        Event saved = eventRepository.save(event);
        return saved.getId().value().toString();
    }

    private static Event.CreateEventFromOris buildCreateFromOris(OrisEventProjection orisProjection) {
        return EventCreateEventFromOrisBuilder.builder()
                .name(orisProjection.name())
                .eventDate(orisProjection.eventDate())
                .location(orisProjection.location())
                .organizer(orisProjection.organizer())
                .websiteUrl(orisProjection.websiteUrl() != null ? WebsiteUrl.of(orisProjection.websiteUrl()) : null)
                .registrationDeadlines(deadlinesOf(orisProjection))
                .categories(toEventCategories(orisProjection))
                .ranking(rankingOf(orisProjection))
                .baseEntryFee(baseEntryFeeOf(orisProjection))
                .build();
    }

    private static RegistrationDeadlines deadlinesOf(OrisEventProjection orisProjection) {
        return RegistrationDeadlines.of(
                orisProjection.registrationDeadline1(),
                orisProjection.registrationDeadline2(),
                orisProjection.registrationDeadline3());
    }

    private static EventRanking rankingOf(OrisEventProjection orisProjection) {
        return orisProjection.rankingLevelId() != null
                ? EventRanking.of(orisProjection.rankingLevelId(), orisProjection.rankingShortName(), orisProjection.rankingName())
                : null;
    }

    private static Money baseEntryFeeOf(OrisEventProjection orisProjection) {
        return orisProjection.baseEntryFeeAmount() != null
                ? Money.of(orisProjection.baseEntryFeeAmount(), Currency.getInstance(orisProjection.baseEntryFeeCurrency()))
                : null;
    }

    @Override
    public void applyToExternal(String externalId, SyncProjection projection) {
        throw new UnsupportedOperationException(
                "The ORIS event adapter declares no outward write capability");
    }

    private static OrisEventProjection localProjection(Event event) {
        RegistrationDeadlines deadlines = event.getRegistrationDeadlines();
        EventRanking ranking = event.getRanking();
        Money baseEntryFee = event.getBaseEntryFee();

        return new OrisEventProjection(
                event.getName(),
                event.getEventDate(),
                event.getLocation(),
                event.getOrganizer(),
                event.getWebsiteUrl() != null ? event.getWebsiteUrl().value() : null,
                deadlines != null ? deadlines.deadline1().orElse(null) : null,
                deadlines != null ? deadlines.deadline2().orElse(null) : null,
                deadlines != null ? deadlines.deadline3().orElse(null) : null,
                orisOriginCategories(event.getCategories()),
                ranking != null ? ranking.levelId() : null,
                ranking != null ? ranking.shortName() : null,
                ranking != null ? ranking.name() : null,
                baseEntryFee != null ? baseEntryFee.amount() : null,
                baseEntryFee != null ? baseEntryFee.currency().getCurrencyCode() : null,
                null,
                null
        );
    }

    private static List<OrisEventProjection.Category> orisOriginCategories(List<EventCategory> categories) {
        return categories.stream()
                .filter(category -> category.orisId() != null)
                .map(category -> new OrisEventProjection.Category(category.orisId(), category.name()))
                .toList();
    }

    private static OrisEventProjection externalProjection(OrisEventData data, EventTypeId resolvedEventTypeId) {
        WebsiteUrl websiteUrl = WebsiteUrl.of(data.websiteUrl());
        RegistrationDeadlines deadlines = registrationDeadlines(data);
        EventRanking ranking = data.levelId() != null
                ? EventRanking.of(data.levelId(), data.levelShortName(), data.levelName())
                : null;
        Money baseEntryFee = deriveBaseEntryFee(data);

        return new OrisEventProjection(
                data.name(),
                data.date(),
                data.place(),
                resolveOrganizer(data),
                websiteUrl.value(),
                deadlines.deadline1().orElse(null),
                deadlines.deadline2().orElse(null),
                deadlines.deadline3().orElse(null),
                extractCategories(data),
                ranking != null ? ranking.levelId() : null,
                ranking != null ? ranking.shortName() : null,
                ranking != null ? ranking.name() : null,
                baseEntryFee != null ? baseEntryFee.amount() : null,
                baseEntryFee != null ? baseEntryFee.currency().getCurrencyCode() : null,
                resolvedEventTypeId,
                data.orisId()
        );
    }

    private EventTypeId resolveEventType(Integer orisDisciplineId) {
        if (orisDisciplineId == null || orisDisciplineId <= 0) {
            // ORIS uses id 0 as sentinel for a missing discipline
            return null;
        }
        return findPairedDisciplineId(orisDisciplineId)
                .flatMap(eventTypeRepository::findByDisciplineId)
                .map(EventType::getId)
                .orElse(null);
    }

    private Optional<DisciplineId> findPairedDisciplineId(int orisDisciplineId) {
        List<SyncedEntityReference> pairings = pairingLookup.findByExternalReferences(
                SyncEntityType.DISCIPLINE, ExternalSystem.ORIS, List.of(String.valueOf(orisDisciplineId)));
        return pairings.stream()
                .findFirst()
                .map(reference -> new DisciplineId(UUID.fromString(reference.target().entityId())));
    }

    private static RegistrationDeadlines registrationDeadlines(OrisEventData data) {
        LocalDate d1 = data.entryDate1();
        LocalDate d2 = data.entryDate2();
        LocalDate d3 = data.entryDate3();
        try {
            return RegistrationDeadlines.of(d1, d2, d3);
        } catch (IllegalArgumentException e) {
            log.error("ORIS event {} contains out-of-order or invalid registration deadlines (d1={}, d2={}, d3={}): {}",
                    data.orisId(), d1, d2, d3, e.getMessage());
            throw new InvalidOrisRegistrationDeadlinesException(data.orisId(), e.getMessage());
        }
    }

    private static String resolveOrganizer(OrisEventData data) {
        if (data.organizer1Abbreviation() != null && !data.organizer1Abbreviation().isBlank()) {
            return data.organizer1Abbreviation();
        }
        if (data.organizer2Abbreviation() != null && !data.organizer2Abbreviation().isBlank()) {
            return data.organizer2Abbreviation();
        }
        return UNKNOWN_ORGANIZER;
    }

    private static List<OrisEventProjection.Category> extractCategories(OrisEventData data) {
        if (data.classes() == null || data.classes().isEmpty()) {
            return List.of();
        }
        return data.classes().stream()
                .filter(c -> c.name() != null && !c.name().isBlank())
                .map(c -> new OrisEventProjection.Category(c.id(), c.name()))
                .toList();
    }

    private static Money deriveBaseEntryFee(OrisEventData data) {
        if (data.classes() == null || data.classes().isEmpty()) {
            return null;
        }
        Currency currency = orisCurrency(data.currency());
        return data.classes().stream()
                .map(OrisEventData.EventClass::fee)
                .filter(fee -> fee != null && !fee.isBlank())
                .map(fee -> {
                    try {
                        return new BigDecimal(fee.trim());
                    } catch (NumberFormatException e) {
                        return (BigDecimal) null;
                    }
                })
                .filter(Objects::nonNull)
                .max(BigDecimal::compareTo)
                .map(maxFee -> Money.of(maxFee, currency))
                .orElse(null);
    }

    /** ORIS leaves the currency out or sends values that are no ISO code; its fees are then in CZK. */
    private static Currency orisCurrency(String code) {
        Currency czk = Currency.getInstance("CZK");
        if (code == null || code.isBlank()) {
            return czk;
        }
        try {
            return Currency.getInstance(code.trim());
        } catch (IllegalArgumentException e) {
            return czk;
        }
    }

    private static EventId toEventId(String entityId) {
        return new EventId(UUID.fromString(entityId));
    }

    private static int toOrisId(String externalId) {
        try {
            return Integer.parseInt(externalId);
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException("Invalid ORIS externalId: " + externalId, ex);
        }
    }
}
