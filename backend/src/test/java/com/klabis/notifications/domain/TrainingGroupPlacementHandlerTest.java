package com.klabis.notifications.domain;

import com.klabis.common.users.UserId;
import com.klabis.members.MemberId;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("TrainingGroupPlacementHandler")
class TrainingGroupPlacementHandlerTest {

    private static final Instant NOW = Instant.parse("2026-03-01T10:00:00Z");

    private final TrainingGroupPlacementHandler handler = new TrainingGroupPlacementHandler();
    private final MemberId member = newMember();
    private final MemberId t1 = newMember();
    private final MemberId t2 = newMember();
    private final MemberId t3 = newMember();
    private final MemberId t4 = newMember();
    private final UUID zaci = UUID.randomUUID();
    private final UUID dorost = UUID.randomUUID();

    private static MemberId newMember() {
        return new MemberId(UUID.randomUUID());
    }

    private List<TrainingGroupPlacementNotification> placed(Set<MemberId> trainers, MemberId actor,
                                                           boolean groupCreation) {
        return handler.onPlaced(member, zaci, "Žáci", trainers, toUserId(actor), groupCreation, NOW);
    }

    private List<TrainingGroupPlacementNotification> moved(MemberId actor, Set<MemberId> trainers,
                                                          Set<MemberId> previousTrainers) {
        return handler.onMoved(member, toUserId(actor), zaci, "Žáci", trainers, dorost, "Dorost", previousTrainers, NOW);
    }

    private static com.klabis.common.users.UserId toUserId(MemberId actor) {
        return actor == null ? null : actor.toUserId();
    }

    private static List<MemberId> recipients(List<TrainingGroupPlacementNotification> notifications) {
        return notifications.stream().map(n -> MemberId.fromUserId(n.getRecipient())).toList();
    }

    @Test
    @DisplayName("placement by registration notifies every trainer of the group and links to it")
    void registrationNotifiesTrainers() {
        List<TrainingGroupPlacementNotification> notifications = placed(Set.of(t1, t2), null, false);

        assertThat(recipients(notifications)).containsExactlyInAnyOrder(t1, t2);
        assertThat(notifications).allSatisfy(n -> {
            assertThat(n.getMember()).isEqualTo(member);
            assertThat(n.getGroup()).isEqualTo(zaci);
            assertThat(n.getGroupName()).isEqualTo("Žáci");
            assertThat(n.getPreviousGroup()).isNull();
            assertThat(n.getLinkedGroup()).isEqualTo(zaci);
            assertThat(n.getOccurredAt()).isEqualTo(NOW);
        });
    }

    @Test
    @DisplayName("manual addition leaves out the trainer who added the member and does not notify the member")
    void manualAdditionExcludesActor() {
        List<TrainingGroupPlacementNotification> notifications = placed(Set.of(t1, t2), t1, false);

        assertThat(recipients(notifications)).containsExactly(t2);
    }

    @Test
    @DisplayName("creating a group sends nothing")
    void groupCreationSendsNothing() {
        assertThat(placed(Set.of(t1, t2), null, true)).isEmpty();
    }

    @Test
    @DisplayName("a trainer's notification about a member has the trainer as addressee")
    void trainerIsAddressee() {
        TrainingGroupPlacementNotification notification = placed(Set.of(t1), null, false).getFirst();

        assertThat(notification.addressee()).isEqualTo(t1.toUserId());
        assertThat(notification.isForGuardian()).isFalse();
    }

    @Test
    @DisplayName("move notifies trainers of the new group, linking to the new group")
    void moveNotifiesNewTrainers() {
        List<TrainingGroupPlacementNotification> notifications = moved(t3, Set.of(t1, t2), Set.of(t3));

        List<TrainingGroupPlacementNotification> forNewTrainers = notifications.stream()
                .filter(n -> Set.of(t1, t2).contains(MemberId.fromUserId(n.getRecipient()))).toList();
        assertThat(forNewTrainers).hasSize(2).allSatisfy(n -> {
            assertThat(n.getLinkedGroup()).isEqualTo(zaci);
            assertThat(n.getPreviousGroup()).isEqualTo(dorost);
            assertThat(n.getPreviousGroupName()).isEqualTo("Dorost");
        });
    }

    @Test
    @DisplayName("move notifies the other trainers of the previous group, linking to the previous group")
    void moveNotifiesPreviousTrainers() {
        List<TrainingGroupPlacementNotification> notifications = moved(t3, Set.of(t1), Set.of(t3, t4));

        TrainingGroupPlacementNotification forT4 = notifications.stream()
                .filter(n -> n.getRecipient().equals(t4.toUserId())).findFirst().orElseThrow();
        assertThat(forT4.getLinkedGroup()).isEqualTo(dorost);
        assertThat(forT4.addressee()).isEqualTo(t4.toUserId());
        assertThat(recipients(notifications)).doesNotContain(t3);
    }

    @Test
    @DisplayName("the actor who trains both groups gets nothing and the other trainers of the new group are told")
    void actorOfBothGroupsExcluded() {
        List<TrainingGroupPlacementNotification> notifications = moved(t1, Set.of(t1, t2), Set.of(t1));

        assertThat(recipients(notifications)).containsExactlyInAnyOrder(t2, member);
    }

    @Test
    @DisplayName("a trainer of both groups gets one notification")
    void trainerOfBothGroupsGetsOne() {
        List<TrainingGroupPlacementNotification> notifications = moved(t3, Set.of(t1), Set.of(t3, t1));

        assertThat(recipients(notifications)).containsExactlyInAnyOrder(t1, member);
        assertThat(notifications.stream().filter(n -> n.getRecipient().equals(t1.toUserId())).findFirst()
                .orElseThrow().getLinkedGroup()).isEqualTo(zaci);
    }

    @Test
    @DisplayName("a moved member who also trains one of the groups gets one notification, as the member")
    void movedMemberWhoIsTrainerGetsOne() {
        List<TrainingGroupPlacementNotification> notifications = moved(t3, Set.of(t1, member), Set.of(t3));

        assertThat(recipients(notifications)).containsExactlyInAnyOrder(t1, member);
    }

    @Test
    @DisplayName("the moved member is the addressee of their own notification, linked to the new group")
    void memberNotified() {
        List<TrainingGroupPlacementNotification> notifications = moved(t3, Set.of(t1), Set.of(t3));

        TrainingGroupPlacementNotification forMember = notifications.stream()
                .filter(n -> n.getRecipient().equals(member.toUserId())).findFirst().orElseThrow();
        assertThat(forMember.addressee()).isEqualTo(member.toUserId());
        assertThat(forMember.getLinkedGroup()).isEqualTo(zaci);
    }

    @Test
    @DisplayName("a guardian copy of the member's notification has the member as addressee and stays about the member")
    void guardianCopyOfMemberNotification() {
        UserId guardian = new UserId(UUID.randomUUID());
        TrainingGroupPlacementNotification forMember = moved(t3, Set.of(t1), Set.of(t3)).stream()
                .filter(n -> n.getRecipient().equals(member.toUserId())).findFirst().orElseThrow();

        Notification copy = forMember.copyFor(guardian);

        assertThat(copy.getRecipient()).isEqualTo(guardian);
        assertThat(copy.addressee()).isEqualTo(member.toUserId());
        assertThat(copy.isForGuardian()).isTrue();
    }

    @Test
    @DisplayName("a move without an actor excludes nobody")
    void moveWithoutActor() {
        List<TrainingGroupPlacementNotification> notifications = moved(null, Set.of(t1), Set.of(t3));

        assertThat(recipients(notifications)).containsExactlyInAnyOrder(t1, t3, member);
    }

    @Test
    @DisplayName("is registered under the training-group-placement key with push on and e-mail off by default")
    void metadata() {
        assertThat(handler.type().key()).isEqualTo("training-group-placement");
        assertThat(handler.label()).isEqualTo("Zařazení do tréninkové skupiny");
        assertThat(handler.defaults()).isEqualTo(new ChannelDefaults(true, false));
    }
}
