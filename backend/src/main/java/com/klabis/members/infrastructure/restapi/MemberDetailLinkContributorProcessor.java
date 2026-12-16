package com.klabis.members.infrastructure.restapi;

import com.klabis.common.mvc.MvcComponent;
import com.klabis.members.MemberLinkContributor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.server.RepresentationModelProcessor;

@MvcComponent
class MemberDetailLinkContributorProcessor implements RepresentationModelProcessor<EntityModel<MemberDetailsResponse>> {

    private final ObjectProvider<MemberLinkContributor> contributors;

    MemberDetailLinkContributorProcessor(ObjectProvider<MemberLinkContributor> contributors) {
        this.contributors = contributors;
    }

    @Override
    public EntityModel<MemberDetailsResponse> process(EntityModel<MemberDetailsResponse> model) {
        MemberDetailsResponse content = model.getContent();
        if (content != null) {
            MemberLinkContributors.apply(contributors, content.id(), model, MemberLinkContributor::detailLinks);
        }
        return model;
    }
}
