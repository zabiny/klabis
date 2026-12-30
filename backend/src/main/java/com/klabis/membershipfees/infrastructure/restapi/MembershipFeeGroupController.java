package com.klabis.membershipfees.infrastructure.restapi;

import com.klabis.common.mvc.MvcComponent;
import com.klabis.common.ui.HalFormsCustomization;
import com.klabis.common.ui.HalResponseContext;
import com.klabis.common.ui.ModelWithDomainPostprocessor;
import com.klabis.members.ActingMember;
import com.klabis.members.MemberDto;
import com.klabis.members.MemberId;
import com.klabis.members.Members;
import com.klabis.members.MemberLinks;
import com.klabis.membershipfees.MembershipFeeGroupId;
import com.klabis.membershipfees.application.FeeSelectionCampaignManagementPort;
import com.klabis.membershipfees.application.FeeYearLifecyclePort;
import com.klabis.membershipfees.domain.FeeGroupMembership;
import com.klabis.membershipfees.domain.MembershipFeeGroup;
import com.klabis.membershipfees.domain.PublishedLevelStatus;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import org.springframework.core.convert.ConversionService;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.MediaTypes;
import org.springframework.hateoas.server.ExposesResourceFor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import static com.klabis.common.ui.HalFormsSupport.*;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

@PrimaryAdapter
@RestController
@RequestMapping(produces = MediaTypes.HAL_FORMS_JSON_VALUE)
@ExposesResourceFor(MembershipFeeGroup.class)
class MembershipFeeGroupController implements MembershipFeeGroupsApi {

    private final FeeSelectionCampaignManagementPort managementPort;
    private final FeeYearLifecyclePort feeYearLifecyclePort;
    private final Members members;
    private final ConversionService conversionService;

    MembershipFeeGroupController(FeeSelectionCampaignManagementPort managementPort,
                                 FeeYearLifecyclePort feeYearLifecyclePort,
                                 Members members,
                                 ConversionService conversionService) {
        this.managementPort = managementPort;
        this.feeYearLifecyclePort = feeYearLifecyclePort;
        this.members = members;
        this.conversionService = conversionService;
    }

    @Override
    public ResponseEntity<MembershipFeeGroupResponse> getFeeGroup(
            UUID id) {
        MembershipFeeGroup group = managementPort.getGroup(new MembershipFeeGroupId(id));

        // The members collection is declared here, not in the postprocessor: it needs the Members
        // port, and MembershipFeeGroupDetailsPostprocessor is shared with
        // FeeSelectionCampaignController.listGroupsForYear, whose items carry no such collection.
        HalResponseContext.setDomain(group);
        HalResponseContext.embedDeferred(() -> buildGroupMembers(group), MemberInGroupResponse.class);
        return ResponseEntity.ok(conversionService.convert(group, MembershipFeeGroupResponse.class));
    }

    private List<MemberInGroupResponse> buildGroupMembers(MembershipFeeGroup group) {
        Set<FeeGroupMembership> memberships = group.getMemberships();
        if (memberships.isEmpty()) {
            return List.of();
        }
        Set<MemberId> memberIds = memberships.stream().map(FeeGroupMembership::memberId).collect(Collectors.toSet());
        Map<MemberId, MemberDto> memberDtos = members.findByIds(memberIds);
        return memberships.stream()
                .map(membership -> MembershipFeesResponseMapper.toResponse(membership, memberDtos.get(membership.memberId())))
                .toList();
    }

    @Override
    public ResponseEntity<Void> editSnapshot(
            UUID id,
            EditGroupSnapshotRequest request) {
        managementPort.editGroupSnapshot(new MembershipFeeGroupId(id), MembershipFeesRequestMapper.toCommand(request));
        return ResponseEntity.noContent().build();
    }

    @Override
    public ResponseEntity<List<PaymentRuleResponse>> listGroupRules(
            UUID id) {
        MembershipFeeGroup group = managementPort.getGroup(new MembershipFeeGroupId(id));
        List<PaymentRuleResponse> items = group.getRulesSnapshot().stream()
                .map(MembershipFeesResponseMapper::toResponse)
                .toList();
        HalResponseContext.setDomainList(group.getRulesSnapshot());
        return ResponseEntity.ok(items);
    }

    @Override
    public ResponseEntity<Void> assignMember(
            UUID groupId,
            AdminAssignMemberRequest request,
            @ActingMember MemberId actingAdmin) {

        feeYearLifecyclePort.assignLevel(new FeeYearLifecyclePort.AssignFeeLevel(
                actingAdmin,
                new MemberId(request.memberId()),
                new MembershipFeeGroupId(groupId),
                request.year()));

        return ResponseEntity.noContent().build();
    }
}

@MvcComponent
class MembershipFeeGroupDetailsPostprocessor
        extends ModelWithDomainPostprocessor<MembershipFeeGroupResponse, MembershipFeeGroup> {

    private final MemberLinks memberLinks;

    MembershipFeeGroupDetailsPostprocessor(MemberLinks memberLinks) {
        this.memberLinks = memberLinks;
    }

    @Override
    public void process(EntityModel<MembershipFeeGroupResponse> dtoModel, MembershipFeeGroup group) {
        UUID id = group.getId().value();
        klabisLinkTo(methodOn(MembershipFeeGroupsApi.class).getFeeGroup(id))
                .map(link -> {
                    var self = link.withSelfRel()
                            .andAffordances(klabisAfford(
                                    methodOn(MembershipFeeGroupsApi.class).assignMember(id, null, null),
                                    HalFormsCustomization.options(Map.of("memberId", memberLinks.memberOptions()))));
                    if (group.getStatus() == PublishedLevelStatus.EDITABLE) {
                        self = self.andAffordances(klabisAfford(
                                methodOn(MembershipFeeGroupsApi.class).editSnapshot(id, null)));
                    }
                    return self;
                })
                .ifPresent(dtoModel::add);
        klabisLinkTo(methodOn(MembershipFeeGroupsApi.class).listGroupRules(id))
                .ifPresent(link -> dtoModel.add(link.withRel("rules")));
        klabisLinkTo(methodOn(MembershipFeeTypesApi.class).getFeeType(group.getSourceTypeId().value()))
                .ifPresent(link -> dtoModel.add(link.withRel("sourceType")));
    }

}
