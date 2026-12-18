package com.klabis.groups.freegroup.infrastructure.restapi;

import com.klabis.common.mvc.MvcComponent;
import com.klabis.groups.freegroup.domain.FreeGroup;
import com.klabis.members.application.OwnedGroupLinkPort;

import java.net.URI;
import java.util.UUID;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

@MvcComponent
class FreeGroupLinkAdapter implements OwnedGroupLinkPort {

    @Override
    public String groupType() {
        return FreeGroup.TYPE_DISCRIMINATOR;
    }

    @Override
    public URI groupLink(UUID groupId) {
        return linkTo(methodOn(GroupsApi.class).getGroup(groupId, null)).toUri();
    }
}
