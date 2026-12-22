package com.klabis.groups.freegroup.application;

import com.klabis.common.groups.domain.GroupMembership;
import com.klabis.common.users.Authority;
import com.klabis.groups.freegroup.domain.FreeGroupFilter;
import com.klabis.groups.freegroup.domain.FreeGroupRepository;
import com.klabis.members.MemberId;
import org.jmolecules.ddd.annotation.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Service
class LedFreeGroupsService implements LedFreeGroups {

    private final FreeGroupRepository freeGroupRepository;

    LedFreeGroupsService(FreeGroupRepository freeGroupRepository) {
        this.freeGroupRepository = freeGroupRepository;
    }

    @Transactional(readOnly = true)
    @Override
    public List<LedFreeGroup> ledBy(MemberId leader, Authority delegated) {
        return freeGroupRepository.findAll(FreeGroupFilter.all().withOwnerIs(leader)).stream()
                .filter(group -> group.delegatedAuthorities().contains(delegated))
                .map(group -> new LedFreeGroup(group.getId(), group.getName(), group.getMembers().stream()
                        .map(GroupMembership::memberId)
                        .collect(Collectors.toUnmodifiableSet())))
                .toList();
    }
}
