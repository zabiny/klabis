package com.klabis.members.infrastructure.restapi;

import com.klabis.common.mvc.MvcComponent;
import com.klabis.members.MemberLinkContributor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.server.RepresentationModelProcessor;

@MvcComponent
class MemberSummaryLinkContributorProcessor implements RepresentationModelProcessor<EntityModel<MemberSummaryResponse>> {

    private final ObjectProvider<MemberLinkContributor> contributors;

    MemberSummaryLinkContributorProcessor(ObjectProvider<MemberLinkContributor> contributors) {
        this.contributors = contributors;
    }

    @Override
    public EntityModel<MemberSummaryResponse> process(EntityModel<MemberSummaryResponse> model) {
        MemberSummaryResponse content = model.getContent();
        if (content != null) {
            MemberLinkContributors.apply(contributors, content.id(), model, MemberLinkContributor::summaryLinks);
        }
        return model;
    }
}
