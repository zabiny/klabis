package com.klabis.notifications.domain;

import com.klabis.members.MemberId;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("GroupChangesHandler")
class GroupChangesHandlerTest {

    private static final Instant NOW = Instant.parse("2026-03-01T10:00:00Z");
    private static final MemberId INVITEE = new MemberId(UUID.randomUUID());
    private static final MemberId O1 = new MemberId(UUID.randomUUID());
    private static final MemberId O2 = new MemberId(UUID.randomUUID());
    private static final MemberId OUTSIDER = new MemberId(UUID.randomUUID());
    private static final UUID GROUP = UUID.randomUUID();

    private final GroupChangesHandler handler = new GroupChangesHandler();

    static Stream<Arguments> cancellationRecipients() {
        return Stream.of(
                Arguments.of("manual cancel notifies owners except the actor", O1, Set.of(O1, O2), Set.of(O2),
                        GroupChangeNotification.Change.INVITATION_CANCELLED),
                Arguments.of("automatic cancel notifies all owners", null, Set.of(O1, O2), Set.of(O1, O2),
                        GroupChangeNotification.Change.INVITATION_CANCELLED_AUTOMATICALLY),
                Arguments.of("actor outside the owners excludes nobody", OUTSIDER, Set.of(O1, O2), Set.of(O1, O2),
                        GroupChangeNotification.Change.INVITATION_CANCELLED),
                Arguments.of("the only owner cancelling notifies nobody", O1, Set.of(O1), Set.of(),
                        GroupChangeNotification.Change.INVITATION_CANCELLED));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("cancellationRecipients")
    @DisplayName("cancellation recipients")
    void cancellationRecipients(String ignored, MemberId actor, Set<MemberId> owners, Set<MemberId> expected,
                                GroupChangeNotification.Change change) {
        List<GroupChangeNotification> notifications =
                handler.onInvitationCancelled(GROUP, "Štafety", INVITEE, actor, "důvod", owners, NOW);

        assertThat(notifications).extracting(GroupChangeNotification::getRecipient)
                .containsExactlyInAnyOrderElementsOf(expected.stream().map(MemberId::toUserId).toList());
        assertThat(notifications).allSatisfy(n -> {
            assertThat(n.addressee()).isEqualTo(n.getRecipient());
            assertThat(n.getChange()).isEqualTo(change);
            assertThat(n.getMember()).isEqualTo(INVITEE);
            assertThat(n.getGroup()).isEqualTo(GROUP);
            assertThat(n.getGroupName()).isEqualTo("Štafety");
            assertThat(n.getReason()).isEqualTo(actor == null ? null : "důvod");
        });
    }

    static Stream<Arguments> acceptanceRecipients() {
        return Stream.of(
                Arguments.of("Owners are notified when an invitation is accepted", Set.of(O1, O2), Set.of(O1, O2)));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("acceptanceRecipients")
    @DisplayName("acceptance recipients")
    void acceptanceRecipients(String ignored, Set<MemberId> owners, Set<MemberId> expected) {
        List<GroupChangeNotification> notifications =
                handler.onInvitationAccepted(GROUP, "Štafety", INVITEE, owners, NOW);

        assertThat(notifications).extracting(GroupChangeNotification::getRecipient)
                .containsExactlyInAnyOrderElementsOf(expected.stream().map(MemberId::toUserId).toList());
        assertThat(notifications).allSatisfy(n -> {
            assertThat(n.addressee()).isEqualTo(n.getRecipient());
            assertThat(n.getChange()).isEqualTo(GroupChangeNotification.Change.INVITATION_ACCEPTED);
            assertThat(n.getMember()).isEqualTo(INVITEE);
            assertThat(n.getGroup()).isEqualTo(GROUP);
            assertThat(n.getGroupName()).isEqualTo("Štafety");
        });
    }

    static Stream<Arguments> rejectionRecipients() {
        return Stream.of(
                Arguments.of("Owners are notified of a rejection with its reason", O1, Set.of(O1, O2),
                        Set.of(O1, O2)),
                Arguments.of("The inviter who is no longer an owner is notified once, together with the owners", OUTSIDER,
                        Set.of(O1, O2), Set.of(O1, O2, OUTSIDER)));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("rejectionRecipients")
    @DisplayName("rejection recipients")
    void rejectionRecipients(String ignored, MemberId invitedBy, Set<MemberId> owners, Set<MemberId> expected) {
        List<GroupChangeNotification> notifications =
                handler.onInvitationRejected(GROUP, "Štafety", INVITEE, invitedBy, "důvod", owners, NOW);

        assertThat(notifications).extracting(GroupChangeNotification::getRecipient)
                .containsExactlyInAnyOrderElementsOf(expected.stream().map(MemberId::toUserId).toList());
        assertThat(notifications).allSatisfy(n -> {
            assertThat(n.addressee()).isEqualTo(n.getRecipient());
            assertThat(n.getChange()).isEqualTo(GroupChangeNotification.Change.INVITATION_REJECTED);
            assertThat(n.getMember()).isEqualTo(INVITEE);
            assertThat(n.getReason()).isEqualTo("důvod");
        });
    }

    static Stream<Arguments> removalRecipients() {
        return Stream.of(
                Arguments.of("Removed member and the other owners are notified", O1, Set.of(O1, O2),
                        Set.of(INVITEE, O2)),
                Arguments.of("A removal without an acting member notifies everybody", null, Set.of(O1, O2),
                        Set.of(INVITEE, O1, O2)));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("removalRecipients")
    @DisplayName("removal recipients")
    void removalRecipients(String ignored, MemberId actor, Set<MemberId> owners, Set<MemberId> expected) {
        List<GroupChangeNotification> notifications =
                handler.onMemberRemoved(GROUP, "Štafety", INVITEE, actor, "důvod", owners, NOW);

        assertThat(notifications).extracting(GroupChangeNotification::getRecipient)
                .containsExactlyInAnyOrderElementsOf(expected.stream().map(MemberId::toUserId).toList());
        assertThat(notifications).allSatisfy(n -> {
            assertThat(n.addressee()).isEqualTo(n.getRecipient());
            assertThat(n.getChange()).isEqualTo(GroupChangeNotification.Change.MEMBER_REMOVED);
            assertThat(n.getMember()).isEqualTo(INVITEE);
            assertThat(n.getReason()).isEqualTo("důvod");
        });
    }

    static Stream<Arguments> leaveRecipients() {
        return Stream.of(
                Arguments.of("Owners are notified when a member leaves", Set.of(O1, O2), Set.of(O1, O2)));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("leaveRecipients")
    @DisplayName("leave recipients")
    void leaveRecipients(String ignored, Set<MemberId> owners, Set<MemberId> expected) {
        List<GroupChangeNotification> notifications =
                handler.onMemberLeft(GROUP, "Štafety", INVITEE, "důvod", owners, NOW);

        assertThat(notifications).extracting(GroupChangeNotification::getRecipient)
                .containsExactlyInAnyOrderElementsOf(expected.stream().map(MemberId::toUserId).toList());
        assertThat(notifications).allSatisfy(n -> {
            assertThat(n.addressee()).isEqualTo(n.getRecipient());
            assertThat(n.getChange()).isEqualTo(GroupChangeNotification.Change.MEMBER_LEFT);
            assertThat(n.getMember()).isEqualTo(INVITEE);
            assertThat(n.getReason()).isEqualTo("důvod");
        });
    }

    static Stream<Arguments> ownershipRecipients() {
        return Stream.of(
                Arguments.of("Promoted member is notified when somebody else promotes", O1, Set.of(INVITEE)),
                Arguments.of("Promotion by a holder without a member profile notifies the member", null,
                        Set.of(INVITEE)),
                Arguments.of("Self-return notifies nobody", INVITEE, Set.<MemberId>of()));
    }

    @ParameterizedTest(name = "promotion: {0}")
    @MethodSource("ownershipRecipients")
    @DisplayName("promotion recipients")
    void promotionRecipients(String ignored, MemberId actor, Set<MemberId> expected) {
        List<GroupChangeNotification> notifications =
                handler.onOwnerPromoted(GROUP, "Štafety", INVITEE, actor, NOW);

        assertThat(notifications).extracting(GroupChangeNotification::getRecipient)
                .containsExactlyInAnyOrderElementsOf(expected.stream().map(MemberId::toUserId).toList());
        assertThat(notifications).allSatisfy(n -> {
            assertThat(n.addressee()).isEqualTo(n.getRecipient());
            assertThat(n.getChange()).isEqualTo(GroupChangeNotification.Change.OWNER_PROMOTED);
            assertThat(n.getMember()).isEqualTo(INVITEE);
        });
    }

    @ParameterizedTest(name = "return: {0}")
    @MethodSource("ownershipRecipients")
    @DisplayName("return to members recipients")
    void returnRecipients(String ignored, MemberId actor, Set<MemberId> expected) {
        List<GroupChangeNotification> notifications =
                handler.onOwnerReturnedToMembers(GROUP, "Štafety", INVITEE, actor, NOW);

        assertThat(notifications).extracting(GroupChangeNotification::getRecipient)
                .containsExactlyInAnyOrderElementsOf(expected.stream().map(MemberId::toUserId).toList());
        assertThat(notifications).allSatisfy(n -> {
            assertThat(n.addressee()).isEqualTo(n.getRecipient());
            assertThat(n.getChange()).isEqualTo(GroupChangeNotification.Change.OWNER_RETURNED_TO_MEMBERS);
            assertThat(n.getMember()).isEqualTo(INVITEE);
        });
    }

    static Stream<Arguments> deletionRecipients() {
        return Stream.of(
                Arguments.of("Owners and members except the actor are notified", O1, Set.of(O1, O2),
                        Set.of(INVITEE), Set.of(O2, INVITEE)),
                Arguments.of("A deletion without an acting member notifies everybody", null, Set.of(O1, O2),
                        Set.of(INVITEE), Set.of(O1, O2, INVITEE)),
                Arguments.of("An actor outside the group excludes nobody", OUTSIDER, Set.of(O1), Set.of(INVITEE),
                        Set.of(O1, INVITEE)),
                Arguments.of("The only owner deleting an empty group notifies nobody", O1, Set.of(O1),
                        Set.<MemberId>of(), Set.<MemberId>of()));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("deletionRecipients")
    @DisplayName("deletion recipients")
    void deletionRecipients(String ignored, MemberId actor, Set<MemberId> owners, Set<MemberId> members,
                            Set<MemberId> expected) {
        List<GroupChangeNotification> notifications =
                handler.onGroupDeleted(GROUP, "Štafety", actor, owners, members, NOW);

        assertThat(notifications).extracting(GroupChangeNotification::getRecipient)
                .containsExactlyInAnyOrderElementsOf(expected.stream().map(MemberId::toUserId).toList());
        assertThat(notifications).allSatisfy(n -> {
            assertThat(n.addressee()).isEqualTo(n.getRecipient());
            assertThat(n.getChange()).isEqualTo(GroupChangeNotification.Change.GROUP_DELETED);
            assertThat(n.getGroup()).isEqualTo(GROUP);
            assertThat(n.getGroupName()).isEqualTo("Štafety");
            assertThat(n.getMember()).isNull();
            assertThat(n.getReason()).isNull();
        });
    }

    @Test
    @DisplayName("belongs to the category of groups")
    void category() {
        assertThat(new GroupChangesHandler().category()).isEqualTo(NotificationCategory.GROUPS);
    }
}
