package com.klabis.events.infrastructure.restapi;

import com.klabis.common.mvc.MvcComponent;
import com.klabis.common.ui.HalFormsInlineOption;
import com.klabis.common.ui.HalFormsOptionsDef;
import com.klabis.common.ui.HalResponseContext;
import com.klabis.events.EventId;
import com.klabis.events.application.EventTransportPort;
import com.klabis.events.application.TransportOverview;
import com.klabis.events.domain.AllocationStatus;
import com.klabis.events.domain.Car;
import com.klabis.events.domain.CarId;
import com.klabis.events.domain.CarSeats;
import com.klabis.events.domain.EventRegistration;
import com.klabis.events.domain.SeatTotals;
import com.klabis.events.domain.TransportSeating;
import com.klabis.members.CurrentUserData;
import com.klabis.members.MemberId;
import com.klabis.members.MemberLinks;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.IanaLinkRelations;
import org.springframework.hateoas.Link;
import org.springframework.hateoas.MediaTypes;
import org.springframework.hateoas.server.RepresentationModelProcessor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import static com.klabis.common.ui.HalFormsSupport.klabisAfford;
import static com.klabis.common.ui.HalFormsSupport.klabisAffordWithOptions;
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
    public ResponseEntity<EventTransportDto> getEventTransport(UUID eventId, CurrentUserData currentUser) {
        TransportOverview overview = transportPort.getTransportOverview(new EventId(eventId), currentUser.userId());
        TransportSeating seating = overview.seating();
        Map<UUID, EventRegistration> registrations = overview.event().getRegistrations().stream()
                .collect(Collectors.toMap(EventRegistration::id, Function.identity()));

        EventTransportDto payload = EventTransportDtoBuilder.builder()
                .transportMode(TransportMode.valueOf(overview.event().getTransportOffer().mode().name()))
                .cars(seating.cars().stream()
                        .map(car -> EntityModel.of(toCarDto(car, seating, registrations)))
                        .toList())
                .members(overview.members().stream()
                        .map(registration -> EntityModel.of(toMemberDto(registration, seating)))
                        .toList())
                .totals(toTotalsDto(seating.totals(), seating.registrationIds().size()))
                .build();

        HalResponseContext.setDomain(overview);
        HalResponseContext.setContext(overview);
        return ResponseEntity.ok(payload);
    }

    @Override
    public ResponseEntity<Void> offerCar(UUID eventId, OfferCarRequest request, CurrentUserData currentUser) {
        transportPort.offerCar(new EventId(eventId), currentUser.userId(), new CarSeats(request.seats()),
                request.note());
        return ResponseEntity.noContent().build();
    }

    @Override
    public ResponseEntity<Void> updateCar(UUID eventId, UUID carId, UpdateCarRequest request,
                                          CurrentUserData currentUser) {
        transportPort.changeCar(new EventId(eventId), new CarId(carId), new CarSeats(request.seats()),
                request.note(), currentUser.userId());
        return ResponseEntity.noContent().build();
    }

    @Override
    public ResponseEntity<Void> cancelCar(UUID eventId, UUID carId, CurrentUserData currentUser) {
        transportPort.cancelCar(new EventId(eventId), new CarId(carId), currentUser.userId());
        return ResponseEntity.noContent().build();
    }

    @Override
    public ResponseEntity<Void> seatPassenger(UUID eventId, UUID carId, SeatPassengerRequest request,
                                              CurrentUserData currentUser) {
        transportPort.seatPassenger(new EventId(eventId), new CarId(carId), new MemberId(request.memberId()),
                currentUser.userId());
        return ResponseEntity.noContent().build();
    }

    @Override
    public ResponseEntity<Void> unseatPassenger(UUID eventId, UUID carId, UUID memberId,
                                                CurrentUserData currentUser) {
        transportPort.unseatPassenger(new EventId(eventId), new CarId(carId), new MemberId(memberId),
                currentUser.userId());
        return ResponseEntity.noContent().build();
    }

    private static EventTransportCarDto toCarDto(Car car, TransportSeating seating,
                                                 Map<UUID, EventRegistration> registrations) {
        return EventTransportCarDtoBuilder.builder()
                .id(car.id().value())
                .seats(car.seats().value())
                .freeSeats(seating.freeSeatsOf(car.id()))
                .note(car.note())
                .passengers(seating.passengersOf(car.id()).stream()
                        .map(id -> EntityModel.of(EventTransportPassengerDtoBuilder.builder()
                                .memberId(registrations.get(id).memberId().uuid())
                                .carId(car.id().value())
                                .build()))
                        .toList())
                .driverId(car.driver().uuid())
                .build();
    }

    private static EventTransportMemberDto toMemberDto(EventRegistration registration, TransportSeating seating) {
        AllocationStatus status = seating.statusOf(registration.id()).orElse(AllocationStatus.NONE);
        return EventTransportMemberDtoBuilder.builder()
                .memberId(registration.memberId().uuid())
                .carId(seating.carOf(registration.id()).map(CarId::value).orElse(null))
                .transportStatus(com.klabis.events.infrastructure.restapi.AllocationStatus.valueOf(status.name()))
                .build();
    }

    private static SharedServiceSummaryDto toTotalsDto(SeatTotals totals, int interested) {
        return SharedServiceSummaryDtoBuilder.builder()
                .count(totals.taken())
                .capacity(totals.unlimited() ? null : totals.seats())
                .substitutesWaiting(totals.substitutesWaiting())
                .interested(interested)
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
        klabisLinkTo(methodOn(EventTransportApi.class).getEventTransport(eventId, null))
                .ifPresent(link -> dtoModel.add(overview.canOfferCar()
                        ? link.withSelfRel().andAffordances(klabisAfford(
                        methodOn(EventTransportApi.class).offerCar(eventId, null, null)))
                        : link.withSelfRel()));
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

@MvcComponent
class EventTransportCarPostprocessor implements RepresentationModelProcessor<EntityModel<EventTransportCarDto>> {

    private final MemberLinks memberLinks;

    EventTransportCarPostprocessor(MemberLinks memberLinks) {
        this.memberLinks = memberLinks;
    }

    @Override
    public EntityModel<EventTransportCarDto> process(EntityModel<EventTransportCarDto> model) {
        EventTransportCarDto car = model.getContent();
        memberLinks.userSummary(car.driverId()).ifPresent(link -> model.add(link.withRel("driver")));

        // Null outside the transport overview request, where nobody may change or seat anyone.
        HalResponseContext.findContext(TransportOverview.class).ifPresent(overview -> {
            UUID eventId = overview.event().getId().value();
            CarId carId = new CarId(car.id());
            boolean manageable = overview.manageableCars().contains(carId);
            List<TransportOverview.SeatOption> options = overview.seatOptions().getOrDefault(carId, List.of());
            if (!manageable && options.isEmpty()) {
                return;
            }
            klabisLinkTo(methodOn(EventTransportApi.class).updateCar(eventId, car.id(), null, null))
                    .ifPresent(link -> {
                        // Plain link: the one built from the invoked method would carry its affordance on its own.
                        Link self = Link.of(link.withSelfRel().getHref(), IanaLinkRelations.SELF);
                        if (manageable) {
                            self = self
                                    .andAffordances(klabisAfford(methodOn(EventTransportApi.class)
                                            .updateCar(eventId, car.id(), null, null)))
                                    .andAffordances(klabisAfford(methodOn(EventTransportApi.class)
                                            .cancelCar(eventId, car.id(), null)));
                        }
                        if (!options.isEmpty()) {
                            self = self.andAffordances(klabisAffordWithOptions(
                                    methodOn(EventTransportApi.class).seatPassenger(eventId, car.id(), null, null),
                                    Map.of("memberId", new HalFormsOptionsDef.Inline(options.stream()
                                            .map(option -> new HalFormsInlineOption(option.memberId().toString(),
                                                    option.name()))
                                            .toList()))));
                        }
                        model.add(self);
                    });
        });
        return model;
    }
}

@MvcComponent
class EventTransportPassengerPostprocessor
        implements RepresentationModelProcessor<EntityModel<EventTransportPassengerDto>> {

    private final MemberLinks memberLinks;

    EventTransportPassengerPostprocessor(MemberLinks memberLinks) {
        this.memberLinks = memberLinks;
    }

    @Override
    public EntityModel<EventTransportPassengerDto> process(EntityModel<EventTransportPassengerDto> model) {
        EventTransportPassengerDto passenger = model.getContent();
        memberLinks.userSummary(passenger.memberId())
                .ifPresent(link -> model.add(link.withRel("member")));

        HalResponseContext.findContext(TransportOverview.class)
                .filter(overview -> overview.unseatablePassengers().contains(passenger.memberId()))
                .ifPresent(overview -> {
                    UUID eventId = overview.event().getId().value();
                    klabisLinkTo(methodOn(EventTransportApi.class)
                            .unseatPassenger(eventId, passenger.carId(), passenger.memberId(), null))
                            .ifPresent(link -> model.add(link.withSelfRel()
                                    .andAffordances(klabisAfford(methodOn(EventTransportApi.class)
                                            .unseatPassenger(eventId, passenger.carId(), passenger.memberId(),
                                                    null)))));
                });
        return model;
    }
}
