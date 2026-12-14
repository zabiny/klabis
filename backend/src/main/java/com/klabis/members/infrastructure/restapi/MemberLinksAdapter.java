package com.klabis.members.infrastructure.restapi;

import com.klabis.common.mvc.MvcComponent;
import com.klabis.members.MemberLinks;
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
}
