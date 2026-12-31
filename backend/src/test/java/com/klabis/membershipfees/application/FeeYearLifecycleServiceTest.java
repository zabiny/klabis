package com.klabis.membershipfees.application;

import com.klabis.common.domain.Money;
import com.klabis.finance.application.ChargePort;
import com.klabis.members.MemberId;
import com.klabis.members.Members;
import com.klabis.membershipfees.FeeSelectionCampaignId;
import com.klabis.membershipfees.MemberFeeSelectionResolvedEvent;
import com.klabis.membershipfees.MemberMissedFeeSelectionEvent;
import com.klabis.membershipfees.MembershipFeeGroupId;
import com.klabis.membershipfees.MembershipFeeTypeId;
import com.klabis.membershipfees.domain.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.math.BigDecimal;
import java.util.Currency;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("FeeYearLifecycleService")
class FeeYearLifecycleServiceTest {

    private static final FeeSelectionCampaignId CAMPAIGN_ID = new FeeSelectionCampaignId(UUID.randomUUID());
    private static final LocalDate DEADLINE_IN_FUTURE = LocalDate.of(2099, 12, 31);
    private static final MemberId MEMBER_ID = new MemberId(UUID.randomUUID());

    private static final LocalDate DEADLINE = LocalDate.of(2026, 3, 31);
    private static final LocalDate DAY_AFTER_DEADLINE = DEADLINE.plusDays(1);

    private static final MemberId MEMBER_WITHOUT_CHOICE = new MemberId(UUID.fromString("aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa"));
    private static final MemberId MEMBER_WITH_CHOICE = new MemberId(UUID.fromString("bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb"));

    private static final MemberId ADMIN_ID = new MemberId(UUID.fromString("a0a0a0a0-a0a0-a0a0-a0a0-a0a0a0a0a0a0"));
    private static final MembershipFeeTypeId LEVEL_ID_A =
            new MembershipFeeTypeId(UUID.fromString("11111111-1111-1111-1111-111111111111"));
    private static final MembershipFeeTypeId LEVEL_ID_B =
            new MembershipFeeTypeId(UUID.fromString("22222222-2222-2222-2222-222222222222"));
    private static final int FEE_YEAR = 2026;
    private static final BigDecimal FEE_AMOUNT = new BigDecimal("1200.00");
    private static final LocalDate CHOICE_TODAY = LocalDate.of(FEE_YEAR, 3, 15);
    private static final LocalDate TODAY = LocalDate.of(FEE_YEAR, 6, 15);
    private static final Instant PROCESSED_AT = Instant.parse("2026-06-01T00:00:00Z");

    @Mock
    private FeeSelectionCampaignRepository campaignRepository;
    @Mock
    private Members members;
    @Mock
    private MembershipFeeGroupRepository groupRepository;
    @Mock
    private ApplicationEventPublisher eventPublisher;
    @Mock
    private ChargePort chargePort;
    @Mock
    private YearlyFeeChargeMarkerRepository markerRepository;

    private Clock clock;
    private FeeYearLifecycleService testedInstance;

    @BeforeEach
    void setUp() {
        // Most tests verify placement, freezing or event publishing. Defaulting the marker to "already
        // charged" keeps the charge path out of their way; tests that assert a charge stub it explicitly.
        lenient().when(markerRepository.existsByMemberIdAndYear(any(), anyInt())).thenReturn(true);
        today(TODAY);
    }

    private void today(LocalDate date) {
        clock = Clock.fixed(date.atStartOfDay(ZoneId.systemDefault()).toInstant(), ZoneId.systemDefault());
        testedInstance = newTestedInstance();
    }

    private FeeYearLifecycleService newTestedInstance() {
        return new FeeYearLifecycleService(
                campaignRepository, members, groupRepository, eventPublisher, chargePort, markerRepository,
                new FeeYearStates(campaignRepository, clock), clock);
    }

    private MembershipFeeGroup buildGroup(MembershipFeeTypeId levelId, String name,
                                          PublishedLevelStatus status, Set<FeeGroupMembership> memberships) {
        return MembershipFeeGroup.reconstruct(
                new MembershipFeeGroupId(UUID.randomUUID()),
                levelId, name, FEE_YEAR,
                Money.ofCzk(FEE_AMOUNT),
                status, List.of(), memberships, null);
    }

    private MembershipFeeGroup buildFrozenGroup(MembershipFeeTypeId levelId) {
        return buildGroup(levelId, "Frozen Group", PublishedLevelStatus.FROZEN, Set.of());
    }

    private MembershipFeeGroup buildEditableGroup(MembershipFeeTypeId levelId) {
        return buildGroup(levelId, "Editable Group", PublishedLevelStatus.EDITABLE, Set.of());
    }

    private MembershipFeeGroup buildChoiceGroup(MembershipFeeTypeId levelId) {
        return buildGroup(levelId, "Test Group", PublishedLevelStatus.EDITABLE, Set.of());
    }

    private MembershipFeeGroup buildYearlyFeeGroup(int year, Money yearlyFee, Set<FeeGroupMembership> memberships) {
        return MembershipFeeGroup.reconstruct(
                new MembershipFeeGroupId(UUID.randomUUID()), LEVEL_ID_A, "Youth", year,
                yearlyFee, PublishedLevelStatus.EDITABLE, List.of(), memberships, null);
    }

    private static Set<FeeGroupMembership> membershipOf(MemberId memberId, int year) {
        return Set.of(new FeeGroupMembership(memberId, LocalDate.of(year, 1, 15), AssignmentSource.MEMBER_CHOICE, null));
    }

    private FeeSelectionCampaign buildClosedPublication() {
        return buildClosedPublication(FEE_YEAR);
    }

    private FeeSelectionCampaign buildClosedPublication(int year) {
        return FeeSelectionCampaign.reconstruct(
                new FeeSelectionCampaignId(UUID.randomUUID()), year, DEADLINE, null, List.of());
    }

    private FeeSelectionCampaign buildProcessedPublication() {
        return FeeSelectionCampaign.reconstruct(
                new FeeSelectionCampaignId(UUID.randomUUID()), FEE_YEAR, TODAY.plusDays(10), PROCESSED_AT, List.of());
    }

    private FeeSelectionCampaign buildOpenCampaign() {
        return FeeSelectionCampaign.reconstruct(
                new FeeSelectionCampaignId(UUID.randomUUID()), FEE_YEAR, TODAY.plusDays(30), null, List.of());
    }

    private FeeSelectionCampaign campaignWithDeadline(LocalDate deadline) {
        return FeeSelectionCampaign.reconstruct(CAMPAIGN_ID, FEE_YEAR, deadline, null, List.of());
    }

    private FeeSelectionCampaign buildChoiceCampaign() {
        return FeeSelectionCampaign.reconstruct(
                new FeeSelectionCampaignId(UUID.randomUUID()), FEE_YEAR, CHOICE_TODAY.plusDays(30), null, List.of());
    }

    @Nested
    @DisplayName("closeCampaign — when campaign exists and has not been processed yet")
    class CloseCampaignWhenCampaignIsActive {

        private FeeSelectionCampaign activeCampaign;

        @BeforeEach
        void setUp() {
            activeCampaign = FeeSelectionCampaign.reconstruct(
                    CAMPAIGN_ID,
                    2099,
                    DEADLINE_IN_FUTURE,
                    null,
                    List.of());
            when(campaignRepository.findById(CAMPAIGN_ID)).thenReturn(Optional.of(activeCampaign));
            when(members.findAllIds()).thenReturn(Set.of(MEMBER_ID));
            when(groupRepository.findByYear(2099)).thenReturn(List.of());
        }

        @Test
        @DisplayName("should mark the campaign as processed after closing")
        void shouldMarkCampaignAsProcessed() {
            testedInstance.closeCampaign(CAMPAIGN_ID);

            verify(campaignRepository).save(argThat(saved -> saved.getDeadlineProcessedAt() != null));
        }
    }

    @Nested
    @DisplayName("closeCampaign — when campaign does not exist")
    class CloseCampaignWhenCampaignNotFound {

        @Test
        @DisplayName("should throw FeeSelectionCampaignNotFoundException")
        void shouldThrowWhenCampaignNotFound() {
            when(campaignRepository.findById(CAMPAIGN_ID)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> testedInstance.closeCampaign(CAMPAIGN_ID))
                    .isInstanceOf(FeeSelectionCampaignNotFoundException.class);
        }
    }

    @Nested
    @DisplayName("closeCampaign — when campaign was already processed")
    class CloseCampaignWhenCampaignAlreadyProcessed {

        @Test
        @DisplayName("should throw CampaignAlreadyProcessedException before processing the campaign")
        void shouldThrowWhenAlreadyProcessed() {
            FeeSelectionCampaign processedCampaign = FeeSelectionCampaign.reconstruct(
                    CAMPAIGN_ID,
                    2020,
                    LocalDate.of(2020, 3, 31),
                    Instant.parse("2020-04-01T00:00:00Z"),
                    List.of());
            when(campaignRepository.findById(CAMPAIGN_ID)).thenReturn(Optional.of(processedCampaign));

            assertThatThrownBy(() -> testedInstance.closeCampaign(CAMPAIGN_ID))
                    .isInstanceOf(CampaignAlreadyProcessedException.class);

            verify(members, never()).findAllIds();
        }
    }

    @Nested
    @DisplayName("closeCampaign — yearly fee charging")
    class CloseCampaignCharging {

        @Test
        @DisplayName("should not charge a member who was already charged by a previous close")
        void shouldNotChargeAlreadyChargedMember() {
            MembershipFeeGroup group = buildYearlyFeeGroup(
                    2099, Money.ofCzk(BigDecimal.valueOf(500)), membershipOf(MEMBER_WITH_CHOICE, 2099));

            when(campaignRepository.findById(CAMPAIGN_ID)).thenReturn(Optional.of(buildClosedPublication(2099)));
            when(members.findAllIds()).thenReturn(Set.of(MEMBER_WITH_CHOICE));
            when(groupRepository.findByYear(2099)).thenReturn(List.of(group));
            when(markerRepository.existsByMemberIdAndYear(MEMBER_WITH_CHOICE, 2099)).thenReturn(true);

            testedInstance.closeCampaign(CAMPAIGN_ID);

            verifyNoInteractions(chargePort);
            verify(markerRepository, never()).markCharged(any(), anyInt());
        }

        @Test
        @DisplayName("should charge the yearly fee in the currency of the group")
        void shouldChargeInCurrencyOfGroup() {
            Money fee = Money.of(BigDecimal.valueOf(20), Currency.getInstance("EUR"));
            MembershipFeeGroup group = buildYearlyFeeGroup(2099, fee, membershipOf(MEMBER_WITH_CHOICE, 2099));

            when(campaignRepository.findById(CAMPAIGN_ID)).thenReturn(Optional.of(buildClosedPublication(2099)));
            when(members.findAllIds()).thenReturn(Set.of(MEMBER_WITH_CHOICE));
            when(groupRepository.findByYear(2099)).thenReturn(List.of(group));
            when(markerRepository.existsByMemberIdAndYear(MEMBER_WITH_CHOICE, 2099)).thenReturn(false);

            testedInstance.closeCampaign(CAMPAIGN_ID);

            verify(chargePort).chargeMembershipFee(MEMBER_WITH_CHOICE, fee, 2099);
        }
    }

    @Nested
    @DisplayName("closeCampaign — member without a choice")
    class CloseCampaignSanction {

        @Test
        @DisplayName("should publish MemberMissedFeeSelectionEvent for a member without a choice")
        void shouldPublishSanctionEventForMemberWithoutChoice() {
            when(campaignRepository.findById(CAMPAIGN_ID)).thenReturn(Optional.of(buildClosedPublication(2099)));
            when(members.findAllIds()).thenReturn(Set.of(MEMBER_WITHOUT_CHOICE));
            when(groupRepository.findByYear(2099)).thenReturn(List.of());

            testedInstance.closeCampaign(CAMPAIGN_ID);

            ArgumentCaptor<Object> eventCaptor = ArgumentCaptor.forClass(Object.class);
            verify(eventPublisher).publishEvent(eventCaptor.capture());

            assertThat(eventCaptor.getValue())
                    .isInstanceOfSatisfying(MemberMissedFeeSelectionEvent.class, event -> {
                        assertThat(event.memberId()).isEqualTo(MEMBER_WITHOUT_CHOICE);
                        assertThat(event.year()).isEqualTo(2099);
                    });
        }
    }

    @Nested
    @DisplayName("processCampaignEnd — when no unprocessed closed publications exist")
    class WhenNoUnprocessedPublications {

        @BeforeEach
        void useDayAfterDeadline() {
            today(DAY_AFTER_DEADLINE);
        }

        @Test
        @DisplayName("should do nothing")
        void shouldDoNothing() {
            when(campaignRepository.findAll())
                    .thenReturn(List.of());

            testedInstance.processCampaignEnd();

            verifyNoInteractions(members, eventPublisher, chargePort, markerRepository);
        }
    }

    @Nested
    @DisplayName("processCampaignEnd — when a closed unprocessed publication exists")
    class WhenUnprocessedPublicationExists {

        private MembershipFeeGroup groupWithMemberWithChoice;

        @BeforeEach
        void setUp() {
            today(DAY_AFTER_DEADLINE);
            groupWithMemberWithChoice = buildYearlyFeeGroup(
                    FEE_YEAR, Money.ofCzk(BigDecimal.valueOf(500)), membershipOf(MEMBER_WITH_CHOICE, FEE_YEAR));

            when(campaignRepository.findAll())
                    .thenReturn(List.of(buildClosedPublication()));
            when(groupRepository.findByYear(FEE_YEAR))
                    .thenReturn(List.of(groupWithMemberWithChoice));
            when(members.findAllIds())
                    .thenReturn(Set.of(MEMBER_WITHOUT_CHOICE, MEMBER_WITH_CHOICE));
        }

        @Test
        @DisplayName("should publish MemberMissedFeeSelectionEvent only for members without a choice")
        void shouldPublishEventOnlyForMembersWithoutChoice() {
            testedInstance.processCampaignEnd();

            ArgumentCaptor<Object> eventCaptor = ArgumentCaptor.forClass(Object.class);
            verify(eventPublisher, times(1)).publishEvent(eventCaptor.capture());

            assertThat(eventCaptor.getValue())
                    .isInstanceOfSatisfying(MemberMissedFeeSelectionEvent.class, event -> {
                        assertThat(event.memberId()).isEqualTo(MEMBER_WITHOUT_CHOICE);
                        assertThat(event.year()).isEqualTo(FEE_YEAR);
                    });
        }

        @Test
        @DisplayName("should mark publication as processed after handling")
        void shouldMarkPublicationAsProcessed() {
            testedInstance.processCampaignEnd();

            ArgumentCaptor<FeeSelectionCampaign> savedCaptor = ArgumentCaptor.forClass(FeeSelectionCampaign.class);
            verify(campaignRepository).save(savedCaptor.capture());

            FeeSelectionCampaign saved = savedCaptor.getValue();
            assertThat(saved.getDeadlineProcessedAt()).isNotNull();
        }

        @Test
        @DisplayName("should freeze the group and save it")
        void shouldFreezeAndSaveGroup() {
            testedInstance.processCampaignEnd();

            verify(groupRepository).save(groupWithMemberWithChoice);
            assertThat(groupWithMemberWithChoice.getStatus()).isEqualTo(PublishedLevelStatus.FROZEN);
        }

        @Test
        @DisplayName("should charge yearly fee for each member in group")
        void shouldChargeYearlyFeeForMembersInGroup() {
            when(markerRepository.existsByMemberIdAndYear(MEMBER_WITH_CHOICE, FEE_YEAR)).thenReturn(false);

            testedInstance.processCampaignEnd();

            verify(chargePort, times(1)).chargeMembershipFee(
                    eq(MEMBER_WITH_CHOICE),
                    eq(Money.ofCzk(BigDecimal.valueOf(500))),
                    eq(FEE_YEAR));
        }

        @Test
        @DisplayName("should save marker after successful charge")
        void shouldSaveMarkerAfterCharge() {
            when(markerRepository.existsByMemberIdAndYear(MEMBER_WITH_CHOICE, FEE_YEAR)).thenReturn(false);

            testedInstance.processCampaignEnd();

            verify(markerRepository).markCharged(MEMBER_WITH_CHOICE, FEE_YEAR);
        }

        @Test
        @DisplayName("should skip charge for member who already has a marker (idempotence)")
        void shouldSkipChargeForAlreadyMarkedMember() {
            when(markerRepository.existsByMemberIdAndYear(MEMBER_WITH_CHOICE, FEE_YEAR)).thenReturn(true);

            testedInstance.processCampaignEnd();

            verifyNoInteractions(chargePort);
            verify(markerRepository, never()).markCharged(any(), anyInt());
        }
    }

    @Nested
    @DisplayName("processCampaignEnd — when all members have chosen")
    class WhenAllMembersHaveChosen {

        @BeforeEach
        void useDayAfterDeadline() {
            today(DAY_AFTER_DEADLINE);
        }

        @Test
        @DisplayName("should not publish any event")
        void shouldPublishNoEvents() {
            MembershipFeeGroup group = buildYearlyFeeGroup(
                    FEE_YEAR, Money.ofCzk(BigDecimal.valueOf(500)), membershipOf(MEMBER_WITH_CHOICE, FEE_YEAR));

            when(campaignRepository.findAll())
                    .thenReturn(List.of(buildClosedPublication()));
            when(groupRepository.findByYear(FEE_YEAR)).thenReturn(List.of(group));
            when(members.findAllIds()).thenReturn(Set.of(MEMBER_WITH_CHOICE));
            when(markerRepository.existsByMemberIdAndYear(MEMBER_WITH_CHOICE, FEE_YEAR)).thenReturn(false);

            testedInstance.processCampaignEnd();

            verifyNoInteractions(eventPublisher);
            verify(chargePort, times(1)).chargeMembershipFee(any(), any(), anyInt());
            verify(campaignRepository).save(any(FeeSelectionCampaign.class));
        }
    }

    @Nested
    @DisplayName("processCampaignEnd — yearly fee charging, member not in any group")
    class MemberNotInAnyGroup {

        @BeforeEach
        void useDayAfterDeadline() {
            today(DAY_AFTER_DEADLINE);
        }

        @Test
        @DisplayName("should not charge members not belonging to any group")
        void shouldNotChargeMembersWithoutGroup() {
            MembershipFeeGroup emptyGroup = buildYearlyFeeGroup(
                    FEE_YEAR, Money.ofCzk(BigDecimal.valueOf(500)), Set.of());

            when(campaignRepository.findAll())
                    .thenReturn(List.of(buildClosedPublication()));
            when(groupRepository.findByYear(FEE_YEAR)).thenReturn(List.of(emptyGroup));
            when(members.findAllIds()).thenReturn(Set.of(MEMBER_WITHOUT_CHOICE));

            testedInstance.processCampaignEnd();

            verifyNoInteractions(chargePort);
        }
    }

    @Nested
    @DisplayName("processCampaignEnd — batch failure")
    class BatchFailure {

        @BeforeEach
        void useDayAfterDeadline() {
            today(DAY_AFTER_DEADLINE);
        }

        @Test
        @DisplayName("should abort the rest of the batch when processing one campaign fails")
        void shouldAbortBatchWhenOneCampaignFails() {
            MembershipFeeGroup group = buildYearlyFeeGroup(
                    FEE_YEAR, Money.ofCzk(BigDecimal.valueOf(500)), membershipOf(MEMBER_WITH_CHOICE, FEE_YEAR));

            when(campaignRepository.findAll())
                    .thenReturn(List.of(buildClosedPublication(2026), buildClosedPublication(2027)));
            when(members.findAllIds()).thenReturn(Set.of(MEMBER_WITH_CHOICE));
            when(groupRepository.findByYear(2026)).thenReturn(List.of(group));
            when(markerRepository.existsByMemberIdAndYear(MEMBER_WITH_CHOICE, 2026)).thenReturn(false);
            doThrow(new IllegalStateException("charge failed"))
                    .when(chargePort).chargeMembershipFee(any(), any(), anyInt());

            assertThatThrownBy(() -> testedInstance.processCampaignEnd())
                    .isInstanceOf(IllegalStateException.class);

            verify(groupRepository, never()).findByYear(2027);
            verify(campaignRepository, never()).save(any(FeeSelectionCampaign.class));
        }
    }

    @Nested
    @DisplayName("assignLevel() — admin assigns after deadline")
    class AssignLevel {

        @Test
        @DisplayName("should assign member to FROZEN group bypassing deadline check")
        void shouldAssignMemberToFrozenGroupWithoutDeadlineCheck() {
            MembershipFeeGroup frozenGroup = buildFrozenGroup(LEVEL_ID_A);
            MembershipFeeGroupId groupId = frozenGroup.getId();

            when(groupRepository.findById(groupId)).thenReturn(Optional.of(frozenGroup));
            when(campaignRepository.findByYear(FEE_YEAR)).thenReturn(Optional.of(buildClosedPublication()));
            when(groupRepository.findByMemberAndYear(MEMBER_WITH_CHOICE, FEE_YEAR)).thenReturn(Optional.empty());
            when(groupRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

            testedInstance.assignLevel(new FeeYearLifecyclePort.AssignFeeLevel(
                    ADMIN_ID, MEMBER_WITH_CHOICE, groupId, FEE_YEAR));

            verify(groupRepository).save(argThat(g -> g.hasMember(MEMBER_WITH_CHOICE)));
            verify(groupRepository, times(1)).save(any());
        }

        @Test
        @DisplayName("should keep one membership and save once when the member is already in the target group")
        void shouldKeepSingleMembershipWhenAlreadyInTargetGroup() {
            MembershipFeeGroup group = buildGroup(LEVEL_ID_A, "Frozen Group", PublishedLevelStatus.FROZEN,
                    membershipOf(MEMBER_WITH_CHOICE, FEE_YEAR));
            MembershipFeeGroupId groupId = group.getId();
            when(groupRepository.findById(groupId)).thenReturn(Optional.of(group));
            when(campaignRepository.findByYear(FEE_YEAR)).thenReturn(Optional.of(buildClosedPublication()));
            when(groupRepository.findByMemberAndYear(MEMBER_WITH_CHOICE, FEE_YEAR)).thenReturn(Optional.of(group));

            testedInstance.assignLevel(new FeeYearLifecyclePort.AssignFeeLevel(
                    ADMIN_ID, MEMBER_WITH_CHOICE, groupId, FEE_YEAR));

            assertThat(group.hasMember(MEMBER_WITH_CHOICE)).isTrue();
            assertThat(group.memberCount()).isEqualTo(1);
            verify(groupRepository).save(group);
            verify(groupRepository, times(1)).save(any());
        }

        @Test
        @DisplayName("should record ADMIN_ASSIGNMENT as source on the membership")
        void shouldRecordAdminAssignmentSource() {
            MembershipFeeGroup frozenGroup = buildFrozenGroup(LEVEL_ID_A);
            MembershipFeeGroupId groupId = frozenGroup.getId();

            when(groupRepository.findById(groupId)).thenReturn(Optional.of(frozenGroup));
            when(campaignRepository.findByYear(FEE_YEAR)).thenReturn(Optional.of(buildClosedPublication()));
            when(groupRepository.findByMemberAndYear(MEMBER_WITH_CHOICE, FEE_YEAR)).thenReturn(Optional.empty());
            when(groupRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

            testedInstance.assignLevel(new FeeYearLifecyclePort.AssignFeeLevel(
                    ADMIN_ID, MEMBER_WITH_CHOICE, groupId, FEE_YEAR));

            ArgumentCaptor<MembershipFeeGroup> captor = ArgumentCaptor.forClass(MembershipFeeGroup.class);
            verify(groupRepository).save(captor.capture());

            FeeGroupMembership membership = captor.getValue().getMemberships().iterator().next();
            assertThat(membership.source()).isEqualTo(AssignmentSource.ADMIN_ASSIGNMENT);
        }

        @Test
        @DisplayName("should record the adminId as assignedBy on the membership")
        void shouldRecordAdminIdAsAssignedBy() {
            MembershipFeeGroup frozenGroup = buildFrozenGroup(LEVEL_ID_A);
            MembershipFeeGroupId groupId = frozenGroup.getId();

            when(groupRepository.findById(groupId)).thenReturn(Optional.of(frozenGroup));
            when(campaignRepository.findByYear(FEE_YEAR)).thenReturn(Optional.of(buildClosedPublication()));
            when(groupRepository.findByMemberAndYear(MEMBER_WITH_CHOICE, FEE_YEAR)).thenReturn(Optional.empty());
            when(groupRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

            testedInstance.assignLevel(new FeeYearLifecyclePort.AssignFeeLevel(
                    ADMIN_ID, MEMBER_WITH_CHOICE, groupId, FEE_YEAR));

            ArgumentCaptor<MembershipFeeGroup> captor = ArgumentCaptor.forClass(MembershipFeeGroup.class);
            verify(groupRepository).save(captor.capture());

            FeeGroupMembership membership = captor.getValue().getMemberships().iterator().next();
            assertThat(membership.assignedBy()).isEqualTo(ADMIN_ID);
        }

        @Test
        @DisplayName("should move member from old group to new group when changing assignment after deadline")
        void shouldMoveMemberBetweenGroupsAfterDeadline() {
            Set<FeeGroupMembership> existingMemberships = membershipOf(MEMBER_WITH_CHOICE, FEE_YEAR);
            MembershipFeeGroup oldGroup = buildGroup(LEVEL_ID_A, "Old Frozen Group",
                    PublishedLevelStatus.FROZEN, existingMemberships);
            MembershipFeeGroup newGroup = buildFrozenGroup(LEVEL_ID_B);

            MembershipFeeGroupId newGroupId = newGroup.getId();
            when(groupRepository.findById(newGroupId)).thenReturn(Optional.of(newGroup));
            when(campaignRepository.findByYear(FEE_YEAR)).thenReturn(Optional.of(buildClosedPublication()));
            when(groupRepository.findByMemberAndYear(MEMBER_WITH_CHOICE, FEE_YEAR)).thenReturn(Optional.of(oldGroup));
            when(groupRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

            testedInstance.assignLevel(new FeeYearLifecyclePort.AssignFeeLevel(
                    ADMIN_ID, MEMBER_WITH_CHOICE, newGroupId, FEE_YEAR));

            verify(groupRepository).save(argThat(g -> !g.hasMember(MEMBER_WITH_CHOICE) && g.getId().equals(oldGroup.getId())));
            verify(groupRepository).save(argThat(g -> g.hasMember(MEMBER_WITH_CHOICE) && g.getId().equals(newGroupId)));
        }

        @Test
        @DisplayName("should assign member to EDITABLE group as well (admin works regardless of status)")
        void shouldAssignMemberToEditableGroupToo() {
            MembershipFeeGroup editableGroup = buildEditableGroup(LEVEL_ID_A);
            MembershipFeeGroupId groupId = editableGroup.getId();

            when(groupRepository.findById(groupId)).thenReturn(Optional.of(editableGroup));
            when(campaignRepository.findByYear(FEE_YEAR)).thenReturn(Optional.of(buildClosedPublication()));
            when(groupRepository.findByMemberAndYear(MEMBER_WITH_CHOICE, FEE_YEAR)).thenReturn(Optional.empty());
            when(groupRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

            testedInstance.assignLevel(new FeeYearLifecyclePort.AssignFeeLevel(
                    ADMIN_ID, MEMBER_WITH_CHOICE, groupId, FEE_YEAR));

            verify(groupRepository).save(argThat(g -> g.hasMember(MEMBER_WITH_CHOICE)));
        }

        @Test
        @DisplayName("should throw MembershipFeeGroupNotFoundException when group does not exist")
        void shouldThrowWhenGroupNotFound() {
            MembershipFeeGroupId unknownGroupId = new MembershipFeeGroupId(UUID.randomUUID());
            when(groupRepository.findById(unknownGroupId)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> testedInstance.assignLevel(new FeeYearLifecyclePort.AssignFeeLevel(
                    ADMIN_ID, MEMBER_WITH_CHOICE, unknownGroupId, FEE_YEAR)))
                    .isInstanceOf(MembershipFeeGroupNotFoundException.class);
        }

        @Test
        @DisplayName("should throw FeeSelectionCampaignNotFoundException when no publication for year")
        void shouldThrowWhenNoPublication() {
            MembershipFeeGroup group = buildFrozenGroup(LEVEL_ID_A);
            MembershipFeeGroupId groupId = group.getId();
            when(groupRepository.findById(groupId)).thenReturn(Optional.of(group));
            when(campaignRepository.findByYear(FEE_YEAR)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> testedInstance.assignLevel(new FeeYearLifecyclePort.AssignFeeLevel(
                    ADMIN_ID, MEMBER_WITH_CHOICE, groupId, FEE_YEAR)))
                    .isInstanceOf(FeeSelectionCampaignNotFoundException.class);
        }

        @Test
        @DisplayName("should reject a command whose year does not match the target group's year")
        void shouldRejectCommandYearMismatch() {
            MembershipFeeGroup group = buildFrozenGroup(LEVEL_ID_A);
            MembershipFeeGroupId groupId = group.getId();
            when(groupRepository.findById(groupId)).thenReturn(Optional.of(group));

            assertThatThrownBy(() -> testedInstance.assignLevel(new FeeYearLifecyclePort.AssignFeeLevel(
                    ADMIN_ID, MEMBER_WITH_CHOICE, groupId, FEE_YEAR + 1)))
                    .isInstanceOf(IllegalArgumentException.class);

            verify(campaignRepository, never()).findByYear(anyInt());
            verify(groupRepository, never()).save(any());
        }
    }

    @Nested
    @DisplayName("assignLevel() — sanction lifting")
    class AssignLevelSanctionLifting {

        @Test
        @DisplayName("should always publish MemberFeeSelectionResolvedEvent on admin assignment")
        void shouldPublishResolvedEventOnAdminAssignment() {
            MembershipFeeGroup group = buildFrozenGroup(LEVEL_ID_A);
            MembershipFeeGroupId groupId = group.getId();

            when(groupRepository.findById(groupId)).thenReturn(Optional.of(group));
            when(campaignRepository.findByYear(FEE_YEAR)).thenReturn(Optional.of(buildClosedPublication()));
            when(groupRepository.findByMemberAndYear(MEMBER_WITH_CHOICE, FEE_YEAR)).thenReturn(Optional.empty());
            when(groupRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

            testedInstance.assignLevel(new FeeYearLifecyclePort.AssignFeeLevel(
                    ADMIN_ID, MEMBER_WITH_CHOICE, groupId, FEE_YEAR));

            ArgumentCaptor<Object> eventCaptor = ArgumentCaptor.forClass(Object.class);
            verify(eventPublisher).publishEvent(eventCaptor.capture());
            assertThat(eventCaptor.getValue())
                    .isInstanceOfSatisfying(MemberFeeSelectionResolvedEvent.class, event -> {
                        assertThat(event.memberId()).isEqualTo(MEMBER_WITH_CHOICE);
                        assertThat(event.year()).isEqualTo(FEE_YEAR);
                    });
        }
    }

    @Nested
    @DisplayName("assignLevel() — immediate fee charge after campaign closure")
    class ImmediateFeeCharge {

        @Test
        @DisplayName("should NOT charge when campaign is still open (before deadline)")
        void shouldNotChargeWhenCampaignIsOpen() {
            MembershipFeeGroup group = buildFrozenGroup(LEVEL_ID_A);
            MembershipFeeGroupId groupId = group.getId();

            when(groupRepository.findById(groupId)).thenReturn(Optional.of(group));
            when(campaignRepository.findByYear(FEE_YEAR)).thenReturn(Optional.of(buildOpenCampaign()));
            when(groupRepository.findByMemberAndYear(MEMBER_WITH_CHOICE, FEE_YEAR)).thenReturn(Optional.empty());
            when(groupRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

            testedInstance.assignLevel(new FeeYearLifecyclePort.AssignFeeLevel(
                    ADMIN_ID, MEMBER_WITH_CHOICE, groupId, FEE_YEAR));

            verify(chargePort, never()).chargeMembershipFee(any(), any(), anyInt());
            verify(markerRepository, never()).markCharged(any(), anyInt());
        }

        @Test
        @DisplayName("should charge immediately when campaign deadline has passed")
        void shouldChargeImmediatelyWhenCampaignDeadlinePassed() {
            MembershipFeeGroup group = buildFrozenGroup(LEVEL_ID_A);
            MembershipFeeGroupId groupId = group.getId();

            when(groupRepository.findById(groupId)).thenReturn(Optional.of(group));
            when(campaignRepository.findByYear(FEE_YEAR)).thenReturn(Optional.of(buildClosedPublication()));
            when(groupRepository.findByMemberAndYear(MEMBER_WITH_CHOICE, FEE_YEAR)).thenReturn(Optional.empty());
            when(groupRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
            when(markerRepository.existsByMemberIdAndYear(MEMBER_WITH_CHOICE, FEE_YEAR)).thenReturn(false);

            testedInstance.assignLevel(new FeeYearLifecyclePort.AssignFeeLevel(
                    ADMIN_ID, MEMBER_WITH_CHOICE, groupId, FEE_YEAR));

            verify(chargePort).chargeMembershipFee(
                    eq(MEMBER_WITH_CHOICE),
                    eq(Money.ofCzk(FEE_AMOUNT)),
                    eq(FEE_YEAR));
            verify(markerRepository).markCharged(MEMBER_WITH_CHOICE, FEE_YEAR);
        }

        @Test
        @DisplayName("should charge immediately when campaign is already processed")
        void shouldChargeImmediatelyWhenCampaignIsProcessed() {
            MembershipFeeGroup group = buildFrozenGroup(LEVEL_ID_A);
            MembershipFeeGroupId groupId = group.getId();

            when(groupRepository.findById(groupId)).thenReturn(Optional.of(group));
            when(campaignRepository.findByYear(FEE_YEAR)).thenReturn(Optional.of(buildProcessedPublication()));
            when(groupRepository.findByMemberAndYear(MEMBER_WITH_CHOICE, FEE_YEAR)).thenReturn(Optional.empty());
            when(groupRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
            when(markerRepository.existsByMemberIdAndYear(MEMBER_WITH_CHOICE, FEE_YEAR)).thenReturn(false);

            testedInstance.assignLevel(new FeeYearLifecyclePort.AssignFeeLevel(
                    ADMIN_ID, MEMBER_WITH_CHOICE, groupId, FEE_YEAR));

            verify(chargePort).chargeMembershipFee(any(), any(), anyInt());
            verify(markerRepository).markCharged(MEMBER_WITH_CHOICE, FEE_YEAR);
        }

        @Test
        @DisplayName("should NOT charge when fee marker already exists (deduplication)")
        void shouldNotChargeWhenMarkerAlreadyExists() {
            MembershipFeeGroup group = buildFrozenGroup(LEVEL_ID_A);
            MembershipFeeGroupId groupId = group.getId();

            when(groupRepository.findById(groupId)).thenReturn(Optional.of(group));
            when(campaignRepository.findByYear(FEE_YEAR)).thenReturn(Optional.of(buildClosedPublication()));
            when(groupRepository.findByMemberAndYear(MEMBER_WITH_CHOICE, FEE_YEAR)).thenReturn(Optional.empty());
            when(groupRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
            when(markerRepository.existsByMemberIdAndYear(MEMBER_WITH_CHOICE, FEE_YEAR)).thenReturn(true);

            testedInstance.assignLevel(new FeeYearLifecyclePort.AssignFeeLevel(
                    ADMIN_ID, MEMBER_WITH_CHOICE, groupId, FEE_YEAR));

            verify(chargePort, never()).chargeMembershipFee(any(), any(), anyInt());
            verify(markerRepository, never()).markCharged(any(), anyInt());
        }
    }

    @Nested
    @DisplayName("chooseFeeLevel()")
    class ChooseFeeLevel {

        @BeforeEach
        void useFixedClock() {
            clock = Clock.fixed(CHOICE_TODAY.atStartOfDay(ZoneId.systemDefault()).toInstant(), ZoneId.systemDefault());
            testedInstance = newTestedInstance();
        }

        @Test
        @DisplayName("should add member to the chosen group when voting is open")
        void shouldAddMemberToGroup() {
            MembershipFeeGroup group = buildChoiceGroup(LEVEL_ID_A);
            MembershipFeeGroupId groupId = group.getId();
            when(groupRepository.findById(groupId)).thenReturn(Optional.of(group));
            when(campaignRepository.findByYear(FEE_YEAR)).thenReturn(Optional.of(buildChoiceCampaign()));
            when(groupRepository.findByMemberAndYear(MEMBER_WITHOUT_CHOICE, FEE_YEAR)).thenReturn(Optional.empty());
            when(groupRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

            testedInstance.chooseFeeLevel(new FeeYearLifecyclePort.ChooseFeeLevel(MEMBER_WITHOUT_CHOICE, groupId, FEE_YEAR));

            verify(groupRepository).save(group);
            verify(groupRepository, times(1)).save(any());
            assertThat(group.getMemberships()).singleElement().satisfies(membership -> {
                assertThat(membership.memberId()).isEqualTo(MEMBER_WITHOUT_CHOICE);
                assertThat(membership.source()).isEqualTo(AssignmentSource.MEMBER_CHOICE);
                assertThat(membership.assignedBy()).isNull();
            });
        }

        @Test
        @DisplayName("should keep one membership and save once when the member is already in the target group")
        void shouldKeepSingleMembershipWhenAlreadyInTargetGroup() {
            MembershipFeeGroup group = buildGroup(LEVEL_ID_A, "Test Group", PublishedLevelStatus.EDITABLE,
                    membershipOf(MEMBER_WITHOUT_CHOICE, FEE_YEAR));
            MembershipFeeGroupId groupId = group.getId();
            when(groupRepository.findById(groupId)).thenReturn(Optional.of(group));
            when(campaignRepository.findByYear(FEE_YEAR)).thenReturn(Optional.of(buildChoiceCampaign()));
            when(groupRepository.findByMemberAndYear(MEMBER_WITHOUT_CHOICE, FEE_YEAR)).thenReturn(Optional.of(group));

            testedInstance.chooseFeeLevel(new FeeYearLifecyclePort.ChooseFeeLevel(MEMBER_WITHOUT_CHOICE, groupId, FEE_YEAR));

            assertThat(group.hasMember(MEMBER_WITHOUT_CHOICE)).isTrue();
            assertThat(group.memberCount()).isEqualTo(1);
            verify(groupRepository).save(group);
            verify(groupRepository, times(1)).save(any());
        }

        @Test
        @DisplayName("should move member from old group to new group when changing choice")
        void shouldMoveMemberBetweenGroups() {
            MembershipFeeGroup oldGroup = buildChoiceGroup(LEVEL_ID_A);
            oldGroup.addMember(MEMBER_WITHOUT_CHOICE, LocalDate.of(FEE_YEAR, 1, 5), AssignmentSource.MEMBER_CHOICE);
            MembershipFeeGroup newGroup = buildChoiceGroup(LEVEL_ID_B);

            MembershipFeeGroupId newGroupId = newGroup.getId();
            when(groupRepository.findById(newGroupId)).thenReturn(Optional.of(newGroup));
            when(campaignRepository.findByYear(FEE_YEAR)).thenReturn(Optional.of(buildChoiceCampaign()));
            when(groupRepository.findByMemberAndYear(MEMBER_WITHOUT_CHOICE, FEE_YEAR)).thenReturn(Optional.of(oldGroup));
            when(groupRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

            testedInstance.chooseFeeLevel(new FeeYearLifecyclePort.ChooseFeeLevel(MEMBER_WITHOUT_CHOICE, newGroupId, FEE_YEAR));

            verify(groupRepository).save(argThat(g -> !g.hasMember(MEMBER_WITHOUT_CHOICE) && g.getId().equals(oldGroup.getId())));
            verify(groupRepository).save(argThat(g -> g.hasMember(MEMBER_WITHOUT_CHOICE) && g.getId().equals(newGroupId)));
        }

        @Test
        @DisplayName("should throw VotingClosedException when the campaign deadline has passed")
        void shouldThrowWhenVotingClosed() {
            MembershipFeeGroup group = buildChoiceGroup(LEVEL_ID_A);
            MembershipFeeGroupId groupId = group.getId();
            when(groupRepository.findById(groupId)).thenReturn(Optional.of(group));
            when(campaignRepository.findByYear(FEE_YEAR)).thenReturn(Optional.of(campaignWithDeadline(CHOICE_TODAY.minusDays(1))));

            assertThatThrownBy(() -> testedInstance.chooseFeeLevel(
                    new FeeYearLifecyclePort.ChooseFeeLevel(MEMBER_WITHOUT_CHOICE, groupId, FEE_YEAR)))
                    .isInstanceOf(VotingClosedException.class);

            verify(groupRepository, never()).save(any());
        }

        @Test
        @DisplayName("should throw VotingClosedException when the campaign was processed before its deadline")
        void shouldThrowWhenCampaignProcessed() {
            MembershipFeeGroup group = buildGroup(LEVEL_ID_A, "Frozen", PublishedLevelStatus.FROZEN, Set.of());
            MembershipFeeGroupId groupId = group.getId();
            when(groupRepository.findById(groupId)).thenReturn(Optional.of(group));
            when(campaignRepository.findByYear(FEE_YEAR)).thenReturn(Optional.of(
                    FeeSelectionCampaign.reconstruct(CAMPAIGN_ID, FEE_YEAR, CHOICE_TODAY.plusDays(30), Instant.now(), List.of())));

            assertThatThrownBy(() -> testedInstance.chooseFeeLevel(
                    new FeeYearLifecyclePort.ChooseFeeLevel(MEMBER_WITHOUT_CHOICE, groupId, FEE_YEAR)))
                    .isInstanceOf(VotingClosedException.class);
        }

        @Test
        @DisplayName("should throw FeeSelectionCampaignNotFoundException when no publication for year")
        void shouldThrowWhenNoPublication() {
            MembershipFeeGroup group = buildChoiceGroup(LEVEL_ID_A);
            MembershipFeeGroupId groupId = group.getId();
            when(groupRepository.findById(groupId)).thenReturn(Optional.of(group));
            when(campaignRepository.findByYear(FEE_YEAR)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> testedInstance.chooseFeeLevel(
                    new FeeYearLifecyclePort.ChooseFeeLevel(MEMBER_WITHOUT_CHOICE, groupId, FEE_YEAR)))
                    .isInstanceOf(FeeSelectionCampaignNotFoundException.class);
        }

        @Test
        @DisplayName("should allow choice on the campaign deadline day itself (boundary: deadline not yet passed)")
        void shouldAllowChoiceOnDeadlineDay() {
            MembershipFeeGroup group = buildChoiceGroup(LEVEL_ID_A);
            MembershipFeeGroupId groupId = group.getId();
            when(groupRepository.findById(groupId)).thenReturn(Optional.of(group));
            when(campaignRepository.findByYear(FEE_YEAR)).thenReturn(Optional.of(campaignWithDeadline(CHOICE_TODAY)));
            when(groupRepository.findByMemberAndYear(MEMBER_WITHOUT_CHOICE, FEE_YEAR)).thenReturn(Optional.empty());
            when(groupRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

            testedInstance.chooseFeeLevel(new FeeYearLifecyclePort.ChooseFeeLevel(MEMBER_WITHOUT_CHOICE, groupId, FEE_YEAR));

            verify(groupRepository).save(argThat(g -> g.hasMember(MEMBER_WITHOUT_CHOICE)));
        }

        @Test
        @DisplayName("should reject a command whose year does not match the target group's year")
        void shouldRejectCommandYearMismatch() {
            MembershipFeeGroup group = buildChoiceGroup(LEVEL_ID_A);
            MembershipFeeGroupId groupId = group.getId();
            when(groupRepository.findById(groupId)).thenReturn(Optional.of(group));

            assertThatThrownBy(() -> testedInstance.chooseFeeLevel(
                    new FeeYearLifecyclePort.ChooseFeeLevel(MEMBER_WITHOUT_CHOICE, groupId, FEE_YEAR - 1)))
                    .isInstanceOf(IllegalArgumentException.class);

            verify(campaignRepository, never()).findByYear(anyInt());
            verify(groupRepository, never()).save(any());
        }
    }

    @Nested
    @DisplayName("removeFeeChoice()")
    class RemoveFeeChoice {

        @BeforeEach
        void useFixedClock() {
            clock = Clock.fixed(CHOICE_TODAY.atStartOfDay(ZoneId.systemDefault()).toInstant(), ZoneId.systemDefault());
            testedInstance = newTestedInstance();
        }

        @Test
        @DisplayName("should remove member from their current group when voting is open")
        void shouldRemoveMemberFromGroup() {
            MembershipFeeGroup group = buildChoiceGroup(LEVEL_ID_A);
            group.addMember(MEMBER_WITHOUT_CHOICE, LocalDate.of(FEE_YEAR, 1, 5), AssignmentSource.MEMBER_CHOICE);
            when(groupRepository.findByMemberAndYear(MEMBER_WITHOUT_CHOICE, FEE_YEAR)).thenReturn(Optional.of(group));
            when(campaignRepository.findByYear(FEE_YEAR)).thenReturn(Optional.of(buildChoiceCampaign()));
            when(groupRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

            testedInstance.removeFeeChoice(MEMBER_WITHOUT_CHOICE, FEE_YEAR);

            verify(groupRepository).save(argThat(g -> !g.hasMember(MEMBER_WITHOUT_CHOICE)));
        }

        @Test
        @DisplayName("should be no-op when member has no choice")
        void shouldBeNoOpWhenNoChoice() {
            when(groupRepository.findByMemberAndYear(MEMBER_WITHOUT_CHOICE, FEE_YEAR)).thenReturn(Optional.empty());
            when(campaignRepository.findByYear(FEE_YEAR)).thenReturn(Optional.of(buildChoiceCampaign()));

            testedInstance.removeFeeChoice(MEMBER_WITHOUT_CHOICE, FEE_YEAR);

            verify(groupRepository, never()).save(any());
        }

        @Test
        @DisplayName("should throw VotingClosedException when removing after the campaign deadline")
        void shouldThrowWhenRemovingAfterDeadline() {
            MembershipFeeGroup group = buildGroup(LEVEL_ID_A, "Group", PublishedLevelStatus.EDITABLE,
                    membershipOf(MEMBER_WITHOUT_CHOICE, FEE_YEAR));
            lenient().when(groupRepository.findByMemberAndYear(MEMBER_WITHOUT_CHOICE, FEE_YEAR))
                    .thenReturn(Optional.of(group));
            when(campaignRepository.findByYear(FEE_YEAR)).thenReturn(Optional.of(campaignWithDeadline(CHOICE_TODAY.minusDays(1))));

            assertThatThrownBy(() -> testedInstance.removeFeeChoice(MEMBER_WITHOUT_CHOICE, FEE_YEAR))
                    .isInstanceOf(VotingClosedException.class);

            assertThat(group.hasMember(MEMBER_WITHOUT_CHOICE)).isTrue();
            verify(groupRepository, never()).save(any());
        }
    }

    @Nested
    @DisplayName("choice window after the voting deadline was extended")
    class ExtendedDeadline {

        private static final LocalDate ORIGINAL_DEADLINE = CHOICE_TODAY.minusDays(5);
        private static final LocalDate EXTENDED_DEADLINE = CHOICE_TODAY.plusDays(10);

        private MembershipFeeGroup group;
        private FeeSelectionCampaign campaign;

        @BeforeEach
        void setUp() {
            clock = Clock.fixed(ORIGINAL_DEADLINE.minusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant(),
                    ZoneId.systemDefault());
            campaign = campaignWithDeadline(ORIGINAL_DEADLINE);
            campaign.changeDeadline(EXTENDED_DEADLINE, ORIGINAL_DEADLINE.minusDays(1));
            group = buildChoiceGroup(LEVEL_ID_A);
            lenient().when(groupRepository.findById(group.getId())).thenReturn(Optional.of(group));
            lenient().when(campaignRepository.findByYear(FEE_YEAR)).thenReturn(Optional.of(campaign));
            lenient().when(groupRepository.findByMemberAndYear(MEMBER_WITHOUT_CHOICE, FEE_YEAR))
                    .thenAnswer(inv -> group.hasMember(MEMBER_WITHOUT_CHOICE) ? Optional.of(group) : Optional.empty());
            lenient().when(groupRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        }

        @Test
        @DisplayName("should let the member choose and withdraw after the original deadline but before the new one")
        void shouldAllowChoiceAndWithdrawalBeforeNewDeadline() {
            today(ORIGINAL_DEADLINE.plusDays(1));

            testedInstance.chooseFeeLevel(
                    new FeeYearLifecyclePort.ChooseFeeLevel(MEMBER_WITHOUT_CHOICE, group.getId(), FEE_YEAR));
            assertThat(group.hasMember(MEMBER_WITHOUT_CHOICE)).isTrue();

            testedInstance.removeFeeChoice(MEMBER_WITHOUT_CHOICE, FEE_YEAR);
            assertThat(group.hasMember(MEMBER_WITHOUT_CHOICE)).isFalse();
        }

        @Test
        @DisplayName("should reject choice and withdrawal after the new deadline")
        void shouldRejectChoiceAndWithdrawalAfterNewDeadline() {
            group.addMember(MEMBER_WITHOUT_CHOICE, LocalDate.of(FEE_YEAR, 1, 5), AssignmentSource.MEMBER_CHOICE);
            today(EXTENDED_DEADLINE.plusDays(1));

            assertThatThrownBy(() -> testedInstance.chooseFeeLevel(
                    new FeeYearLifecyclePort.ChooseFeeLevel(MEMBER_WITHOUT_CHOICE, group.getId(), FEE_YEAR)))
                    .isInstanceOf(VotingClosedException.class);
            assertThatThrownBy(() -> testedInstance.removeFeeChoice(MEMBER_WITHOUT_CHOICE, FEE_YEAR))
                    .isInstanceOf(VotingClosedException.class);
        }
    }

    @Nested
    @DisplayName("processCampaignEnd — campaign selection")
    class ProcessCampaignEndSelection {

        @BeforeEach
        void useDayAfterDeadline() {
            today(DAY_AFTER_DEADLINE);
        }

        @Test
        @DisplayName("should process only closed unprocessed campaigns and skip open and processed ones")
        void shouldProcessOnlyClosedCampaigns() {
            FeeSelectionCampaign closed = campaignWithDeadline(DEADLINE);
            FeeSelectionCampaign open = FeeSelectionCampaign.reconstruct(
                    new FeeSelectionCampaignId(UUID.randomUUID()), 2027, DEADLINE.plusDays(1), null, List.of());
            FeeSelectionCampaign processed = FeeSelectionCampaign.reconstruct(
                    new FeeSelectionCampaignId(UUID.randomUUID()), 2025, DEADLINE.minusYears(1), Instant.now(), List.of());
            when(campaignRepository.findAll()).thenReturn(List.of(closed, open, processed));
            when(members.findAllIds()).thenReturn(Set.of());
            when(groupRepository.findByYear(FEE_YEAR)).thenReturn(List.of());

            testedInstance.processCampaignEnd();

            verify(campaignRepository).save(closed);
            verify(campaignRepository, never()).save(open);
            verify(campaignRepository, never()).save(processed);
        }
    }
}
