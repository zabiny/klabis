package com.klabis.events.infrastructure.restapi;

import com.klabis.common.mvc.MvcComponent;
import com.klabis.common.ui.HalResponseContext;
import com.klabis.common.ui.ModelWithDomainPostprocessor;
import com.klabis.events.EventId;
import com.klabis.events.application.AccommodationOverview;
import com.klabis.events.application.EventAccommodationPort;
import com.klabis.events.domain.AllocationStatus;
import com.klabis.events.domain.CapacityAllocation;
import com.klabis.events.domain.EventRegistration;
import com.klabis.members.MemberLinks;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.MediaTypes;
import org.springframework.hateoas.server.RepresentationModelProcessor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

import static com.klabis.common.ui.HalFormsSupport.klabisLinkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

@PrimaryAdapter
@RestController
@RequestMapping(produces = MediaTypes.HAL_FORMS_JSON_VALUE)
class EventAccommodationController implements EventAccommodationApi {

    private final EventAccommodationPort accommodationPort;

    EventAccommodationController(EventAccommodationPort accommodationPort) {
        this.accommodationPort = accommodationPort;
    }

    @Override
    public ResponseEntity<EventAccommodationDto> getEventAccommodation(UUID eventId) {
        AccommodationOverview overview = accommodationPort.getAccommodationOverview(new EventId(eventId));
        CapacityAllocation allocation = overview.allocation();

        EventAccommodationDto payload = EventAccommodationDtoBuilder.builder()
                .members(overview.members().stream()
                        .map(registration -> EntityModel.of(toMemberDto(registration, allocation)))
                        .toList())
                .totals(toTotalsDto(overview))
                .build();

        HalResponseContext.setDomain(overview);
        return ResponseEntity.ok(payload);
    }

    private static EventAccommodationMemberDto toMemberDto(EventRegistration registration,
                                                           CapacityAllocation allocation) {
        AllocationStatus status = allocation.statusOf(registration.id())
                .orElse(AllocationStatus.NONE);
        return EventAccommodationMemberDtoBuilder.builder()
                .memberId(registration.memberId().uuid())
                .allocationStatus(com.klabis.events.infrastructure.restapi.AllocationStatus.valueOf(status.name()))
                .build();
    }

    private static SharedServiceSummaryDto toTotalsDto(AccommodationOverview overview) {
        CapacityAllocation allocation = overview.allocation();
        Integer beds = allocation.capacity().placesOrNull();
        return SharedServiceSummaryDtoBuilder.builder()
                .count(allocation.placesTaken())
                .capacity(beds)
                .substitutesWaiting(allocation.substitutesWaiting())
                .interested(allocation.interested())
                .free(beds == null ? null : allocation.free())
                .missing(allocation.missing())
                .build();
    }
}

@MvcComponent
class EventAccommodationPostprocessor
        extends ModelWithDomainPostprocessor<EventAccommodationDto, AccommodationOverview> {

    @Override
    public void process(EntityModel<EventAccommodationDto> dtoModel, AccommodationOverview overview) {
        UUID eventId = overview.event().getId().value();
        klabisLinkTo(methodOn(EventAccommodationApi.class).getEventAccommodation(eventId))
                .ifPresent(link -> dtoModel.add(link.withSelfRel()));
        klabisLinkTo(methodOn(EventsApi.class).getEvent(eventId, null))
                .ifPresent(link -> dtoModel.add(link.withRel("event")));
    }
}

@MvcComponent
class EventAccommodationMemberPostprocessor
        implements RepresentationModelProcessor<EntityModel<EventAccommodationMemberDto>> {

    private final MemberLinks memberLinks;

    EventAccommodationMemberPostprocessor(MemberLinks memberLinks) {
        this.memberLinks = memberLinks;
    }

    @Override
    public EntityModel<EventAccommodationMemberDto> process(EntityModel<EventAccommodationMemberDto> model) {
        memberLinks.userSummary(model.getContent().memberId())
                .ifPresent(link -> model.add(link.withRel("member")));
        return model;
    }
}
