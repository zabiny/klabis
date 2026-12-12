package com.klabis.members.application;

import com.klabis.common.users.UserId;
import com.klabis.members.BirthNumberAccessedEvent;
import com.klabis.members.BirthNumberAccessedEvent.BirthNumberAction;
import com.klabis.members.MemberId;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

@DisplayName("BirthNumberAuditService")
class BirthNumberAuditServiceTest {

    private final BirthNumberAuditLog auditLog = mock(BirthNumberAuditLog.class);
    private final BirthNumberAuditService service = new BirthNumberAuditService(auditLog);

    @Test
    @DisplayName("appends the access to the audit log with the time it occurred at")
    void appendsAccess() {
        UserId user = new UserId(UUID.randomUUID());
        MemberId member = new MemberId(UUID.randomUUID());
        Instant occurredAt = Instant.parse("2026-12-01T10:15:30Z");

        service.recordAccess(new BirthNumberAccessedEvent(UUID.randomUUID(), user, member,
                BirthNumberAction.MODIFY_BIRTH_NUMBER, occurredAt));

        verify(auditLog).append(user, member, BirthNumberAction.MODIFY_BIRTH_NUMBER, occurredAt);
    }
}
