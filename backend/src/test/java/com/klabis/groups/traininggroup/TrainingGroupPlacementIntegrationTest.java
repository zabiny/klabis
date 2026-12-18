package com.klabis.groups.traininggroup;

import com.klabis.CleanupTestData;
import com.klabis.KlabisModuleTest;
import com.klabis.common.groups.domain.GroupMembership;
import com.klabis.groups.traininggroup.application.TrainingGroupManagementPort;
import com.klabis.groups.traininggroup.domain.AgeRange;
import com.klabis.groups.traininggroup.domain.TrainingGroup;
import com.klabis.groups.traininggroup.domain.TrainingGroupFilter;
import com.klabis.groups.traininggroup.domain.TrainingGroupRepository;
import com.klabis.members.ActiveMembersByAgeProvider;
import com.klabis.members.LegalGuardians;
import com.klabis.members.MemberCreatedEvent;
import com.klabis.members.MemberId;
import com.klabis.members.MemberLinks;
import com.klabis.members.Members;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.modulith.test.Scenario;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.when;

@KlabisModuleTest
@CleanupTestData
@DisplayName("Placement of members into training groups — module scenarios")
class TrainingGroupPlacementIntegrationTest {

    private static final MemberId TRAINER = newMemberId();
    private static final MemberId UNPLACED = newMemberId();

    @MockitoBean
    @SuppressWarnings("unused")
    private MemberLinks memberLinks;

    @MockitoBean
    @SuppressWarnings("unused")
    private Members members;

    @MockitoBean
    private ActiveMembersByAgeProvider activeMembersByAgeProvider;

    @MockitoBean
    @SuppressWarnings("unused")
    private LegalGuardians legalGuardians;

    @Autowired
    private TrainingGroupRepository trainingGroupRepository;

    @Autowired
    private TrainingGroupManagementPort trainingGroupManagement;

    @BeforeEach
    void removeGroupsOfPreviousTests() {
        trainingGroupRepository.findAll(TrainingGroupFilter.all())
                .forEach(group -> trainingGroupRepository.delete(group.getId()));
    }

    private static MemberId newMemberId() {
        return new MemberId(UUID.randomUUID());
    }

    @Test
    @DisplayName("New member is placed into the group matching their age")
    void newMemberIsPlacedByAge(Scenario scenario) {
        TrainingGroup group = saveGroup("Žáci", 10, 12);
        LocalDate bornAtMinAge = LocalDate.of(LocalDate.now().getYear() - 10, 5, 1);

        scenario.publish(new MemberCreatedEvent(UNPLACED, bornAtMinAge))
                .andWaitForStateChange(() -> reload(group).hasMember(UNPLACED))
                .andVerify(placed -> assertThat(placed).isTrue());
    }

    @Test
    @DisplayName("Creating a group places the members returned by the active members provider")
    void creatingGroupPlacesInitialTrainees(Scenario scenario) {
        when(activeMembersByAgeProvider.findActiveMemberIdsBornBetween(anyInt(), anyInt()))
                .thenReturn(List.of(UNPLACED));

        scenario.stimulate((tx) -> trainingGroupManagement.createTrainingGroup(
                        new TrainingGroup.CreateTrainingGroup("Žáci", TRAINER, new AgeRange(10, 12))))
                .andWaitForStateChange(() -> findByName("Žáci").filter(g -> !g.getMembers().isEmpty()).orElse(null))
                .andVerify(created -> assertThat(traineesOf(created)).containsExactly(UNPLACED));
    }

    private TrainingGroup saveGroup(String name, int minAge, int maxAge) {
        TrainingGroup group = TrainingGroup.create(
                new TrainingGroup.CreateTrainingGroup(name, TRAINER, new AgeRange(minAge, maxAge)));
        group.clearDomainEvents();
        return trainingGroupRepository.save(group);
    }

    private TrainingGroup reload(TrainingGroup group) {
        return trainingGroupRepository.findById(group.getId()).orElseThrow();
    }

    private Optional<TrainingGroup> findByName(String name) {
        return trainingGroupRepository.findAll(TrainingGroupFilter.all()).stream()
                .filter(g -> g.getName().equals(name))
                .findFirst();
    }

    private Set<MemberId> traineesOf(TrainingGroup group) {
        return group.getMembers().stream().map(GroupMembership::memberId).collect(Collectors.toSet());
    }
}
