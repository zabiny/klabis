package com.klabis.events.infrastructure.restapi;

import com.klabis.common.authorization.AuthorizationEvaluator;
import com.klabis.common.authorization.TargetRef;
import com.klabis.common.authorization.TargetType;
import com.klabis.common.mvc.MvcComponent;
import com.klabis.common.security.KlabisJwtAuthenticationToken;
import com.klabis.common.ui.*;
import com.klabis.common.users.ActingUser;
import com.klabis.common.users.Authority;
import com.klabis.common.tagging.TagId;
import com.klabis.common.tagging.TaggableType;
import com.klabis.common.tagging.application.TaggingPort;
import com.klabis.common.tagging.infrastructure.restapi.ChangeTagsRequest;
import com.klabis.common.tagging.infrastructure.restapi.TagDtos;
import com.klabis.common.tagging.infrastructure.restapi.TagSelectionResponse;
import com.klabis.common.tagging.infrastructure.restapi.TagsApi;
import com.klabis.common.tagging.infrastructure.restapi.TaggableObjectTypeParam;
import com.klabis.events.EventId;
import com.klabis.events.EventTypeId;
import com.klabis.events.application.*;
import com.klabis.events.domain.Event;
import com.klabis.events.domain.EventFilter;
import com.klabis.events.domain.EventRegistration;
import com.klabis.members.CurrentUserData;
import com.klabis.members.MemberAccommodationDto;
import com.klabis.members.MemberId;
import com.klabis.members.Members;
import com.klabis.members.infrastructure.restapi.MembersApi;
import com.klabis.events.application.OrisEventRegistrationDiscoveryPort;
import com.klabis.sync.domain.SyncEntityType;
import com.klabis.sync.domain.SyncPairing;
import com.klabis.sync.application.SyncPairingLookup;
import com.klabis.sync.domain.SyncTarget;
import com.klabis.sync.infrastructure.restapi.SyncLinks;
import jakarta.annotation.Nullable;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.core.convert.ConversionService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.hateoas.*;
import org.springframework.hateoas.server.ExposesResourceFor;
import org.springframework.hateoas.server.RepresentationModelProcessor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Clock;
import java.time.LocalDate;
import java.time.Period;
import java.util.*;
import java.util.stream.Collectors;

import static com.klabis.common.ui.HalFormsSupport.*;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

/**
 * REST controller for Event resources.
 * <p>
 * Provides HATEOAS-compliant endpoints for event management.
 * All mutation operations require EVENTS:MANAGE authority.
 */
@RestController
@RequestMapping(produces = MediaTypes.HAL_FORMS_JSON_VALUE)
@PrimaryAdapter
@ExposesResourceFor(Event.class)
public class EventController implements EventsApi {

    private final EventManagementPort eventManagementService;
    private final EventRegistrationPort eventRegistrationService;
    private final Members members;
    private final AccommodationListPort accommodationListService;
    private final AccommodationListCsvRenderer csvRenderer;
    private final RegisteredListPort registeredListService;
    private final RegisteredListCsvRenderer registeredListCsvRenderer;
    private final TransportListPort transportListService;
    private final TransportListCsvRenderer transportListCsvRenderer;
    private final ConversionService conversionService;
    private final AuthorizationEvaluator authorizationEvaluator;

    public EventController(
            EventManagementPort eventManagementService,
            EventRegistrationPort eventRegistrationService,
            Members members,
            AccommodationListPort accommodationListService,
            java.util.Optional<OrisEventImportPort> orisEventImportPort,
            AccommodationListCsvRenderer csvRenderer,
            RegisteredListPort registeredListService,
            RegisteredListCsvRenderer registeredListCsvRenderer,
            TransportListPort transportListService,
            TransportListCsvRenderer transportListCsvRenderer,
            ConversionService conversionService,
            AuthorizationEvaluator authorizationEvaluator) {
        this.authorizationEvaluator = authorizationEvaluator;
        this.eventManagementService = eventManagementService;
        this.eventRegistrationService = eventRegistrationService;
        this.members = members;
        this.accommodationListService = accommodationListService;
        this.csvRenderer = csvRenderer;
        this.registeredListService = registeredListService;
        this.registeredListCsvRenderer = registeredListCsvRenderer;
        this.transportListService = transportListService;
        this.transportListCsvRenderer = transportListCsvRenderer;
        this.conversionService = conversionService;
    }

    @Override
    public ResponseEntity<Void> createEvent(
            CreateEventRequest request) {

        Event.CreateEvent command = conversionService.convert(request, Event.CreateEvent.class);
        Event created = eventManagementService.createEvent(command);

        return ResponseEntity
                .created(linkTo(methodOn(EventsApi.class).getEvent(created.getId().value(), null)).toUri())
                .build();
    }

    @Override
    public ResponseEntity<Void> updateEvent(
            @PathVariable UUID id,
            UpdateEventRequest request) {

        EventId eventId = new EventId(id);
        Event existingEvent = eventManagementService.getEvent(eventId, true);

        Event.UpdateEvent prefilled = Event.UpdateEvent.from(existingEvent);
        Event.UpdateEvent command = UpdateEventRequestMapper.toCommand(request, prefilled);
        eventManagementService.updateEvent(eventId, command);
        return ResponseEntity.noContent().build();
    }

    @Override
    public ResponseEntity<EventDto> getEvent(
            @PathVariable UUID id,
            @ActingUser CurrentUserData currentUser) {

        Event event = eventManagementService.getEvent(new EventId(id),
                authorizationEvaluator.isAllowed(List.of(Authority.EVENTS_MANAGE, Authority.EVENTS_EDIT),
                        TargetRef.event(id)));

        EventDto dto = conversionService.convert(event, EventDto.class);
        dto = EventDtoBuilder.builder(dto)
                .sharedServicesSummary(sharedServicesSummary(event))
                .build();

        // Deferred: building the registrations needs the registration port and Members, which
        // @MvcComponent beans should not inject, and must not run for a non-HAL response.
        HalResponseContext.setDomain(event);
        HalResponseContext.embedDeferred(() -> buildRegistrationDtos(event), RegistrationSummaryDto.class);

        return ResponseEntity.ok(dto);
    }

    /**
     * The per-offer count summary shown on the event detail page. Returned only to callers who may read
     * the event's registrations, only on ACTIVE events, and only while at
     * least one offer is enabled; {@code null} otherwise, which {@code @JsonInclude(NON_NULL)} on
     * {@link EventDto} drops from the response. Each sub-object is present only when its offer is
     * enabled — the count itself is a plain tally regardless of the flag.
     */
    @Nullable
    private SharedServicesSummaryDto sharedServicesSummary(Event event) {
        boolean anyOfferEnabled = event.isSharedTransportEnabled() || event.isSharedAccommodationEnabled();
        if (event.getStatus() != com.klabis.events.domain.EventStatus.ACTIVE
                || !anyOfferEnabled
                || !EventAffordanceSupport.canOverviewRegistrations(authorizationEvaluator, event.getId().value())) {
            return null;
        }

        return SharedServicesSummaryDtoBuilder.builder()
                .sharedTransport(event.isSharedTransportEnabled()
                        ? new SharedServiceCountDto((int) event.sharedTransportCount())
                        : null)
                .sharedAccommodation(event.isSharedAccommodationEnabled()
                        ? new SharedServiceCountDto((int) event.sharedAccommodationCount())
                        : null)
                .build();
    }

    private List<RegistrationSummaryDto> buildRegistrationDtos(Event event) {
        List<EventRegistration> registrations = eventRegistrationService.listRegistrations(event.getId());
        return RegistrationDtoMapper.toDtoList(registrations, members, event);
    }

    @Override
    public ResponseEntity<Page<EventSummaryDto>> listEvents(
            EventStatus status,
            String q,
            String organizer,
            UUID coordinator,
            String registeredBy,
            LocalDate dateFrom,
            LocalDate dateTo,
            String deadlineWithin,
            String notRegisteredBy,
            List<UUID> eventTypeId,
            UUID tag,
            @PageableDefault(size = 10, sort = "eventDate", direction = Sort.Direction.DESC) @ParameterObject Pageable pageable,
            @ActingUser CurrentUserData currentUser) {

        validateSortFields(pageable.getSort());

        Period deadlinePeriod = deadlineWithin != null ? Period.parse(deadlineWithin) : null;

        EventFilter filter = buildFilter(status, q, organizer, coordinator, registeredBy, dateFrom, dateTo, deadlinePeriod, notRegisteredBy, eventTypeId, currentUser);
        if (filter == null) {
            Page<Event> empty = new PageImpl<>(List.of(), pageable, 0);
            HalResponseContext.setDomainList(List.of());
            return ResponseEntity.ok(empty.map(e -> conversionService.convert(e, EventSummaryDto.class)));
        }
        Page<Event> page = eventManagementService.listEvents(filter.withTag(tag == null ? null : new TagId(tag)), pageable,
                draftVisibilityOfCaller(), currentUser.memberId());

        HalResponseContext.setDomainList(page.getContent());
        return ResponseEntity.ok(page.map(e -> conversionService.convert(e, EventSummaryDto.class)));
    }

    private DraftVisibility draftVisibilityOfCaller() {
        if (authorizationEvaluator.has(Authority.EVENTS_MANAGE)) {
            return DraftVisibility.all();
        }
        return DraftVisibility.only(authorizationEvaluator.targetIdsOf(Authority.EVENTS_EDIT, TargetType.EVENT).stream()
                .map(EventId::new)
                .collect(Collectors.toUnmodifiableSet()));
    }

    /**
     * Builds an {@link EventFilter} from the query parameters received by {@code listEvents}.
     * Returns {@code null} when the request implies an empty result without querying the
     * repository — specifically when {@code registeredBy=me} or {@code notRegisteredBy=me}
     * is requested but the current user has no member profile (silent no-op per design decision).
     *
     * @throws IllegalArgumentException when {@code registeredBy} or {@code notRegisteredBy}
     *         has an unsupported value (anything other than {@code "me"}), which propagates to HTTP 400.
     */
    @Nullable
    private EventFilter buildFilter(
            EventStatus status,
            String q,
            String organizer,
            UUID coordinator,
            String registeredBy,
            LocalDate dateFrom,
            LocalDate dateTo,
            Period deadlineWithin,
            String notRegisteredBy,
            List<UUID> eventTypeId,
            CurrentUserData currentUser) {

        EventFilter filter = status != null ? EventFilter.byStatus(toDomainStatus(status)) : EventFilter.all();

        if (q != null) {
            filter = filter.withFulltext(q);
        }

        if (organizer != null) {
            filter = filter.withOrganizer(organizer);
        }

        if (coordinator != null) {
            filter = filter.withCoordinator(new MemberId(coordinator));
        }

        if (dateFrom != null || dateTo != null) {
            filter = filter.withDateRange(dateFrom, dateTo);
        }

        if (deadlineWithin != null) {
            filter = filter.withDeadlineWithin(deadlineWithin);
        }

        if (registeredBy != null) {
            if (!"me".equals(registeredBy)) {
                throw new IllegalArgumentException(
                        "Unsupported registeredBy value: '" + registeredBy + "'. Only 'me' is currently accepted.");
            }
            if (!currentUser.isMember()) {
                return null;
            }
            filter = filter.withRegisteredBy(currentUser.memberId());
        }

        if (notRegisteredBy != null) {
            if (!"me".equals(notRegisteredBy)) {
                throw new IllegalArgumentException(
                        "Unsupported notRegisteredBy value: '" + notRegisteredBy + "'. Only 'me' is currently accepted.");
            }
            if (!currentUser.isMember()) {
                return null;
            }
            filter = filter.withNotRegisteredBy(currentUser.memberId());
        }

        if (eventTypeId != null && !eventTypeId.isEmpty()) {
            List<EventTypeId> typeIds = eventTypeId.stream()
                    .map(EventTypeId::new)
                    .toList();
            filter = filter.withEventTypeIds(typeIds);
        }

        return filter;
    }

    private static com.klabis.events.domain.EventStatus toDomainStatus(EventStatus status) {
        return status == null ? null : com.klabis.events.domain.EventStatus.valueOf(status.name());
    }

    private void validateSortFields(Sort sort) {
        final var allowedSortFields = Set.of(
                "id",
                "name",
                "eventDate",
                "location",
                "organizer",
                "status",
                "registrationDeadline"
        );

        for (Sort.Order order : sort) {
            if (!allowedSortFields.contains(order.getProperty())) {
                throw new IllegalArgumentException(
                        "Invalid sort field: " + order.getProperty() +
                        ". Allowed fields: " + allowedSortFields
                );
            }
        }
    }

    @Override
    public ResponseEntity<Void> publishEvent(
            @PathVariable UUID id) {

        eventManagementService.publishEvent(new EventId(id));
        return ResponseEntity.noContent().build();
    }

    @Override
    public ResponseEntity<TagSelectionResponse> getEventTagSelection(@PathVariable UUID id) {
        return ResponseEntity.ok(TagDtos.selection(eventManagementService.assignedTagSelection(new EventId(id))));
    }

    @Override
    public ResponseEntity<Void> changeEventTags(@PathVariable UUID id, ChangeTagsRequest request) {
        eventManagementService.changeEventTags(new EventId(id), TagDtos.tagIds(request));
        return ResponseEntity.noContent().build();
    }

    @Override
    public ResponseEntity<Void> cancelEvent(
            @PathVariable UUID id,
            CancelEventRequest request) {

        Event.CancelEvent command = request != null
                ? new Event.CancelEvent(request.cancellationReason())
                : Event.CancelEvent.withoutReason();
        eventManagementService.cancelEvent(new EventId(id), command);
        return ResponseEntity.noContent().build();
    }

    // Narrows the interface's inherited produces (which lists text/csv too, for documentation
    // purposes — see events.yaml) down to the HAL variant only. Without this, Spring sees two
    // handler methods both willing to serve text/csv (this one via the inherited mapping, plus
    // getAccommodationListAsCsv below) and refuses to dispatch — IllegalStateException: Ambiguous
    // handler methods.
    @GetMapping(value = EventsApi.PATH_GET_ACCOMMODATION_LIST, produces = {MediaTypes.HAL_FORMS_JSON_VALUE, "application/problem+json"})
    @Override
    public ResponseEntity<List<AccommodationListItemDto>> getAccommodationList(
            @PathVariable UUID eventId) {

        EventId id = new EventId(eventId);
        loadAuthorizedEventForAccommodation(id);
        AccommodationList accommodationList = accommodationListService.getAccommodationList(id);
        List<AccommodationListItemDto> items = toAccommodationListItems(accommodationList);

        HalResponseContext.setDomainList(accommodationList.rows());
        HalResponseContext.setContext(accommodationList);
        return ResponseEntity.ok(items);
    }

    @GetMapping(value = "/api/events/{eventId}/accommodation-list", produces = "text/csv")
    public ResponseEntity<byte[]> getAccommodationListAsCsv(
            @PathVariable UUID eventId) {

        EventId id = new EventId(eventId);
        loadAuthorizedEventForAccommodation(id);
        AccommodationList accommodationList = accommodationListService.getAccommodationList(id);
        List<AccommodationListItemDto> items = toAccommodationListItems(accommodationList);
        byte[] csv = csvRenderer.renderToBytes(items);

        String filename = "ubytovani-" + EventNameSlugifier.slugify(accommodationList.eventName()) + ".csv";

        return ResponseEntity.ok()
                .header("Content-Disposition", "attachment; filename=\"" + filename + "\"")
                .header("Content-Type", "text/csv; charset=UTF-8")
                .body(csv);
    }

    // Same produces narrowing as getAccommodationList.
    @GetMapping(value = EventsApi.PATH_GET_REGISTERED_LIST, produces = {MediaTypes.HAL_FORMS_JSON_VALUE, "application/problem+json"})
    @Override
    public ResponseEntity<List<RegisteredListItemDto>> getRegisteredList(@PathVariable UUID eventId) {
        requireOverviewAccess(eventId);

        RegisteredList registeredList = registeredListService.getRegisteredList(new EventId(eventId));

        HalResponseContext.setDomainList(registeredList.rows());
        HalResponseContext.setContext(registeredList);
        return ResponseEntity.ok(toRegisteredListItems(registeredList));
    }

    @GetMapping(value = "/api/events/{eventId}/registered-list", produces = "text/csv")
    public ResponseEntity<byte[]> getRegisteredListAsCsv(@PathVariable UUID eventId) {
        requireOverviewAccess(eventId);

        RegisteredList registeredList = registeredListService.getRegisteredList(new EventId(eventId));
        byte[] csv = registeredListCsvRenderer.renderToBytes(toRegisteredListItems(registeredList));

        return csvResponse("prihlaseni-" + EventNameSlugifier.slugify(registeredList.eventName()) + ".csv", csv);
    }

    @GetMapping(value = EventsApi.PATH_GET_TRANSPORT_LIST, produces = {MediaTypes.HAL_FORMS_JSON_VALUE, "application/problem+json"})
    @Override
    public ResponseEntity<TransportListDto> getTransportList(@PathVariable UUID eventId) {
        requireTransportListAccess(new EventId(eventId));

        TransportList transportList = transportListService.getTransportList(new EventId(eventId));

        HalResponseContext.setDomain(transportList);
        return ResponseEntity.ok(toTransportListDto(transportList));
    }

    @GetMapping(value = "/api/events/{eventId}/transport-list", produces = "text/csv")
    public ResponseEntity<byte[]> getTransportListAsCsv(@PathVariable UUID eventId) {
        requireTransportListAccess(new EventId(eventId));

        TransportList transportList = transportListService.getTransportList(new EventId(eventId));
        byte[] csv = transportListCsvRenderer.renderToBytes(toTransportListDto(transportList).rows());

        return csvResponse("doprava-" + EventNameSlugifier.slugify(transportList.eventName()) + ".csv", csv);
    }

    private static ResponseEntity<byte[]> csvResponse(String filename, byte[] csv) {
        return ResponseEntity.ok()
                .header("Content-Disposition", "attachment; filename=\"" + filename + "\"")
                .header("Content-Type", "text/csv; charset=UTF-8")
                .body(csv);
    }

    // Not declarative: see getAccommodationList in events.yaml.
    private void requireOverviewAccess(UUID eventId) {
        if (!EventAffordanceSupport.canOverviewRegistrations(authorizationEvaluator, eventId)) {
            throw new AccessDeniedException(
                    "Event lists require EVENTS:REGISTER_MEMBER authority or being the event coordinator");
        }
    }

    private void requireTransportListAccess(EventId eventId) {
        requireOverviewAccess(eventId.value());
        if (!eventManagementService.getEvent(eventId, false).isSharedTransportEnabled()) {
            throw new AccessDeniedException("Transport list is available only when the event offers shared transport");
        }
    }

    private static List<RegisteredListItemDto> toRegisteredListItems(RegisteredList registeredList) {
        return registeredList.rows().stream()
                .map(row -> RegisteredListItemDtoBuilder.builder()
                        .firstName(row.firstName())
                        .lastName(row.lastName())
                        .registrationNumber(row.registrationNumber())
                        .category(row.category())
                        .siCardNumber(row.siCardNumber())
                        .wantsToRentSi(row.wantsToRentSi())
                        .participationState(RegisteredListItemDtoParticipationState.fromValue(row.participationState().name()))
                        .excuseReason(row.excuseReason())
                        .internalNote(row.internalNote())
                        .build())
                .toList();
    }

    private static TransportListDto toTransportListDto(TransportList transportList) {
        return TransportListDtoBuilder.builder()
                .count(transportList.count())
                .rows(transportList.rows().stream()
                        .map(row -> TransportListRowDtoBuilder.builder()
                                .firstName(row.firstName())
                                .lastName(row.lastName())
                                .telephone(row.telephone())
                                .build())
                        .toList())
                .build();
    }

    private Event loadAuthorizedEventForAccommodation(EventId eventId) {
        Event event = eventManagementService.getEvent(eventId, false);
        if (!EventAffordanceSupport.canOverviewRegistrations(authorizationEvaluator, event.getId().value())) {
            throw AccommodationListAccessDeniedException.callerNotPermitted();
        }
        if (!event.isSharedAccommodationEnabled()) {
            throw AccommodationListAccessDeniedException.sharedAccommodationNotOffered();
        }
        return event;
    }

    private static List<AccommodationListItemDto> toAccommodationListItems(AccommodationList accommodationList) {
        return accommodationList.rows().stream()
                .map(EventController::toAccommodationListItem)
                .toList();
    }

    private static AccommodationListItemDto toAccommodationListItem(AccommodationList.AccommodationListRow row) {
        MemberAccommodationDto accommodationData = row.memberData();
        if (accommodationData == null) {
            return AccommodationListItemDtoBuilder.builder().build();
        }
        return AccommodationListItemDtoBuilder.builder()
                .firstName(accommodationData.firstName())
                .lastName(accommodationData.lastName())
                .identityCardNumber(accommodationData.identityCardNumber())
                .identityCardValidityDate(accommodationData.identityCardValidityDate())
                .dateOfBirth(accommodationData.dateOfBirth())
                .addressStreet(accommodationData.addressStreet())
                .addressCity(accommodationData.addressCity())
                .addressPostalCode(accommodationData.addressPostalCode())
                .addressCountry(accommodationData.addressCountry())
                .build();
    }

}

class EventAffordanceSupport {

    static final List<RegistrationAction> MEMBER_ACTIONS =
            List.of(RegistrationAction.UNREGISTER, RegistrationAction.EDIT, RegistrationAction.REGISTER);

    private static final List<Authority> REGISTRATION_OVERVIEW_AUTHORITIES =
            List.of(Authority.EVENTS_REGISTER_MEMBER, Authority.EVENTS_MANAGE_REGISTRATIONS);

    /**
     * Event-wide registration data (accommodation list, registration time, sorting by it). The
     * registrations manager holds EVENTS_REGISTER_MEMBER over everybody and passes; a holder of it over
     * specific members (a guardian, the member themself) does not, because the target kinds differ.
     */
    static boolean canOverviewRegistrations(AuthorizationEvaluator authorizationEvaluator, UUID eventId) {
        return authorizationEvaluator.isAllowed(REGISTRATION_OVERVIEW_AUTHORITIES, TargetRef.event(eventId));
    }

    static Link addManagementAffordances(Link selfLink, Event event) {
        UUID eventId = event.getId().value();

        Map<String, HalFormsOptionsDef> coordinatorsOptions = Map.of("coordinators",
                HalFormsOptionsDef.remote(methodOn(MembersApi.class).listMemberOptions()));

        switch (event.getStatus()) {
            case DRAFT:
                selfLink = selfLink.andAffordances(klabisAffordWithOptions(
                        methodOn(EventsApi.class).updateEvent(eventId, null), coordinatorsOptions));
                selfLink = selfLink.andAffordances(klabisAfford(methodOn(EventsApi.class).publishEvent(eventId)));
                selfLink = selfLink.andAffordances(klabisAfford(methodOn(EventsApi.class).cancelEvent(eventId, null)));
                break;

            case ACTIVE:
                selfLink = selfLink.andAffordances(klabisAffordWithOptions(
                        methodOn(EventsApi.class).updateEvent(eventId, null), coordinatorsOptions));
                selfLink = selfLink.andAffordances(klabisAfford(methodOn(EventsApi.class).cancelEvent(eventId, null)));
                break;

            case FINISHED:
            case CANCELLED:
                break;
        }

        return selfLink;
    }

    static Link addMemberRegistrationAffordances(Link selfLink, RepresentationModel<?> dtoModel, Event event,
                                                 @Nullable MemberId currentMemberId,
                                                 RegistrationEligibility eligibility) {
        if (currentMemberId == null) {
            return selfLink;
        }
        RegistrationOptions options = eligibility.of(event, currentMemberId);
        if (options.allows(RegistrationAction.REGISTER)) {
            klabisLinkTo(methodOn(EventRegistrationsApi.class).getRegistration(currentMemberId.value(), event.getId().value(), true))
                    .ifPresent(link -> dtoModel.add(link.withRel("newRegistration")));
        }
        return withRegistrationAffordances(selfLink, options, event, currentMemberId, MEMBER_ACTIONS, false);
    }

    static Link withRegistrationAffordances(Link selfLink, RegistrationOptions options, Event event,
                                            MemberId memberId, List<RegistrationAction> rendered,
                                            boolean unregisterReasonRequired) {
        Map<String, HalFormsOptionsDef> categoryOptions =
                Map.of("categoryId", new HalFormsOptionsDef.Inline(categoryInlineOptions(event)));

        List<Affordance> affordances = rendered.stream()
                .filter(options::allows)
                .flatMap(action -> registrationAffordance(action, event.getId().value(), memberId, categoryOptions,
                        unregisterReasonRequired).stream())
                .toList();
        return selfLink.andAffordances(affordances);
    }

    private static List<Affordance> registrationAffordance(RegistrationAction action, UUID eventId, MemberId memberId,
                                                     Map<String, HalFormsOptionsDef> categoryOptions,
                                                     boolean unregisterReasonRequired) {
        return switch (action) {
            case REGISTER -> klabisAffordWithOptions(
                    methodOn(EventRegistrationsApi.class).registerForEvent(eventId, memberId.value(), null, null),
                    categoryOptions);
            case EDIT -> klabisAffordWithOptions(
                    methodOn(EventRegistrationsApi.class).editRegistration(eventId, memberId.value(), null),
                    categoryOptions);
            case UNREGISTER -> klabisAffordWithDeleteBody(
                    methodOn(EventRegistrationsApi.class).unregisterFromEvent(eventId, memberId.value(), null, null),
                    unregisterReasonRequired ? Set.of("reason") : Set.of());
            case EXCUSE -> klabisAfford(
                    methodOn(EventRegistrationsApi.class).excuseRegistration(eventId, memberId.value(), null));
            case WITHDRAW_EXCUSE -> klabisAfford(
                    methodOn(EventRegistrationsApi.class).withdrawExcuse(eventId, memberId.value()));
        };
    }

    static void addCoordinatorAndEventTypeLinks(RepresentationModel<?> dtoModel, Event event) {
        event.getCoordinators().forEach(coordinatorId ->
                klabisLinkTo(methodOn(MembersApi.class).getMember(coordinatorId.value(), null))
                        .ifPresent(link -> dtoModel.add(link.withRel("coordinator"))));

        event.getEventTypeId().ifPresent(eventTypeId ->
                klabisLinkTo(methodOn(EventTypesApi.class).getEventType(eventTypeId.value()))
                        .ifPresent(link -> dtoModel.add(link.withRel("event-type"))));
    }

    @Nullable
    static MemberId resolveMemberId(Authentication auth) {
        if (auth instanceof KlabisJwtAuthenticationToken token) {
            return token.getMemberIdUuid()
                    .map(MemberId::new)
                    .orElse(null);
        }
        return null;
    }

    static List<HalFormsInlineOption> categoryInlineOptions(Event event) {
        return event.getCategories().stream()
                .map(category -> new HalFormsInlineOption(category.id().toString(), category.name()))
                .toList();
    }
}

@MvcComponent
class EventDetailsPostprocessor extends ModelWithDomainPostprocessor<EventDto, Event> {

    private final RegistrationEligibility registrationEligibility;
    private final AuthorizationEvaluator authorizationEvaluator;
    private final RegistrationManagementQuery registrationManagementQuery;
    private final SyncPairingLookup pairingLookup;
    private final SyncLinks syncLinks;
    private final TaggingPort taggingPort;
    private final boolean orisRegistrationDiscoveryAvailable;
    private final Clock clock;

    EventDetailsPostprocessor(RegistrationEligibility registrationEligibility,
                              RegistrationManagementQuery registrationManagementQuery, SyncPairingLookup pairingLookup,
                              SyncLinks syncLinks,
                              TaggingPort taggingPort,
                              AuthorizationEvaluator authorizationEvaluator,
                              Optional<OrisEventRegistrationDiscoveryPort> orisRegistrationDiscoveryPort,
                              Clock clock) {
        this.registrationEligibility = registrationEligibility;
        this.registrationManagementQuery = registrationManagementQuery;
        this.authorizationEvaluator = authorizationEvaluator;
        this.pairingLookup = pairingLookup;
        this.syncLinks = syncLinks;
        this.taggingPort = taggingPort;
        this.orisRegistrationDiscoveryAvailable = orisRegistrationDiscoveryPort.isPresent();
        this.clock = clock;
    }

    @Override
    public void process(EntityModel<EventDto> dtoModel, Event event) {
        UUID eventId = event.getId().value();

        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        MemberId currentMemberId = EventAffordanceSupport.resolveMemberId(auth);

        SyncTarget syncTarget = new SyncTarget(SyncEntityType.EVENT, eventId.toString());

        klabisLinkTo(methodOn(EventsApi.class).getEvent(eventId, null)).ifPresent(selfLinkBuilder -> {
            var selfLink = EventAffordanceSupport.addManagementAffordances(selfLinkBuilder.withSelfRel(), event);

            selfLink = EventAffordanceSupport.addMemberRegistrationAffordances(selfLink, dtoModel, event,
                    currentMemberId, registrationEligibility);

            if (offersOrisRegistrationDiscovery(event, syncTarget)) {
                selfLink = selfLink.andAffordances(klabisAfford(methodOn(OrisEventsApi.class).discoverOrisRegistrations(eventId, null)));
            }

            if (offersTagChange(event)) {
                selfLink = selfLink.andAffordances(klabisAffordWithOptions(
                        methodOn(EventsApi.class).changeEventTags(eventId, null),
                        Map.of("tagIds", HalFormsOptionsDef.remote(
                                methodOn(TagsApi.class).listTagOptions(TaggableObjectTypeParam.EVENT, true)))));
            }

            dtoModel.add(selfLink);
        });

        klabisLinkTo(methodOn(TagsApi.class).listAssignedTags(TaggableObjectTypeParam.EVENT, eventId))
                .ifPresent(link -> dtoModel.add(link.withRel("tags")));

        klabisLinkTo(methodOn(EventsApi.class).listEvents(null, null, null, null, null, null, null, null, null, null, null, null, null))
                .ifPresent(link -> dtoModel.add(link.withRel("collection")));

        if (event.getStatus() != com.klabis.events.domain.EventStatus.DRAFT) {
            klabisLinkTo(methodOn(EventRegistrationsApi.class).listRegistrations(eventId, null))
                    .ifPresent(link -> dtoModel.add(link.withRel("registrations").expand()));
        }

        if (registrationManagementQuery.mayChangeRegistrationOfOthers(event, currentMemberId)) {
            klabisLinkTo(methodOn(EventRegistrationsApi.class).getRegistrationManagement(eventId, null))
                    .ifPresent(link -> dtoModel.add(link.withRel("registrationManagement")));
        }

        klabisLinkTo(methodOn(CategoryPresetsApi.class).listPresets())
                .ifPresent(link -> dtoModel.add(link.withRel("categoryPresets")));

        EventAffordanceSupport.addCoordinatorAndEventTypeLinks(dtoModel, event);

        boolean canOverviewRegistrations = EventAffordanceSupport.canOverviewRegistrations(
                authorizationEvaluator, event.getId().value());

        if (canOverviewRegistrations && event.isSharedAccommodationEnabled()) {
            klabisLinkTo(methodOn(EventsApi.class).getAccommodationList(eventId))
                    .ifPresent(link -> dtoModel.add(link.withRel("accommodation-list")));
        }

        if (canOverviewRegistrations) {
            klabisLinkTo(methodOn(EventsApi.class).getRegisteredList(eventId))
                    .ifPresent(link -> dtoModel.add(link.withRel("registeredList")));
            if (event.isSharedTransportEnabled()) {
                klabisLinkTo(methodOn(EventsApi.class).getTransportList(eventId))
                        .ifPresent(link -> dtoModel.add(link.withRel("transportList")));
            }
        }

        if (canOverviewRegistrations && event.isRollCallOpen(LocalDate.now(clock))) {
            klabisLinkTo(methodOn(EventRegistrationsApi.class).getRollCall(eventId))
                    .ifPresent(link -> dtoModel.add(link.withRel("rollCall")));
        }

        syncLinks.addTo(dtoModel, syncTarget);
    }

    // The operation has no declarative authority (who may attach depends on the tag), so klabisAfford would
    // offer it to everyone; the template is offered only when the caller could actually change some tag.
    private boolean offersTagChange(Event event) {
        return event.getStatus() == com.klabis.events.domain.EventStatus.ACTIVE
                && !taggingPort.assignableTags(TaggableType.EVENT).isEmpty();
    }

    private boolean offersOrisRegistrationDiscovery(Event event, SyncTarget syncTarget) {
        return orisRegistrationDiscoveryAvailable
                && event.getStatus() == com.klabis.events.domain.EventStatus.ACTIVE
                && pairingLookup.pairingOf(syncTarget) == SyncPairing.ACTIVE;
    }
}

@MvcComponent
class EventSummaryPostprocessor extends ModelWithDomainPostprocessor<EventSummaryDto, Event> {

    private final RegistrationEligibility registrationEligibility;

    private final SyncLinks syncLinks;

    EventSummaryPostprocessor(RegistrationEligibility registrationEligibility, SyncLinks syncLinks) {
        this.registrationEligibility = registrationEligibility;
        this.syncLinks = syncLinks;
    }

    @Override
    public void process(EntityModel<EventSummaryDto> dtoModel, Event event) {
        UUID eventId = event.getId().value();

        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        MemberId currentMemberId = EventAffordanceSupport.resolveMemberId(auth);

        klabisLinkTo(methodOn(EventsApi.class).getEvent(eventId, null)).ifPresent(selfLinkBuilder -> {
            var selfLink = EventAffordanceSupport.addManagementAffordances(selfLinkBuilder.withSelfRel(), event);

            selfLink = EventAffordanceSupport.addMemberRegistrationAffordances(selfLink, dtoModel, event,
                    currentMemberId, registrationEligibility);

            dtoModel.add(selfLink);
        });

        EventAffordanceSupport.addCoordinatorAndEventTypeLinks(dtoModel, event);

        if (event.getStatus() == com.klabis.events.domain.EventStatus.DRAFT
                || event.getStatus() == com.klabis.events.domain.EventStatus.ACTIVE) {
            syncLinks.addTo(dtoModel, new SyncTarget(SyncEntityType.EVENT, eventId.toString()));
        }
    }
}

/**
 * Adds the collection-level affordances (create, and — when ORIS integration is active and the
 * caller has EVENTS:MANAGE — the three ORIS import/sync operations). The self link itself is built
 * by {@code HalResponseBodyAdvice} from the current request.
 */
@MvcComponent
class EventListPostprocessor implements RepresentationModelProcessor<PagedModel<EntityModel<EventSummaryDto>>> {

    private final boolean orisIntegrationActive;
    private final AuthorizationEvaluator authorizationEvaluator;

    EventListPostprocessor(Optional<OrisEventImportPort> orisEventImportPort, AuthorizationEvaluator authorizationEvaluator) {
        this.orisIntegrationActive = orisEventImportPort.isPresent();
        this.authorizationEvaluator = authorizationEvaluator;
    }

    @Override
    public PagedModel<EntityModel<EventSummaryDto>> process(PagedModel<EntityModel<EventSummaryDto>> model) {
        boolean hasManageAuthority = authorizationEvaluator.has(Authority.EVENTS_MANAGE);

        model.mapLink(IanaLinkRelations.SELF, selfLink -> {
            Link link = (Link) selfLink.andAffordances(klabisAffordWithOptions(
                    methodOn(EventsApi.class).createEvent(null),
                    Map.of("coordinators", HalFormsOptionsDef.remote(methodOn(MembersApi.class).listMemberOptions()))));
            if (orisIntegrationActive && hasManageAuthority) {
                link = link.andAffordances(klabisAfford(methodOn(OrisEventsApi.class).importEvent(null)));
                link = link.andAffordances(klabisAfford(methodOn(OrisEventsApi.class).importEventsBatch(null)));
                link = link.andAffordances(klabisAfford(methodOn(OrisEventsApi.class).syncAllUpcomingFromOris()));
            }
            return link;
        });
        klabisLinkTo(methodOn(CategoryPresetsApi.class).listPresets())
                .ifPresent(link -> model.add(link.withRel("categoryPresets")));
        klabisLinkTo(methodOn(MembersApi.class).listMemberOptions())
                .ifPresent(link -> model.add(link.withRel("coordinatorOptions")));
        klabisLinkTo(methodOn(TagsApi.class).listTagOptions(TaggableObjectTypeParam.EVENT, null))
                .ifPresent(link -> model.add(link.withRel("tagOptions")));
        return model;
    }
}

/**
 * Contributes the {@code event} relation to the accommodation list. The list is published by
 * {@code EventController#getAccommodationList} through {@link HalResponseContext#setContext}, so the
 * collection postprocessor can read the eventId even when the list is empty.
 */
@MvcComponent
class AccommodationListPostprocessor
        implements RepresentationModelProcessor<CollectionModel<EntityModel<AccommodationListItemDto>>> {

    @Override
    public CollectionModel<EntityModel<AccommodationListItemDto>> process(
            CollectionModel<EntityModel<AccommodationListItemDto>> model) {
        HalResponseContext.findContext(AccommodationList.class)
                .map(AccommodationList::eventId)
                .ifPresent(eventId -> klabisLinkTo(methodOn(EventsApi.class).getEvent(eventId, null))
                        .ifPresent(link -> model.add(link.withRel("event"))));
        return model;
    }
}

/**
 * Gives each accommodation row a {@code self} link pointing at the registration it projects.
 */
@MvcComponent
class AccommodationListItemPostprocessor
        extends ModelWithDomainPostprocessor<AccommodationListItemDto, AccommodationList.AccommodationListRow> {

    @Override
    public void process(EntityModel<AccommodationListItemDto> dtoModel, AccommodationList.AccommodationListRow row) {
        klabisLinkTo(methodOn(EventRegistrationsApi.class)
                .getRegistration(row.registration().memberId().value(), row.eventId(), false))
                .ifPresent(link -> dtoModel.add(link.withSelfRel()));
    }
}

/**
 * Contributes the {@code event} relation to the registered list; see {@link AccommodationListPostprocessor}.
 */
@MvcComponent
class RegisteredListPostprocessor
        implements RepresentationModelProcessor<CollectionModel<EntityModel<RegisteredListItemDto>>> {

    @Override
    public CollectionModel<EntityModel<RegisteredListItemDto>> process(
            CollectionModel<EntityModel<RegisteredListItemDto>> model) {
        HalResponseContext.findContext(RegisteredList.class)
                .map(RegisteredList::eventId)
                .ifPresent(eventId -> klabisLinkTo(methodOn(EventsApi.class).getEvent(eventId.value(), null))
                        .ifPresent(link -> model.add(link.withRel("event"))));
        return model;
    }
}

@MvcComponent
class RegisteredListItemPostprocessor
        extends ModelWithDomainPostprocessor<RegisteredListItemDto, RegisteredList.Row> {

    @Override
    public void process(EntityModel<RegisteredListItemDto> dtoModel, RegisteredList.Row row) {
        klabisLinkTo(methodOn(EventRegistrationsApi.class).getRegistration(row.memberId().value(), row.eventId().value(), false))
                .ifPresent(link -> dtoModel.add(link.withSelfRel()));
    }
}

@MvcComponent
class TransportListPostprocessor extends ModelWithDomainPostprocessor<TransportListDto, TransportList> {

    @Override
    public void process(EntityModel<TransportListDto> dtoModel, TransportList transportList) {
        klabisLinkTo(methodOn(EventsApi.class).getTransportList(transportList.eventId().value()))
                .ifPresent(link -> dtoModel.add(link.withSelfRel()));
        klabisLinkTo(methodOn(EventsApi.class).getEvent(transportList.eventId().value(), null))
                .ifPresent(link -> dtoModel.add(link.withRel("event")));
    }
}

@MvcComponent
class EventsRootPostprocessor implements RepresentationModelProcessor<EntityModel<RootModel>> {

    @Override
    public EntityModel<RootModel> process(EntityModel<RootModel> model) {
        klabisLinkTo(methodOn(EventsApi.class).listEvents(null, null, null, null, null, null, null, null, null, null, null, Pageable.unpaged(), null))
                .ifPresent(link -> model.add(link.withRel("events")));
        klabisLinkTo(methodOn(CategoryPresetsApi.class).createCategoryPreset(null))
                .ifPresent(link -> model.add(link.withRel("category-presets")));
        return model;
    }
}
