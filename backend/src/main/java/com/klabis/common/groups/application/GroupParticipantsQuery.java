package com.klabis.common.groups.application;

import org.jmolecules.architecture.hexagonal.PrimaryPort;

import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Who owns and who belongs to a group of any type, as plain person ids.
 */
@PrimaryPort
public interface GroupParticipantsQuery {

    Optional<GroupParticipants> findParticipants(UUID groupId);

    record GroupParticipants(Set<UUID> ownerIds, Set<UUID> memberIds) {
    }
}
