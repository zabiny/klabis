package com.klabis.members.infrastructure.restapi;

import com.klabis.common.mvc.MvcComponent;
import com.klabis.common.settings.OrisClubKeyManagementPort;
import com.klabis.members.application.MemberDiscoveryPort;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.IanaLinkRelations;
import org.springframework.hateoas.Link;
import org.springframework.hateoas.PagedModel;
import org.springframework.hateoas.server.RepresentationModelProcessor;

import java.util.Optional;

import static com.klabis.common.ui.HalFormsSupport.klabisAfford;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

/**
 * Adds the importFromOris affordance to the member list's self link, but only while a club key
 * is held — without one the action could not do anything, so it must not be
 * offered even to a caller holding SYNC:MANAGE. {@code klabisAfford} already withholds the
 * affordance from a caller lacking SYNC:MANAGE, so this postprocessor only adds the second,
 * state-dependent condition.
 */
@MvcComponent
public class MemberOrisImportAffordancePostprocessor implements RepresentationModelProcessor<PagedModel<EntityModel<MemberSummaryResponse>>> {

    private final Optional<MemberDiscoveryPort> memberDiscoveryPort;
    private final OrisClubKeyManagementPort orisClubKeyManagementPort;

    public MemberOrisImportAffordancePostprocessor(Optional<MemberDiscoveryPort> memberDiscoveryPort,
                                                   OrisClubKeyManagementPort orisClubKeyManagementPort) {
        this.memberDiscoveryPort = memberDiscoveryPort;
        this.orisClubKeyManagementPort = orisClubKeyManagementPort;
    }

    @Override
    public PagedModel<EntityModel<MemberSummaryResponse>> process(PagedModel<EntityModel<MemberSummaryResponse>> pagedModel) {
        boolean clubKeyHeld = memberDiscoveryPort.isPresent() && orisClubKeyManagementPort.isSet();
        if (!clubKeyHeld) {
            return pagedModel;
        }
        pagedModel.mapLink(IanaLinkRelations.SELF, selfLink -> (Link) selfLink
                .andAffordances(klabisAfford(methodOn(MembersApi.class).importFromOris())));
        return pagedModel;
    }
}
