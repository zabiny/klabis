package com.klabis.events.application;

import com.klabis.events.EventId;
import com.klabis.events.domain.AccommodationAllocation;
import com.klabis.events.domain.AllocationStatus;
import com.klabis.events.domain.Event;
import com.klabis.events.domain.EventRegistration;
import com.klabis.members.MemberAccommodationDto;
import com.klabis.members.MemberId;
import com.klabis.members.Members;
import org.jmolecules.ddd.annotation.Service;
import org.jspecify.annotations.NonNull;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Service
@Transactional(readOnly = true)
class AccommodationListService implements AccommodationListPort {

    private final EventManagementPort eventManagement;
    private final Members members;

    AccommodationListService(EventManagementPort eventManagement, Members members) {
        this.eventManagement = eventManagement;
        this.members = members;
    }

    @Override
    public AccommodationList getAccommodationList(@NonNull EventId eventId) {
        Event event = eventManagement.getEvent(eventId, false);
        if (!event.isSharedAccommodationEnabled()) {
            throw AccommodationListAccessDeniedException.sharedAccommodationNotOffered();
        }

        AccommodationAllocation allocation = event.accommodationAllocation();
        Map<UUID, EventRegistration> byId = event.getRegistrations().stream()
                .collect(Collectors.toMap(EventRegistration::id, Function.identity()));
        List<EventRegistration> beds = registrationsWith(allocation, byId, AllocationStatus.PLACE);
        List<EventRegistration> substitutes = registrationsWith(allocation, byId, AllocationStatus.SUBSTITUTE);

        List<MemberId> memberIds = Stream.concat(beds.stream(), substitutes.stream())
                .map(EventRegistration::memberId).toList();
        Map<MemberId, MemberAccommodationDto> memberData = members.findAccommodationDataByIds(memberIds);

        List<AccommodationList.AccommodationListRow> rows = Stream.concat(
                        beds.stream().map(registration -> row(eventId, registration, memberData, false)),
                        substitutes.stream().map(registration -> row(eventId, registration, memberData, true)))
                .toList();
        return new AccommodationList(eventId.value(), event.getName(), rows);
    }

    private static List<EventRegistration> registrationsWith(AccommodationAllocation allocation,
                                                             Map<UUID, EventRegistration> byId,
                                                             AllocationStatus status) {
        return allocation.order().stream()
                .filter(id -> allocation.statusOf(id).orElse(AllocationStatus.NONE) == status)
                .map(byId::get)
                .toList();
    }

    private static AccommodationList.AccommodationListRow row(EventId eventId, EventRegistration registration,
                                                              Map<MemberId, MemberAccommodationDto> memberData,
                                                              boolean substitute) {
        return new AccommodationList.AccommodationListRow(
                eventId.value(), registration, memberData.get(registration.memberId()), substitute);
    }
}
