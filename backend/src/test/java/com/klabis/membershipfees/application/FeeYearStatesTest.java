package com.klabis.membershipfees.application;

import com.klabis.membershipfees.FeeSelectionCampaignId;
import com.klabis.membershipfees.domain.FeeSelectionCampaign;
import com.klabis.membershipfees.domain.FeeSelectionCampaignRepository;
import com.klabis.membershipfees.domain.FeeYearState;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("FeeYearStates")
class FeeYearStatesTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 3, 15);
    private static final Clock CLOCK = Clock.fixed(TODAY.atStartOfDay().toInstant(ZoneOffset.UTC), ZoneOffset.UTC);

    private final FakeCampaignRepository repository = new FakeCampaignRepository();
    private final FeeYearStates testedInstance = new FeeYearStates(repository, CLOCK);

    private static FeeSelectionCampaign campaign(int year, LocalDate deadline, Instant processedAt) {
        return FeeSelectionCampaign.reconstruct(
                new FeeSelectionCampaignId(UUID.randomUUID()), year, deadline, processedAt, List.of());
    }

    @Test
    @DisplayName("of() should evaluate the campaign on the clock's today")
    void ofShouldUseClockToday() {
        assertThat(testedInstance.of(campaign(2026, TODAY, null))).isEqualTo(FeeYearState.OPEN);
        assertThat(testedInstance.of(campaign(2026, TODAY.minusDays(1), null))).isEqualTo(FeeYearState.CLOSED);
        assertThat(testedInstance.of(campaign(2026, TODAY.plusDays(5), Instant.now()))).isEqualTo(FeeYearState.PROCESSED);
    }

    @Test
    @DisplayName("ofYear() should be empty when the year has no campaign")
    void ofYearShouldBeEmptyWithoutCampaign() {
        assertThat(testedInstance.ofYear(2026)).isEmpty();
    }

    @Test
    @DisplayName("ofYear() should return the state of the year's campaign")
    void ofYearShouldReturnState() {
        repository.save(campaign(2026, TODAY.minusDays(1), null));

        assertThat(testedInstance.ofYear(2026)).contains(FeeYearState.CLOSED);
    }

    @Test
    @DisplayName("activeCampaign() should be empty when there is no campaign")
    void activeCampaignShouldBeEmptyWithNoCampaign() {
        assertThat(testedInstance.activeCampaign()).isEmpty();
    }

    @Test
    @DisplayName("activeCampaign() should return the open campaign")
    void activeCampaignShouldReturnOpenCampaign() {
        FeeSelectionCampaign open = campaign(2026, TODAY.plusDays(10), null);
        repository.save(open);

        assertThat(testedInstance.activeCampaign()).containsSame(open);
    }

    @Test
    @DisplayName("activeCampaign() should ignore closed unprocessed and processed campaigns")
    void activeCampaignShouldIgnoreNonOpenCampaigns() {
        repository.save(campaign(2024, TODAY.minusDays(1), null));
        repository.save(campaign(2025, TODAY.plusDays(10), Instant.now()));

        assertThat(testedInstance.activeCampaign()).isEmpty();
    }

    @Test
    @DisplayName("activeCampaign() should pick the open campaign among others")
    void activeCampaignShouldPickOpenAmongOthers() {
        repository.save(campaign(2024, TODAY.minusDays(1), null));
        FeeSelectionCampaign open = campaign(2026, TODAY, null);
        repository.save(open);

        assertThat(testedInstance.activeCampaign()).containsSame(open);
    }

    private static class FakeCampaignRepository implements FeeSelectionCampaignRepository {

        private final List<FeeSelectionCampaign> campaigns = new ArrayList<>();

        @Override
        public FeeSelectionCampaign save(FeeSelectionCampaign campaign) {
            campaigns.add(campaign);
            return campaign;
        }

        @Override
        public Optional<FeeSelectionCampaign> findById(FeeSelectionCampaignId id) {
            return campaigns.stream().filter(c -> c.getId().equals(id)).findFirst();
        }

        @Override
        public Optional<FeeSelectionCampaign> findByYear(int year) {
            return campaigns.stream().filter(c -> c.getYear() == year).findFirst();
        }

        @Override
        public List<FeeSelectionCampaign> findAll() {
            return List.copyOf(campaigns);
        }

        @Override
        public Optional<FeeSelectionCampaign> findActive(LocalDate today) {
            throw new UnsupportedOperationException();
        }
    }
}
