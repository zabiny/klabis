package com.klabis.events.application;

import com.klabis.events.EventId;
import com.klabis.events.domain.Event;
import com.klabis.events.domain.EventRegistration;
import com.klabis.events.domain.RegistrationNote;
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
class RegisteredListService implements RegisteredListPort {

    private static final Comparator<RegisteredList.Row> BY_NAME = Comparator
            .comparing(RegisteredList.Row::lastName, String.CASE_INSENSITIVE_ORDER)
            .thenComparing(RegisteredList.Row::firstName, String.CASE_INSENSITIVE_ORDER);

    private final EventManagementPort eventManagement;
    private final Members members;

    RegisteredListService(EventManagementPort eventManagement, Members members) {
        this.eventManagement = eventManagement;
        this.members = members;
    }

    @Override
    public RegisteredList getRegisteredList(@NonNull EventId eventId) {
        Event event = eventManagement.getEvent(eventId, false);

        List<EventRegistration> registrations = event.getRegistrations();
        Map<MemberId, MemberDto> memberData = members.findByIds(
                registrations.stream().map(EventRegistration::memberId).toList());

        List<RegisteredList.Row> rows = registrations.stream()
                .map(registration -> row(event, registration, memberData.get(registration.memberId())))
                .sorted(BY_NAME)
                .toList();
        return new RegisteredList(eventId.value(), event.getName(), rows);
    }

    private static RegisteredList.Row row(Event event, EventRegistration registration, MemberDto member) {
        return new RegisteredList.Row(
                event.getId().value(),
                registration.memberId().value(),
                member.firstName(),
                member.lastName(),
                member.registrationNumber(),
                event.findCategory(registration.categoryId()).map(category -> category.name()).orElse(null),
                registration.siCardNumber() != null ? registration.siCardNumber().toString() : null,
                registration.wantsToRentSi(),
                event.participationOf(registration.memberId()),
                registration.isExcused() ? registration.excuse().reason().value() : null,
                RegistrationNote.textOrNull(registration.internalNote()));
    }
}
