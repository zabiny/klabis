package com.klabis.groups.freegroup.application.bootstrap;

import com.klabis.common.bootstrap.BootstrapDataInitializer;
import com.klabis.common.users.Authority;
import com.klabis.groups.freegroup.application.FreeGroupManagementPort;
import com.klabis.groups.freegroup.domain.FreeGroup;
import com.klabis.groups.freegroup.domain.FreeGroupFilter;
import com.klabis.groups.freegroup.domain.FreeGroupRepository;
import com.klabis.members.MemberId;
import com.klabis.members.Members;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@Component
@Profile("example-data & !oris")
@Order(6)
class FreeGroupDataBootstrap implements BootstrapDataInitializer {

    private static final Logger LOG = LoggerFactory.getLogger(FreeGroupDataBootstrap.class);

    // Members without special authorities whom no E2E scenario acts as or modifies.
    private static final String LEADER = "ZBM9800";
    private static final List<String> GROUP_MEMBERS = List.of("ZBM9600", "ZBM8700", "ZBM0200");

    private final FreeGroupRepository freeGroupRepository;
    private final FreeGroupManagementPort freeGroupManagement;
    private final Members members;

    FreeGroupDataBootstrap(FreeGroupRepository freeGroupRepository,
                           FreeGroupManagementPort freeGroupManagement,
                           Members members) {
        this.freeGroupRepository = freeGroupRepository;
        this.freeGroupManagement = freeGroupManagement;
        this.members = members;
    }

    @Override
    public boolean requiresBootstrap() {
        return !freeGroupRepository.exists(FreeGroupFilter.all());
    }

    @Override
    public void bootstrapData() {
        Optional<MemberId> leader = findMember(LEADER);
        Set<MemberId> invited = GROUP_MEMBERS.stream()
                .flatMap(registrationNumber -> findMember(registrationNumber).stream())
                .collect(Collectors.toSet());

        if (leader.isEmpty() || invited.size() != GROUP_MEMBERS.size()) {
            LOG.warn("Bootstrap members not found — skipping free group bootstrap");
            return;
        }

        FreeGroup group = freeGroupManagement.createGroup("Parta na závody", leader.get(),
                Set.of(Authority.EVENTS_REGISTER_MEMBER));
        freeGroupManagement.inviteMembers(group.getId(), leader.get(), invited);
        freeGroupManagement.getGroup(group.getId()).getPendingInvitations()
                .forEach(invitation -> freeGroupManagement.acceptInvitation(
                        group.getId(), invitation.getId(), invitation.getInvitedMember()));

        LOG.info("Created bootstrap free group led by {}", LEADER);
    }

    private Optional<MemberId> findMember(String registrationNumber) {
        return members.findByRegistrationNumber(registrationNumber)
                .map(member -> new MemberId(member.memberId()));
    }
}
