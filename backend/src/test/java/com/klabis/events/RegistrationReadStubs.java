package com.klabis.events;

import com.klabis.events.application.EventManagementPort;
import com.klabis.events.application.EventRegistrationPort;
import com.klabis.events.application.RegistrationDefaults;
import com.klabis.events.application.RegistrationDetail;
import com.klabis.events.application.RegistrationList;
import com.klabis.events.domain.Event;
import com.klabis.events.domain.EventRegistration;
import com.klabis.events.domain.RegistrationNotFoundException;
import com.klabis.members.MemberId;
import com.klabis.members.Members;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.lenient;

public final class RegistrationReadStubs {

    private RegistrationReadStubs() {
    }

    /**
     * Makes the registration read methods of the mocked port return what the tests stub on
     * {@code EventManagementPort.getEvent} and {@code Members}, in registration order.
     */
    public static void delegateToStubbedEventAndMembers(EventRegistrationPort port, EventManagementPort eventManagement,
                                                        Members members) {
        lenient().when(port.listRegistrations(any(EventId.class), any())).thenAnswer(invocation -> {
            Event event = eventManagement.getEvent(invocation.getArgument(0), false);
            List<EventRegistration> registrations = event.getRegistrations();
            return new RegistrationList(event, registrations, members.findByIds(registrations.stream()
                    .map(EventRegistration::memberId)
                    .toList()));
        });
        lenient().when(port.registrationDefaults(any(), any())).thenAnswer(invocation -> {
            MemberId memberId = invocation.getArgument(1);
            return new RegistrationDefaults(eventManagement.getEvent(invocation.getArgument(0), false),
                    members.findById(memberId).orElseThrow(() -> new IllegalStateException("Member not found: " + memberId)));
        });
        lenient().when(port.getRegistration(any(), any())).thenAnswer(invocation -> {
            EventId eventId = invocation.getArgument(0);
            MemberId memberId = invocation.getArgument(1);
            Event event = eventManagement.getEvent(eventId, false);
            EventRegistration registration = event.findRegistration(memberId)
                    .orElseThrow(() -> new RegistrationNotFoundException(memberId, eventId));
            return new RegistrationDetail(event, registration, members.findById(memberId)
                    .orElseThrow(() -> new IllegalStateException("Member not found for registration: " + memberId)));
        });
    }
}
