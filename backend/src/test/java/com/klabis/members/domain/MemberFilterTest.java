package com.klabis.members.domain;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("MemberFilter")
class MemberFilterTest {

    @Test
    @DisplayName("forViewer defaults a missing status to ACTIVE")
    void missingStatusDefaultsToActive() {
        assertThat(MemberFilter.forViewer(null, null, false, true).status())
                .isEqualTo(MemberFilter.StatusFilter.ACTIVE);
    }

    @ParameterizedTest
    @EnumSource(MemberFilter.StatusFilter.class)
    @DisplayName("forViewer keeps the requested status for a viewer who can manage members")
    void managerKeepsRequestedStatus(MemberFilter.StatusFilter requested) {
        assertThat(MemberFilter.forViewer(requested, null, false, true).status()).isEqualTo(requested);
    }

    @ParameterizedTest
    @EnumSource(MemberFilter.StatusFilter.class)
    @DisplayName("forViewer silently forces ACTIVE for a viewer who cannot manage members")
    void regularViewerIsForcedToActive(MemberFilter.StatusFilter requested) {
        assertThat(MemberFilter.forViewer(requested, null, false, false).status())
                .isEqualTo(MemberFilter.StatusFilter.ACTIVE);
    }

    @Test
    @DisplayName("forViewer applies incompleteOnly only for a viewer who can manage members")
    void incompleteOnlyIsHonouredForManagerOnly() {
        assertThat(MemberFilter.forViewer(null, null, true, true).incompleteOnly()).isTrue();
        assertThat(MemberFilter.forViewer(null, null, true, false).incompleteOnly()).isFalse();
    }

    @Test
    @DisplayName("forViewer keeps the fulltext query for any viewer")
    void fulltextQueryIsKept() {
        assertThat(MemberFilter.forViewer(null, "novak", false, false).fulltextQuery()).isEqualTo("novak");
        assertThat(MemberFilter.forViewer(null, "novak", false, true).fulltextQuery()).isEqualTo("novak");
    }
}
