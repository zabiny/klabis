package com.klabis.membershipfees.application;

import com.klabis.common.domain.Money;
import com.klabis.membershipfees.FeeSelectionCampaignId;
import com.klabis.membershipfees.MembershipFeeTypeId;
import com.klabis.membershipfees.domain.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.NullSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static com.klabis.common.domain.Money.ofCzk;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("FeeSelectionCampaignManagementService")
class FeeSelectionCampaignManagementServiceTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 3, 1);
    private static final int YEAR = 2026;

    @Mock
    private FeeSelectionCampaignRepository publicationRepository;
    @Mock
    private MembershipFeeGroupRepository groupRepository;
    @Mock
    private MembershipFeeTypeRepository typeRepository;

    private FeeSelectionCampaignManagementService service;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(Instant.parse("2026-03-01T00:00:00Z"), ZoneId.of("UTC"));
        service = new FeeSelectionCampaignManagementService(
                publicationRepository, groupRepository, typeRepository,
                new FeeYearStates(publicationRepository, clock), clock);
    }

    private MembershipFeeType aType() {
        return MembershipFeeType.create("Dospělý", ofCzk(new BigDecimal("1200.00")));
    }

    private FeeSelectionCampaign anActiveCampaign() {
        LocalDate futureDeadline = TODAY.plusDays(30);
        return FeeSelectionCampaign.reconstruct(
                new FeeSelectionCampaignId(UUID.randomUUID()),
                YEAR, futureDeadline, null, List.of());
    }

    @Nested
    @DisplayName("publishYear()")
    class PublishYear {

        @Test
        @DisplayName("should throw DeadlineNotInFutureException when deadline is in the past")
        void shouldThrowWhenDeadlineInPast() {
            LocalDate pastDeadline = TODAY.minusDays(1);
            MembershipFeeTypeId typeId = new MembershipFeeTypeId(UUID.randomUUID());

            assertThatThrownBy(() -> service.publishYear(new FeeSelectionCampaignManagementPort.PublishYearCommand(
                    YEAR, pastDeadline, List.of(typeId))))
                    .isInstanceOf(DeadlineNotInFutureException.class);

            verifyNoInteractions(publicationRepository);
        }

        @Test
        @DisplayName("should throw DeadlineNotInFutureException when deadline is today")
        void shouldThrowWhenDeadlineIsToday() {
            MembershipFeeTypeId typeId = new MembershipFeeTypeId(UUID.randomUUID());

            assertThatThrownBy(() -> service.publishYear(new FeeSelectionCampaignManagementPort.PublishYearCommand(
                    YEAR, TODAY, List.of(typeId))))
                    .isInstanceOf(DeadlineNotInFutureException.class);

            verifyNoInteractions(publicationRepository);
        }

        @Test
        @DisplayName("should throw ActiveCampaignExistsException when an active campaign already exists")
        void shouldThrowWhenActiveCampaignExists() {
            LocalDate futureDeadline = TODAY.plusDays(30);
            MembershipFeeTypeId typeId = new MembershipFeeTypeId(UUID.randomUUID());
            when(publicationRepository.findAll()).thenReturn(List.of(anActiveCampaign()));

            assertThatThrownBy(() -> service.publishYear(new FeeSelectionCampaignManagementPort.PublishYearCommand(
                    YEAR, futureDeadline, List.of(typeId))))
                    .isInstanceOf(ActiveCampaignExistsException.class);

            verify(publicationRepository, never()).save(any());
        }

        @Test
        @DisplayName("should publish successfully when deadline is in the future and no active campaign exists")
        void shouldPublishWhenValid() {
            LocalDate futureDeadline = TODAY.plusDays(30);
            MembershipFeeType type = aType();
            when(publicationRepository.findAll()).thenReturn(List.of());
            when(typeRepository.findById(type.getId())).thenReturn(Optional.of(type));
            when(groupRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
            when(publicationRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

            service.publishYear(new FeeSelectionCampaignManagementPort.PublishYearCommand(
                    YEAR, futureDeadline, List.of(type.getId())));

            verify(publicationRepository).save(any());
        }
    }

    @Nested
    @DisplayName("editGroupSnapshot()")
    class EditGroupSnapshot {

        private final com.klabis.membershipfees.MembershipFeeGroupId groupId =
                new com.klabis.membershipfees.MembershipFeeGroupId(UUID.randomUUID());

        private MembershipFeeGroup anEditableGroup() {
            return MembershipFeeGroup.reconstruct(groupId, new MembershipFeeTypeId(UUID.randomUUID()),
                    "Dospělý", YEAR, ofCzk(new BigDecimal("1000")), PublishedLevelStatus.EDITABLE,
                    List.of(), java.util.Set.of(), null);
        }

        private PaymentRuleInput percentageRule(String ranking, int percentage) {
            return new PaymentRuleInput(UUID.randomUUID(), ranking,
                    new PaymentRuleValueInput("PERCENTAGE", percentage, null));
        }

        @Test
        @DisplayName("should turn the given rules into domain rules")
        void shouldConvertRules() {
            MembershipFeeGroup group = anEditableGroup();
            when(groupRepository.findById(groupId)).thenReturn(Optional.of(group));

            service.editGroupSnapshot(groupId, new FeeSelectionCampaignManagementPort.EditGroupSnapshotCommand(
                    Money.ofCzk(new BigDecimal("1500")), List.of(percentageRule("A", 50))));

            assertThat(group.getYearlyFeeSnapshot()).isEqualTo(ofCzk(new BigDecimal("1500")));
            assertThat(group.getRulesSnapshot()).hasSize(1);
            assertThat(group.getRulesSnapshot().get(0).value())
                    .isEqualTo(new MembershipPaymentRule.RuleValue.Percentage(50));
            verify(groupRepository).save(group);
        }

        private MembershipFeeGroup anEditableGroupWithRule() {
            MembershipFeeGroup group = anEditableGroup();
            group.editSnapshot(group.getYearlyFeeSnapshot(), List.of(percentageRule("A", 50).toRule()));
            return group;
        }

        @Test
        @DisplayName("absent rules keep the existing rules")
        void absentRulesKeepExistingRules() {
            MembershipFeeGroup group = anEditableGroupWithRule();
            List<MembershipPaymentRule> original = List.copyOf(group.getRulesSnapshot());
            when(groupRepository.findById(groupId)).thenReturn(Optional.of(group));

            service.editGroupSnapshot(groupId, new FeeSelectionCampaignManagementPort.EditGroupSnapshotCommand(
                    Money.ofCzk(new BigDecimal("1500")), null));

            assertThat(group.getYearlyFeeSnapshot()).isEqualTo(ofCzk(new BigDecimal("1500")));
            assertThat(group.getRulesSnapshot()).isEqualTo(original);
        }

        @Test
        @DisplayName("empty rules remove all rules")
        void emptyRulesRemoveAllRules() {
            MembershipFeeGroup group = anEditableGroupWithRule();
            when(groupRepository.findById(groupId)).thenReturn(Optional.of(group));

            service.editGroupSnapshot(groupId, new FeeSelectionCampaignManagementPort.EditGroupSnapshotCommand(
                    Money.ofCzk(new BigDecimal("1500")), List.of()));

            assertThat(group.getRulesSnapshot()).isEmpty();
        }

        @Test
        @DisplayName("a rule of the wrong shape is rejected before the group is looked up")
        void invalidRuleRejectedBeforeLookup() {
            PaymentRuleInput invalid = new PaymentRuleInput(UUID.randomUUID(), "A",
                    new PaymentRuleValueInput("PERCENTAGE", null, null));

            assertThatThrownBy(() -> service.editGroupSnapshot(groupId,
                    new FeeSelectionCampaignManagementPort.EditGroupSnapshotCommand(
                            Money.ofCzk(new BigDecimal("1500")), List.of(invalid))))
                    .isInstanceOf(PaymentRuleValueMissingException.class);
            verifyNoInteractions(groupRepository);
        }
    }

    @Nested
    @DisplayName("listPublications(CampaignStatusFilter)")
    class ListPublicationsWithFilter {

        private FeeSelectionCampaign anActiveCampaign() {
            LocalDate futureDeadline = TODAY.plusDays(30);
            return FeeSelectionCampaign.reconstruct(
                    new FeeSelectionCampaignId(UUID.randomUUID()),
                    YEAR, futureDeadline, null, List.of());
        }

        private FeeSelectionCampaign aClosedCampaign() {
            return FeeSelectionCampaign.reconstruct(
                    new FeeSelectionCampaignId(UUID.randomUUID()),
                    2020, LocalDate.of(2020, 3, 31),
                    java.time.Instant.parse("2020-04-01T00:00:00Z"), List.of());
        }

        @ParameterizedTest(name = "filter {0}")
        @NullSource
        @EnumSource(value = CampaignStatusFilter.class, names = "ALL")
        @DisplayName("should return all campaigns when filter is ALL or not given")
        void shouldReturnAllCampaignsWhenFilterIsAllOrNull(CampaignStatusFilter filter) {
            FeeSelectionCampaign active = anActiveCampaign();
            FeeSelectionCampaign closed = aClosedCampaign();
            when(publicationRepository.findAll()).thenReturn(List.of(active, closed));

            List<FeeSelectionCampaign> result = service.listPublications(filter);

            assertThat(result).containsExactly(active, closed);
        }

        @Test
        @DisplayName("should return only closed campaigns when filter is CLOSED")
        void shouldReturnOnlyClosedCampaignsWhenFilterIsClosed() {
            FeeSelectionCampaign active = anActiveCampaign();
            FeeSelectionCampaign closed = aClosedCampaign();
            when(publicationRepository.findAll()).thenReturn(List.of(active, closed));

            List<FeeSelectionCampaign> result = service.listPublications(CampaignStatusFilter.CLOSED);

            assertThat(result).containsExactly(closed);
            assertThat(result).doesNotContain(active);
        }
    }

    @Nested
    @DisplayName("changeDeadline()")
    class ChangeDeadline {

        private FeeSelectionCampaign campaignWithDeadline(LocalDate deadline) {
            return FeeSelectionCampaign.reconstruct(
                    new FeeSelectionCampaignId(UUID.randomUUID()),
                    YEAR, deadline, null, List.of());
        }

        @Test
        @DisplayName("should load campaign, call changeDeadline on domain object, and save")
        void shouldDelegateToAggregateAndSave() {
            LocalDate newDeadline = TODAY.plusDays(15);
            FeeSelectionCampaign campaign = campaignWithDeadline(TODAY.plusDays(30));
            FeeSelectionCampaignId id = campaign.getId();
            when(publicationRepository.findById(id)).thenReturn(Optional.of(campaign));
            when(publicationRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

            service.changeDeadline(id, new FeeSelectionCampaignManagementPort.ChangeDeadlineCommand(newDeadline));

            verify(publicationRepository).save(argThat(c -> c.getVotingDeadline().equals(newDeadline)));
        }

        @Test
        @DisplayName("should throw FeeSelectionCampaignNotFoundException when campaign does not exist")
        void shouldThrowWhenCampaignNotFound() {
            FeeSelectionCampaignId unknownId = new FeeSelectionCampaignId(UUID.randomUUID());
            when(publicationRepository.findById(unknownId)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.changeDeadline(
                    unknownId, new FeeSelectionCampaignManagementPort.ChangeDeadlineCommand(TODAY.plusDays(10))))
                    .isInstanceOf(FeeSelectionCampaignNotFoundException.class);

            verify(publicationRepository, never()).save(any());
        }
    }
}
