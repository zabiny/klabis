package com.klabis.events.infrastructure.restapi;

import com.klabis.events.domain.AccommodationAllocation;
import com.klabis.events.domain.Car;
import com.klabis.events.domain.Event;
import com.klabis.events.domain.SharedServiceView;
import com.klabis.events.domain.SharedServices;
import com.klabis.members.MemberLinks;
import org.springframework.hateoas.RepresentationModel;
import com.klabis.events.domain.EventRegistration;
import com.klabis.events.domain.TransportSeating;
import com.klabis.members.MemberDto;
import com.klabis.members.MemberId;
import com.klabis.members.Members;

import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.Optional;

class RegistrationDtoMapper {

    static RegistrationSummaryDto toDto(EventRegistration registration, Map<MemberId, MemberDto> memberIndex, Members members, Event event,
                                           SharedServices services) {
        MemberDto member = memberIndex.get(registration.memberId());
        if (member == null) {
            member = members.findById(registration.memberId())
                    .orElseThrow(() -> new IllegalStateException("Member not found for registration: " + registration.memberId()));
        }
        return RegistrationSummaryDtoBuilder.builder()
                .firstName(member.firstName())
                .lastName(member.lastName())
                .category(toCategoryDto(registration, event))
                .registrationTime(registration.registeredAt())
                .missingInOris(registration.missingInOris())
                .excused(registration.isExcused())
                .excuseReason(excuseReasonOrNull(registration))
                .transportChoice(transportChoice(registration, services.transport()))
                .transportStatus(shownStatus(registration, services.transport()))
                .offeredCarSeats(offeredCarSeats(registration, services.transport()))
                .accommodationChoice(accommodationChoice(registration, event))
                .accommodationStatus(shownStatus(registration, services.accommodation()))
                .eventId(event.getId().value())
                .registeredMemberId(registration.memberId().uuid())
                .build();
    }

    static String excuseReasonOrNull(EventRegistration registration) {
        return registration.isExcused() ? registration.excuse().reason().value() : null;
    }

    static TransportChoice transportChoice(EventRegistration registration, TransportSeating seating) {
        return seating.choiceOf(registration).map(RegistrationDtoMapper::toChoiceDto).orElse(null);
    }

    private static TransportChoice toChoiceDto(com.klabis.events.domain.TransportChoice choice) {
        return switch (choice) {
            case com.klabis.events.domain.TransportChoice.NoTransport none -> TransportChoice.NONE;
            case com.klabis.events.domain.TransportChoice.WantsTransport wants -> TransportChoice.WANTS_TRANSPORT;
            case com.klabis.events.domain.TransportChoice.OffersCar offers -> TransportChoice.OFFERS_CAR;
        };
    }

    static AllocationStatus shownStatus(EventRegistration registration, SharedServiceView<?> view) {
        return view.shownStatusOf(registration).map(RegistrationDtoMapper::toStatusDto).orElse(null);
    }

    private static AllocationStatus toStatusDto(com.klabis.events.domain.AllocationStatus status) {
        return AllocationStatus.valueOf(status.name());
    }

    static Optional<Car> offeredCar(EventRegistration registration, TransportSeating seating) {
        return seating.carDrivenBy(registration.memberId().toUserId());
    }

    static Integer offeredCarSeats(EventRegistration registration, TransportSeating seating) {
        return offeredCar(registration, seating).map(car -> car.seats().value()).orElse(null);
    }

    static ServiceHintDto transportHint(@Nullable EventRegistration registration, TransportSeating seating) {
        return seating.hintFor(registration)
                .map(hint -> ServiceHintDtoBuilder.builder()
                        .freePlaces(hint.bus() == null ? null : hint.bus().freePlaces())
                        .status(hint.bus() == null ? null : toStatusDto(hint.bus().status()))
                        .carFreeSeats(hint.carFreeSeats())
                        .build())
                .orElse(null);
    }

    static void addTransportDriverLink(MemberLinks memberLinks, RepresentationModel<?> model, Event event,
                                       MemberId memberId) {
        TransportSeating seating = event.transportSeating();
        event.findRegistration(memberId)
                .flatMap(registration -> seating.driverOf(registration.id()))
                .flatMap(driver -> memberLinks.userSummary(driver.uuid()))
                .ifPresent(link -> model.add(link.withRel("transportDriver")));
    }

    static AccommodationChoice accommodationChoice(EventRegistration registration, Event event) {
        if (!event.isSharedAccommodationEnabled()) {
            return null;
        }
        return registration.wantsSharedAccommodation() ? AccommodationChoice.WANTS_ACCOMMODATION : AccommodationChoice.NONE;
    }

    static ServiceHintDto accommodationHint(@Nullable EventRegistration registration,
                                            AccommodationAllocation beds) {
        return beds.hintFor(registration)
                .map(hint -> ServiceHintDtoBuilder.builder()
                        .freePlaces(hint.freePlaces())
                        .status(toStatusDto(hint.status()))
                        .build())
                .orElse(null);
    }

    static EventCategoryDto toCategoryDto(EventRegistration registration, Event event) {
        return event.findCategory(registration.categoryId())
                .map(category -> EventCategoryDtoBuilder.builder()
                        .id(category.id().value())
                        .name(category.name())
                        .fee(null)
                        .build())
                .orElse(null);
    }

    static List<RegistrationSummaryDto> toDtoList(List<EventRegistration> registrations, Members members, Event event) {
        List<MemberId> memberIds = registrations.stream().map(EventRegistration::memberId).toList();
        Map<MemberId, MemberDto> memberIndex = members.findByIds(memberIds);
        SharedServices services = event.sharedServices();
        return registrations.stream()
                .map(r -> toDto(r, memberIndex, members, event, services))
                .toList();
    }
}
