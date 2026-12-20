package com.klabis.members.infrastructure.restapi;

import com.klabis.common.ui.HalFormsOptionsDef;
import com.klabis.common.mvc.MvcComponent;
import com.klabis.members.MemberLinks;
import com.klabis.members.application.GroupParticipantRole;
import org.springframework.hateoas.Link;
import org.springframework.hateoas.server.mvc.WebMvcLinkBuilder;

import java.util.Optional;
import java.util.UUID;

import static com.klabis.common.ui.HalFormsSupport.klabisLinkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

@MvcComponent
class MemberLinksAdapter implements MemberLinks {

    @Override
    public Optional<Link> memberItem(UUID memberId) {
        return klabisLinkTo(methodOn(MembersApi.class).getMember(memberId, null))
                .map(WebMvcLinkBuilder::withSelfRel);
    }

    @Override
    public Optional<Link> userSummary(UUID userId) {
        return klabisLinkTo(methodOn(UserSummariesApi.class).getUserSummary(userId))
                .map(WebMvcLinkBuilder::withSelfRel);
    }

    @Override
    public Optional<Link> memberOptionsLink() {
        return klabisLinkTo(methodOn(MembersApi.class).listMemberOptions())
                .map(WebMvcLinkBuilder::withSelfRel);
    }

    @Override
    public HalFormsOptionsDef.Remote memberOptions() {
        return HalFormsOptionsDef.remote(methodOn(MembersApi.class).listMemberOptions());
    }

    @Override
    public HalFormsOptionsDef.Remote groupMemberOptions(UUID groupId, GroupParticipantRole role) {
        return HalFormsOptionsDef.remote(methodOn(GroupMemberOptionsApi.class)
                .listGroupMemberOptions(groupId, GroupRole.valueOf(role.name())));
    }
}
