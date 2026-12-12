package com.klabis.members.legalguardiangroup.application;

import com.klabis.common.authorization.AuthorizationEvaluator;
import com.klabis.common.authorization.TargetRef;
import com.klabis.common.groups.domain.GroupNotFoundException;
import com.klabis.common.groups.domain.GroupMembership;
import com.klabis.common.text.CzechCollation;
import com.klabis.common.users.Authority;
import com.klabis.common.users.UserId;
import com.klabis.members.MemberId;
import com.klabis.members.application.MemberNotFoundException;
import com.klabis.members.domain.Member;
import com.klabis.members.domain.MemberRepository;
import com.klabis.members.legalguardian.application.GuardianContact;
import com.klabis.members.legalguardian.application.GuardianContactResolver;
import com.klabis.members.legalguardian.application.LegalGuardianPort;
import com.klabis.members.legalguardian.application.LegalGuardianPort.GuardianInput;
import com.klabis.members.legalguardiangroup.LegalGuardianGroupId;
import com.klabis.members.legalguardiangroup.domain.LegalGuardianGroup;
import com.klabis.members.legalguardiangroup.domain.LegalGuardianGroup.Guardian;
import com.klabis.members.legalguardiangroup.domain.LegalGuardianGroup.Minor;
import com.klabis.members.legalguardiangroup.domain.LegalGuardianGroupFilter;
import com.klabis.members.legalguardiangroup.domain.LegalGuardianGroupRepository;
import com.klabis.members.legalguardiangroup.domain.LegalGuardianGroupWithoutGuardianException;
import org.jmolecules.ddd.annotation.Service;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
class LegalGuardianGroupService implements LegalGuardianGroupPort {

    private static final List<Authority> GUARDIAN_LIST_AUTHORITIES =
            List.of(Authority.MEMBERS_EDIT_PROFILE, Authority.MEMBERS_VIEW_PROFILE);

    private final LegalGuardianGroupRepository groupRepository;
    private final GuardianContactResolver guardianContactResolver;
    private final MemberRepository memberRepository;
    private final LegalGuardianPort legalGuardianPort;
    private final AuthorizationEvaluator authorizationEvaluator;

    LegalGuardianGroupService(LegalGuardianGroupRepository groupRepository,
                              GuardianContactResolver guardianContactResolver,
                              MemberRepository memberRepository,
                              LegalGuardianPort legalGuardianPort,
                              AuthorizationEvaluator authorizationEvaluator) {
        this.groupRepository = groupRepository;
        this.guardianContactResolver = guardianContactResolver;
        this.memberRepository = memberRepository;
        this.legalGuardianPort = legalGuardianPort;
        this.authorizationEvaluator = authorizationEvaluator;
    }

    @Transactional(readOnly = true)
    @Override
    public List<LegalGuardianGroup> listGroups() {
        return groupRepository.findAll(LegalGuardianGroupFilter.all()).stream()
                .sorted(Comparator.comparing(LegalGuardianGroup::getName, CzechCollation.comparator()))
                .toList();
    }

    @Transactional(readOnly = true)
    @Override
    public LegalGuardianGroup getGroup(LegalGuardianGroupId id) {
        return loadGroup(id);
    }

    @Transactional
    @Override
    public void changeGroupGuardians(LegalGuardianGroupId id, Set<UserId> guardianIds) {
        LegalGuardianGroup group = loadGroup(id);
        Set<Guardian> guardians = resolveGuardians(guardianIds);

        Optional<LegalGuardianGroup> existing = findGroupWithGuardians(guardianIds)
                .filter(other -> !other.getId().equals(id));
        if (existing.isPresent()) {
            LegalGuardianGroup target = existing.get();
            target.takeMinorsFrom(group);
            groupRepository.save(target);
            groupRepository.delete(group.getId());
        } else {
            group.changeGuardians(guardians);
            groupRepository.save(group);
        }
    }

    @Transactional
    @Override
    public void setGuardiansOf(MemberId minorId, Set<UserId> guardianIds) {
        Set<Guardian> guardians = resolveGuardians(guardianIds);
        Minor minor = loadMinor(minorId);
        Optional<LegalGuardianGroup> current = findGroupOf(minorId);
        Optional<LegalGuardianGroup> target = findGroupWithGuardians(guardianIds);

        if (target.isPresent() && current.map(c -> c.getId().equals(target.get().getId())).orElse(false)) {
            return;
        }

        if (target.isPresent()) {
            leaveCurrentGroup(current, minorId);
            target.get().addMinor(minor);
            groupRepository.save(target.get());
        } else if (current.isPresent() && current.get().getMinors().size() == 1) {
            current.get().changeGuardians(guardians);
            groupRepository.save(current.get());
        } else {
            leaveCurrentGroup(current, minorId);
            groupRepository.save(LegalGuardianGroup.create(guardians, minor));
        }
    }

    @Transactional
    @Override
    public void changeGroupGuardians(LegalGuardianGroupId id, List<GuardianInput> guardians) {
        changeGroupGuardians(id, legalGuardianPort.resolveGuardians(guardians));
    }

    @Transactional
    @Override
    public void setGuardiansOf(MemberId minor, List<GuardianInput> guardians) {
        setGuardiansOf(minor, legalGuardianPort.resolveGuardians(guardians));
    }

    @Transactional(readOnly = true)
    @Override
    public List<GuardianContact> listGuardians(LegalGuardianGroupId id) {
        return listGuardians(loadGroup(id));
    }

    @Transactional(readOnly = true)
    @Override
    public List<GuardianContact> listGuardiansForViewer(LegalGuardianGroupId id) {
        LegalGuardianGroup group = loadGroup(id);
        if (!mayListGuardians(group)) {
            throw new AccessDeniedException(
                    "Access to legal guardians requires MEMBERS:MANAGE authority"
                    + " or holding MEMBERS:EDIT_PROFILE or MEMBERS:VIEW_PROFILE over a minor of the group");
        }
        return listGuardians(group);
    }

    @Override
    public boolean mayListGuardians(LegalGuardianGroup group) {
        return authorizationEvaluator.has(Authority.MEMBERS_MANAGE)
               || group.getMembers().stream().anyMatch(minor -> authorizationEvaluator.isAllowed(
                GUARDIAN_LIST_AUTHORITIES, TargetRef.member(minor.memberId().uuid())));
    }

    @Transactional(readOnly = true)
    @Override
    public List<GuardianContact> listGuardians(LegalGuardianGroup group) {
        return guardianContactResolver.resolve(group.getGuardians());
    }

    @Transactional(readOnly = true)
    @Override
    public Map<LegalGuardianGroupId, List<GuardianContact>> listGuardiansOf(Collection<LegalGuardianGroup> groups) {
        Map<UserId, List<LegalGuardianGroup>> groupsByGuardian = new HashMap<>();
        Map<LegalGuardianGroupId, List<GuardianContact>> contactsByGroup = new HashMap<>();
        for (LegalGuardianGroup group : groups) {
            contactsByGroup.put(group.getId(), new ArrayList<>());
            group.getGuardians().forEach(guardian ->
                    groupsByGuardian.computeIfAbsent(guardian, key -> new ArrayList<>()).add(group));
        }
        for (GuardianContact contact : guardianContactResolver.resolve(groupsByGuardian.keySet())) {
            groupsByGuardian.get(contact.userId()).forEach(group -> contactsByGroup.get(group.getId()).add(contact));
        }
        return contactsByGroup;
    }

    @Transactional(readOnly = true)
    @Override
    public Set<UserId> guardiansOf(MemberId minor) {
        return findGroupOf(minor)
                .map(LegalGuardianGroup::getGuardians)
                .orElse(Set.of());
    }

    @Transactional(readOnly = true)
    @Override
    public Set<MemberId> wardsOf(UserId guardian) {
        return groupRepository.findAll(LegalGuardianGroupFilter.all().withGuardianIs(guardian)).stream()
                .flatMap(group -> group.getMinors().stream())
                .map(GroupMembership::memberId)
                .collect(Collectors.toUnmodifiableSet());
    }

    @Transactional(readOnly = true)
    @Override
    public Optional<LegalGuardianGroup> findGroupOf(MemberId minor) {
        return groupRepository.findOne(LegalGuardianGroupFilter.all().withMinorIs(minor.toUserId()));
    }

    @Transactional
    @Override
    public void removeMinor(MemberId minor) {
        leaveCurrentGroup(findGroupOf(minor), minor);
    }

    @Transactional
    @Override
    public void removeGuardianFromGroupsWithOtherGuardians(UserId guardian) {
        groupRepository.findAll(LegalGuardianGroupFilter.all().withGuardianIs(guardian)).stream()
                .filter(group -> !group.isLastGuardian(guardian))
                .forEach(group -> {
                    Set<UserId> remaining = group.getGuardians().stream()
                            .filter(other -> !other.equals(guardian))
                            .collect(Collectors.toUnmodifiableSet());
                    changeGroupGuardians(group.getId(), remaining);
                });
    }

    private void leaveCurrentGroup(Optional<LegalGuardianGroup> current, MemberId minorId) {
        current.ifPresent(group -> {
            group.removeMinor(minorId);
            if (group.hasMinors()) {
                groupRepository.save(group);
            } else {
                groupRepository.delete(group.getId());
            }
        });
    }

    private Optional<LegalGuardianGroup> findGroupWithGuardians(Set<UserId> guardianIds) {
        return groupRepository.findOne(LegalGuardianGroupFilter.all().withGuardiansAre(guardianIds));
    }

    private Set<Guardian> resolveGuardians(Set<UserId> guardianIds) {
        if (guardianIds == null || guardianIds.isEmpty()) {
            throw new LegalGuardianGroupWithoutGuardianException();
        }
        Map<UserId, GuardianContact> contacts = guardianContactResolver.resolve(guardianIds).stream()
                .collect(Collectors.toMap(GuardianContact::userId, Function.identity()));
        return guardianIds.stream().map(userId -> {
            GuardianContact contact = contacts.get(userId);
            if (contact == null) {
                throw new GuardianNotFoundException(userId);
            }
            return new Guardian(userId, contact.lastName());
        }).collect(Collectors.toUnmodifiableSet());
    }

    private Minor loadMinor(MemberId minorId) {
        Member member = memberRepository.findById(minorId).orElseThrow(() -> new MemberNotFoundException(minorId));
        return new Minor(minorId, member.getDateOfBirth());
    }

    private LegalGuardianGroup loadGroup(LegalGuardianGroupId id) {
        return groupRepository.findById(id).orElseThrow(() -> new GroupNotFoundException("LegalGuardian", id));
    }
}
