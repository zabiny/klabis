package com.klabis.events.application;

import com.klabis.events.domain.Event;
import com.klabis.events.domain.EventRegistration;
import com.klabis.members.MemberId;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;

@Component
public class RegistrationEligibility {

    private final MemberRegistrationSanctionPort sanctionPort;

    RegistrationEligibility(MemberRegistrationSanctionPort sanctionPort) {
        this.sanctionPort = sanctionPort;
    }

    public RegistrationOptions of(Event event, MemberId memberId) {
        boolean open = event.areRegistrationsOpen();
        Optional<EventRegistration> registration = event.findRegistration(memberId);
        boolean registered = registration.isPresent();

        Map<RegistrationAction, Refusal> refused = new EnumMap<>(RegistrationAction.class);
        registerRefusal(open, registered, memberId).ifPresent(refusal -> refused.put(RegistrationAction.REGISTER, refusal));
        existingRegistrationRefusal(open, registered).ifPresent(refusal -> {
            refused.put(RegistrationAction.EDIT, refusal);
            refused.put(RegistrationAction.UNREGISTER, refusal);
        });
        excuseRefusal(event, registration, true).ifPresent(refusal -> refused.put(RegistrationAction.EXCUSE, refusal));
        excuseRefusal(event, registration, false)
                .ifPresent(refusal -> refused.put(RegistrationAction.WITHDRAW_EXCUSE, refusal));
        return new RegistrationOptions(refused);
    }

    private Optional<Refusal> excuseRefusal(Event event, Optional<EventRegistration> registration, boolean excusing) {
        if (!event.isExcuseWindowOpen(LocalDate.now())) {
            return Optional.of(Refusal.EXCUSE_WINDOW_CLOSED);
        }
        if (registration.isEmpty()) {
            return Optional.of(Refusal.NOT_REGISTERED);
        }
        boolean excused = registration.get().excuse() != null;
        if (excusing && excused) {
            return Optional.of(Refusal.ALREADY_EXCUSED);
        }
        return !excusing && !excused ? Optional.of(Refusal.NOT_EXCUSED) : Optional.empty();
    }

    private Optional<Refusal> registerRefusal(boolean open, boolean registered, MemberId memberId) {
        if (sanctionPort.isMemberBlocked(memberId)) {
            return Optional.of(Refusal.MEMBER_BLOCKED);
        }
        if (!open) {
            return Optional.of(Refusal.REGISTRATIONS_CLOSED);
        }
        return registered ? Optional.of(Refusal.ALREADY_REGISTERED) : Optional.empty();
    }

    private Optional<Refusal> existingRegistrationRefusal(boolean open, boolean registered) {
        if (!open) {
            return Optional.of(Refusal.REGISTRATIONS_CLOSED);
        }
        return registered ? Optional.empty() : Optional.of(Refusal.NOT_REGISTERED);
    }
}
