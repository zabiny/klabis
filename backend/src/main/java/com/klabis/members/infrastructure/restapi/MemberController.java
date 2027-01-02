package com.klabis.members.infrastructure.restapi;

import com.klabis.common.authorization.AuthorizationEvaluator;
import com.klabis.common.authorization.TargetRef;
import com.klabis.common.concurrency.ConcurrencyConflicts;
import com.klabis.common.concurrency.OutdatedFormArea;
import com.klabis.common.mvc.MvcComponent;
import com.klabis.common.mvc.etag.EditStateETag;
import com.klabis.common.mvc.etag.EntityTag;
import com.klabis.common.mvc.etag.OutdatedForms;
import com.klabis.common.ui.HalFormsCustomization;
import com.klabis.common.ui.HalResponseContext;
import com.klabis.common.ui.ModelWithDomainPostprocessor;
import com.klabis.common.ui.RootModel;
import com.klabis.common.users.Authority;
import com.klabis.common.users.UserId;
import com.klabis.common.users.ActingUser;
import com.klabis.members.Members;
import com.klabis.members.CurrentUserData;
import com.klabis.members.MemberId;
import com.klabis.members.application.MemberAccountActivationPort;
import com.klabis.members.application.ManagementPort;
import com.klabis.members.application.MemberDetail;
import com.klabis.members.application.MemberListItem;
import com.klabis.members.application.MemberListQuery;
import com.klabis.members.application.MemberDiscoveryPort;
import com.klabis.members.application.MemberViewAccess;
import com.klabis.members.application.MemberViewPort;
import com.klabis.members.domain.Member;
import com.klabis.members.domain.MemberFilter;
import com.klabis.members.legalguardiangroup.LegalGuardianGroupId;
import com.klabis.members.legalguardiangroup.infrastructure.restapi.MemberLegalGuardianGroup;
import com.klabis.sync.domain.SyncEntityType;
import com.klabis.sync.domain.SyncTarget;
import com.klabis.sync.SyncLinks;
import jakarta.validation.Valid;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.core.convert.ConversionService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.hateoas.*;
import org.springframework.hateoas.server.ExposesResourceFor;
import org.springframework.hateoas.server.RepresentationModelProcessor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.ErrorResponseException;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import static com.klabis.common.ui.HalFormsSupport.klabisAfford;
import static com.klabis.common.ui.HalFormsSupport.klabisLinkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

@PrimaryAdapter
@RestController
@RequestMapping(produces = MediaTypes.HAL_FORMS_JSON_VALUE)
@ExposesResourceFor(Member.class)
public class MemberController implements MembersApi {

    private final ManagementPort managementService;
    private final ConversionService conversionService;
    private final Optional<MemberDiscoveryPort> memberDiscoveryPort;
    private final AuthorizationEvaluator authorizationEvaluator;
    private final MemberViewPort memberViewPort;
    private final Members members;
    private final ConcurrencyConflicts concurrencyConflicts;
    private final EditStateETag editStateETag;

    public MemberController(
            ManagementPort managementService,
            ConversionService conversionService,
            Optional<MemberDiscoveryPort> memberDiscoveryPort,
            AuthorizationEvaluator authorizationEvaluator,
            MemberViewPort memberViewPort,
            Members members,
            ConcurrencyConflicts concurrencyConflicts,
            EditStateETag editStateETag) {
        this.concurrencyConflicts = concurrencyConflicts;
        this.editStateETag = editStateETag;
        this.managementService = managementService;
        this.conversionService = conversionService;
        this.memberDiscoveryPort = memberDiscoveryPort;
        this.authorizationEvaluator = authorizationEvaluator;
        this.memberViewPort = memberViewPort;
        this.members = members;
    }

    /**
     * Runs the exact same discovery pass the scheduled trigger runs
     * — this only lets a human start it once, deliberately, before the
     * schedule is relied upon. Running it twice brings nobody in twice: already-paired
     * members are skipped identically either way.
     * <p>
     * The only implementation of {@link MemberDiscoveryPort} only exists under the
     * {@code oris} profile ({@code @OrisIntegrationComponent}); without it there is nothing to trigger.
     */
    @Override
    public ResponseEntity<Void> importFromOris() {
        return memberDiscoveryPort
                .map(port -> {
                    port.discoverNewMembers();
                    return ResponseEntity.noContent().<Void>build();
                })
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @Override
    public ResponseEntity<Void> updateMember(
            @PathVariable UUID id,
            UpdateMemberRequest request,
            String ifMatch,
            @ActingUser CurrentUserData currentUser) {

        EntityTag openedWith = EntityTag.required(ifMatch);
        MemberId memberId = new MemberId(id);
        Member updatedMember = managementService.updateMember(memberId, current -> {
            // Compared first: an outdated form is reported as such even when its values can no longer be processed
            OutdatedForms.requireCurrent(concurrencyConflicts, OutdatedFormArea.MEMBER, memberId.uuid(),
                    openedWith, EntityTag.of(current.getVersion()));
            return UpdateMemberRequestMapper.toCommand(request, Member.UpdateMember.from(current),
                    currentUser.userId());
        });

        List<String> warnings = updatedMember.birthNumberConsistencyWarnings();
        if (!warnings.isEmpty()) {
            return ResponseEntity.noContent()
                    .header("X-Warnings", warnings.toArray(String[]::new))
                    .build();
        }
        return ResponseEntity.noContent().build();
    }

    @Override
    public ResponseEntity<Void> resumeMember(
            @PathVariable UUID id,
            @ActingUser UserId currentUserId) {

        var command = new Member.ResumeMembership(currentUserId);
        managementService.resumeMember(new MemberId(id), command);
        return ResponseEntity.noContent()
                .location(linkTo(methodOn(MembersApi.class).listMembers(null, null, null, Pageable.unpaged(), null)).toUri())
                .build();
    }

    @Override
    public ResponseEntity<Void> suspendMember(
            @PathVariable UUID id,
            SuspendMembershipRequest request,
            @ActingUser UserId currentUserId) {

        var command = new Member.SuspendMembership(
                currentUserId,
                conversionService.convert(request.reason(), com.klabis.members.domain.DeactivationReason.class),
                request.note()
        );

        Set<LegalGuardianGroupId> cascadeGroupIds = request.cascadeGroupIds() == null
                ? Set.of()
                : request.cascadeGroupIds().stream().map(LegalGuardianGroupId::new).collect(Collectors.toSet());

        managementService.suspendMember(new MemberId(id), command, cascadeGroupIds);
        return ResponseEntity.noContent()
                .location(linkTo(methodOn(MembersApi.class).listMembers(null, null, null, Pageable.unpaged(), null)).toUri())
                .build();
    }

    @Override
    public ResponseEntity<List<MemberOptionResponse>> listMemberOptions() {
        List<MemberOptionResponse> options = members.activeMemberOptionsExcluding(Set.of()).stream()
                .map(option -> MemberOptionResponseBuilder.builder()
                        .prompt(option.prompt())
                        .value(option.memberId().uuid().toString())
                        .build())
                .toList();
        return ResponseEntity.ok(options);
    }

    @Override
    public ResponseEntity<Page<MemberSummaryResponse>> listMembers(
            @Valid @RequestParam(required = false) String q,
            @Valid @RequestParam(required = false) String status,
            @Valid @RequestParam(required = false) Boolean incomplete,
            @PageableDefault(size = 10, sort = {"lastName", "firstName"}, direction = Sort.Direction.ASC) @ParameterObject Pageable pageable,
            @ActingUser CurrentUserData currentUser) {

        validateSortFields(pageable.getSort());

        // Resolved only for those who may read the column, so lookups for others would not be wasted.
        boolean showsContact = authorizationEvaluator.canReadField(MemberSummaryResponse.class, "displayContact", null);
        MemberListQuery query = new MemberListQuery(parseStatus(status), q, Boolean.TRUE.equals(incomplete), showsContact);

        Page<MemberListItem> memberPage = memberViewPort.listMembers(query, pageable);

        HalResponseContext.setDomainList(memberPage.map(MemberListItem::member).getContent());

        return ResponseEntity.ok(memberPage.map(item -> {
            MemberSummaryResponse summary = conversionService.convert(item.member(), MemberSummaryResponse.class);
            if (item.effectiveContact() == null) {
                return summary;
            }
            return MemberSummaryResponseBuilder.builder(summary)
                    .displayContact(conversionService.convert(item.effectiveContact(), DisplayContact.class))
                    .build();
        }));
    }

    private MemberFilter.StatusFilter parseStatus(String status) {
        if (status == null) {
            return null;
        }
        try {
            return MemberFilter.StatusFilter.valueOf(status.toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new ErrorResponseException(HttpStatus.BAD_REQUEST,
                    ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST,
                            "Invalid status filter value: " + status +
                            ". Allowed values: ACTIVE, INACTIVE, ALL"
                    ),
                    null);
        }
    }

    private static final List<Authority> EDIT_VIEW_AUTHORITIES = List.of(Authority.MEMBERS_MANAGE, Authority.MEMBERS_EDIT_PROFILE);
    private static final Set<String> ALLOWED_SORT_FIELDS = Set.of("firstName", "lastName", "registrationNumber");

    private void validateSortFields(Sort sort) {
        for (Sort.Order order : sort) {
            if (!ALLOWED_SORT_FIELDS.contains(order.getProperty())) {
                throw new ErrorResponseException(HttpStatus.BAD_REQUEST,
                        ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST,
                                "Invalid sort field: " + order.getProperty() +
                                ". Allowed fields: " + ALLOWED_SORT_FIELDS
                        ),
                        null);
            }
        }
    }

    @Override
    public ResponseEntity<MemberDetailsResponse> getMember(
            @PathVariable UUID id,
            @ActingUser CurrentUserData currentUser) {

        MemberId memberId = new MemberId(id);
        MemberDetail detail = memberViewPort.getMemberDetail(memberId, currentUser.userId(), viewAccessTo(memberId));

        HalResponseContext.setContext(new MemberLegalGuardianGroup(detail.guardianGroup()));

        HalResponseContext.setDomain(detail.member());
        MemberDetailsResponse response = conversionService.convert(detail.member(), MemberDetailsResponse.class);
        editStateETag.send(EntityTag.of(detail.member().getVersion()));
        return ResponseEntity.ok(MemberDetailsResponseBuilder.builder(response)
                .missingData(detail.missingData().stream().map(item -> MissingDataItem.valueOf(item.name())).toList())
                .displayContact(conversionService.convert(detail.effectiveContact(), DisplayContact.class))
                .build());
    }

    // The birth number rule is asked of the response field itself so the audit can never disagree with what is serialized.
    private MemberViewAccess viewAccessTo(MemberId memberId) {
        TargetRef member = TargetRef.member(memberId.uuid());
        return new MemberViewAccess(
                authorizationEvaluator.isAllowed(EDIT_VIEW_AUTHORITIES, member),
                authorizationEvaluator.canReadField(MemberDetailsResponse.class, "birthNumber", member));
    }

}

// Runs before MemberLegalGuardianGroupLinkProcessor, which extends the self link created here.
@MvcComponent
@Order(Ordered.HIGHEST_PRECEDENCE)
class MemberDetailsPostprocessor extends ModelWithDomainPostprocessor<MemberDetailsResponse, Member> {

    private final MemberAccountActivationPort accountActivationPort;
    private final SyncLinks syncLinks;

    MemberDetailsPostprocessor(MemberAccountActivationPort accountActivationPort, SyncLinks syncLinks) {
        this.accountActivationPort = accountActivationPort;
        this.syncLinks = syncLinks;
    }

    @Override
    public void process(EntityModel<MemberDetailsResponse> dtoModel, Member member) {
        MemberSelfLinkSupport.addSelfLinkWithAffordances(dtoModel, member);

        if (accountActivationPort.isAvailableFor(member)) {
            UUID id = member.getId().uuid();
            dtoModel.mapLink(IanaLinkRelations.SELF, self -> (Link) self.andAffordances(
                    klabisAfford(methodOn(MemberAccountActivationApi.class).sendMemberAccountActivation(id))));
        }

        klabisLinkTo(methodOn(MembersApi.class).listMembers(null, null, null, Pageable.unpaged(), null))
                .ifPresent(link -> dtoModel.add(link.withRel("collection")));

        syncLinks.addTo(dtoModel, new SyncTarget(SyncEntityType.MEMBER, member.getId().uuid().toString()));
    }
}

@MvcComponent
class MemberSummaryPostprocessor extends ModelWithDomainPostprocessor<MemberSummaryResponse, Member> {

    private final SyncLinks syncLinks;

    MemberSummaryPostprocessor(SyncLinks syncLinks) {
        this.syncLinks = syncLinks;
    }

    @Override
    public void process(EntityModel<MemberSummaryResponse> dtoModel, Member member) {
        MemberSelfLinkSupport.addSelfLinkWithAffordances(dtoModel, member);
        syncLinks.addTo(dtoModel, new SyncTarget(SyncEntityType.MEMBER, member.getId().uuid().toString()));
    }
}

/**
 * Self link + status-dependent affordances (suspend/resume) are identical for the member detail
 * and summary DTOs — the logic only touches {@code Member} and {@code RepresentationModel.add},
 * neither of which depends on the DTO's generic type.
 */
final class MemberSelfLinkSupport {

    private MemberSelfLinkSupport() {
    }

    static void addSelfLinkWithAffordances(RepresentationModel<?> dtoModel, Member member) {
        UUID memberId = member.getId().uuid();

        klabisLinkTo(methodOn(MembersApi.class).getMember(memberId, null)).map(link -> {
            var self = link.withSelfRel()
                    .andAffordances(klabisAfford(methodOn(MembersApi.class).updateMember(memberId, null, null, null)));
            if (member.isActive()) {
                self = self.andAffordances(klabisAfford(
                        methodOn(MembersApi.class).suspendMember(memberId, null, null)));
            } else {
                self = self.andAffordances(klabisAfford(methodOn(MembersApi.class).resumeMember(memberId, null)));
            }
            return (Link) self;
        }).ifPresent(dtoModel::add);
    }
}

@MvcComponent
class MemberListPostprocessor implements RepresentationModelProcessor<PagedModel<EntityModel<MemberSummaryResponse>>> {

    @Override
    public PagedModel<EntityModel<MemberSummaryResponse>> process(PagedModel<EntityModel<MemberSummaryResponse>> pagedModel) {
        pagedModel.mapLink(IanaLinkRelations.SELF, selfLink -> (Link) selfLink
                .andAffordances(klabisAfford(methodOn(MembersApi.class).updateMember(null, null, null, null)))
                .andAffordances(klabisAfford(
                        methodOn(RegistrationApi.class).registerMember(null, null),
                        HalFormsCustomization.options(LegalGuardianOptions.forRegistration()))));
        return pagedModel;
    }
}

@MvcComponent
class MembersRootPostprocessor implements RepresentationModelProcessor<EntityModel<RootModel>> {

    @Override
    public EntityModel<RootModel> process(EntityModel<RootModel> model) {
        klabisLinkTo(methodOn(MembersApi.class).listMembers(null, null, null, Pageable.unpaged(), null))
                .ifPresent(link -> model.add(link.withRel("members")));
        return model;
    }
}
