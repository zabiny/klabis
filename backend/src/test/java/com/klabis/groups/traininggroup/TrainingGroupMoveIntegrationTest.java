package com.klabis.groups.traininggroup;

import com.klabis.CleanupTestData;
import com.klabis.KlabisModuleTest;
import com.klabis.common.groups.domain.OwnerCannotBeMemberException;
import com.klabis.groups.MemberMovedBetweenTrainingGroupsEvent;
import com.klabis.groups.PlacementKind;
import com.klabis.groups.traininggroup.application.TrainingGroupManagementPort;
import com.klabis.groups.traininggroup.domain.AgeRange;
import com.klabis.groups.traininggroup.domain.TrainingGroup;
import com.klabis.groups.traininggroup.domain.TrainingGroupFilter;
import com.klabis.groups.traininggroup.domain.TrainingGroupRepository;
import com.klabis.members.ActiveMembersByAgeProvider;
import com.klabis.members.LegalGuardians;
import com.klabis.members.MemberId;
import com.klabis.members.Members;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.modulith.test.PublishedEvents;
import org.springframework.modulith.test.Scenario;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@KlabisModuleTest
@CleanupTestData
@DisplayName("Moving a trainee between training groups — module scenarios")
class TrainingGroupMoveIntegrationTest {

    private static final MemberId TRAINER = newMemberId();
    private static final MemberId OTHER_TRAINER = newMemberId();
    private static final MemberId TRAINEE = newMemberId();

    @MockitoBean
    @SuppressWarnings("unused")
    private Members members;

    @MockitoBean
    @SuppressWarnings("unused")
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
    @DisplayName("Move publishes MemberMovedBetweenTrainingGroupsEvent and changes the trainee's group")
    void movePublishesEvent(Scenario scenario, PublishedEvents events) {
        TrainingGroup from = saveGroup("Dorost", TRAINER, 13, 15, TRAINEE);
        TrainingGroup to = saveGroup("Žáci", OTHER_TRAINER, 10, 12);

        scenario.stimulate((tx, publisher) -> {
                    trainingGroupManagement.moveTrainingGroupMember(from.getId(), TRAINEE, to.getId(), TRAINER.toUserId());
                })
                .andWaitForEventOfType(MemberMovedBetweenTrainingGroupsEvent.class)
                .toArrive();

        assertThat(trainingGroupRepository.findById(from.getId()).orElseThrow().hasMember(TRAINEE)).isFalse();
        assertThat(trainingGroupRepository.findById(to.getId()).orElseThrow().hasMember(TRAINEE)).isTrue();
        assertThat(events.ofType(MemberMovedBetweenTrainingGroupsEvent.class))
                .singleElement()
                .satisfies(event -> {
                    assertThat(event.member()).isEqualTo(TRAINEE);
                    assertThat(event.actor()).isEqualTo(TRAINER.toUserId());
                    assertThat(event.group()).isEqualTo(to.getId());
                    assertThat(event.groupName()).isEqualTo("Žáci");
                    assertThat(event.trainers()).containsExactly(OTHER_TRAINER);
                    assertThat(event.previousGroup()).isEqualTo(from.getId());
                    assertThat(event.previousGroupName()).isEqualTo("Dorost");
                    assertThat(event.previousTrainers()).containsExactly(TRAINER);
                });
    }

    @Test
    @DisplayName("A rejected move rolls back and leaves the member in the old group")
    void rejectedMoveLeavesMemberInOldGroup(PublishedEvents events) {
        TrainingGroup from = saveGroup("Dorost", TRAINER, 13, 15, TRAINEE);
        TrainingGroup trainedByTrainee = saveGroup("Žáci", TRAINEE, 10, 12);

        assertThatThrownBy(() -> trainingGroupManagement.moveTrainingGroupMember(
                from.getId(), TRAINEE, trainedByTrainee.getId(), TRAINER.toUserId()))
                .isInstanceOf(OwnerCannotBeMemberException.class);

        assertThat(trainingGroupRepository.findById(from.getId()).orElseThrow().hasMember(TRAINEE)).isTrue();
        assertThat(events.ofType(MemberMovedBetweenTrainingGroupsEvent.class)).isEmpty();
    }

    private TrainingGroup saveGroup(String name, MemberId trainer, int minAge, int maxAge, MemberId... trainees) {
        TrainingGroup group = TrainingGroup.create(
                new TrainingGroup.CreateTrainingGroup(name, trainer, new AgeRange(minAge, maxAge)));
        for (MemberId trainee : trainees) {
            group.addTrainee(trainee, PlacementKind.MANUAL_ADD, null);
        }
        group.clearDomainEvents();
        return trainingGroupRepository.save(group);
    }
}
