package com.klabis.events.application;

import com.klabis.events.EventId;
import com.klabis.events.domain.AllocationStatus;
import com.klabis.events.domain.Event;
import com.klabis.events.domain.EventRegistration;
import com.klabis.events.domain.TransportSeating;
import com.klabis.members.MemberDto;
import com.klabis.members.MemberId;
import com.klabis.members.Members;
import org.jmolecules.ddd.annotation.Service;
import org.jspecify.annotations.NonNull;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
class TransportListService implements TransportListPort {

    private record SeatedRegistration(EventRegistration registration, boolean substitute) {
    }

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

        TransportSeating seating = event.transportSeating();
        Map<UUID, EventRegistration> registrationsById = event.getRegistrations().stream()
                .collect(Collectors.toMap(EventRegistration::id, Function.identity()));
        List<SeatedRegistration> seated = seating.order().stream()
                .flatMap(id -> seating.statusOf(id)
                        .filter(status -> status != AllocationStatus.NONE)
                        .map(status -> new SeatedRegistration(registrationsById.get(id), status == AllocationStatus.SUBSTITUTE))
                        .stream())
                .toList();

        List<MemberId> memberIds = seated.stream().map(entry -> entry.registration().memberId()).toList();
        Map<MemberId, MemberDto> names = members.findByIds(memberIds);
        Map<MemberId, String> telephones = members.findEffectiveTelephonesByIds(memberIds);

        List<TransportList.Row> rows = seated.stream()
                .map(entry -> {
                    MemberId memberId = entry.registration().memberId();
                    MemberDto member = names.get(memberId);
                    return new TransportList.Row(member.firstName(), member.lastName(), telephones.get(memberId),
                            entry.substitute());
                })
                .toList();
        return new TransportList(eventId, event.getName(), rows);
    }
}
