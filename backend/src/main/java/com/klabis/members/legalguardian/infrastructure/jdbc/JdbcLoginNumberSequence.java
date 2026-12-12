package com.klabis.members.legalguardian.infrastructure.jdbc;

import com.klabis.members.legalguardian.application.LoginNumberSequence;
import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.Objects;

@SecondaryAdapter
@Component
class JdbcLoginNumberSequence implements LoginNumberSequence {

    private final JdbcTemplate jdbcTemplate;

    JdbcLoginNumberSequence(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public long next() {
        return Objects.requireNonNull(
                jdbcTemplate.queryForObject("SELECT nextval('members.legal_guardian_login_number_seq')", Long.class));
    }
}
