package com.klabis.members.application;

import com.klabis.common.groups.application.GroupParticipantsQuery;
import org.jmolecules.ddd.annotation.Service;

import java.util.Optional;
import java.util.UUID;

@Service
class GroupParticipantsAdapter implements GroupParticipantsPort {

    private final GroupParticipantsQuery groups;

    GroupParticipantsAdapter(GroupParticipantsQuery groups) {
        this.groups = groups;
    }

    @Override
    public Optional<GroupParticipants> findByGroupId(UUID groupId) {
        return groups.findParticipants(groupId)
                .map(participants -> new GroupParticipants(participants.ownerIds(), participants.memberIds()));
    }
}
