package com.klabis.events.infrastructure.jdbc;

import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.domain.Persistable;
import org.springframework.data.relational.core.mapping.Column;
import org.springframework.data.relational.core.mapping.Table;

import java.time.Instant;
import java.util.UUID;

@Table(schema = "events", value = "member_registration_block")
class MemberRegistrationBlockMemento implements Persistable<UUID> {

    @Id
    @Column("member_id")
    private UUID memberId;

    @CreatedDate
    @Column("blocked_at")
    private Instant blockedAt;

    MemberRegistrationBlockMemento() {
    }

    MemberRegistrationBlockMemento(UUID memberId) {
        this.memberId = memberId;
    }

    UUID getMemberId() {
        return memberId;
    }

    @Override
    public UUID getId() {
        return memberId;
    }

    @Override
    public boolean isNew() {
        return blockedAt == null;
    }
}
