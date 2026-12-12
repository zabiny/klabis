package com.klabis.common.groups.infrastructure.jdbc;

import com.klabis.common.groups.application.GroupParticipantsQuery.GroupParticipants;
import com.klabis.common.groups.application.GroupParticipantsSource;
import com.klabis.common.groups.domain.GroupMembership;
import org.springframework.stereotype.Component;

import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Component
class GroupParticipantsJdbcSource implements GroupParticipantsSource {

    private final GroupJdbcRepository groups;

    GroupParticipantsJdbcSource(GroupJdbcRepository groups) {
        this.groups = groups;
    }

    @Override
    public Optional<GroupParticipants> read(UUID groupId) {
        return groups.findById(groupId).map(group -> new GroupParticipants(
                group.ownerIds(Function.<UUID>identity()),
                group.memberships(Function.<UUID>identity()).stream()
                        .map(GroupMembership::memberId)
                        .collect(Collectors.toSet())));
    }
}
