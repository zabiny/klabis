package com.klabis.groups.freegroup.infrastructure.restapi;

import com.klabis.common.mvc.MvcComponent;
import com.klabis.common.ui.HalFormsCustomization;
import com.klabis.common.ui.HalResponseContext;
import com.klabis.groups.freegroup.domain.FreeGroup;
import com.klabis.groups.freegroup.domain.Invitation;
import com.klabis.common.groups.infrastructure.restapi.FreeGroupMembershipResponse;
import com.klabis.common.groups.infrastructure.restapi.OwnerResponse;
import com.klabis.common.groups.infrastructure.restapi.GroupPendingInvitationResponse;
import com.klabis.members.MemberLinks;
import org.jspecify.annotations.Nullable;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.server.RepresentationModelProcessor;

import java.util.UUID;

import static com.klabis.common.ui.HalFormsSupport.klabisAfford;
import static com.klabis.common.ui.HalFormsSupport.klabisLinkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

/**
 * The group a nested item (owner, member, pending invitation) belongs to, published once per
 * {@code getGroup} request so the stateless item postprocessors can read it.
 */
record FreeGroupItemContext(FreeGroup group, boolean requestingUserIsOwner) {

    // Null outside the group-detail request: item postprocessors are global per item DTO type, so the
    // same DTO rendered elsewhere must pass through unchanged.
    static @Nullable FreeGroupItemContext current() {
        return HalResponseContext.findContext(FreeGroupItemContext.class).orElse(null);
    }
}

@MvcComponent
class OwnerItemPostprocessor implements RepresentationModelProcessor<EntityModel<OwnerResponse>> {

    private final MemberLinks memberLinks;

    OwnerItemPostprocessor(MemberLinks memberLinks) {
        this.memberLinks = memberLinks;
    }

    @Override
    public EntityModel<OwnerResponse> process(EntityModel<OwnerResponse> model) {
        FreeGroupItemContext context = FreeGroupItemContext.current();
        if (context == null) {
            return model;
        }
        UUID groupUuid = context.group().getId().uuid();
        UUID ownerUuid = model.getContent().memberId();

        memberLinks.memberItem(ownerUuid)
                .map(link -> link.withRel("member"))
                .ifPresent(model::add);
        if (context.group().canRemoveOwner()) {
            klabisLinkTo(methodOn(GroupsApi.class).removeGroupOwner(groupUuid, ownerUuid, null))
                    .ifPresent(link -> model.add(link.withSelfRel()
                            .andAffordances(klabisAfford(methodOn(GroupsApi.class)
                                    .removeGroupOwner(groupUuid, ownerUuid, null)))));
        }
        return model;
    }
}

@MvcComponent
class FreeGroupMembershipItemPostprocessor implements RepresentationModelProcessor<EntityModel<FreeGroupMembershipResponse>> {

    private final MemberLinks memberLinks;

    FreeGroupMembershipItemPostprocessor(MemberLinks memberLinks) {
        this.memberLinks = memberLinks;
    }

    @Override
    public EntityModel<FreeGroupMembershipResponse> process(EntityModel<FreeGroupMembershipResponse> model) {
        FreeGroupItemContext context = FreeGroupItemContext.current();
        if (context == null) {
            return model;
        }
        UUID groupUuid = context.group().getId().uuid();
        UUID memberUuid = model.getContent().memberId();

        memberLinks.memberItem(memberUuid)
                .map(link -> link.withRel("member"))
                .ifPresent(model::add);
        if (context.requestingUserIsOwner()) {
            klabisLinkTo(methodOn(GroupsApi.class).removeGroupMember(groupUuid, memberUuid, null, null))
                    .ifPresent(link -> model.add(link.withSelfRel()
                            .andAffordances(klabisAfford(
                                methodOn(GroupsApi.class).removeGroupMember(groupUuid, memberUuid, null, null),
                                HalFormsCustomization.none().withDeleteBody()))));
        }
        return model;
    }
}

@MvcComponent
class GroupDetailPendingInvitationPostprocessor implements RepresentationModelProcessor<EntityModel<GroupPendingInvitationResponse>> {

    private final MemberLinks memberLinks;

    GroupDetailPendingInvitationPostprocessor(MemberLinks memberLinks) {
        this.memberLinks = memberLinks;
    }

    @Override
    public EntityModel<GroupPendingInvitationResponse> process(EntityModel<GroupPendingInvitationResponse> model) {
        FreeGroupItemContext context = FreeGroupItemContext.current();
        if (context == null) {
            return model;
        }
        UUID groupUuid = context.group().getId().uuid();
        UUID invitationUuid = model.getContent().invitationId();
        Invitation invitation = context.group().getPendingInvitations().stream()
                .filter(inv -> inv.getId().value().equals(invitationUuid))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException(
                        "Invitation " + invitationUuid + " is not pending in group " + groupUuid));

        InvitationLinks.addRecipientLinks(model, groupUuid, invitation, memberLinks);
        klabisLinkTo(methodOn(GroupsApi.class).cancelInvitation(groupUuid, invitationUuid, null, null))
                .ifPresent(link -> model.add(link.withSelfRel()
                        .andAffordances(klabisAfford(
                                methodOn(GroupsApi.class).cancelInvitation(groupUuid, invitationUuid, null, null),
                                HalFormsCustomization.none().withDeleteBody()))));
        return model;
    }
}

final class InvitationLinks {

    private InvitationLinks() {
    }

    // TODO: "accept" and "reject" rels point to POST endpoints and should be pure affordances
    //   per backend-patterns skill. Kept as links because the frontend (GroupsPage.tsx) reads
    //   _links.accept / _links.reject directly to render action buttons.
    static void addRecipientLinks(EntityModel<?> model, UUID groupUuid, Invitation invitation,
                                  MemberLinks memberLinks) {
        UUID invitationUuid = invitation.getId().value();
        memberLinks.memberItem(invitation.getInvitedMember().uuid())
                .map(link -> link.withRel("invitedMember"))
                .ifPresent(model::add);
        klabisLinkTo(methodOn(GroupsApi.class).acceptInvitation(groupUuid, invitationUuid, null))
                .ifPresent(link -> model.add(link.withRel("accept")
                        .andAffordances(klabisAfford(methodOn(GroupsApi.class)
                                .acceptInvitation(groupUuid, invitationUuid, null)))));
        klabisLinkTo(methodOn(GroupsApi.class).rejectInvitation(groupUuid, invitationUuid, null, null))
                .ifPresent(link -> model.add(link.withRel("reject")
                        .andAffordances(klabisAfford(methodOn(GroupsApi.class)
                                .rejectInvitation(groupUuid, invitationUuid, null, null)))));
    }
}
