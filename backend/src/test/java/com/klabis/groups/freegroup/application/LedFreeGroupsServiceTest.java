package com.klabis.groups.freegroup.application;

import com.klabis.common.domain.AuditMetadata;
import com.klabis.common.groups.domain.GroupMembership;
import com.klabis.common.users.Authority;
import com.klabis.groups.freegroup.FreeGroupId;
import com.klabis.groups.freegroup.application.LedFreeGroups.LedFreeGroup;
import com.klabis.groups.freegroup.domain.FreeGroup;
import com.klabis.groups.freegroup.domain.FreeGroupFilter;
import com.klabis.groups.freegroup.domain.FreeGroupRepository;
import com.klabis.members.MemberId;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("Free groups led by a member")
class LedFreeGroupsServiceTest {

    private final FreeGroupRepository repository = mock(FreeGroupRepository.class);
    private final LedFreeGroups ledFreeGroups = new LedFreeGroupsService(repository);

    private final MemberId leader = new MemberId(UUID.randomUUID());
    private final MemberId member = new MemberId(UUID.randomUUID());

    private FreeGroup group(String name, Set<Authority> delegated) {
        return FreeGroup.reconstruct(new FreeGroupId(UUID.randomUUID()), name, Set.of(leader),
                Set.of(GroupMembership.of(member)), Set.of(), delegated,
                new AuditMetadata(Instant.now(), "test", Instant.now(), "test", 0L));
    }

    @Test
    @DisplayName("returns only the led groups delegating the authority, with their members")
    void returnsDelegatingGroupsOnly() {
        FreeGroup delegating = group("Rodiče", Set.of(Authority.EVENTS_REGISTER_MEMBER));
        FreeGroup other = group("Výbor", Set.of(Authority.MEMBERS_EDIT_PROFILE));
        when(repository.findAll(FreeGroupFilter.all().withOwnerIs(leader))).thenReturn(List.of(delegating, other));

        assertThat(ledFreeGroups.ledBy(leader, Authority.EVENTS_REGISTER_MEMBER))
                .containsExactly(new LedFreeGroup(delegating.getId(), "Rodiče", Set.of(member)));
    }
}
