package com.klabis.groups.freegroup.application;

import com.klabis.common.users.Authority;
import com.klabis.groups.freegroup.FreeGroupId;
import com.klabis.members.MemberId;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

import java.util.List;
import java.util.Set;

@PrimaryPort
public interface LedFreeGroups {

    /**
     * Free groups the member leads whose owners hold the given authority over the group's members.
     */
    List<LedFreeGroup> ledBy(MemberId leader, Authority delegated);

    record LedFreeGroup(FreeGroupId id, String name, Set<MemberId> memberIds) {
    }
}
