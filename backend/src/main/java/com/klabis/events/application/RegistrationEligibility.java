package com.klabis.events.application;

import com.klabis.events.domain.Event;
import com.klabis.members.MemberId;
import org.springframework.stereotype.Component;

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
        boolean registered = event.findRegistration(memberId).isPresent();

        Map<RegistrationAction, Refusal> refused = new EnumMap<>(RegistrationAction.class);
        registerRefusal(open, registered, memberId).ifPresent(refusal -> refused.put(RegistrationAction.REGISTER, refusal));
        existingRegistrationRefusal(open, registered).ifPresent(refusal -> {
            refused.put(RegistrationAction.EDIT, refusal);
            refused.put(RegistrationAction.UNREGISTER, refusal);
        });
        return new RegistrationOptions(refused);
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
