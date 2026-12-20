package com.klabis.members.infrastructure.restapi;

import com.klabis.members.MemberId;
import com.klabis.members.application.MemberNotFoundException;
import com.klabis.common.ui.HalResponseContext;
import com.klabis.common.ui.ModelWithDomainPostprocessor;
import com.klabis.common.mvc.MvcComponent;
import com.klabis.common.users.UserId;
import com.klabis.members.application.UserContact;
import com.klabis.members.application.UserContacts;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

import static com.klabis.common.ui.HalFormsSupport.klabisLinkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

@PrimaryAdapter
@RestController
@RequestMapping(produces = MediaTypes.HAL_FORMS_JSON_VALUE)
class UserSummaryController implements UserSummariesApi {

    private final UserContacts userContacts;

    UserSummaryController(UserContacts userContacts) {
        this.userContacts = userContacts;
    }

    @Override
    public ResponseEntity<UserSummaryDto> getUserSummary(UUID userId) {
        UserContact contact = userContacts.resolve(List.of(new UserId(userId))).stream()
                .findFirst()
                .orElseThrow(() -> new MemberNotFoundException(new MemberId(userId)));

        HalResponseContext.setDomain(contact);
        return ResponseEntity.ok(UserSummaryDtoBuilder.builder()
                .firstName(contact.firstName())
                .lastName(contact.lastName())
                .build());
    }
}

@MvcComponent
class UserSummaryPostprocessor extends ModelWithDomainPostprocessor<UserSummaryDto, UserContact> {

    @Override
    public void process(EntityModel<UserSummaryDto> dtoModel, UserContact contact) {
        klabisLinkTo(methodOn(UserSummariesApi.class).getUserSummary(contact.userId().uuid()))
                .map(link -> link.withSelfRel())
                .ifPresent(dtoModel::add);
    }
}
