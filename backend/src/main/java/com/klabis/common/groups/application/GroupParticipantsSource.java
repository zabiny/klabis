package com.klabis.common.groups.application;

import com.klabis.common.groups.application.GroupParticipantsQuery.GroupParticipants;
import org.jmolecules.architecture.hexagonal.SecondaryPort;

import java.util.Optional;
import java.util.UUID;

@SecondaryPort
public interface GroupParticipantsSource {

    Optional<GroupParticipants> read(UUID groupId);
}
