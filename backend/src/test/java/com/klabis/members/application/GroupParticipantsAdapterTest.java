package com.klabis.members.application;

import com.klabis.common.groups.application.GroupParticipantsQuery;
import com.klabis.members.application.GroupParticipantsPort.GroupParticipants;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("GroupParticipantsAdapter")
class GroupParticipantsAdapterTest {

    private static final UUID GROUP_ID = UUID.randomUUID();

    private final GroupParticipantsQuery groups = mock(GroupParticipantsQuery.class);
    private final GroupParticipantsAdapter adapter = new GroupParticipantsAdapter(groups);

    @Test
    @DisplayName("reads owners and members of the group through the groups' query")
    void readsParticipants() {
        UUID owner = UUID.randomUUID();
        UUID member = UUID.randomUUID();
        when(groups.findParticipants(GROUP_ID)).thenReturn(Optional.of(
                new GroupParticipantsQuery.GroupParticipants(Set.of(owner), Set.of(member))));

        assertThat(adapter.findByGroupId(GROUP_ID)).contains(new GroupParticipants(Set.of(owner), Set.of(member)));
    }

    @Test
    @DisplayName("unknown group id is empty")
    void unknownGroup() {
        when(groups.findParticipants(GROUP_ID)).thenReturn(Optional.empty());

        assertThat(adapter.findByGroupId(GROUP_ID)).isEmpty();
    }
}
