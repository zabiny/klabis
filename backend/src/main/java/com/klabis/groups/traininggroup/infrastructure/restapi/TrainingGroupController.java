package com.klabis.groups.traininggroup.infrastructure.restapi;

import com.klabis.common.mvc.MvcComponent;
import com.klabis.common.ui.*;
import com.klabis.common.users.ActingUser;
import com.klabis.common.groups.infrastructure.restapi.*;
import com.klabis.groups.traininggroup.TrainingGroupId;
import com.klabis.groups.traininggroup.application.TrainingGroupDetail;
import com.klabis.groups.traininggroup.application.TrainingGroupManagementPort;
import com.klabis.groups.traininggroup.application.TrainingGroupViewPort;
import com.klabis.groups.traininggroup.domain.AgeRange;
import com.klabis.groups.traininggroup.domain.TrainingGroup;
import com.klabis.members.CurrentUserData;
import com.klabis.members.MemberDto;
import com.klabis.members.MemberId;
import com.klabis.members.MemberLinks;
import com.klabis.members.Members;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import org.jspecify.annotations.Nullable;
import org.springframework.hateoas.*;
import org.springframework.hateoas.server.ExposesResourceFor;
import org.springframework.hateoas.server.RepresentationModelProcessor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.*;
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
    private final TrainingGroupViewPort trainingGroupViewService;

    private final Members members;

    TrainingGroupController(TrainingGroupManagementPort trainingGroupManagementService,
                            TrainingGroupViewPort trainingGroupViewService,
                            Members members) {
        this.trainingGroupManagementService = trainingGroupManagementService;
        this.trainingGroupViewService = trainingGroupViewService;
        this.members = members;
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

        List<TrainingGroup> groups = trainingGroupViewService.listTrainingGroups();

        Set<MemberId> trainerIds = groups.stream()
                .flatMap(group -> group.getTrainers().stream())
                .collect(Collectors.toSet());
        Map<MemberId, MemberDto> trainers = members.findByIds(trainerIds);

        HalResponseContext.setDomainList(groups);
        return ResponseEntity.ok(groups.stream().map(group -> toSummaryResponse(group, trainers)).toList());
    }

    // The response record is hand-written because trainers/members are List<EntityModel<X>> — each
    // item carries its own _links/_templates, which the generator cannot express. Everything else,
    // the payload type included, comes from the spec.
    @Override
    public ResponseEntity<TrainingGroupResponse> getTrainingGroup(
            UUID id,
            @ActingUser CurrentUserData currentUser) {

        TrainingGroupDetail detail = trainingGroupViewService.getTrainingGroupDetail(
                new TrainingGroupId(id), currentUser.userId(), currentUser.memberId());
        TrainingGroup group = detail.group();

        TrainingGroupResponse response = detail.fullView()
                ? toTrainingGroupResponse(detail)
                : buildLimitedGroupResponse(group);

        HalResponseContext.setDomain(group);
        HalResponseContext.setDeferredContext(TrainingGroupItemContext.class,
                () -> new TrainingGroupItemContext(group, detail.hasTrainingAuthority(), trainingGroupViewService));
        return ResponseEntity.ok(response);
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

    private TrainingGroupSummaryResponse toSummaryResponse(TrainingGroup group, Map<MemberId, MemberDto> trainers) {
        return TrainingGroupSummaryResponseBuilder.builder()
                .id(group.getId().uuid())
                .name(group.getName())
                .minAge(group.getAgeRange().minAge())
                .maxAge(group.getAgeRange().maxAge())
                .memberCount(group.getMembers().size())
                .trainers(trainerSummaryModels(group, trainers))
                .build();
    }

    private List<EntityModel<TrainingGroupTrainerSummaryResponse>> trainerSummaryModels(
            TrainingGroup group, Map<MemberId, MemberDto> trainers) {
        return group.getTrainers().stream()
                .map(trainers::get)
                .filter(Objects::nonNull)
                .sorted(Comparator.comparing(MemberDto::lastName).thenComparing(MemberDto::firstName))
                .map(trainer -> EntityModel.of(TrainingGroupTrainerSummaryResponseBuilder.builder()
                        .memberId(trainer.memberId())
                        .firstName(trainer.firstName())
                        .lastName(trainer.lastName())
                        .build()))
                .toList();
    }

    private TrainingGroupResponse toTrainingGroupResponse(TrainingGroupDetail detail) {
        TrainingGroup group = detail.group();
        List<EntityModel<GroupMembershipResponse>> memberModels = detail.trainees().stream()
                .map(trainee -> EntityModel.of(GroupMembershipResponseBuilder.builder()
                        .memberId(trainee.memberId().uuid())
                        .firstName(trainee.firstName())
                        .lastName(trainee.lastName())
                        .ageThisYear(trainee.ageThisYear())
                        .outsideAgeRange(trainee.outsideAgeRange())
                        .joinedAt(trainee.joinedAt())
                        .build()))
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
                                TrainingGroupViewPort viewPort) {

    HalFormsOptionsDef moveTargets(MemberId trainee) {
        return new HalFormsOptionsDef.Inline(viewPort.moveTargets(group.getId(), trainee).stream()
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

    private final MemberLinks memberLinks;

    TrainerItemPostprocessor(MemberLinks memberLinks) {
        this.memberLinks = memberLinks;
    }

    @Override
    public EntityModel<TrainerResponse> process(EntityModel<TrainerResponse> model) {
        TrainingGroupItemContext context = TrainingGroupItemContext.current();
        if (context == null) {
            return model;
        }
        UUID groupUuid = context.group().getId().uuid();
        UUID trainerUuid = model.getContent().memberId();

        memberLinks.memberItem(trainerUuid)
                .map(link -> link.withRel("member"))
                .ifPresent(model::add);
        if (context.hasTrainingAuthority() && context.group().canRemoveTrainer()) {
            klabisLinkTo(methodOn(TrainingGroupsApi.class).removeTrainer(groupUuid, trainerUuid))
                    .ifPresent(link -> model.add(link.withSelfRel()
                            .andAffordances(klabisAfford(methodOn(TrainingGroupsApi.class)
                                    .removeTrainer(groupUuid, trainerUuid)))));
        }
        return model;
    }
}

@MvcComponent
class TrainingGroupTrainerSummaryPostprocessor
        implements RepresentationModelProcessor<EntityModel<TrainingGroupTrainerSummaryResponse>> {

    private final MemberLinks memberLinks;

    TrainingGroupTrainerSummaryPostprocessor(MemberLinks memberLinks) {
        this.memberLinks = memberLinks;
    }

    @Override
    public EntityModel<TrainingGroupTrainerSummaryResponse> process(
            EntityModel<TrainingGroupTrainerSummaryResponse> model) {
        memberLinks.memberItem(model.getContent().memberId())
                .map(link -> link.withRel("member"))
                .ifPresent(model::add);
        return model;
    }
}

@MvcComponent
class TrainingGroupMembershipItemPostprocessor implements RepresentationModelProcessor<EntityModel<GroupMembershipResponse>> {

    private final MemberLinks memberLinks;

    TrainingGroupMembershipItemPostprocessor(MemberLinks memberLinks) {
        this.memberLinks = memberLinks;
    }

    @Override
    public EntityModel<GroupMembershipResponse> process(EntityModel<GroupMembershipResponse> model) {
        TrainingGroupItemContext context = TrainingGroupItemContext.current();
        if (context == null) {
            return model;
        }
        UUID groupUuid = context.group().getId().uuid();
        UUID memberUuid = model.getContent().memberId();

        memberLinks.memberItem(memberUuid)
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

@MvcComponent
class TrainingGroupDetailsPostprocessor extends ModelWithDomainPostprocessor<TrainingGroupResponse, TrainingGroup> {

    private final TrainingGroupViewPort viewPort;
    private final MemberLinks memberLinks;

    TrainingGroupDetailsPostprocessor(TrainingGroupViewPort viewPort, MemberLinks memberLinks) {
        this.viewPort = viewPort;
        this.memberLinks = memberLinks;
    }

    @Override
    public void process(EntityModel<TrainingGroupResponse> dtoModel, TrainingGroup group) {
        UUID id = group.getId().uuid();
        HalFormsOptionsDef.Remote memberOptions = memberLinks.memberOptions();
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

        if (viewPort.mayListTrainingGroups()) {
            dtoModel.add(linkTo(methodOn(TrainingGroupsApi.class).listTrainingGroups()).withRel("collection"));
        }
    }
}

@MvcComponent
class TrainingGroupsRootPostprocessor implements RepresentationModelProcessor<EntityModel<RootModel>> {

    private final TrainingGroupViewPort viewPort;

    TrainingGroupsRootPostprocessor(TrainingGroupViewPort viewPort) {
        this.viewPort = viewPort;
    }

    @Override
    public EntityModel<RootModel> process(EntityModel<RootModel> model) {
        if (viewPort.mayListTrainingGroups()) {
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

    private final MemberLinks memberLinks;

    TrainingGroupListPostprocessor(MemberLinks memberLinks) {
        this.memberLinks = memberLinks;
    }

    @Override
    public CollectionModel<EntityModel<TrainingGroupSummaryResponse>> process(
            CollectionModel<EntityModel<TrainingGroupSummaryResponse>> model) {
        model.mapLink(org.springframework.hateoas.IanaLinkRelations.SELF, selfLink -> (org.springframework.hateoas.Link) selfLink
                .andAffordances(klabisAffordWithOptions(
                        methodOn(TrainingGroupsApi.class).createTrainingGroup(null),
                        Map.of("trainerId", memberLinks.memberOptions()))));
        return model;
    }
}
