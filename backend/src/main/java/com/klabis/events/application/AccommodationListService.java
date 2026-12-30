package com.klabis.events.application;

import com.klabis.events.EventId;
import com.klabis.events.domain.AllocationStatus;
import com.klabis.events.domain.Event;
import com.klabis.events.domain.EventRegistration;
import com.klabis.events.domain.SharedServiceView;
import com.klabis.members.MemberAccommodationDto;
import com.klabis.members.MemberId;
import com.klabis.members.Members;
import org.jmolecules.ddd.annotation.Service;
import org.jspecify.annotations.NonNull;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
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

        List<SharedServiceView.Requester> requesters = event.accommodationAllocation().requesters();
        List<EventRegistration> beds = registrationsWith(requesters, AllocationStatus.PLACE);
        List<EventRegistration> substitutes = registrationsWith(requesters, AllocationStatus.SUBSTITUTE);

        List<MemberId> memberIds = Stream.concat(beds.stream(), substitutes.stream())
                .map(EventRegistration::memberId).toList();
        Map<MemberId, MemberAccommodationDto> memberData = members.findAccommodationDataByIds(memberIds);

        List<AccommodationList.AccommodationListRow> rows = Stream.concat(
                        beds.stream().map(registration -> row(eventId, registration, memberData, false)),
                        substitutes.stream().map(registration -> row(eventId, registration, memberData, true)))
                .toList();
        return new AccommodationList(eventId.value(), event.getName(), rows);
    }

    private static List<EventRegistration> registrationsWith(List<SharedServiceView.Requester> requesters,
                                                             AllocationStatus status) {
        return requesters.stream()
                .filter(requester -> requester.status() == status)
                .map(SharedServiceView.Requester::registration)
                .toList();
    }

    private static AccommodationList.AccommodationListRow row(EventId eventId, EventRegistration registration,
                                                              Map<MemberId, MemberAccommodationDto> memberData,
                                                              boolean substitute) {
        return new AccommodationList.AccommodationListRow(
                eventId.value(), registration, memberData.get(registration.memberId()), substitute);
    }
}
