package com.klabis.members.infrastructure.jdbc;

import com.klabis.common.users.UserId;
import com.klabis.members.BirthNumberAccessedEvent.BirthNumberAction;
import com.klabis.members.MemberId;
import com.klabis.members.application.BirthNumberAuditLog;
import org.springframework.stereotype.Component;

import java.time.Instant;

@Component
class BirthNumberAuditLogAdapter implements BirthNumberAuditLog {

    private final BirthNumberAuditLogJdbcRepository repository;

    BirthNumberAuditLogAdapter(BirthNumberAuditLogJdbcRepository repository) {
        this.repository = repository;
    }

    @Override
    public void append(UserId actingUserId, MemberId memberId, BirthNumberAction action, Instant occurredAt) {
        repository.save(BirthNumberAuditLogMemento.of(actingUserId.uuid(), memberId.uuid(), action, occurredAt));
    }
}
