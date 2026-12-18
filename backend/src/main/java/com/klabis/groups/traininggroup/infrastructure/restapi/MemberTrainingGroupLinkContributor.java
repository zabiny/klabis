package com.klabis.groups.traininggroup.infrastructure.restapi;

import com.klabis.common.mvc.MvcComponent;
import com.klabis.groups.traininggroup.application.TrainingGroupManagementPort;
import com.klabis.members.MemberId;
import com.klabis.members.MemberLinkContributor;
import org.springframework.hateoas.Link;

import java.util.List;

import static com.klabis.common.ui.HalFormsSupport.klabisLinkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

@MvcComponent
class MemberTrainingGroupLinkContributor implements MemberLinkContributor {

    private final TrainingGroupManagementPort trainingGroupManagementPort;

    MemberTrainingGroupLinkContributor(TrainingGroupManagementPort trainingGroupManagementPort) {
        this.trainingGroupManagementPort = trainingGroupManagementPort;
    }

    @Override
    public List<Link> detailLinks(MemberId memberId) {
        return trainingGroupManagementPort.findTrainingGroupOfMember(memberId)
                .flatMap(group -> klabisLinkTo(methodOn(TrainingGroupsApi.class).getTrainingGroup(group.getId().uuid(), null)))
                .map(link -> link.withRel("trainingGroup"))
                .stream().toList();
    }
}
