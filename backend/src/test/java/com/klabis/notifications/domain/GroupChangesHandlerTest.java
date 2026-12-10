package com.klabis.notifications.domain;

import com.klabis.members.MemberId;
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
            assertThat(n.getReason()).isEqualTo("důvod");
        });
    }
}
