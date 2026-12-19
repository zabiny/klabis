package com.klabis.events.application;

import com.klabis.events.EventId;
import com.klabis.events.domain.Event;
import com.klabis.events.domain.EventRegistration;
import com.klabis.members.MemberDto;
import com.klabis.members.MemberId;
import com.klabis.members.Members;
import org.jmolecules.ddd.annotation.Service;
import org.jspecify.annotations.NonNull;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.Map;

@Service
@Transactional(readOnly = true)
class TransportListService implements TransportListPort {

    private static final Comparator<TransportList.Row> BY_NAME = NameOrdering.byName(TransportList.Row::lastName, TransportList.Row::firstName);

    private final EventManagementPort eventManagement;
    private final Members members;

    TransportListService(EventManagementPort eventManagement, Members members) {
        this.eventManagement = eventManagement;
        this.members = members;
    }

    @Override
    public TransportList getTransportList(@NonNull EventId eventId) {
        Event event = eventManagement.getEvent(eventId, false);
        if (!event.getTransportOffer().hasBus()) {
            throw new AccessDeniedException("Transport list is available only when the event offers shared transport");
        }

        List<EventRegistration> registrations = event.getRegistrations().stream()
                .filter(registration -> !registration.isExcused())
                .filter(EventRegistration::wantsSharedTransport)
                .toList();
        List<MemberId> memberIds = registrations.stream().map(EventRegistration::memberId).toList();
        Map<MemberId, MemberDto> names = members.findByIds(memberIds);
        Map<MemberId, String> telephones = members.findEffectiveTelephonesByIds(memberIds);

        List<TransportList.Row> rows = registrations.stream()
                .map(registration -> {
                    MemberDto member = names.get(registration.memberId());
                    return new TransportList.Row(member.firstName(), member.lastName(),
                            telephones.get(registration.memberId()));
                })
                .sorted(BY_NAME)
                .toList();
        return new TransportList(eventId, event.getName(), rows);
    }
}
