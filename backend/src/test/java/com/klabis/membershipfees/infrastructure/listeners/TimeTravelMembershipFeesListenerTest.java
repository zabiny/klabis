package com.klabis.membershipfees.infrastructure.listeners;

import com.klabis.CleanupTestData;
import com.klabis.KlabisModuleTest;
import com.klabis.TestApplicationConfiguration;
import com.klabis.common.FixedApplicationClock;
import com.klabis.common.timetravel.ApplicationTimeAdvanced;
import com.klabis.common.timetravel.domain.TimeOffset;
import com.klabis.members.application.AllMembersPort;
import com.klabis.membershipfees.FeeSelectionCampaignId;
import com.klabis.membershipfees.domain.FeeSelectionCampaign;
import com.klabis.membershipfees.domain.FeeSelectionCampaignRepository;
import com.klabis.membershipfees.domain.FeeYearState;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Import;
import org.springframework.modulith.test.ApplicationModuleTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@KlabisModuleTest(mode = ApplicationModuleTest.BootstrapMode.ALL_DEPENDENCIES, extraIncludes = "sync")
@ActiveProfiles({"test", "time-travel"})
@CleanupTestData
@Import(TestApplicationConfiguration.class)
@DisplayName("Membership fees reaction to time travel")
class TimeTravelMembershipFeesListenerTest {

    @MockitoBean
    @SuppressWarnings("unused")
    private AllMembersPort allMembersPort;

    @Autowired
    private ApplicationEventPublisher publisher;
    @Autowired
    private FeeSelectionCampaignRepository campaignRepository;

    @Test
    @FixedApplicationClock("2026-06-15T10:00:00Z")
    @DisplayName("processes a fee selection whose deadline is before the new day before publishEvent returns")
    void processesCampaignClosedByTheNewDay() {
        FeeSelectionCampaignId id = new FeeSelectionCampaignId(UUID.randomUUID());
        campaignRepository.save(FeeSelectionCampaign.reconstruct(
                id, 2026, LocalDate.of(2026, 6, 14), null, List.of()));

        publisher.publishEvent(new ApplicationTimeAdvanced(LocalDate.of(2026, 6, 15), TimeOffset.none()));

        FeeSelectionCampaign campaign = campaignRepository.findById(id).orElseThrow();
        assertThat(campaign.stateOn(LocalDate.of(2026, 6, 15))).isEqualTo(FeeYearState.PROCESSED);
    }
}
