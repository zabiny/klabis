package com.klabis.events.infrastructure.jdbc;

import com.klabis.CleanupTestData;
import com.klabis.common.FixedApplicationClock;
import com.klabis.events.domain.MemberRegistrationBlockRepository;
import com.klabis.members.MemberId;
import org.jmolecules.ddd.annotation.Repository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jdbc.test.autoconfigure.DataJdbcTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("MemberRegistrationBlock JDBC Repository Tests")
@DataJdbcTest(includeFilters = @ComponentScan.Filter(
        type = FilterType.ANNOTATION,
        value = {Repository.class}))
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@CleanupTestData
class MemberRegistrationBlockRepositoryAdapterTest {

    private static final MemberId MEMBER = new MemberId(UUID.fromString("aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa"));

    @Autowired
    private MemberRegistrationBlockRepository repository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    @DisplayName("should stamp blockedAt with application time")
    @FixedApplicationClock("2026-03-05T10:15:30Z")
    void shouldStampBlockedAtWithApplicationTime() {
        repository.block(MEMBER);

        assertThat(repository.isBlocked(MEMBER)).isTrue();
        assertThat(blockedAt()).isEqualTo(Instant.parse("2026-03-05T10:15:30Z"));
    }

    @Test
    @DisplayName("should be idempotent")
    void shouldBeIdempotent() {
        repository.block(MEMBER);
        repository.block(MEMBER);

        assertThat(repository.isBlocked(MEMBER)).isTrue();
    }

    @Test
    @DisplayName("should not be blocked after unblock")
    void shouldUnblock() {
        repository.block(MEMBER);
        repository.unblock(MEMBER);

        assertThat(repository.isBlocked(MEMBER)).isFalse();
    }

    private Instant blockedAt() {
        return jdbcTemplate.queryForObject(
                "SELECT blocked_at FROM events.member_registration_block WHERE member_id = ?",
                Timestamp.class, MEMBER.value()).toInstant();
    }
}
