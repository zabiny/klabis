package com.klabis.members.infrastructure.restapi;

import com.klabis.members.MemberId;
import com.klabis.members.MemberLinkContributor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.Link;

import java.util.List;
import java.util.UUID;
import java.util.function.BiFunction;

final class MemberLinkContributors {

    private MemberLinkContributors() {
    }

    static void apply(ObjectProvider<MemberLinkContributor> contributors, UUID id, EntityModel<?> model,
                      BiFunction<MemberLinkContributor, MemberId, List<Link>> linksOf) {
        if (id == null) {
            return;
        }
        MemberId memberId = new MemberId(id);
        contributors.orderedStream().forEach(contributor -> model.add(linksOf.apply(contributor, memberId)));
    }
}
