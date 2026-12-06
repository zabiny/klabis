package com.klabis.membershipfees.infrastructure.restapi;

import com.klabis.members.MemberId;
import com.klabis.membershipfees.MembershipFeeGroupId;
import com.klabis.membershipfees.application.FeeYearLifecyclePort;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@PrimaryAdapter
@RestController
@RequestMapping(produces = MediaTypes.HAL_FORMS_JSON_VALUE)
// Authorization is declared in membershipfees.yaml and enforced on the generated interface.
class MemberFeeChoiceController implements MemberFeeChoiceApi {

    private final FeeYearLifecyclePort feeYearLifecyclePort;

    MemberFeeChoiceController(FeeYearLifecyclePort feeYearLifecyclePort) {
        this.feeYearLifecyclePort = feeYearLifecyclePort;
    }

    @Override
    public ResponseEntity<Void> chooseFeeType(
            UUID memberId,
            Integer year,
            ChooseFeeChoiceRequest request) {

        feeYearLifecyclePort.chooseFeeLevel(new FeeYearLifecyclePort.ChooseFeeLevel(
                new MemberId(memberId),
                new MembershipFeeGroupId(request.membershipFeeGroupId()),
                year));

        return ResponseEntity.noContent().build();
    }

    @Override
    public ResponseEntity<Void> removeChoice(
            UUID memberId,
            Integer year) {

        feeYearLifecyclePort.removeFeeChoice(new MemberId(memberId), year);

        return ResponseEntity.noContent().build();
    }
}
