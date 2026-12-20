package com.klabis.notifications.infrastructure.rendering;

import com.klabis.groups.freegroup.infrastructure.restapi.GroupsApi;
import com.klabis.groups.traininggroup.infrastructure.restapi.TrainingGroupsApi;
import com.klabis.events.infrastructure.restapi.EventsApi;
import com.klabis.finance.infrastructure.restapi.FinanceApi;
import com.klabis.members.MemberId;
import com.klabis.notifications.domain.CapacityReachedNotification;
import com.klabis.notifications.domain.GroupChangeNotification;
import com.klabis.notifications.domain.GroupInvitationNotification;
import com.klabis.notifications.domain.NegativeBalanceNotification;
import com.klabis.notifications.domain.RegistrationByOthersNotification;
import com.klabis.notifications.domain.TrainingGroupPlacementNotification;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.hateoas.Link;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("Notification link paths match the controller mappings")
class NotificationLinkPathsTest {

    private static final UUID ID = UUID.randomUUID();

    private static String expanded(String template, String variable) {
        return template.replace("{" + variable + "}", ID.toString());
    }

    private static String path(Optional<Link> link) {
        return link.orElseThrow().getHref();
    }

    @Test
    @DisplayName("event detail")
    void event() {
        RegistrationByOthersNotification n = mock(RegistrationByOthersNotification.class);
        when(n.getEvent()).thenReturn(ID);

        assertThat(path(new RegistrationsByOthersLinkBuilder().link(n)))
                .isEqualTo(expanded(EventsApi.PATH_GET_EVENT, "id"));
    }

    @Test
    @DisplayName("event detail for a reached capacity")
    void eventForReachedCapacity() {
        CapacityReachedNotification n = mock(CapacityReachedNotification.class);
        when(n.getEvent()).thenReturn(ID);

        assertThat(path(new CapacityReachedLinkBuilder().link(n)))
                .isEqualTo(expanded(EventsApi.PATH_GET_EVENT, "id"));
    }

    @Test
    @DisplayName("training group detail")
    void trainingGroup() {
        TrainingGroupPlacementNotification n = mock(TrainingGroupPlacementNotification.class);
        when(n.getLinkedGroup()).thenReturn(ID);

        assertThat(path(new TrainingGroupPlacementLinkBuilder().link(n)))
                .isEqualTo(expanded(TrainingGroupsApi.PATH_GET_TRAINING_GROUP, "id"));
    }

    @Test
    @DisplayName("group list for invitations")
    void groupListForInvitations() {
        assertThat(path(new GroupInvitationsLinkBuilder().link(mock(GroupInvitationNotification.class))))
                .isEqualTo(GroupsApi.PATH_LIST_GROUPS);
    }

    @Test
    @DisplayName("group list and group detail for group changes")
    void groupChanges() {
        GroupChangeNotification deleted = mock(GroupChangeNotification.class);
        when(deleted.getChange()).thenReturn(GroupChangeNotification.Change.GROUP_DELETED);
        GroupChangeNotification other = mock(GroupChangeNotification.class);
        when(other.getChange()).thenReturn(GroupChangeNotification.Change.MEMBER_REMOVED);
        when(other.getGroup()).thenReturn(ID);
        when(other.getMember()).thenReturn(null);

        GroupChangesLinkBuilder builder = new GroupChangesLinkBuilder();
        assertThat(path(builder.link(deleted))).isEqualTo(GroupsApi.PATH_LIST_GROUPS);
        assertThat(path(builder.link(other))).isEqualTo(expanded(GroupsApi.PATH_GET_GROUP, "id"));
    }

    @Test
    @DisplayName("member account")
    void account() {
        MemberId owner = new MemberId(ID);
        NegativeBalanceNotification n = mock(NegativeBalanceNotification.class);
        when(n.getAccountId()).thenReturn(owner);

        assertThat(path(new NegativeBalanceLinkBuilder().link(n)))
                .isEqualTo(expanded(FinanceApi.PATH_GET_ACCOUNT, "memberId"));
    }
}
