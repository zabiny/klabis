package com.klabis.events.infrastructure.restapi;

import com.klabis.events.domain.Capacity;
import com.klabis.events.domain.Event;
import com.klabis.events.domain.EventRegistration;
import com.klabis.events.domain.TransportSeating;
import com.klabis.members.MemberDto;
import com.klabis.members.MemberId;
import com.klabis.members.Members;

import java.util.List;
import java.util.Map;

class RegistrationDtoMapper {

    static RegistrationSummaryDto toDto(EventRegistration registration, Map<MemberId, MemberDto> memberIndex, Members members, Event event,
                                           TransportSeating seating) {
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
                .transportChoice(transportChoice(registration, event))
                .transportStatus(transportStatus(registration, event, seating))
                .wantsSharedAccommodation(wantsSharedAccommodation(registration, event))
                .eventId(event.getId().value())
                .registeredMemberId(registration.memberId().uuid())
                .build();
    }

    static String excuseReasonOrNull(EventRegistration registration) {
        return registration.isExcused() ? registration.excuse().reason().value() : null;
    }

    static TransportChoice transportChoice(EventRegistration registration, Event event) {
        if (!event.getTransportOffer().hasBus()) {
            return null;
        }
        return registration.wantsSharedTransport() ? TransportChoice.WANTS_TRANSPORT : TransportChoice.NONE;
    }

    /**
     * Present only when the bus has a limited capacity and the registration is in the transport order.
     */
    static AllocationStatus transportStatus(EventRegistration registration, Event event, TransportSeating seating) {
        if (!(event.getTransportOffer().busCapacity() instanceof Capacity.Limited)) {
            return null;
        }
        return seating.statusOf(registration.id())
                .map(status -> AllocationStatus.valueOf(status.name()))
                .orElse(null);
    }

    /**
     * Present for a not excused registration that has no transport request yet (a not-yet-existing registration
     * counts as such) while the bus has a limited capacity.
     */
    static ServiceHintDto transportHint(EventRegistration registration, TransportSeating seating) {
        if (registration != null && (registration.isExcused() || registration.transportRequest().isPresent())) {
            return null;
        }
        return seating.prospectiveHint()
                .map(hint -> ServiceHintDtoBuilder.builder()
                        .freePlaces(hint.freePlaces())
                        .status(AllocationStatus.valueOf(hint.status().name()))
                        .build())
                .orElse(null);
    }

    static Boolean wantsSharedAccommodation(EventRegistration registration, Event event) {
        return event.isSharedAccommodationEnabled() ? registration.wantsSharedAccommodation() : null;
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
        return registrations.stream()
                .map(r -> toDto(r, memberIndex, members, event, seating))
                .toList();
    }
}
