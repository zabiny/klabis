package com.klabis.groups.traininggroup.infrastructure.restapi;

import com.klabis.common.authorization.AuthorizationEvaluator;
import com.klabis.common.authorization.TargetRef;
import com.klabis.common.authorization.TargetType;
import com.klabis.common.exceptions.InsufficientAuthorityException;
import com.klabis.common.groups.domain.GroupMembership;
import com.klabis.common.mvc.MvcComponent;
import com.klabis.common.ui.*;
import com.klabis.common.users.ActingUser;
import com.klabis.common.users.Authority;
import com.klabis.common.groups.infrastructure.restapi.*;
import com.klabis.groups.traininggroup.TrainingGroupId;
import com.klabis.groups.traininggroup.application.TrainingGroupManagementPort;
import com.klabis.groups.traininggroup.domain.AgeRange;
import com.klabis.groups.traininggroup.domain.TrainingGroup;
import com.klabis.members.CurrentUserData;
import com.klabis.members.LegalGuardians;
import com.klabis.members.MemberDto;
import com.klabis.members.MemberId;
import com.klabis.members.Members;
import com.klabis.members.infrastructure.restapi.MembersApi;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import org.jspecify.annotations.Nullable;
import org.springframework.hateoas.*;
import org.springframework.hateoas.server.ExposesResourceFor;
import org.springframework.hateoas.server.RepresentationModelProcessor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Clock;
import java.time.LocalDate;
import java.util.*;
import java.util.function.Supplier;
import java.util.stream.Collectors;

import static com.klabis.common.ui.HalFormsSupport.*;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

@PrimaryAdapter
@RestController
@RequestMapping(produces = MediaTypes.HAL_FORMS_JSON_VALUE)
@ExposesResourceFor(TrainingGroup.class)
class TrainingGroupController implements TrainingGroupsApi {

    private final TrainingGroupManagementPort trainingGroupManagementService;
    private final AuthorizationEvaluator authorizationEvaluator;
    private final TrainingGroupListAccess listAccess;
    private final Members members;
    private final LegalGuardians legalGuardians;
    private final Clock clock;

    TrainingGroupController(TrainingGroupManagementPort trainingGroupManagementService,
                            AuthorizationEvaluator authorizationEvaluator,
                            TrainingGroupListAccess listAccess,
                            Members members,
                            LegalGuardians legalGuardians,
                            Clock clock) {
        this.trainingGroupManagementService = trainingGroupManagementService;
        this.authorizationEvaluator = authorizationEvaluator;
        this.listAccess = listAccess;
        this.members = members;
        this.legalGuardians = legalGuardians;
        this.clock = clock;
    }

    @Override
    public ResponseEntity<Void> createTrainingGroup(CreateTrainingGroupRequest request) {

        AgeRange ageRange = new AgeRange(request.minAge(), request.maxAge());
        TrainingGroup.CreateTrainingGroup command = new TrainingGroup.CreateTrainingGroup(
                request.name(), new MemberId(request.trainerId()), ageRange);
        TrainingGroup group = trainingGroupManagementService.createTrainingGroup(command);

        return ResponseEntity.created(
                linkTo(methodOn(TrainingGroupsApi.class).getTrainingGroup(group.getId().uuid(), null)).toUri()
        ).build();
    }

    @Override
    public ResponseEntity<List<TrainingGroupSummaryResponse>> listTrainingGroups() {

        List<TrainingGroup> groups = listAccess.visibleGroups().orElseThrow(() ->
                new InsufficientAuthorityException("GROUPS:TRAINING or being a trainer of a training group required"));

        HalResponseContext.setDomainList(groups);
        return ResponseEntity.ok(groups.stream().map(this::toSummaryResponse).toList());
    }

    // The response record is hand-written because trainers/members are List<EntityModel<X>> — each
    // item carries its own _links/_templates, which the generator cannot express. Everything else,
    // the payload type included, comes from the spec.
    @Override
    public ResponseEntity<TrainingGroupResponse> getTrainingGroup(
            UUID id,
            @ActingUser CurrentUserData currentUser) {

        TrainingGroupId groupId = new TrainingGroupId(id);
        TrainingGroup group = trainingGroupManagementService.getTrainingGroup(groupId);

        boolean hasTrainingAuthority = authorizationEvaluator.has(Authority.GROUPS_TRAINING);
        boolean isMember = currentUser.isMemberOf(group::hasMember);
        boolean isTrainer = authorizationEvaluator.has(Authority.GROUPS_OWNER, TargetRef.group(id));
        boolean fullView = hasTrainingAuthority || isTrainer;

        // Guardianship is the fallback only: a full-view caller or a trainee must not pay the extra cross-module lookup.
        boolean isGuardian = !fullView && !isMember && isGuardianOfTrainee(group, currentUser);

        if (!fullView && !isMember && !isGuardian) {
            throw new InsufficientAuthorityException(
                    "GROUPS:TRAINING, being a trainer or a member of this group, or the legal guardian of a trainee");
        }

        TrainingGroupResponse response = fullView
                ? toTrainingGroupResponse(group)
                : buildLimitedGroupResponse(group);

        HalResponseContext.setDomain(group);
        Supplier<List<TrainingGroup>> allGroups = memoize(trainingGroupManagementService::listTrainingGroups);
        HalResponseContext.setDeferredContext(TrainingGroupItemContext.class,
                () -> new TrainingGroupItemContext(group, hasTrainingAuthority, allGroups));
        return ResponseEntity.ok(response);
    }

    private boolean isGuardianOfTrainee(TrainingGroup group, CurrentUserData currentUser) {
        Set<MemberId> wards = legalGuardians.wardsOf(currentUser.userId());
        return group.getMembers().stream()
                .map(GroupMembership::memberId)
                .anyMatch(wards::contains);
    }

    private TrainingGroupResponse buildLimitedGroupResponse(TrainingGroup group) {
        return TrainingGroupResponseBuilder.builder()
                .id(group.getId().uuid())
                .name(group.getName())
                .ageRange(null)
                .trainers(trainerModels(group))
                .members(null)
                .build();
    }

    @Override
    public ResponseEntity<Void> updateTrainingGroup(UUID id, UpdateTrainingGroupRequest request) {

        TrainingGroupId groupId = new TrainingGroupId(id);
        var prefilled = trainingGroupManagementService.prefilledUpdateCommand(groupId);
        var command = UpdateTrainingGroupRequestMapper.toCommand(request, prefilled);
        trainingGroupManagementService.updateTrainingGroup(groupId, command);
        return ResponseEntity.noContent().build();
    }

    @Override
    public ResponseEntity<Void> deleteTrainingGroup(UUID id) {

        TrainingGroupId groupId = new TrainingGroupId(id);
        trainingGroupManagementService.deleteTrainingGroup(groupId);
        return ResponseEntity.noContent().build();
    }

    @Override
    public ResponseEntity<Void> addTrainingGroupMember(UUID id, TrainingGroupAddMemberRequest request,
                                                       @ActingUser CurrentUserData currentUser) {

        TrainingGroupId groupId = new TrainingGroupId(id);
        trainingGroupManagementService.addMemberToTrainingGroup(groupId, new MemberId(request.memberId()),
                currentUser.userId());
        return ResponseEntity.noContent().build();
    }

    @Override
    public ResponseEntity<Void> removeTrainingGroupMember(UUID id, UUID memberId) {

        TrainingGroupId groupId = new TrainingGroupId(id);
        MemberId memberToRemove = new MemberId(memberId);
        trainingGroupManagementService.removeMemberFromTrainingGroup(groupId, memberToRemove);
        return ResponseEntity.noContent().build();
    }

    @Override
    public ResponseEntity<Void> moveTrainingGroupMember(UUID id, UUID memberId,
                                                        MoveTrainingGroupMemberRequest request,
                                                        @ActingUser CurrentUserData currentUser) {
        trainingGroupManagementService.moveTrainingGroupMember(new TrainingGroupId(id), new MemberId(memberId),
                new TrainingGroupId(request.targetGroupId()), currentUser.userId());
        return ResponseEntity.noContent().build();
    }

    @Override
    public ResponseEntity<Void> addTrainer(UUID id, AddTrainerRequest request) {

        TrainingGroupId groupId = new TrainingGroupId(id);
        trainingGroupManagementService.addTrainer(groupId, new MemberId(request.memberId()));
        return ResponseEntity.noContent().build();
    }

    @Override
    public ResponseEntity<Void> removeTrainer(UUID id, UUID memberId) {

        TrainingGroupId groupId = new TrainingGroupId(id);
        trainingGroupManagementService.removeTrainer(groupId, new MemberId(memberId));
        return ResponseEntity.noContent().build();
    }

    private TrainingGroupSummaryResponse toSummaryResponse(TrainingGroup group) {
        return TrainingGroupSummaryResponseBuilder.builder()
                .id(group.getId().uuid())
                .name(group.getName())
                .minAge(group.getAgeRange().minAge())
                .maxAge(group.getAgeRange().maxAge())
                .memberCount(group.getMembers().size())
                .build();
    }

    private TrainingGroupResponse toTrainingGroupResponse(TrainingGroup group) {
        Set<MemberId> traineeIds = group.getMembers().stream().map(GroupMembership::memberId).collect(Collectors.toSet());
        Map<MemberId, MemberDto> names = members.findByIds(traineeIds);
        Map<MemberId, LocalDate> birthDates = members.birthDatesOf(traineeIds);
        int year = LocalDate.now(clock).getYear();

        List<EntityModel<GroupMembershipResponse>> memberModels = group.getMembers().stream()
                .map(m -> {
                    MemberDto name = names.get(m.memberId());
                    LocalDate birthDate = birthDates.get(m.memberId());
                    return EntityModel.of(GroupMembershipResponseBuilder.builder()
                            .memberId(m.memberId().uuid())
                            .firstName(name == null ? null : name.firstName())
                            .lastName(name == null ? null : name.lastName())
                            .ageThisYear(birthDate == null ? null : AgeRange.ageInYear(birthDate, year))
                            .outsideAgeRange(birthDate == null ? null
                                    : !group.getAgeRange().includesAgeInYear(birthDate, year))
                            .joinedAt(m.joinedAt())
                            .build());
                })
                .toList();

        return TrainingGroupResponseBuilder.builder()
                .id(group.getId().uuid())
                .name(group.getName())
                .ageRange(AgeRangeResponseBuilder.builder()
                        .minAge(group.getAgeRange().minAge())
                        .maxAge(group.getAgeRange().maxAge())
                        .build())
                .trainers(trainerModels(group))
                .members(memberModels)
                .build();
    }

    private static <T> Supplier<T> memoize(Supplier<T> source) {
        return new Supplier<>() {
            private @Nullable T value;

            @Override
            public T get() {
                if (value == null) {
                    value = source.get();
                }
                return value;
            }
        };
    }

    private List<EntityModel<TrainerResponse>> trainerModels(TrainingGroup group) {
        return group.getTrainers().stream()
                .map(trainerId -> EntityModel.of(TrainerResponseBuilder.builder().memberId(trainerId.uuid()).build()))
                .toList();
    }
}

/**
 * The group a nested trainer or member item belongs to, published once per {@code getTrainingGroup}
 * request so the stateless item postprocessors can read it. Item remove affordances are offered only
 * to callers holding GROUPS:TRAINING; every other caller of the endpoint — a trainer, a trainee, a
 * legal guardian of a trainee — gets just the member link.
 */
record TrainingGroupItemContext(TrainingGroup group, boolean hasTrainingAuthority,
                                Supplier<List<TrainingGroup>> allGroups) {

    HalFormsOptionsDef moveTargets(MemberId trainee) {
        return new HalFormsOptionsDef.Inline(allGroups.get().stream()
                .filter(candidate -> !candidate.getId().equals(group.getId()) && !candidate.hasTrainer(trainee))
                .map(candidate -> new HalFormsInlineOption(candidate.getId().uuid().toString(), candidate.getName()))
                .toList());
    }

    // Null outside the group-detail request: item postprocessors are global per item DTO type, so the
    // same DTO rendered elsewhere must pass through unchanged.
    static @Nullable TrainingGroupItemContext current() {
        return HalResponseContext.findContext(TrainingGroupItemContext.class).orElse(null);
    }
}

@MvcComponent
class TrainerItemPostprocessor implements RepresentationModelProcessor<EntityModel<TrainerResponse>> {

    @Override
    public EntityModel<TrainerResponse> process(EntityModel<TrainerResponse> model) {
        TrainingGroupItemContext context = TrainingGroupItemContext.current();
        if (context == null) {
            return model;
        }
        UUID groupUuid = context.group().getId().uuid();
        UUID trainerUuid = model.getContent().memberId();

        klabisLinkTo(methodOn(MembersApi.class).getMember(trainerUuid, null))
                .map(link -> link.withRel("member"))
                .ifPresent(model::add);
        if (context.hasTrainingAuthority() && context.group().getTrainers().size() > 1) {
            klabisLinkTo(methodOn(TrainingGroupsApi.class).removeTrainer(groupUuid, trainerUuid))
                    .ifPresent(link -> model.add(link.withSelfRel()
                            .andAffordances(klabisAfford(methodOn(TrainingGroupsApi.class)
                                    .removeTrainer(groupUuid, trainerUuid)))));
        }
        return model;
    }
}

@MvcComponent
class TrainingGroupMembershipItemPostprocessor implements RepresentationModelProcessor<EntityModel<GroupMembershipResponse>> {

    @Override
    public EntityModel<GroupMembershipResponse> process(EntityModel<GroupMembershipResponse> model) {
        TrainingGroupItemContext context = TrainingGroupItemContext.current();
        if (context == null) {
            return model;
        }
        UUID groupUuid = context.group().getId().uuid();
        UUID memberUuid = model.getContent().memberId();

        klabisLinkTo(methodOn(MembersApi.class).getMember(memberUuid, null))
                .map(link -> link.withRel("member"))
                .ifPresent(model::add);
        // Plain Link from the URI: linkTo(methodOn(remove..)).withSelfRel() would also attach the remove affordance to trainers.
        String href = linkTo(methodOn(TrainingGroupsApi.class).removeTrainingGroupMember(groupUuid, memberUuid))
                .toUri().toString();
        Link self = Link.of(href, IanaLinkRelations.SELF);
        if (context.hasTrainingAuthority()) {
            self = self.andAffordances(klabisAfford(
                    methodOn(TrainingGroupsApi.class).removeTrainingGroupMember(groupUuid, memberUuid)));
        }
        model.add(self.andAffordances(klabisAffordWithOptions(
                methodOn(TrainingGroupsApi.class).moveTrainingGroupMember(groupUuid, memberUuid, null, null),
                Map.of("targetGroupId", context.moveTargets(new MemberId(memberUuid))))));
        return model;
    }
}

/**
 * Access rule of {@code listTrainingGroups} and of the links pointing to it. It is imperative because
 * GROUPS:OWNER is held over specific groups only and a list has no target id to declare.
 */
@MvcComponent
class TrainingGroupListAccess {

    private final TrainingGroupManagementPort trainingGroupManagementService;
    private final AuthorizationEvaluator authorizationEvaluator;

    TrainingGroupListAccess(TrainingGroupManagementPort trainingGroupManagementService,
                            AuthorizationEvaluator authorizationEvaluator) {
        this.trainingGroupManagementService = trainingGroupManagementService;
        this.authorizationEvaluator = authorizationEvaluator;
    }

    Optional<List<TrainingGroup>> visibleGroups() {
        if (authorizationEvaluator.has(Authority.GROUPS_TRAINING)) {
            return Optional.of(trainingGroupManagementService.listTrainingGroups());
        }
        Set<UUID> trained = authorizationEvaluator.targetIdsOf(Authority.GROUPS_OWNER, TargetType.GROUP);
        if (trained.isEmpty()) {
            return Optional.empty();
        }
        List<TrainingGroup> trainedGroups = trainingGroupManagementService.listTrainingGroups().stream()
                .filter(group -> trained.contains(group.getId().uuid()))
                .toList();
        return trainedGroups.isEmpty() ? Optional.empty() : Optional.of(trainedGroups);
    }

    boolean mayList() {
        if (authorizationEvaluator.has(Authority.GROUPS_TRAINING)) {
            return true;
        }
        Set<TrainingGroupId> owned = authorizationEvaluator.targetIdsOf(Authority.GROUPS_OWNER, TargetType.GROUP)
                .stream().map(TrainingGroupId::new).collect(Collectors.toSet());
        return !owned.isEmpty() && trainingGroupManagementService.existsAnyTrainingGroup(owned);
    }
}

@MvcComponent
class TrainingGroupDetailsPostprocessor extends ModelWithDomainPostprocessor<TrainingGroupResponse, TrainingGroup> {

    private final TrainingGroupListAccess listAccess;

    TrainingGroupDetailsPostprocessor(TrainingGroupListAccess listAccess) {
        this.listAccess = listAccess;
    }

    @Override
    public void process(EntityModel<TrainingGroupResponse> dtoModel, TrainingGroup group) {
        UUID id = group.getId().uuid();
        HalFormsOptionsDef.Remote memberOptions = HalFormsOptionsDef.remote(methodOn(MembersApi.class).listMemberOptions());
        klabisLinkTo(methodOn(TrainingGroupsApi.class).getTrainingGroup(id, null))
                .map(link -> link.withSelfRel()
                        .andAffordances(klabisAffordWithOptions(
                                methodOn(TrainingGroupsApi.class).updateTrainingGroup(id, null),
                                Map.of("trainers", memberOptions)))
                        .andAffordances(klabisAfford(methodOn(TrainingGroupsApi.class).deleteTrainingGroup(id)))
                        .andAffordances(klabisAffordWithOptions(
                                methodOn(TrainingGroupsApi.class).addTrainingGroupMember(id, null, null),
                                Map.of("memberId", memberOptions)))
                        .andAffordances(klabisAffordWithOptions(
                                methodOn(TrainingGroupsApi.class).addTrainer(id, null),
                                Map.of("memberId", memberOptions))))
                .ifPresent(dtoModel::add);

        if (listAccess.mayList()) {
            dtoModel.add(linkTo(methodOn(TrainingGroupsApi.class).listTrainingGroups()).withRel("collection"));
        }
    }
}

@MvcComponent
class TrainingGroupsRootPostprocessor implements RepresentationModelProcessor<EntityModel<RootModel>> {

    private final TrainingGroupListAccess listAccess;

    TrainingGroupsRootPostprocessor(TrainingGroupListAccess listAccess) {
        this.listAccess = listAccess;
    }

    @Override
    public EntityModel<RootModel> process(EntityModel<RootModel> model) {
        if (listAccess.mayList()) {
            model.add(linkTo(methodOn(TrainingGroupsApi.class).listTrainingGroups()).withRel("training-groups"));
        }
        return model;
    }
}

@MvcComponent
class TrainingGroupSummaryPostprocessor extends ModelWithDomainPostprocessor<TrainingGroupSummaryResponse, TrainingGroup> {

    @Override
    public void process(EntityModel<TrainingGroupSummaryResponse> dtoModel, TrainingGroup group) {
        UUID id = group.getId().uuid();
        klabisLinkTo(methodOn(TrainingGroupsApi.class).getTrainingGroup(id, null))
                .ifPresent(link -> dtoModel.add(link.withSelfRel()));
    }
}

// The self link itself is built by HalResponseBodyAdvice from the current request; this processor
// only contributes the create affordance, which stays authorization-sensitive via klabisAfford.
@MvcComponent
class TrainingGroupListPostprocessor
        implements RepresentationModelProcessor<CollectionModel<EntityModel<TrainingGroupSummaryResponse>>> {

    @Override
    public CollectionModel<EntityModel<TrainingGroupSummaryResponse>> process(
            CollectionModel<EntityModel<TrainingGroupSummaryResponse>> model) {
        model.mapLink(org.springframework.hateoas.IanaLinkRelations.SELF, selfLink -> (org.springframework.hateoas.Link) selfLink
                .andAffordances(klabisAffordWithOptions(
                        methodOn(TrainingGroupsApi.class).createTrainingGroup(null),
                        Map.of("trainerId", HalFormsOptionsDef.remote(methodOn(MembersApi.class).listMemberOptions())))));
        return model;
    }
}
