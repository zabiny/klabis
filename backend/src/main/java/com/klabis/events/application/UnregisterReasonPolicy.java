package com.klabis.events.application;

import com.klabis.common.users.UserId;
import com.klabis.members.LegalGuardians;
import com.klabis.members.MemberId;
import org.springframework.stereotype.Component;

import java.util.Set;

@Component
public class UnregisterReasonPolicy {

    private final LegalGuardians legalGuardians;

    UnregisterReasonPolicy(LegalGuardians legalGuardians) {
        this.legalGuardians = legalGuardians;
    }

    public boolean isRequired(UserId actor, MemberId member) {
        return isRequired(actor, member, legalGuardians.wardsOf(actor));
    }

    public boolean isRequired(UserId actor, MemberId member, Set<MemberId> wardsOfActor) {
        if (MemberId.fromUserId(actor).equals(member)) {
            return false;
        }
        return !wardsOfActor.contains(member);
    }
}
