package com.klabis.events.infrastructure.restapi;

import com.klabis.common.concurrency.ConcurrencyConflicts;
import com.klabis.common.concurrency.OutdatedFormArea;
import com.klabis.common.mvc.MvcComponent;
import com.klabis.common.mvc.etag.EditStateETag;
import com.klabis.common.mvc.etag.EntityTag;
import com.klabis.common.mvc.etag.OutdatedForms;
import com.klabis.common.ui.HalResponseContext;
import com.klabis.common.ui.ModelWithDomainPostprocessor;
import com.klabis.common.users.ActingUser;
import com.klabis.events.EventCategoryId;
import com.klabis.events.EventId;
import com.klabis.events.application.EventActingCapacity;
import com.klabis.events.application.EventRegistrationPort;
import com.klabis.events.application.RegistrationAction;
import com.klabis.events.application.RegistrationDefaults;
import com.klabis.events.application.RegistrationDetail;
import com.klabis.events.application.RegistrationList;
import com.klabis.events.application.RegistrationEligibility;
import com.klabis.events.application.RollCall;
import com.klabis.events.application.RollCallPort;
import com.klabis.events.application.RegistrationManagementQuery;
import com.klabis.events.application.RegistrationManagementQuery.RegistrationManagement;
import com.klabis.events.application.RegistrationManagementQuery.Row;
import com.klabis.events.application.UnregisterReasonPolicy;
import com.klabis.events.domain.CarSeats;
import com.klabis.events.domain.Event;
import com.klabis.events.domain.EventRegistration;
import com.klabis.events.domain.ExcuseReason;
import com.klabis.events.domain.RegistrationNote;
import com.klabis.events.domain.RegistrationSyncId;
import com.klabis.events.domain.SharedServices;
import com.klabis.events.domain.SiCardNumber;
import com.klabis.events.domain.TransportChoice;
import org.springframework.util.StringUtils;
import com.klabis.members.CurrentUserData;
import com.klabis.members.MemberDto;
import com.klabis.members.MemberId;
import com.klabis.members.MemberLinks;
import com.klabis.members.Members;
import com.klabis.sync.domain.SyncEntityType;
import com.klabis.sync.domain.SyncTarget;
import com.klabis.sync.SyncLinks;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import org.springframework.hateoas.CollectionModel;
import org.jspecify.annotations.Nullable;
import org.springframework.util.Assert;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.MediaTypes;
import org.springframework.hateoas.server.ExposesResourceFor;
import org.springframework.hateoas.server.RepresentationModelProcessor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.klabis.common.ui.HalFormsSupport.*;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

@RestController
@RequestMapping(produces = MediaTypes.HAL_FORMS_JSON_VALUE)
@PrimaryAdapter
@ExposesResourceFor(EventRegistration.class)
class EventRegistrationController implements EventRegistrationsApi {

    private final EventRegistrationPort registrationService;
    private final Members members;
    private final RollCallPort rollCallService;
    private final EventActingCapacity actingCapacity;
    private final RegistrationManagementQuery registrationManagementQuery;
    private final ConcurrencyConflicts concurrencyConflicts;
    private final EditStateETag editStateETag;

    private static final String MEMBERSHIP_FEE_SELECTION_MISSED = "MEMBERSHIP_FEE_SELECTION_MISSED";

    public EventRegistrationController(EventRegistrationPort registrationService, Members members,
                                       RollCallPort rollCallService, EventActingCapacity actingCapacity,
                                       RegistrationManagementQuery registrationManagementQuery,
                                       ConcurrencyConflicts concurrencyConflicts,
                                       EditStateETag editStateETag) {
        this.concurrencyConflicts = concurrencyConflicts;
        this.editStateETag = editStateETag;
        this.rollCallService = rollCallService;
        this.actingCapacity = actingCapacity;
        this.registrationManagementQuery = registrationManagementQuery;
        this.registrationService = registrationService;
        this.members = members;
    }

    @Override
    public ResponseEntity<Void> registerForEvent(
            @PathVariable UUID eventId,
            @PathVariable UUID memberId,
            RegisterEventRequest request,
            @ActingUser CurrentUserData currentUser) {

        Event.RegisterCommand command = new Event.RegisterCommand(
                request.siCardNumber(),
                request.categoryId() != null ? new EventCategoryId(request.categoryId()) : null,
                transportChoice(request.transportChoice(), request.offeredCarSeats()),
                request.accommodationChoice() == RegisterEventRequestAccommodationChoice.WANTS_ACCOMMODATION,
                RegistrationNote.ofNullable(request.internalNote()),
                RegistrationNote.ofNullable(request.orisNote()),
                Boolean.TRUE.equals(request.wantsToRentSi()));
        registrationService.registerMember(new EventId(eventId), new MemberId(memberId), command,
                currentUser.userId());

        return ResponseEntity.created(
                linkTo(methodOn(EventRegistrationsApi.class).getRegistration(memberId,
                        eventId,
                        false)).toUri()
        ).build();
    }

    @Override
    public ResponseEntity<Void> unregisterFromEvent(
            @PathVariable UUID eventId,
            @PathVariable UUID memberId,
            UnregisterRequest request,
            @ActingUser CurrentUserData currentUser) {

        registrationService.unregisterMember(new EventId(eventId), new MemberId(memberId),
                request != null ? request.reason() : null, currentUser.userId());
        return ResponseEntity.noContent().build();
    }

    @Override
    public ResponseEntity<Void> editRegistration(
            @PathVariable UUID eventId,
            @PathVariable UUID memberId,
            EditRegistrationRequest request,
            String ifMatch,
            @ActingUser CurrentUserData currentUser) {

        EventId editedEvent = new EventId(eventId);
        MemberId editedMember = new MemberId(memberId);
        EntityTag openedWith = ifMatch != null ? EntityTag.fromIfMatch(ifMatch) : null;
        registrationService.editRegistration(editedEvent, editedMember, current -> {
            if (openedWith != null) {
                requireCurrentRegistrationForm(current, editedMember, openedWith);
            }
            return editCommand(request);
        }, currentUser.userId());

        return ResponseEntity.noContent().build();
    }

    private static Event.EditRegistrationCommand editCommand(EditRegistrationRequest request) {
        return new Event.EditRegistrationCommand(
                StringUtils.hasText(request.siCardNumber()) ? SiCardNumber.of(request.siCardNumber()) : null,
                request.categoryId() != null ? new EventCategoryId(request.categoryId()) : null,
                transportChoice(request.transportChoice(), request.offeredCarSeats()),
                request.accommodationChoice() == EditRegistrationRequestAccommodationChoice.WANTS_ACCOMMODATION,
                RegistrationNote.ofNullable(request.internalNote()),
                RegistrationNote.ofNullable(request.orisNote()),
                Boolean.TRUE.equals(request.wantsToRentSi())
        );
    }

    // Without a registration there is nothing to compare; the edit then reports that it is missing
    private void requireCurrentRegistrationForm(Event current, MemberId memberId, EntityTag openedWith) {
        Event.EditRegistrationCommand.from(current, memberId).ifPresent(stored -> OutdatedForms.requireCurrent(
                concurrencyConflicts, OutdatedFormArea.REGISTRATION,
                current.getId().value() + "/" + memberId.uuid(), openedWith, EntityTag.fingerprintOf(stored)));
    }

    private static TransportChoice transportChoice(@Nullable RegisterEventRequestTransportChoice choice,
                                                  @Nullable Integer seats) {
        return switch (choice) {
            case null -> new TransportChoice.NoTransport();
            case NONE -> new TransportChoice.NoTransport();
            case WANTS_TRANSPORT -> new TransportChoice.WantsTransport();
            case OFFERS_CAR -> new TransportChoice.OffersCar(offeredCarSeats(seats));
        };
    }

    private static TransportChoice transportChoice(@Nullable EditRegistrationRequestTransportChoice choice,
                                                  @Nullable Integer seats) {
        return switch (choice) {
            case null -> new TransportChoice.NoTransport();
            case NONE -> new TransportChoice.NoTransport();
            case WANTS_TRANSPORT -> new TransportChoice.WantsTransport();
            case OFFERS_CAR -> new TransportChoice.OffersCar(offeredCarSeats(seats));
        };
    }

    private static CarSeats offeredCarSeats(@Nullable Integer seats) {
        Assert.notNull(seats, "offeredCarSeats is required when the member offers a car");
        return new CarSeats(seats);
    }

    @Override
    public ResponseEntity<Void> excuseRegistration(
            @PathVariable UUID eventId,
            @PathVariable UUID memberId,
            ExcuseRegistrationRequest request) {

        registrationService.excuseRegistration(new EventId(eventId), new MemberId(memberId),
                ExcuseReason.of(request.reason()));
        return ResponseEntity.noContent().build();
    }

    @Override
    public ResponseEntity<Void> withdrawExcuse(
            @PathVariable UUID eventId,
            @PathVariable UUID memberId) {

        registrationService.withdrawExcuse(new EventId(eventId), new MemberId(memberId));
        return ResponseEntity.noContent().build();
    }

    @Override
    public ResponseEntity<List<RollCallItemDto>> getRollCall(@PathVariable UUID eventId) {
        requireRollCallAccess(eventId);

        RollCall rollCall = rollCallService.getRollCall(new EventId(eventId));
        List<RollCallItemDto> payload = rollCall.rows().stream()
                .map(row -> RollCallItemDtoBuilder.builder()
                        .memberId(row.memberId().value())
                        .firstName(row.firstName())
                        .lastName(row.lastName())
                        .telephone(row.telephone())
                        .present(row.present())
                        .build())
                .toList();

        HalResponseContext.setDomainList(rollCall.rows().stream()
                .map(row -> new RollCallRowView(eventId, row.memberId()))
                .toList());
        HalResponseContext.setContext(rollCall);
        return ResponseEntity.ok(payload);
    }

    @Override
    public ResponseEntity<Void> markPresence(
            @PathVariable UUID eventId,
            @PathVariable UUID memberId,
            MarkPresenceRequest request) {

        requireRollCallAccess(eventId);

        registrationService.markPresence(new EventId(eventId), new MemberId(memberId), request.present());
        return ResponseEntity.noContent().build();
    }

    // Not declarative: see getRollCall in events.yaml.
    private void requireRollCallAccess(UUID eventId) {
        if (!actingCapacity.actsForEveryoneAt(new EventId(eventId))) {
            throw new AccessDeniedException("Roll-call requires EVENTS:REGISTER_MEMBER or being the event coordinator");
        }
    }

    @Override
    public ResponseEntity<List<RegistrationSummaryDto>> listRegistrations(
            @PathVariable UUID eventId,
            @RequestParam(required = false) String sort) {

        RegistrationList list = registrationService.listRegistrations(new EventId(eventId), sort);
        Event event = list.event();
        Map<MemberId, MemberDto> memberIndex = list.members();
        List<EventRegistration> sorted = list.registrations();

        SharedServices services = event.sharedServices();
        List<RegistrationSummaryDto> payload = sorted.stream()
                .map(registration -> RegistrationDtoMapper.toDto(registration, memberIndex, members, event, services))
                .toList();
        List<RegistrationView> domainList = sorted.stream()
                .map(registration -> new RegistrationView(event, registration.memberId(), false))
                .toList();

        HalResponseContext.setDomainList(domainList);
        HalResponseContext.setDeferredContext(RegistrationsCollectionContext.class, () -> new RegistrationsCollectionContext(eventId));
        return ResponseEntity.ok(payload);
    }

    @Override
    public ResponseEntity<RegistrationDto> getRegistration(
            @PathVariable UUID memberId,
            @PathVariable UUID eventId,
            @RequestParam(required = false, defaultValue = "false") Boolean newRegistration) {

        MemberId targetMember = new MemberId(memberId);

        if (Boolean.TRUE.equals(newRegistration)) {
            RegistrationDefaults registrationDefaults = registrationService.registrationDefaults(
                    new EventId(eventId), targetMember);
            MemberDto memberDto = registrationDefaults.member();
            SharedServices services = registrationDefaults.event().sharedServices();
            RegistrationDto defaults = RegistrationDtoBuilder.builder()
                    .firstName(memberDto.firstName())
                    .lastName(memberDto.lastName())
                    .siCardNumber(memberDto.chipNumber())
                    .category(null)
                    .registeredAt(null)
                    .transportHint(RegistrationDtoMapper.transportHint(null, services.transport()))
                    .accommodationHint(RegistrationDtoMapper.accommodationHint(null, services.accommodation()))
                    .build();
            HalResponseContext.setDomain(new RegistrationView(registrationDefaults.event(), targetMember, true));
            return ResponseEntity.ok(defaults);
        }

        RegistrationDetail detail = registrationService.getRegistration(new EventId(eventId), targetMember);
        RegistrationDto payload = toRegistrationDto(detail.registration(), detail.event(), detail.member());
        HalResponseContext.setDomain(new RegistrationView(detail.event(), targetMember, false));
        Event.EditRegistrationCommand.from(detail.event(), targetMember)
                .ifPresent(stored -> editStateETag.send(EntityTag.fingerprintOf(stored)));
        return ResponseEntity.ok(payload);
    }

    @Override
    public ResponseEntity<RegistrationManagementDto> getRegistrationManagement(
            @PathVariable UUID eventId,
            @ActingUser CurrentUserData currentUser) {

        RegistrationManagement management = registrationManagementQuery.forEvent(new EventId(eventId), currentUser.userId());
        SharedServices services = management.event().sharedServices();

        RegistrationManagementDto payload = RegistrationManagementDtoBuilder.builder()
                .allowedRegistrationWindow(RegistrationManagementDtoAllowedRegistrationWindow.valueOf(management.window().name()))
                .deadlinePassed(management.deadlinePassed())
                .transportMode(TransportMode.valueOf(management.event().getTransportOffer().mode().name()))
                .sharedAccommodationEnabled(management.event().isSharedAccommodationEnabled())
                .siRentalAllowed(management.event().getSiPolicy().rentalAllowed())
                .groupFilters(management.groupFilters().stream()
                        .map(filter -> new RegistrationManagementGroupFilterDto(filter.id(), filter.name()))
                        .toList())
                .rows(management.rows().stream()
                        .map(row -> EntityModel.of(toRowDto(row, management.event(), services)))
                        .toList())
                .build();

        HalResponseContext.setContext(management);
        HalResponseContext.setDomain(management);
        return ResponseEntity.ok(payload);
    }

    private static RegistrationManagementRowDto toRowDto(Row row, Event event, SharedServices services) {
        return RegistrationManagementRowDtoBuilder.builder()
                .memberId(row.member().memberId())
                .firstName(row.member().firstName())
                .lastName(row.member().lastName())
                .profileSiCardNumber(row.member().chipNumber())
                .groupFilterIds(row.groupFilterIds())
                .blockedReason(row.blocked() ? MEMBERSHIP_FEE_SELECTION_MISSED : null)
                .registration(row.registration() == null ? null : toManagementRegistrationDto(row.registration(), event, services))
                .build();
    }

    private static RegistrationManagementRegistrationDto toManagementRegistrationDto(EventRegistration registration,
                                                                                    Event event,
                                                                                    SharedServices services) {
        return RegistrationManagementRegistrationDtoBuilder.builder()
                .siCardNumber(registration.siCardNumber() != null ? registration.siCardNumber().value() : null)
                .categoryId(registration.categoryId() != null ? registration.categoryId().value() : null)
                .wantsToRentSi(registration.wantsToRentSi())
                .transportChoice(RegistrationDtoMapper.transportChoice(registration, services.transport()))
                .transportStatus(RegistrationDtoMapper.shownStatus(registration, services.transport()))
                .offeredCarSeats(RegistrationDtoMapper.offeredCarSeats(registration, services.transport()))
                .accommodationChoice(RegistrationDtoMapper.accommodationChoice(registration, event))
                .accommodationStatus(RegistrationDtoMapper.shownStatus(registration, services.accommodation()))
                .internalNote(RegistrationNote.textOrNull(registration.internalNote()))
                .orisNote(RegistrationNote.textOrNull(registration.orisNote()))
                .registeredAt(registration.registeredAt())
                .build();
    }

    private RegistrationDto toRegistrationDto(EventRegistration registration, Event event, MemberDto member) {
        SharedServices services = event.sharedServices();
        return RegistrationDtoBuilder.builder()
                .firstName(member.firstName())
                .lastName(member.lastName())
                .siCardNumber(registration.siCardNumber() != null ? registration.siCardNumber().value() : null)
                .wantsToRentSi(registration.wantsToRentSi())
                .category(RegistrationDtoMapper.toCategoryDto(registration, event))
                .registeredAt(registration.registeredAt())
                .missingInOris(registration.missingInOris())
                .excused(registration.isExcused())
                .excuseReason(RegistrationDtoMapper.excuseReasonOrNull(registration))
                .transportChoice(RegistrationDtoMapper.transportChoice(registration, services.transport()))
                .transportStatus(RegistrationDtoMapper.shownStatus(registration, services.transport()))
                .offeredCarSeats(RegistrationDtoMapper.offeredCarSeats(registration, services.transport()))
                .transportHint(RegistrationDtoMapper.transportHint(registration, services.transport()))
                .accommodationChoice(RegistrationDtoMapper.accommodationChoice(registration, event))
                .accommodationStatus(RegistrationDtoMapper.shownStatus(registration, services.accommodation()))
                .accommodationHint(RegistrationDtoMapper.accommodationHint(registration, services.accommodation()))
                .internalNote(RegistrationNote.textOrNull(registration.internalNote()))
                .orisNote(RegistrationNote.textOrNull(registration.orisNote()))
                .build();
    }

    /**
     * Pairs the event with the target member for {@link RegistrationDetailsPostprocessor} — the
     * event alone is not enough to build the self/edit/unregister links, which depend on which
     * member the registration (or the "new" defaults) belongs to. The {@code prefill} flag marks
     * the new-registration defaults response, whose affordances differ from an existing
     * registration's (registerForEvent instead of edit/unregister).
     */
    record RegistrationView(Event event, MemberId memberId, boolean prefill) {
    }

    record RollCallRowView(UUID eventId, MemberId memberId) {
    }

}

record RegistrationsCollectionContext(UUID eventId) {
}

class RegistrationSyncTargets {

    static void addSyncLink(SyncLinks syncLinks, EntityModel<?> model, EventId eventId, MemberId memberId) {
        syncLinks.addTo(model, new SyncTarget(SyncEntityType.EVENT_REGISTRATION,
                new RegistrationSyncId(eventId, memberId).format()));
    }
}

@MvcComponent
class RegistrationSummaryPostprocessor
        extends ModelWithDomainPostprocessor<RegistrationSummaryDto, EventRegistrationController.RegistrationView> {

    private final RegistrationEligibility registrationEligibility;
    private final SyncLinks syncLinks;
    private final MemberLinks memberLinks;

    RegistrationSummaryPostprocessor(RegistrationEligibility registrationEligibility, SyncLinks syncLinks,
                                     MemberLinks memberLinks) {
        this.registrationEligibility = registrationEligibility;
        this.syncLinks = syncLinks;
        this.memberLinks = memberLinks;
    }

    @Override
    public void process(EntityModel<RegistrationSummaryDto> dtoModel, EventRegistrationController.RegistrationView view) {
        Event event = view.event();
        UUID eventId = event.getId().value();
        UUID rowMemberId = view.memberId().value();

        klabisLinkTo(methodOn(EventRegistrationsApi.class).getRegistration(rowMemberId, eventId, false))
                .ifPresent(selfLinkBuilder -> {
                    dtoModel.add(EventAffordanceSupport.withRegistrationAffordances(selfLinkBuilder.withSelfRel(),
                            registrationEligibility.of(event, view.memberId()), event, view.memberId(),
                            List.of(RegistrationAction.EDIT, RegistrationAction.EXCUSE,
                                    RegistrationAction.WITHDRAW_EXCUSE),
                            RegistrationTemplates.forCurrentUser(event, view.memberId(),
                                    RegistrationTemplates.Place.REGISTRATION, false)));
                });
        RegistrationDtoMapper.addTransportDriverLink(memberLinks, dtoModel, event, view.memberId());

        RegistrationSyncTargets.addSyncLink(syncLinks, dtoModel, event.getId(), view.memberId());
    }
}

/**
 * Adds the collection-level {@code event} link — always present, regardless of whether the event
 * has any registrations. The eventId is published by {@code listRegistrations} through
 * {@link HalResponseContext}, since {@code CollectionModel<EntityModel<RegistrationSummaryDto>>}
 * carries no reference back to the event when the list is empty. The self link itself is built by
 * {@code HalResponseBodyAdvice}.
 */
@MvcComponent
class RegistrationListPostprocessor
        implements RepresentationModelProcessor<CollectionModel<EntityModel<RegistrationSummaryDto>>> {

    @Override
    public CollectionModel<EntityModel<RegistrationSummaryDto>> process(
            CollectionModel<EntityModel<RegistrationSummaryDto>> model) {
        HalResponseContext.findContext(RegistrationsCollectionContext.class)
                .map(RegistrationsCollectionContext::eventId)
                .flatMap(eventId -> klabisLinkTo(methodOn(EventsApi.class).getEvent(eventId, null)))
                .ifPresent(l -> model.add(l.withRel("event")));
        return model;
    }
}

@MvcComponent
class RegistrationDetailsPostprocessor
        extends ModelWithDomainPostprocessor<RegistrationDto, EventRegistrationController.RegistrationView> {

    private final RegistrationEligibility registrationEligibility;
    private final UnregisterReasonPolicy unregisterReasonPolicy;
    private final SyncLinks syncLinks;
    private final MemberLinks memberLinks;

    RegistrationDetailsPostprocessor(RegistrationEligibility registrationEligibility,
                                     UnregisterReasonPolicy unregisterReasonPolicy, SyncLinks syncLinks,
                                     MemberLinks memberLinks) {
        this.registrationEligibility = registrationEligibility;
        this.unregisterReasonPolicy = unregisterReasonPolicy;
        this.syncLinks = syncLinks;
        this.memberLinks = memberLinks;
    }

    @Override
    public void process(EntityModel<RegistrationDto> dtoModel, EventRegistrationController.RegistrationView view) {
        Event event = view.event();
        MemberId memberId = view.memberId();
        UUID eventId = event.getId().value();

        klabisLinkTo(methodOn(EventRegistrationsApi.class).getRegistration(memberId.value(), eventId, false))
                .ifPresent(selfLinkBuilder -> {
                    List<RegistrationAction> rendered = view.prefill()
                            ? List.of(RegistrationAction.REGISTER)
                            : List.of(RegistrationAction.EDIT, RegistrationAction.UNREGISTER, RegistrationAction.EXCUSE,
                                    RegistrationAction.WITHDRAW_EXCUSE);
                    dtoModel.add(EventAffordanceSupport.withRegistrationAffordances(selfLinkBuilder.withSelfRel(),
                            registrationEligibility.of(event, memberId), event, memberId, rendered,
                            RegistrationTemplates.forCurrentUser(event, memberId,
                                    RegistrationTemplates.Place.REGISTRATION,
                                    unregisterReasonRequiredFor(memberId))));
                });
        if (!view.prefill()) {
            RegistrationDtoMapper.addTransportDriverLink(memberLinks, dtoModel, event, memberId);
        }
        klabisLinkTo(methodOn(EventsApi.class).getEvent(eventId, null))
                .map(l -> l.withRel("event"))
                .ifPresent(dtoModel::add);

        if (!view.prefill()) {
            RegistrationSyncTargets.addSyncLink(syncLinks, dtoModel, event.getId(), memberId);
        }
    }

    private boolean unregisterReasonRequiredFor(MemberId memberId) {
        return CurrentUserData.from(SecurityContextHolder.getContext().getAuthentication())
                .map(user -> unregisterReasonPolicy.isRequired(user.userId(), memberId))
                .orElse(true);
    }
}

@MvcComponent
class RollCallPostprocessor implements RepresentationModelProcessor<CollectionModel<EntityModel<RollCallItemDto>>> {

    @Override
    public CollectionModel<EntityModel<RollCallItemDto>> process(CollectionModel<EntityModel<RollCallItemDto>> model) {
        HalResponseContext.findContext(RollCall.class)
                .map(RollCall::eventId)
                .ifPresent(eventId -> klabisLinkTo(methodOn(EventsApi.class).getEvent(eventId.value(), null))
                        .ifPresent(link -> model.add(link.withRel("event"))));
        return model;
    }
}

@MvcComponent
class RollCallItemPostprocessor
        extends ModelWithDomainPostprocessor<RollCallItemDto, EventRegistrationController.RollCallRowView> {

    @Override
    public void process(EntityModel<RollCallItemDto> dtoModel, EventRegistrationController.RollCallRowView row) {
        klabisLinkTo(methodOn(EventRegistrationsApi.class).markPresence(row.eventId(), row.memberId().value(), null))
                .ifPresent(selfLinkBuilder -> dtoModel.add(selfLinkBuilder.withSelfRel().andAffordances(
                        klabisAfford(methodOn(EventRegistrationsApi.class)
                                .markPresence(row.eventId(), row.memberId().value(), null)))));
    }
}

@MvcComponent
class RegistrationManagementPostprocessor
        extends ModelWithDomainPostprocessor<RegistrationManagementDto, RegistrationManagement> {

    @Override
    public void process(EntityModel<RegistrationManagementDto> dtoModel, RegistrationManagement management) {
        UUID eventId = management.event().getId().value();
        klabisLinkTo(methodOn(EventRegistrationsApi.class).getRegistrationManagement(eventId, null))
                .ifPresent(link -> dtoModel.add(link.withSelfRel()));
        klabisLinkTo(methodOn(EventsApi.class).getEvent(eventId, null))
                .ifPresent(link -> dtoModel.add(link.withRel("event")));
    }
}

@MvcComponent
class RegistrationManagementRowPostprocessor implements RepresentationModelProcessor<EntityModel<RegistrationManagementRowDto>> {

    private final MemberLinks memberLinks;

    RegistrationManagementRowPostprocessor(MemberLinks memberLinks) {
        this.memberLinks = memberLinks;
    }

    @Override
    public EntityModel<RegistrationManagementRowDto> process(EntityModel<RegistrationManagementRowDto> model) {
        RegistrationManagement management = HalResponseContext.findContext(RegistrationManagement.class).orElse(null);
        if (management == null) {
            return model;
        }
        UUID memberId = model.getContent().memberId();
        Row row = management.rows().stream()
                .filter(candidate -> candidate.member().memberId().equals(memberId))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("No management row for member " + memberId));
        Event event = management.event();
        UUID eventId = event.getId().value();

        klabisLinkTo(methodOn(EventRegistrationsApi.class).getRegistration(memberId, eventId, false)).ifPresent(link -> {
            model.add(EventAffordanceSupport.withRegistrationAffordances(link.withSelfRel(), row.options(), event,
                    new MemberId(memberId),
                    List.of(RegistrationAction.REGISTER, RegistrationAction.EDIT, RegistrationAction.UNREGISTER),
                    RegistrationTemplates.forCurrentUser(event, new MemberId(memberId),
                            RegistrationTemplates.Place.MANAGEMENT_ROW, row.unregisterReasonRequired())));
            if (row.registration() != null) {
                model.add(link.withRel("registration"));
            }
        });
        memberLinks.memberItem(memberId)
                .ifPresent(link -> model.add(link.withRel("member")));
        RegistrationDtoMapper.addTransportDriverLink(memberLinks, model, event, new MemberId(memberId));
        return model;
    }
}
