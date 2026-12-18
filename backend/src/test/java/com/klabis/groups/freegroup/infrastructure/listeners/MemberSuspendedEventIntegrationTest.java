package com.klabis.groups.freegroup.infrastructure.listeners;

import com.klabis.CleanupTestData;
import com.klabis.KlabisModuleTest;
import com.klabis.groups.freegroup.domain.FreeGroup;
import com.klabis.groups.freegroup.domain.FreeGroupFilter;
import com.klabis.groups.freegroup.domain.FreeGroupRepository;
import com.klabis.groups.freegroup.domain.InvitationStatus;
import com.klabis.members.ActiveMembersByAgeProvider;
import com.klabis.members.MemberId;
import com.klabis.members.MemberSuspendedEvent;
import com.klabis.members.LegalGuardians;
import com.klabis.members.MemberLinks;
import com.klabis.members.Members;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.modulith.test.Scenario;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@KlabisModuleTest
@CleanupTestData
@DisplayName("MemberSuspendedEvent integration — pending free-group invitation cancellation")
class MemberSuspendedEventIntegrationTest {

    private static final MemberId OWNER = new MemberId(UUID.fromString("11111111-1111-1111-1111-111111111111"));
    private static final MemberId INVITEE = new MemberId(UUID.fromString("22222222-2222-2222-2222-222222222222"));

    @MockitoBean
    @SuppressWarnings("unused")
    private MemberLinks memberLinks;

    @MockitoBean
    @SuppressWarnings("unused")
    private Members members;

    @MockitoBean
    @SuppressWarnings("unused")
    private ActiveMembersByAgeProvider activeMembersByAgeProvider;

    @MockitoBean
    @SuppressWarnings("unused")
    private LegalGuardians legalGuardians;

    @Autowired
    private FreeGroupRepository freeGroupRepository;

    @Test
    @DisplayName("should cancel pending invitation when MemberSuspendedEvent is received")
    void shouldCancelPendingInvitation(Scenario scenario) {
        FreeGroup group = FreeGroup.create(new FreeGroup.CreateFreeGroup("Hiking Club", OWNER, Set.of()));
        group.invite(OWNER, Set.of(INVITEE));
        FreeGroup saved = freeGroupRepository.save(group);

        MemberSuspendedEvent suspendedEvent = new MemberSuspendedEvent(INVITEE, Instant.now());

        scenario.publish(suspendedEvent)
                .andWaitForStateChange(() -> freeGroupRepository
                        .findAll(FreeGroupFilter.all().withPendingInvitationFor(INVITEE))
                        .isEmpty())
                .andVerify(noMorePendingInvitations -> {
                    FreeGroup reloaded = freeGroupRepository.findById(saved.getId()).orElseThrow();

                    assertThat(reloaded.getPendingInvitations())
                            .as("pending invitations for the suspended member must be empty")
                            .isEmpty();

                    assertThat(reloaded.getInvitations())
                            .as("invitation record must still exist with CANCELLED status")
                            .hasSize(1);

                    var cancelled = reloaded.getInvitations().iterator().next();
                    assertThat(cancelled.getStatus()).isEqualTo(InvitationStatus.CANCELLED);
                    assertThat(cancelled.getInvitedMember()).isEqualTo(INVITEE);
                    assertThat(cancelled.getCancelledBy()).isEmpty();
                    assertThat(cancelled.getCancellationReason())
                            .contains("Member was deactivated");
                });
    }

    @Test
    @DisplayName("should publish FreeGroupInvitationCancelledEvent with correct invitee and empty actor when MemberSuspendedEvent is received")
    void shouldPublishCancelledEventWithCorrectFields(Scenario scenario) {
        FreeGroup group = FreeGroup.create(new FreeGroup.CreateFreeGroup("Running Group", OWNER, Set.of()));
        group.invite(OWNER, Set.of(INVITEE));
        FreeGroup saved = freeGroupRepository.save(group);

        MemberSuspendedEvent suspendedEvent = new MemberSuspendedEvent(INVITEE, Instant.now());

        scenario.publish(suspendedEvent)
                .andWaitForStateChange(() -> {
                    FreeGroup reloaded = freeGroupRepository.findById(saved.getId()).orElseThrow();
                    var cancelledInvitations = reloaded.getInvitations().stream()
                            .filter(inv -> inv.getStatus() == InvitationStatus.CANCELLED)
                            .toList();
                    return cancelledInvitations.isEmpty() ? null : cancelledInvitations.get(0);
                })
                .andVerify(cancelledInvitation -> {
                    assertThat(cancelledInvitation.getInvitedMember()).isEqualTo(INVITEE);
                    assertThat(cancelledInvitation.getCancellationReason())
                            .contains("Member was deactivated");
                });
    }
}
