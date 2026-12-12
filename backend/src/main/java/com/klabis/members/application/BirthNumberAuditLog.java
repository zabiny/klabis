package com.klabis.members.application;

import com.klabis.common.users.UserId;
import com.klabis.members.BirthNumberAccessedEvent.BirthNumberAction;
import com.klabis.members.MemberId;
import org.jmolecules.architecture.hexagonal.SecondaryPort;

import java.time.Instant;

@SecondaryPort
public interface BirthNumberAuditLog {

    void append(UserId actingUserId, MemberId memberId, BirthNumberAction action, Instant occurredAt);
}
