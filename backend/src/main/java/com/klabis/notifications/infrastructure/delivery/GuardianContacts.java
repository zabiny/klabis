package com.klabis.notifications.infrastructure.delivery;

import com.klabis.members.LegalGuardianContactDto;
import com.klabis.members.LegalGuardians;
import com.klabis.members.MemberId;
import com.klabis.notifications.domain.Notification;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
class GuardianContacts {

    private final LegalGuardians legalGuardians;

    GuardianContacts(LegalGuardians legalGuardians) {
        this.legalGuardians = legalGuardians;
    }

    /**
     * A guardian copy outlives the guardianship it was created for, so delivery re-checks that the recipient
     * is still a guardian of the addressee.
     */
    Optional<LegalGuardianContactDto> contactOf(Notification guardianCopy) {
        return legalGuardians.guardiansOf(MemberId.fromUserId(guardianCopy.addressee())).stream()
                .filter(guardian -> guardian.userId().equals(guardianCopy.getRecipient().uuid()))
                .findFirst();
    }
}
