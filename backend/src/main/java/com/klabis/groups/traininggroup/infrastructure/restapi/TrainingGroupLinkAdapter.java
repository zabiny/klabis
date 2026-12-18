package com.klabis.groups.traininggroup.infrastructure.restapi;

import com.klabis.common.mvc.MvcComponent;
import com.klabis.groups.traininggroup.domain.TrainingGroup;
import com.klabis.members.application.OwnedGroupLinkPort;

import java.net.URI;
import java.util.UUID;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

@MvcComponent
class TrainingGroupLinkAdapter implements OwnedGroupLinkPort {

    @Override
    public String groupType() {
        return TrainingGroup.TYPE_DISCRIMINATOR;
    }

    @Override
    public URI groupLink(UUID groupId) {
        return linkTo(methodOn(TrainingGroupsApi.class).getTrainingGroup(groupId, null)).toUri();
    }
}
