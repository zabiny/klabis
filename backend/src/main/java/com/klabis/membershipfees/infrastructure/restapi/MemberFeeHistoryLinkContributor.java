package com.klabis.membershipfees.infrastructure.restapi;

import com.klabis.common.mvc.MvcComponent;
import com.klabis.members.MemberId;
import com.klabis.members.MemberLinkContributor;
import org.springframework.hateoas.Link;

import java.util.List;

import static com.klabis.common.ui.HalFormsSupport.klabisLinkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

@MvcComponent
class MemberFeeHistoryLinkContributor implements MemberLinkContributor {

    @Override
    public List<Link> detailLinks(MemberId memberId) {
        return klabisLinkTo(methodOn(MemberFeeSummaryApi.class).getFeeHistory(memberId.uuid()))
                .map(link -> link.withRel("feeHistory"))
                .stream().toList();
    }
}
