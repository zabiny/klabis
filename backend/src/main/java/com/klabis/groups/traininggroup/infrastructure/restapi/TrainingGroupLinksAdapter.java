package com.klabis.groups.traininggroup.infrastructure.restapi;

import com.klabis.common.mvc.MvcComponent;
import com.klabis.groups.traininggroup.TrainingGroupLinks;
import org.springframework.hateoas.Link;
import org.springframework.hateoas.server.mvc.WebMvcLinkBuilder;

import java.util.Optional;
import java.util.UUID;

import static com.klabis.common.ui.HalFormsSupport.klabisLinkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

@MvcComponent
class TrainingGroupLinksAdapter implements TrainingGroupLinks {

    @Override
    public Optional<Link> trainingGroupItem(UUID groupId) {
        return klabisLinkTo(methodOn(TrainingGroupsApi.class).getTrainingGroup(groupId, null))
                .map(WebMvcLinkBuilder::withSelfRel);
    }
}
