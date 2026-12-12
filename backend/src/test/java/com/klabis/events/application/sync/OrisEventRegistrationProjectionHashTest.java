package com.klabis.events.application.sync;

import com.klabis.sync.infrastructure.SyncProjectionCodec;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class OrisEventRegistrationProjectionHashTest {

    @Test
    @DisplayName("projection hash is pinned: the persisted hash of existing records must not change")
    void presentProjectionHashIsStable() {
        var hash = SyncProjectionCodec.hash(
                new OrisEventRegistrationProjection(true, "101", "8000123", true, "Note", null, null));

        assertThat(hash.value()).isEqualTo("e71737804b70f3e9933fe145080427ce7f5ed81db0c50bf45c6cb1c3f2d639df");
    }

    @Test
    @DisplayName("absent projection hash is pinned")
    void absentProjectionHashIsStable() {
        var hash = SyncProjectionCodec.hash(OrisEventRegistrationProjection.absent());

        assertThat(hash.value()).isEqualTo("50a3f49f19908b272571270e90123137ee1aac1901e1ae21516b1313a6fd6a33");
    }
}
