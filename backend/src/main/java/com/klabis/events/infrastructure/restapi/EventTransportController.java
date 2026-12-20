package com.klabis.events.infrastructure.restapi;

import com.klabis.common.mvc.MvcComponent;
import com.klabis.common.ui.HalResponseContext;
import com.klabis.events.EventId;
import com.klabis.events.application.EventTransportPort;
import com.klabis.events.application.TransportOverview;
import com.klabis.events.domain.AllocationStatus;
import com.klabis.events.domain.EventRegistration;
import com.klabis.events.domain.SeatTotals;
import com.klabis.events.domain.TransportSeating;
import com.klabis.members.MemberLinks;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.MediaTypes;
import org.springframework.hateoas.server.RepresentationModelProcessor;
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
class EventTransportController implements EventTransportApi {

    private final EventTransportPort transportPort;

    EventTransportController(EventTransportPort transportPort) {
        this.transportPort = transportPort;
    }

    @Override
    public ResponseEntity<EventTransportDto> getEventTransport(UUID eventId) {
        TransportOverview overview = transportPort.getTransportOverview(new EventId(eventId));
        TransportSeating seating = overview.seating();

        EventTransportDto payload = EventTransportDtoBuilder.builder()
                .transportMode(TransportMode.valueOf(overview.event().getTransportOffer().mode().name()))
                .members(overview.members().stream()
                        .map(registration -> EntityModel.of(toMemberDto(registration, seating)))
                        .toList())
                .totals(toTotalsDto(seating.totals()))
                .build();

        HalResponseContext.setDomain(overview);
        return ResponseEntity.ok(payload);
    }

    private static EventTransportMemberDto toMemberDto(EventRegistration registration, TransportSeating seating) {
        AllocationStatus status = seating.statusOf(registration.id()).orElse(AllocationStatus.NONE);
        return EventTransportMemberDtoBuilder.builder()
                .memberId(registration.memberId().uuid())
                .transportStatus(com.klabis.events.infrastructure.restapi.AllocationStatus.valueOf(status.name()))
                .build();
    }

    private static SharedServiceSummaryDto toTotalsDto(SeatTotals totals) {
        return SharedServiceSummaryDtoBuilder.builder()
                .count(totals.taken())
                .capacity(totals.unlimited() ? null : totals.seats())
                .substitutesWaiting(totals.substitutesWaiting())
                .free(totals.unlimited() ? null : totals.free())
                .missing(totals.missing())
                .build();
    }
}

@MvcComponent
class EventTransportPostprocessor
        extends com.klabis.common.ui.ModelWithDomainPostprocessor<EventTransportDto, TransportOverview> {

    @Override
    public void process(EntityModel<EventTransportDto> dtoModel, TransportOverview overview) {
        UUID eventId = overview.event().getId().value();
        klabisLinkTo(methodOn(EventTransportApi.class).getEventTransport(eventId))
                .ifPresent(link -> dtoModel.add(link.withSelfRel()));
        klabisLinkTo(methodOn(EventsApi.class).getEvent(eventId, null))
                .ifPresent(link -> dtoModel.add(link.withRel("event")));
    }
}

@MvcComponent
class EventTransportMemberPostprocessor implements RepresentationModelProcessor<EntityModel<EventTransportMemberDto>> {

    private final MemberLinks memberLinks;

    EventTransportMemberPostprocessor(MemberLinks memberLinks) {
        this.memberLinks = memberLinks;
    }

    @Override
    public EntityModel<EventTransportMemberDto> process(EntityModel<EventTransportMemberDto> model) {
        memberLinks.userSummary(model.getContent().memberId())
                .ifPresent(link -> model.add(link.withRel("member")));
        return model;
    }
}
