package com.klabis.groups.freegroup.infrastructure.restapi;

import com.klabis.common.mvc.MvcComponent;
import com.klabis.common.ui.HalResponseContext;
import com.klabis.common.ui.ModelWithDomainPostprocessor;
import com.klabis.groups.freegroup.application.FreeGroupManagementPort;
import com.klabis.groups.freegroup.application.PendingInvitationView;
import com.klabis.common.groups.infrastructure.restapi.PendingInvitationResponse;
import com.klabis.common.groups.infrastructure.restapi.PendingInvitationResponseBuilder;
import com.klabis.members.ActingMember;
import com.klabis.members.MemberDto;
import com.klabis.members.MemberLinks;
import com.klabis.members.MemberId;
import com.klabis.members.Members;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@PrimaryAdapter
@RestController
@RequestMapping(produces = MediaTypes.HAL_FORMS_JSON_VALUE)
class PendingInvitationsController implements InvitationsApi {

    private final FreeGroupManagementPort membersGroupManagementService;
    private final Members members;

    PendingInvitationsController(FreeGroupManagementPort membersGroupManagementService,
                                 Members members) {
        this.membersGroupManagementService = membersGroupManagementService;
        this.members = members;
    }

    @Override
    public ResponseEntity<List<PendingInvitationResponse>> getPendingInvitations(
            @ActingMember MemberId actingMember) {

        List<PendingInvitationView> views = membersGroupManagementService.getPendingInvitationsForMember(actingMember);

        HalResponseContext.setDomainList(views);
        Map<MemberId, MemberDto> names = members.findByIds(views.stream()
                .flatMap(view -> Stream.concat(Stream.of(view.invitation().getInvitedBy()), view.owners().stream()))
                .collect(Collectors.toSet()));

        return ResponseEntity.ok(views.stream()
                .map(view -> toResponse(view, names))
                .toList());
    }

    private static PendingInvitationResponse toResponse(PendingInvitationView view, Map<MemberId, MemberDto> names) {
        return PendingInvitationResponseBuilder.builder()
                .groupId(view.groupId().uuid())
                .groupName(view.groupName())
                .invitationId(view.invitation().getId().value())
                .invitedBy(view.invitation().getInvitedBy().uuid())
                .invitedByName(MemberNames.fullName(names.get(view.invitation().getInvitedBy())))
                .owners(view.owners().stream()
                        .map(owner -> MemberNames.fullName(names.get(owner)))
                        .filter(Objects::nonNull)
                        .toList())
                .delegatedAuthorities(DelegatedAuthorities.toWire(view.delegatedAuthorities()))
                .build();
    }
}

@MvcComponent
class PendingInvitationPostprocessor
        extends ModelWithDomainPostprocessor<PendingInvitationResponse, PendingInvitationView> {

    private final MemberLinks memberLinks;

    PendingInvitationPostprocessor(MemberLinks memberLinks) {
        this.memberLinks = memberLinks;
    }

    @Override
    public void process(EntityModel<PendingInvitationResponse> dtoModel, PendingInvitationView view) {
        InvitationLinks.addRecipientLinks(dtoModel, view.groupId().uuid(), view.invitation(), memberLinks);
    }
}
