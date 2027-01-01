package com.klabis.notifications.infrastructure.rendering;

import com.klabis.common.users.UserId;
import com.klabis.events.infrastructure.restapi.EventsApi;
import com.klabis.finance.infrastructure.restapi.FinanceApi;
import com.klabis.groups.freegroup.infrastructure.restapi.GroupsApi;
import com.klabis.groups.traininggroup.infrastructure.restapi.TrainingGroupsApi;
import com.klabis.members.MemberId;
import com.klabis.notifications.domain.CapacityReachedHandler;
import com.klabis.notifications.domain.CapacityReachedNotification;
import com.klabis.notifications.domain.CapacityReachedNotification.Limit;
import com.klabis.notifications.domain.GroupChangeNotification;
import com.klabis.notifications.domain.GroupChangesHandler;
import com.klabis.notifications.domain.GroupInvitationNotification;
import com.klabis.notifications.domain.GroupInvitationsHandler;
import com.klabis.notifications.domain.NegativeBalanceNotification;
import com.klabis.notifications.domain.RegistrationByOthersNotification;
import com.klabis.notifications.domain.RegistrationsByOthersHandler;
import com.klabis.notifications.domain.TrainingGroupPlacementHandler;
import com.klabis.notifications.domain.TrainingGroupPlacementNotification;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.hateoas.Link;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Notification link paths match the controller mappings")
class NotificationLinkPathsTest {

    private static final UUID ID = UUID.randomUUID();
    private static final Instant NOW = Instant.parse("2026-03-01T10:00:00Z");
    private static final MemberId MEMBER = new MemberId(UUID.randomUUID());
    private static final MemberId OWNER = new MemberId(UUID.randomUUID());

    private static String expanded(String template, String variable) {
        return template.replace("{" + variable + "}", ID.toString());
    }

    private static String path(Optional<Link> link) {
        return link.orElseThrow().getHref();
    }

    @Test
    @DisplayName("event detail")
    void event() {
        RegistrationByOthersNotification n = new RegistrationsByOthersHandler()
                .onRegistered(MEMBER, OWNER.toUserId(), Set.of(), ID, "Závod", NOW).orElseThrow();

        assertThat(path(new RegistrationsByOthersLinkBuilder().link(n)))
                .isEqualTo(expanded(EventsApi.PATH_GET_EVENT, "id"));
    }

    @Test
    @DisplayName("event detail for a reached capacity")
    void eventForReachedCapacity() {
        CapacityReachedNotification n = new CapacityReachedHandler()
                .onCapacityReached(Set.of(MEMBER), ID, "Závod", Limit.TRANSPORT, NOW).getFirst();

        assertThat(path(new CapacityReachedLinkBuilder().link(n)))
                .isEqualTo(expanded(EventsApi.PATH_GET_EVENT, "id"));
    }

    @Test
    @DisplayName("training group detail")
    void trainingGroup() {
        TrainingGroupPlacementNotification n = new TrainingGroupPlacementHandler()
                .onPlaced(MEMBER, ID, "Žáci", Set.of(OWNER), null, false, NOW).getFirst();

        assertThat(path(new TrainingGroupPlacementLinkBuilder().link(n)))
                .isEqualTo(expanded(TrainingGroupsApi.PATH_GET_TRAINING_GROUP, "id"));
    }

    @Test
    @DisplayName("group list for invitations")
    void groupListForInvitations() {
        GroupInvitationNotification n = new GroupInvitationsHandler()
                .onInvitationCreated(ID, "Štafety", MEMBER, NOW).getFirst();

        assertThat(path(new GroupInvitationsLinkBuilder().link(n))).isEqualTo(GroupsApi.PATH_LIST_GROUPS);
    }

    @Test
    @DisplayName("group list and group detail for group changes")
    void groupChanges() {
        GroupChangesHandler handler = new GroupChangesHandler();
        GroupChangeNotification deleted = handler
                .onGroupDeleted(ID, "Štafety", null, Set.of(OWNER), Set.of(), NOW).getFirst();
        GroupChangeNotification removalForOwner = handler
                .onMemberRemoved(ID, "Štafety", MEMBER, null, null, Set.of(OWNER), NOW).stream()
                .filter(n -> n.getRecipient().equals(OWNER.toUserId())).findFirst().orElseThrow();

        GroupChangesLinkBuilder builder = new GroupChangesLinkBuilder();
        assertThat(path(builder.link(deleted))).isEqualTo(GroupsApi.PATH_LIST_GROUPS);
        assertThat(path(builder.link(removalForOwner))).isEqualTo(expanded(GroupsApi.PATH_GET_GROUP, "id"));
    }

    @Test
    @DisplayName("account of the member, for the owner's and a guardian's copy alike")
    void account() {
        NegativeBalanceNotification ownerCopy = new NegativeBalanceNotification(new MemberId(ID).toUserId(), NOW,
                new MemberId(ID), new BigDecimal("-50"));
        NegativeBalanceNotification guardianCopy =
                (NegativeBalanceNotification) ownerCopy.copyFor(new UserId(UUID.randomUUID()));

        NegativeBalanceLinkBuilder builder = new NegativeBalanceLinkBuilder();
        assertThat(path(builder.link(ownerCopy))).isEqualTo(expanded(FinanceApi.PATH_GET_ACCOUNT, "memberId"));
        assertThat(path(builder.link(guardianCopy))).isEqualTo(expanded(FinanceApi.PATH_GET_ACCOUNT, "memberId"));
    }
}
