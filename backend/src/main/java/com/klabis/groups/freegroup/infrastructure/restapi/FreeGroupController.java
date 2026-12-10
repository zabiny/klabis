package com.klabis.groups.freegroup.infrastructure.restapi;

import org.jspecify.annotations.Nullable;
import com.klabis.common.authorization.AuthorizationEvaluator;
import com.klabis.common.authorization.TargetRef;
import com.klabis.common.exceptions.InsufficientAuthorityException;
import com.klabis.common.mvc.MvcComponent;
import com.klabis.common.security.KlabisJwtAuthenticationToken;
import com.klabis.common.users.ActingUser;
import com.klabis.common.users.Authority;
import com.klabis.common.ui.HalFormsOptionsDef;
import com.klabis.common.ui.HalResponseContext;
import com.klabis.common.ui.ModelWithDomainPostprocessor;
import com.klabis.common.ui.RootModel;
import com.klabis.groups.freegroup.FreeGroupId;
import com.klabis.groups.freegroup.application.FreeGroupManagementPort;
import com.klabis.groups.freegroup.domain.FreeGroup;
import com.klabis.groups.freegroup.domain.Invitation;
import com.klabis.groups.freegroup.domain.InvitationId;
import com.klabis.common.groups.infrastructure.restapi.*;
import com.klabis.members.ActingMember;
import com.klabis.members.CurrentUserData;
import com.klabis.common.groups.domain.GroupMembership;
import com.klabis.members.MemberDto;
import com.klabis.members.MemberId;
import com.klabis.members.Members;
import com.klabis.members.infrastructure.restapi.GroupMemberOptionsApi;
import com.klabis.members.infrastructure.restapi.GroupRole;
import com.klabis.members.infrastructure.restapi.MembersApi;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import org.springframework.hateoas.Affordance;
import org.springframework.hateoas.CollectionModel;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.MediaTypes;
import org.springframework.hateoas.server.ExposesResourceFor;
import org.springframework.hateoas.server.RepresentationModelProcessor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static com.klabis.common.ui.HalFormsSupport.*;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

@PrimaryAdapter
@RestController
@RequestMapping(produces = MediaTypes.HAL_FORMS_JSON_VALUE)
@ExposesResourceFor(FreeGroup.class)
class FreeGroupController implements GroupsApi {

    private final FreeGroupManagementPort membersGroupManagementService;
    private final AuthorizationEvaluator authorizationEvaluator;
    private final Members members;

    FreeGroupController(FreeGroupManagementPort membersGroupManagementService,
                        AuthorizationEvaluator authorizationEvaluator,
                        Members members) {
        this.membersGroupManagementService = membersGroupManagementService;
        this.authorizationEvaluator = authorizationEvaluator;
        this.members = members;
    }

    @Override
    public ResponseEntity<Void> createGroup(CreateGroupRequest request, @ActingMember MemberId actingMember) {
        FreeGroup group = membersGroupManagementService.createGroup(request.name(), actingMember,
                DelegatedAuthorities.toDomain(request.delegatedAuthorities()));

        return ResponseEntity.created(
                linkTo(methodOn(GroupsApi.class).getGroup(group.getId().uuid(), null)).toUri()
        ).build();
    }

    @Override
    public ResponseEntity<List<GroupSummaryResponse>> listGroups(@ActingMember MemberId actingMember) {

        List<FreeGroup> groups = membersGroupManagementService.listGroupsForMember(actingMember);

        HalResponseContext.setDomainList(groups);
        return ResponseEntity.ok(groups.stream()
                .map(group -> GroupSummaryResponseBuilder.builder().id(group.getId().uuid()).name(group.getName()).build())
                .toList());
    }

    // The response record is hand-written because owners/members/pendingInvitations are
    // List<EntityModel<X>> — each item carries its own _links/_templates, which the generator cannot
    // express. Everything else, the payload type included, comes from the spec.
    @Override
    public ResponseEntity<GroupResponse> getGroup(UUID id, @ActingUser CurrentUserData currentUser) {

        FreeGroupId groupId = new FreeGroupId(id);
        FreeGroup group = membersGroupManagementService.getGroup(groupId);

        boolean isOwner = authorizationEvaluator.has(Authority.GROUPS_OWNER, TargetRef.group(id));
        boolean isMember = currentUser.isMemberOf(group::hasMember);
        if (!isOwner && !isMember && !authorizationEvaluator.has(Authority.MEMBERS_MANAGE)) {
            throw new InsufficientAuthorityException(
                    "Free group ownership or membership, or MEMBERS:MANAGE permission required");
        }

        HalResponseContext.setDomain(group);
        HalResponseContext.setDeferredContext(FreeGroupItemContext.class,
                () -> new FreeGroupItemContext(group, isOwner));
        return ResponseEntity.ok(toGroupResponse(group, pendingInvitationsVisibleTo(group, currentUser, isOwner)));
    }

    @Override
    public ResponseEntity<Void> updateGroup(UUID id, RenameGroupRequest request) {

        FreeGroupId groupId = new FreeGroupId(id);
        membersGroupManagementService.renameGroup(groupId, request.name());
        return ResponseEntity.noContent().build();
    }

    @Override
    public ResponseEntity<Void> deleteGroup(UUID id, @ActingUser CurrentUserData currentUser) {

        FreeGroupId groupId = new FreeGroupId(id);
        membersGroupManagementService.deleteGroup(groupId, currentUser.memberId());
        return ResponseEntity.noContent().build();
    }

    @Override
    public ResponseEntity<Void> removeGroupMember(UUID id, UUID memberId, RemoveGroupMemberRequest request,
            @ActingMember MemberId actingMember) {

        FreeGroupId groupId = new FreeGroupId(id);
        String reason = request != null ? request.reason() : null;
        membersGroupManagementService.removeMember(groupId, new MemberId(memberId), actingMember, reason);
        return ResponseEntity.noContent().build();
    }

    @Override
    public ResponseEntity<Void> addGroupOwner(UUID id, AddOwnerRequest request,
            @ActingUser CurrentUserData currentUser) {

        FreeGroupId groupId = new FreeGroupId(id);
        membersGroupManagementService.addOwner(groupId, new MemberId(request.memberId()), currentUser.memberId());
        return ResponseEntity.noContent().build();
    }

    @Override
    public ResponseEntity<Void> removeGroupOwner(UUID id, UUID memberId,
            @ActingMember MemberId actingMember) {

        FreeGroupId groupId = new FreeGroupId(id);
        membersGroupManagementService.returnOwnerToMembers(groupId, new MemberId(memberId), actingMember);
        return ResponseEntity.noContent().build();
    }

    @Override
    public ResponseEntity<Void> inviteMember(UUID id, InviteMembersRequest request, @ActingMember MemberId actingMember) {

        FreeGroupId groupId = new FreeGroupId(id);
        Set<MemberId> invitees = request.memberIds().stream()
                .map(MemberId::new)
                .collect(Collectors.toCollection(LinkedHashSet::new));
        membersGroupManagementService.inviteMembers(groupId, actingMember, invitees);
        return ResponseEntity.noContent().build();
    }

    @Override
    public ResponseEntity<Void> cancelInvitation(UUID id, UUID invitationId,
            CancelInvitationRequest request, @ActingMember MemberId actingMember) {

        FreeGroupId groupId = new FreeGroupId(id);
        InvitationId invId = new InvitationId(invitationId);
        String reason = request != null ? request.reason() : null;
        membersGroupManagementService.cancelInvitation(groupId, invId, actingMember, reason);
        return ResponseEntity.noContent().build();
    }

    @Override
    public ResponseEntity<Void> acceptInvitation(UUID id, UUID invitationId, @ActingMember MemberId actingMember) {

        FreeGroupId groupId = new FreeGroupId(id);
        InvitationId invId = new InvitationId(invitationId);
        membersGroupManagementService.acceptInvitation(groupId, invId, actingMember);
        return ResponseEntity.noContent().build();
    }

    @Override
    public ResponseEntity<Void> rejectInvitation(UUID id, UUID invitationId,
            RejectInvitationRequest request, @ActingMember MemberId actingMember) {

        FreeGroupId groupId = new FreeGroupId(id);
        InvitationId invId = new InvitationId(invitationId);
        membersGroupManagementService.rejectInvitation(groupId, invId, actingMember,
                request != null ? request.reason() : null);
        return ResponseEntity.noContent().build();
    }

    private List<Invitation> pendingInvitationsVisibleTo(FreeGroup group, CurrentUserData currentUser, boolean isOwner) {
        if (isOwner) {
            return group.getPendingInvitations();
        }
        MemberId viewer = currentUser.memberId();
        if (viewer == null || !authorizationEvaluator.has(Authority.GROUPS_INVITATIONS, TargetRef.group(group.getId().uuid()))) {
            return List.of();
        }
        return group.pendingInvitationsVisibleTo(viewer);
    }

    private GroupResponse toGroupResponse(FreeGroup group, List<Invitation> pendingInvitations) {
        Map<MemberId, MemberDto> names = members.findByIds(Stream.of(
                        group.getOwners().stream(),
                        group.getMembers().stream().map(GroupMembership::memberId),
                        pendingInvitations.stream().map(Invitation::getInvitedMember))
                .flatMap(Function.identity())
                .collect(Collectors.toSet()));

        List<EntityModel<OwnerResponse>> ownerModels = group.getOwners().stream()
                .map(ownerId -> EntityModel.of(OwnerResponseBuilder.builder()
                        .memberId(ownerId.uuid())
                        .firstName(MemberNames.firstName(names.get(ownerId)))
                        .lastName(MemberNames.lastName(names.get(ownerId)))
                        .build()))
                .toList();

        List<EntityModel<FreeGroupMembershipResponse>> memberModels = group.getMembers().stream()
                .map(m -> EntityModel.of(FreeGroupMembershipResponseBuilder.builder()
                        .memberId(m.memberId().uuid())
                        .joinedAt(m.joinedAt())
                        .firstName(MemberNames.firstName(names.get(m.memberId())))
                        .lastName(MemberNames.lastName(names.get(m.memberId())))
                        .build()))
                .toList();

        List<EntityModel<GroupPendingInvitationResponse>> pendingInvitationModels = pendingInvitations.stream()
                .map(inv -> EntityModel.of(toPendingInvitationResponse(group, inv, names.get(inv.getInvitedMember()))))
                .toList();

        return GroupResponseBuilder.builder()
                .id(group.getId().uuid())
                .name(group.getName())
                .delegatedAuthorities(DelegatedAuthorities.toWire(group.delegatedAuthorities()))
                .owners(ownerModels)
                .members(memberModels)
                .pendingInvitations(pendingInvitationModels)
                .build();
    }

    private GroupPendingInvitationResponse toPendingInvitationResponse(FreeGroup group, Invitation invitation,
                                                                  @Nullable MemberDto invitedMember) {
        return GroupPendingInvitationResponseBuilder.builder()
                .groupId(group.getId().uuid())
                .groupName(group.getName())
                .invitationId(invitation.getId().value())
                .invitedBy(invitation.getInvitedBy().uuid())
                .memberId(invitation.getInvitedMember().uuid())
                .firstName(MemberNames.firstName(invitedMember))
                .lastName(MemberNames.lastName(invitedMember))
                .delegatedAuthorities(DelegatedAuthorities.toWire(group.delegatedAuthorities()))
                .build();
    }

}

@MvcComponent
class FreeGroupDetailsPostprocessor extends ModelWithDomainPostprocessor<GroupResponse, FreeGroup> {

    @Override
    public void process(EntityModel<GroupResponse> dtoModel, FreeGroup group) {
        UUID id = group.getId().uuid();
        klabisLinkTo(methodOn(GroupsApi.class).getGroup(id, null)).ifPresent(link ->
                dtoModel.add(link.withSelfRel().andAffordances(selfLinkAffordances(group))));
        klabisLinkTo(methodOn(GroupsApi.class).listGroups(null))
                .ifPresent(link -> dtoModel.add(link.withRel("collection")));
    }

    private List<Affordance> selfLinkAffordances(FreeGroup group) {
        UUID id = group.getId().uuid();
        Map<String, HalFormsOptionsDef> memberIdOptions = Map.of("memberIds",
                HalFormsOptionsDef.remote(methodOn(MembersApi.class).listMemberOptions()));
        Map<String, HalFormsOptionsDef> currentMemberOptions = Map.of("memberId",
                HalFormsOptionsDef.remote(methodOn(GroupMemberOptionsApi.class).listGroupMemberOptions(id, GroupRole.MEMBER)));
        // Owner templates are filtered by the authorization of each operation: owners get all of them, a
        // MEMBERS:MANAGE holder only addGroupOwner and deleteGroup.
        List<Affordance> ownerAffordances = Stream.<List<Affordance>>of(
                        klabisAfford(methodOn(GroupsApi.class).updateGroup(id, null)),
                        klabisAfford(methodOn(GroupsApi.class).deleteGroup(id, null)),
                        klabisAffordWithOptions(methodOn(GroupsApi.class).addGroupOwner(id, null, null), currentMemberOptions))
                .flatMap(List::stream)
                .toList();
        List<Affordance> inviteAffordance = klabisAffordWithOptions(
                methodOn(GroupsApi.class).inviteMember(id, null, null), memberIdOptions);
        // Owners step back through removeGroupOwner, so until then the self link only offers "leave the group"
        // to plain members. It reuses removeGroupMember with the caller's own id; the client renders it as
        // "Opustit skupinu" and reads it off the self link, where it cannot collide with the per-row
        // removeGroupMember affordance an owner sees on the member list.
        List<Affordance> leaveAffordance = actingMember()
                .filter(group::hasMember)
                .map(member -> klabisAfford(
                        methodOn(GroupsApi.class).removeGroupMember(id, member.uuid(), null, null)))
                .orElseGet(List::of);
        return Stream.of(ownerAffordances, inviteAffordance, leaveAffordance).flatMap(List::stream).toList();
    }

    private Optional<MemberId> actingMember() {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth instanceof KlabisJwtAuthenticationToken token) {
            return token.getMemberIdUuid().map(MemberId::new);
        }
        return Optional.empty();
    }
}

@MvcComponent
class GroupsRootPostprocessor implements RepresentationModelProcessor<EntityModel<RootModel>> {

    @Override
    public EntityModel<RootModel> process(EntityModel<RootModel> model) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (!(auth instanceof KlabisJwtAuthenticationToken token) || !token.hasMemberProfile()) {
            return model;
        }
        klabisLinkTo(methodOn(GroupsApi.class).listGroups(null))
                .ifPresent(link -> model.add(link.withRel("groups")));
        return model;
    }
}

@MvcComponent
class GroupSummaryPostprocessor extends ModelWithDomainPostprocessor<GroupSummaryResponse, FreeGroup> {

    @Override
    public void process(EntityModel<GroupSummaryResponse> dtoModel, FreeGroup group) {
        UUID id = group.getId().uuid();
        klabisLinkTo(methodOn(GroupsApi.class).getGroup(id, null))
                .ifPresent(link -> dtoModel.add(link.withSelfRel()));
    }
}

// The self link itself is built by HalResponseBodyAdvice from the current request; this processor
// only contributes the create affordance, which stays authorization-sensitive via klabisAfford.
@MvcComponent
class GroupListPostprocessor
        implements RepresentationModelProcessor<CollectionModel<EntityModel<GroupSummaryResponse>>> {

    @Override
    public CollectionModel<EntityModel<GroupSummaryResponse>> process(
            CollectionModel<EntityModel<GroupSummaryResponse>> model) {
        model.mapLink(org.springframework.hateoas.IanaLinkRelations.SELF, selfLink -> (org.springframework.hateoas.Link) selfLink
                .andAffordances(klabisAffordWithOptions(methodOn(GroupsApi.class).createGroup(null, null),
                        Map.of("delegatedAuthorities", HalFormsOptionsDef.values(FreeGroup.delegatableAuthorities().stream()
                                .map(Authority::getValue)
                                .toList())))));
        return model;
    }
}
