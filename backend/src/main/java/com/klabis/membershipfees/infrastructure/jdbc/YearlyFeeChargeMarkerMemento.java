package com.klabis.membershipfees.infrastructure.jdbc;

import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.domain.Persistable;
import org.springframework.data.relational.core.mapping.Column;
import org.springframework.data.relational.core.mapping.Table;

import java.time.Instant;
import java.util.UUID;

// Only ever inserted via JdbcAggregateTemplate; the (member_id, charge_year) primary key enforces uniqueness.
@Table(schema = "membershipfees", value = "yearly_fee_charge_marker")
class YearlyFeeChargeMarkerMemento implements Persistable<UUID> {

    @Id
    @Column("member_id")
    private UUID memberId;

    @Column("charge_year")
    private int chargeYear;

    @CreatedDate
    @Column("charged_at")
    private Instant chargedAt;

    YearlyFeeChargeMarkerMemento() {
    }

    YearlyFeeChargeMarkerMemento(UUID memberId, int chargeYear) {
        this.memberId = memberId;
        this.chargeYear = chargeYear;
    }

    @Override
    public UUID getId() {
        return memberId;
    }

    @Override
    public boolean isNew() {
        return chargedAt == null;
    }
}
