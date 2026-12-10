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
class RollCallService implements RollCallPort {

    private static final Comparator<RollCall.Row> BY_NAME = Comparator
            .comparing(RollCall.Row::lastName, String.CASE_INSENSITIVE_ORDER)
            .thenComparing(RollCall.Row::firstName, String.CASE_INSENSITIVE_ORDER);

    private final EventManagementPort eventManagement;
    private final Members members;

    RollCallService(EventManagementPort eventManagement, Members members) {
        this.eventManagement = eventManagement;
        this.members = members;
    }

    @Override
    public RollCall getRollCall(@NonNull EventId eventId) {
        Event event = eventManagement.getEvent(eventId, false);

        List<EventRegistration> registrations = event.getRegistrations().stream()
                .filter(registration -> !registration.isExcused())
                .toList();
        List<MemberId> memberIds = registrations.stream().map(EventRegistration::memberId).toList();
        Map<MemberId, MemberDto> names = members.findByIds(memberIds);
        Map<MemberId, String> telephones = members.findEffectiveTelephonesByIds(memberIds);

        List<RollCall.Row> rows = registrations.stream()
                .map(registration -> row(registration, names.get(registration.memberId()),
                        telephones.get(registration.memberId())))
                .sorted(BY_NAME)
                .toList();
        return new RollCall(eventId.value(), rows);
    }

    private static RollCall.Row row(EventRegistration registration, MemberDto member, String telephone) {
        return new RollCall.Row(registration.memberId(), member.firstName(), member.lastName(), telephone,
                registration.present());
    }
}
