package com.klabis.groups.freegroup.application;

import com.klabis.common.SecurityContextAuthorizationEvaluator;
import com.klabis.common.authorization.TargetRef;
import com.klabis.common.authorization.TestSnapshots;
import com.klabis.common.exceptions.InsufficientAuthorityException;
import com.klabis.common.groups.domain.GroupMembership;
import com.klabis.common.groups.domain.GroupNotFoundException;
import com.klabis.common.security.JwtParams;
import com.klabis.common.security.KlabisAuthenticationFactory;
import com.klabis.common.users.Authority;
import com.klabis.common.users.UserId;
import com.klabis.groups.freegroup.FreeGroupId;
import com.klabis.groups.freegroup.domain.FreeGroup;
import com.klabis.groups.freegroup.domain.FreeGroupRepository;
import com.klabis.groups.freegroup.domain.Invitation;
import com.klabis.groups.freegroup.domain.InvitationId;
import com.klabis.groups.freegroup.domain.InvitationStatus;
import com.klabis.members.MemberId;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("FreeGroupViewService")
class FreeGroupViewServiceTest {

    private static final MemberId OWNER = new MemberId(UUID.fromString("aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa"));
    private static final MemberId MEMBER = new MemberId(UUID.fromString("bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb"));
    private static final MemberId OUTSIDER = new MemberId(UUID.fromString("99999999-9999-9999-9999-999999999999"));
    private static final FreeGroupId GROUP_ID = new FreeGroupId(UUID.fromString("cccccccc-cccc-cccc-cccc-cccccccccccc"));
    private static final TargetRef GROUP_TARGET = TargetRef.group(GROUP_ID.uuid());

    @Mock
    private FreeGroupRepository repository;

    private FreeGroupViewService service;

    @BeforeEach
    void setUp() {
        service = new FreeGroupViewService(repository, SecurityContextAuthorizationEvaluator.create());
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    private void authenticateAs(MemberId member, Set<Authority> overAll, Map<Authority, Set<TargetRef>> overTargets) {
        SecurityContextHolder.getContext().setAuthentication(KlabisAuthenticationFactory.createAuthenticationToken(
                JwtParams.jwtTokenParams("viewer", new UserId(member.uuid())).withMemberId(member),
                TestSnapshots.of(overAll, overTargets)));
    }

    private void authenticateWithoutProfile(Set<Authority> overAll) {
        SecurityContextHolder.getContext().setAuthentication(KlabisAuthenticationFactory.createAuthenticationToken(
                JwtParams.jwtTokenParams("manager", new UserId(UUID.randomUUID())),
                TestSnapshots.of(overAll, Map.of())));
    }

    private void authenticateAsOwner() {
        authenticateAs(OWNER, Set.of(), Map.of(
                Authority.GROUPS_OWNER, Set.of(GROUP_TARGET),
                Authority.GROUPS_INVITATIONS, Set.of(GROUP_TARGET)));
    }

    private static Invitation pending(MemberId invitee, MemberId invitedBy) {
        return Invitation.reconstruct(InvitationId.newId(), invitee, invitedBy, InvitationStatus.PENDING,
                Instant.now(), null, null, null);
    }

    private FreeGroup group(Set<Invitation> invitations, Set<Authority> delegated) {
        FreeGroup group = FreeGroup.reconstruct(GROUP_ID, "Sprint Team", Set.of(OWNER),
                Set.of(GroupMembership.of(MEMBER)), invitations, delegated, null);
        when(repository.findById(GROUP_ID)).thenReturn(Optional.of(group));
        return group;
    }

    @Nested
    @DisplayName("access to the detail")
    class Access {

        @Test
        @DisplayName("an owner sees the group and is flagged as owner")
        void ownerSeesGroup() {
            authenticateAsOwner();
            FreeGroup group = group(Set.of(), Set.of());

            FreeGroupDetail detail = service.getGroupDetail(GROUP_ID, OWNER);

            assertThat(detail.group()).isSameAs(group);
            assertThat(detail.viewerIsOwner()).isTrue();
        }

        @Test
        @DisplayName("a plain member sees the group and is not flagged as owner")
        void memberSeesGroup() {
            authenticateAs(MEMBER, Set.of(), Map.of());
            group(Set.of(), Set.of());

            FreeGroupDetail detail = service.getGroupDetail(GROUP_ID, MEMBER);

            assertThat(detail.viewerIsOwner()).isFalse();
        }

        @Test
        @DisplayName("MEMBERS:MANAGE without a member profile sees the group")
        void managerWithoutProfileSeesGroup() {
            authenticateWithoutProfile(Set.of(Authority.MEMBERS_MANAGE));
            group(Set.of(), Set.of());

            FreeGroupDetail detail = service.getGroupDetail(GROUP_ID, null);

            assertThat(detail.viewerIsOwner()).isFalse();
        }

        @Test
        @DisplayName("MEMBERS:MANAGE with a member profile sees a group they do not belong to")
        void managerWithProfileSeesGroup() {
            authenticateAs(OUTSIDER, Set.of(Authority.MEMBERS_MANAGE), Map.of());
            group(Set.of(), Set.of());

            FreeGroupDetail detail = service.getGroupDetail(GROUP_ID, OUTSIDER);

            assertThat(detail.viewerIsOwner()).isFalse();
        }

        @Test
        @DisplayName("a member who is neither owner nor member is refused")
        void outsiderIsRefused() {
            authenticateAs(OUTSIDER, Set.of(), Map.of());
            group(Set.of(), Set.of());

            assertThatThrownBy(() -> service.getGroupDetail(GROUP_ID, OUTSIDER))
                    .isInstanceOf(InsufficientAuthorityException.class);
        }

        @Test
        @DisplayName("a user without a member profile and without MEMBERS:MANAGE is refused")
        void userWithoutProfileIsRefused() {
            authenticateWithoutProfile(Set.of());
            group(Set.of(), Set.of());

            assertThatThrownBy(() -> service.getGroupDetail(GROUP_ID, null))
                    .isInstanceOf(InsufficientAuthorityException.class);
        }

        @Test
        @DisplayName("an unknown group is reported as not found")
        void unknownGroup() {
            authenticateAsOwner();
            when(repository.findById(GROUP_ID)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.getGroupDetail(GROUP_ID, OWNER))
                    .isInstanceOf(GroupNotFoundException.class);
        }
    }

    @Nested
    @DisplayName("pending invitations")
    class PendingInvitations {

        private final MemberId ownInvitee = new MemberId(UUID.randomUUID());
        private final MemberId foreignInvitee = new MemberId(UUID.randomUUID());

        @Test
        @DisplayName("an owner sees every pending invitation")
        void ownerSeesAll() {
            authenticateAsOwner();
            group(Set.of(pending(ownInvitee, MEMBER), pending(foreignInvitee, OWNER)), Set.of());

            assertThat(service.getGroupDetail(GROUP_ID, OWNER).pendingInvitations())
                    .extracting(Invitation::getInvitedMember)
                    .containsExactlyInAnyOrder(ownInvitee, foreignInvitee);
        }

        @Test
        @DisplayName("an owner sees invitations sent by others even when they sent none")
        void ownerSeesInvitationsOfOthers() {
            authenticateAsOwner();
            group(Set.of(pending(ownInvitee, MEMBER)), Set.of());

            assertThat(service.getGroupDetail(GROUP_ID, OWNER).pendingInvitations())
                    .extracting(Invitation::getInvitedMember)
                    .containsExactly(ownInvitee);
        }

        @Test
        @DisplayName("MEMBERS:MANAGE with a member profile sees no invitations")
        void managerWithProfileSeesNone() {
            authenticateAs(OUTSIDER, Set.of(Authority.MEMBERS_MANAGE), Map.of());
            group(Set.of(pending(ownInvitee, OWNER)), Set.of());

            assertThat(service.getGroupDetail(GROUP_ID, OUTSIDER).pendingInvitations()).isEmpty();
        }

        @Test
        @DisplayName("a member holding GROUPS:INVITATIONS sees only the invitations they sent")
        void inviterSeesOwnOnly() {
            authenticateAs(MEMBER, Set.of(), Map.of(Authority.GROUPS_INVITATIONS, Set.of(GROUP_TARGET)));
            group(Set.of(pending(ownInvitee, MEMBER), pending(foreignInvitee, OWNER)),
                    Set.of(Authority.GROUPS_INVITATIONS));

            assertThat(service.getGroupDetail(GROUP_ID, MEMBER).pendingInvitations())
                    .extracting(Invitation::getInvitedMember)
                    .containsExactly(ownInvitee);
        }

        @Test
        @DisplayName("a member without GROUPS:INVITATIONS sees none")
        void memberWithoutInvitationsSeesNone() {
            authenticateAs(MEMBER, Set.of(), Map.of());
            group(Set.of(pending(ownInvitee, MEMBER)), Set.of(Authority.GROUPS_INVITATIONS));

            assertThat(service.getGroupDetail(GROUP_ID, MEMBER).pendingInvitations()).isEmpty();
        }

        @Test
        @DisplayName("MEMBERS:MANAGE without a member profile sees none")
        void managerWithoutProfileSeesNone() {
            authenticateWithoutProfile(Set.of(Authority.MEMBERS_MANAGE));
            group(Set.of(pending(ownInvitee, OWNER)), Set.of());

            assertThat(service.getGroupDetail(GROUP_ID, null).pendingInvitations()).isEmpty();
        }
    }

    @Test
    @DisplayName("lists no invitations when none are pending")
    void noInvitations() {
        authenticateAsOwner();
        group(Set.of(), Set.of());

        assertThat(service.getGroupDetail(GROUP_ID, OWNER).pendingInvitations()).isEqualTo(List.of());
    }
}
