package com.klabis.common.domain;

import com.klabis.common.FixedApplicationClock;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("AuditMetadata application time")
class AuditMetadataTest {

    @Test
    @FixedApplicationClock("2020-05-15T10:00:00Z")
    @DisplayName("stamps lastModifiedAt from the application clock")
    void stampsLastModifiedAtFromApplicationClock() {
        AuditMetadata metadata = new AuditMetadata(
                Instant.parse("2019-01-01T08:00:00Z"), "creator", null, null, 1L);

        AuditMetadata modified = metadata.markModified("editor");

        assertThat(modified.lastModifiedAt()).isEqualTo(Instant.parse("2020-05-15T10:00:00Z"));
        assertThat(modified.lastModifiedBy()).isEqualTo("editor");
        assertThat(modified.createdAt()).isEqualTo(Instant.parse("2019-01-01T08:00:00Z"));
    }
}
