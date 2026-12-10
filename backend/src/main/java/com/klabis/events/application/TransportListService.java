package com.klabis.events.application;

import com.klabis.events.EventId;
import com.klabis.events.domain.Event;
import com.klabis.events.domain.EventRegistration;
import com.klabis.members.MemberDto;
import com.klabis.members.MemberId;
import com.klabis.members.Members;
import org.jmolecules.ddd.annotation.Service;
import org.jspecify.annotations.NonNull;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.Map;

@Service
@Transactional(readOnly = true)
class TransportListService implements TransportListPort {

    private static final Comparator<TransportList.Row> BY_NAME = Comparator
            .comparing(TransportList.Row::lastName, String.CASE_INSENSITIVE_ORDER)
            .thenComparing(TransportList.Row::firstName, String.CASE_INSENSITIVE_ORDER);

    private final EventManagementPort eventManagement;
    private final Members members;

    TransportListService(EventManagementPort eventManagement, Members members) {
        this.eventManagement = eventManagement;
        this.members = members;
    }

    @Override
    public TransportList getTransportList(@NonNull EventId eventId) {
        Event event = eventManagement.getEvent(eventId, false);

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
        return new TransportList(eventId.value(), event.getName(), rows);
    }
}
