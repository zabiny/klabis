package com.klabis.common.groups.application;

import org.jmolecules.ddd.annotation.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;
import java.util.UUID;

@Service
class GroupParticipantsService implements GroupParticipantsQuery {

    private final GroupParticipantsSource source;

    GroupParticipantsService(GroupParticipantsSource source) {
        this.source = source;
    }

    @Transactional(readOnly = true)
    @Override
    public Optional<GroupParticipants> findParticipants(UUID groupId) {
        return source.read(groupId);
    }
}
