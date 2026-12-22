package com.klabis.membershipfees.domain;

import com.klabis.finance.domain.Money;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("FeeSelectionCampaign domain tests")
class FeeSelectionCampaignTest {

    private static final int YEAR = 2026;
    private static final LocalDate DEADLINE = LocalDate.of(2026, 3, 31);
    private static final Money YEARLY_FEE = Money.ofCzk(new BigDecimal("1200.00"));

    private MembershipFeeType buildLevel(String name) {
        return MembershipFeeType.create(name, YEARLY_FEE);
    }

    @Nested
    @DisplayName("publish() factory method")
    class Publish {

        @Test
        @DisplayName("should create publication with year, deadline, and groups for each level")
        void shouldCreatePublicationWithYearAndDeadline() {
            MembershipFeeType level = buildLevel("Dospělý");

            var result = FeeSelectionCampaign.publish(YEAR, DEADLINE, List.of(level));

            assertThat(result.publication().getId()).isNotNull();
            assertThat(result.publication().getYear()).isEqualTo(YEAR);
            assertThat(result.publication().getVotingDeadline()).isEqualTo(DEADLINE);
            assertThat(result.publication().getPublishedGroupIds()).hasSize(1);
        }

        @Test
        @DisplayName("should copy the level's payment rules into each group snapshot")
        void shouldCopyRulesIntoGroupSnapshot() {
            MembershipFeeType level = buildLevel("Dospělý");
            MembershipPaymentRule rule = MembershipPaymentRule.percentage(
                    EventTypeReference.of(UUID.randomUUID()), "A", 50);
            level.addRule(rule);

            var result = FeeSelectionCampaign.publish(YEAR, DEADLINE, List.of(level));

            assertThat(result.groups().getFirst().getRulesSnapshot()).containsExactly(rule);
        }

        @Test
        @DisplayName("should create one MembershipFeeGroup snapshot per level")
        void shouldCreateGroupSnapshotsForEachLevel() {
            MembershipFeeType level1 = buildLevel("Dospělý");
            MembershipFeeType level2 = buildLevel("Mládež");

            var result = FeeSelectionCampaign.publish(YEAR, DEADLINE, List.of(level1, level2));

            assertThat(result.publication().getPublishedGroupIds()).hasSize(2);
            assertThat(result.groups()).hasSize(2);
        }

        @Test
        @DisplayName("should expose created groups via groups()")
        void shouldExposeCreatedGroups() {
            MembershipFeeType level = buildLevel("Závodník");

            var result = FeeSelectionCampaign.publish(YEAR, DEADLINE, List.of(level));

            assertThat(result.groups()).hasSize(1);
            MembershipFeeGroup group = result.groups().get(0);
            assertThat(group.getName()).isEqualTo("Závodník");
            assertThat(group.getYear()).isEqualTo(YEAR);
            assertThat(group.getYearlyFeeSnapshot()).isEqualTo(YEARLY_FEE);
        }

        @Test
        @DisplayName("should set deadlineProcessedAt to null at creation")
        void shouldHaveNullDeadlineProcessedAt() {
            var result = FeeSelectionCampaign.publish(YEAR, DEADLINE, List.of(buildLevel("Dospělý")));

            assertThat(result.publication().getDeadlineProcessedAt()).isNull();
        }
    }

    @Nested
    @DisplayName("stateOn()")
    class StateOn {

        private FeeSelectionCampaign campaign() {
            return FeeSelectionCampaign.publish(YEAR, DEADLINE, List.of(buildLevel("Dospělý"))).publication();
        }

        @ParameterizedTest(name = "{2}: deadline {0} days, processed={1}")
        @CsvSource({
                "-1, false, OPEN",
                "0, false, OPEN",
                "1, false, CLOSED",
                "-5, true, PROCESSED",
                "1, true, PROCESSED"
        })
        @DisplayName("should derive state from the voting deadline and processing")
        void shouldDeriveState(int daysFromDeadline, boolean processed, FeeYearState expected) {
            var campaign = campaign();
            if (processed) {
                campaign.markProcessed(Instant.now());
            }

            assertThat(campaign.stateOn(DEADLINE.plusDays(daysFromDeadline))).isEqualTo(expected);
        }
    }

    @Nested
    @DisplayName("markProcessed()")
    class MarkProcessed {

        @Test
        @DisplayName("should set deadlineProcessedAt to the given instant")
        void shouldSetDeadlineProcessedAt() {
            var publication = FeeSelectionCampaign.publish(YEAR, DEADLINE, List.of(buildLevel("Dospělý"))).publication();
            Instant processedAt = Instant.parse("2026-04-01T10:00:00Z");

            publication.markProcessed(processedAt);

            assertThat(publication.getDeadlineProcessedAt()).isEqualTo(processedAt);
        }
    }

    @Nested
    @DisplayName("changeDeadline()")
    class ChangeDeadline {

        private static final LocalDate TODAY = LocalDate.of(2026, 2, 1);

        @Test
        @DisplayName("should update votingDeadline when new deadline is in the future")
        void shouldUpdateDeadlineWhenInFuture() {
            var campaign = FeeSelectionCampaign.publish(YEAR, DEADLINE, List.of(buildLevel("Dospělý"))).publication();
            LocalDate newDeadline = TODAY.plusDays(10);

            campaign.changeDeadline(newDeadline, TODAY);

            assertThat(campaign.getVotingDeadline()).isEqualTo(newDeadline);
        }

        @Test
        @DisplayName("should allow setting deadline to today (same as today is OK)")
        void shouldAllowDeadlineEqualToToday() {
            var campaign = FeeSelectionCampaign.publish(YEAR, DEADLINE, List.of(buildLevel("Dospělý"))).publication();

            campaign.changeDeadline(TODAY, TODAY);

            assertThat(campaign.getVotingDeadline()).isEqualTo(TODAY);
        }

        @Test
        @DisplayName("should throw DeadlineNotInFutureException when new deadline is in the past")
        void shouldThrowWhenDeadlineInPast() {
            var campaign = FeeSelectionCampaign.publish(YEAR, DEADLINE, List.of(buildLevel("Dospělý"))).publication();
            LocalDate pastDeadline = TODAY.minusDays(1);

            assertThatThrownBy(() -> campaign.changeDeadline(pastDeadline, TODAY))
                    .isInstanceOf(DeadlineNotInFutureException.class);
        }

        @Test
        @DisplayName("should throw CampaignClosedException when campaign is already closed")
        void shouldThrowWhenCampaignClosed() {
            LocalDate closedDeadline = TODAY.minusDays(1);
            var campaign = FeeSelectionCampaign.publish(YEAR, closedDeadline, List.of(buildLevel("Dospělý"))).publication();
            LocalDate newDeadline = TODAY.plusDays(5);

            assertThatThrownBy(() -> campaign.changeDeadline(newDeadline, TODAY))
                    .isInstanceOf(CampaignClosedException.class);
        }
    }
}
