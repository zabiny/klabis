package com.klabis.members.application.sync;

import com.klabis.members.domain.Gender;
import com.klabis.sync.infrastructure.SyncProjectionCodec;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class MemberProjectionHashTest {

    @Test
    @DisplayName("full projection hash is pinned: the persisted hash of existing records must not change")
    void fullProjectionHashIsStable() {
        var hash = SyncProjectionCodec.hash(new MemberProjection("ZBM0001", "Jan", "Novák", LocalDate.of(1990, 1, 15),
                Gender.MALE, "CZ", "9001151234", "jan@example.com", "+420123456789", "Testovací 1", "Brno", "60000",
                "CZ", "12345"));

        assertThat(hash.value()).isEqualTo("d84c1526955ef4b49b7bfe21e43f1de590dd01b4f20e2b8e19ec51a2090a2ce2");
    }

    @Test
    @DisplayName("sparse projection hash is pinned")
    void sparseProjectionHashIsStable() {
        var hash = SyncProjectionCodec.hash(new MemberProjection("ZBM0001", "Jan", "Novák", LocalDate.of(1990, 1, 15),
                Gender.MALE, "CZ", null, null, null, null, null, null, null, null));

        assertThat(hash.value()).isEqualTo("ba1f45edc6c75d45185685851338f30f0edf2391a6a61bb762e7bae367bce983");
    }
}
