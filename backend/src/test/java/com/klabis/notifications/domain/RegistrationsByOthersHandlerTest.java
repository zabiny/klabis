package com.klabis.notifications.domain;

import com.klabis.common.users.UserId;
import com.klabis.members.MemberId;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static com.klabis.notifications.domain.RegistrationByOthersNotification.Change;
import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("RegistrationsByOthersHandler")
class RegistrationsByOthersHandlerTest {

    private static final Instant NOW = Instant.parse("2026-03-01T10:00:00Z");

    private final RegistrationsByOthersHandler handler = new RegistrationsByOthersHandler();
    private final MemberId member = new MemberId(UUID.randomUUID());
    private final UserId trainer = UserId.newId();
    private final UUID event = UUID.randomUUID();

    @Test
    @DisplayName("registration by a trainer notifies the member, who is also the addressee")
    void trainerRegistersTrainee() {
        Optional<RegistrationByOthersNotification> notification =
                handler.onRegistered(member, trainer, Set.of(), event, "Oblastní žebříček", NOW);

        assertThat(notification).hasValueSatisfying(n -> {
            assertThat(n.getRecipient()).isEqualTo(member.toUserId());
            assertThat(n.addressee()).isEqualTo(member.toUserId());
            assertThat(n.getChange()).isEqualTo(Change.REGISTERED);
            assertThat(n.getEvent()).isEqualTo(event);
            assertThat(n.getEventName()).isEqualTo("Oblastní žebříček");
            assertThat(n.getActor()).isEqualTo(trainer);
            assertThat(n.getReason()).isNull();
        });
    }

    @Test
    @DisplayName("unregistration by a coordinator notifies the member with the reason")
    void coordinatorUnregistersWithReason() {
        Optional<RegistrationByOthersNotification> notification =
                handler.onUnregistered(member, trainer, Set.of(), event, "Oblastní žebříček", "Akce je plná", NOW);

        assertThat(notification).hasValueSatisfying(n -> {
            assertThat(n.getChange()).isEqualTo(Change.UNREGISTERED);
            assertThat(n.getReason()).isEqualTo("Akce je plná");
            assertThat(n.getActor()).isEqualTo(trainer);
        });
    }

    @Test
    @DisplayName("a blank reason is dropped")
    void blankReasonDropped() {
        assertThat(handler.onUnregistered(member, trainer, Set.of(), event, "Žebříček", "  ", NOW))
                .hasValueSatisfying(n -> assertThat(n.getReason()).isNull());
    }

    @Test
    @DisplayName("synchronisation and system changes without an actor notify nobody")
    void noActor() {
        assertThat(handler.onRegistered(member, null, Set.of(), event, "Žebříček", NOW)).isEmpty();
        assertThat(handler.onUnregistered(member, null, Set.of(), event, "Žebříček", "x", NOW)).isEmpty();
    }

    @Test
    @DisplayName("the member acting on themself notifies nobody")
    void memberActsThemself() {
        assertThat(handler.onRegistered(member, member.toUserId(), Set.of(), event, "Žebříček", NOW)).isEmpty();
        assertThat(handler.onUnregistered(member, member.toUserId(), Set.of(), event, "Žebříček", null, NOW))
                .isEmpty();
    }

    @Test
    @DisplayName("a guardian acting for their own child notifies nobody")
    void guardianActsForChild() {
        UserId guardian = UserId.newId();

        assertThat(handler.onRegistered(member, guardian, Set.of(member), event, "Žebříček", NOW)).isEmpty();
        assertThat(handler.onUnregistered(member, guardian, Set.of(member), event, "Žebříček", null, NOW))
                .isEmpty();
    }

    @Test
    @DisplayName("a guardian of other children still notifies when acting for somebody else's child")
    void guardianActsForSomebodyElse() {
        UserId guardian = UserId.newId();
        MemberId ownChild = new MemberId(UUID.randomUUID());

        assertThat(handler.onRegistered(member, guardian, Set.of(ownChild), event, "Žebříček", NOW)).isPresent();
    }

    @Test
    @DisplayName("is listed in the settings with push and e-mail on")
    void settingsRow() {
        assertThat(handler.label()).isEqualTo("Přihlášky někým jiným");
        assertThat(handler.defaults()).isEqualTo(new ChannelDefaults(true, true));
    }
}
