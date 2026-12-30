package com.klabis.events.infrastructure.restapi;

import com.klabis.common.users.UserId;
import com.klabis.events.domain.AccommodationAllocation;
import com.klabis.events.domain.Car;
import com.klabis.events.domain.Event;
import com.klabis.events.domain.ServiceHint;
import com.klabis.events.domain.TransportMode;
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
                                           TransportSeating seating, AccommodationAllocation beds) {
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
                .transportChoice(transportChoice(registration, event, seating))
                .transportStatus(transportStatus(registration, seating))
                .offeredCarSeats(offeredCarSeats(registration, seating))
                .accommodationChoice(accommodationChoice(registration, event))
                .accommodationStatus(accommodationStatus(registration, beds))
                .eventId(event.getId().value())
                .registeredMemberId(registration.memberId().uuid())
                .build();
    }

    static String excuseReasonOrNull(EventRegistration registration) {
        return registration.isExcused() ? registration.excuse().reason().value() : null;
    }

    static TransportChoice transportChoice(EventRegistration registration, Event event, TransportSeating seating) {
        if (event.getTransportOffer().mode() == TransportMode.NONE) {
            return null;
        }
        if (offeredCar(registration, seating).isPresent()) {
            return TransportChoice.OFFERS_CAR;
        }
        return registration.wantsSharedTransport() ? TransportChoice.WANTS_TRANSPORT : TransportChoice.NONE;
    }

    static AllocationStatus transportStatus(EventRegistration registration, TransportSeating seating) {
        return seating.reportedStatusOf(registration.id())
                .map(status -> AllocationStatus.valueOf(status.name()))
                .orElse(null);
    }

    static Optional<Car> offeredCar(EventRegistration registration, TransportSeating seating) {
        return seating.carDrivenBy(new UserId(registration.memberId().uuid()));
    }

    static Integer offeredCarSeats(EventRegistration registration, TransportSeating seating) {
        return offeredCar(registration, seating).map(car -> car.seats().value()).orElse(null);
    }

    static ServiceHintDto transportHint(@Nullable EventRegistration registration, TransportSeating seating) {
        Optional<ServiceHint> busHint = seating.hintFor(registration);
        boolean showCars = seating.allowsCars() && (registration == null || !registration.isExcused());
        if (busHint.isEmpty() && !showCars) {
            return null;
        }
        return ServiceHintDtoBuilder.builder()
                .freePlaces(busHint.map(ServiceHint::freePlaces).orElse(null))
                .status(busHint.map(hint -> AllocationStatus.valueOf(hint.status().name())).orElse(null))
                .carFreeSeats(showCars ? seating.carFreeSeats() : null)
                .build();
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

    static AllocationStatus accommodationStatus(EventRegistration registration, AccommodationAllocation beds) {
        if (!beds.capacity().isLimited()) {
            return null;
        }
        return beds.statusOf(registration.id()).map(status -> AllocationStatus.valueOf(status.name())).orElse(null);
    }

    static ServiceHintDto accommodationHint(@Nullable EventRegistration registration, AccommodationAllocation beds) {
        if (registration != null && (registration.isExcused() || registration.accommodationRequest().isPresent())) {
            return null;
        }
        return beds.prospectiveHint()
                .map(hint -> ServiceHintDtoBuilder.builder()
                        .freePlaces(hint.freePlaces())
                        .status(AllocationStatus.valueOf(hint.status().name()))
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
        TransportSeating seating = event.transportSeating();
        AccommodationAllocation beds = event.accommodationAllocation();
        return registrations.stream()
                .map(r -> toDto(r, memberIndex, members, event, seating, beds))
                .toList();
    }
}
