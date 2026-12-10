package com.klabis.groups.traininggroup;

import com.klabis.CleanupTestData;
import com.klabis.TestApplicationConfiguration;
import com.klabis.common.authorization.AuthorizationSnapshot;
import com.klabis.common.authorization.AuthorizationSnapshotLoader;
import com.klabis.common.authorization.TargetRef;
import com.klabis.common.users.Authority;
import com.klabis.groups.traininggroup.application.TrainingGroupManagementPort;
import com.klabis.groups.traininggroup.domain.AgeRange;
import com.klabis.groups.traininggroup.domain.TrainingGroup;
import com.klabis.groups.traininggroup.domain.TrainingGroupRepository;
import com.klabis.members.MemberId;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
@Import(TestApplicationConfiguration.class)
@CleanupTestData
@DisplayName("Trainer registration grants in the authorization snapshot")
class TrainingGroupRegistrationGrantsIntegrationTest {

    @Autowired
    private AuthorizationSnapshotLoader snapshotLoader;

    @Autowired
    private TrainingGroupRepository groups;

    @Autowired
    private TrainingGroupManagementPort management;

    private static MemberId newMemberId() {
        return new MemberId(UUID.randomUUID());
    }

    private TrainingGroup givenGroup(String name, MemberId trainer, int minAge, int maxAge, MemberId... trainees) {
        TrainingGroup group = TrainingGroup.create(
                new TrainingGroup.CreateTrainingGroup(name, trainer, new AgeRange(minAge, maxAge)));
        for (MemberId trainee : trainees) {
            group.addTrainee(trainee, PlacementKind.MANUAL_ADD, null);
        }
        group.clearDomainEvents();
        return groups.save(group);
    }

    @Test
    @DisplayName("a trainer manages registrations of own trainees only, and holds nothing over any event")
    void shouldGrantRegistrationManagementOverOwnTraineesOnly() {
        MemberId trainer = newMemberId();
        MemberId trainee = newMemberId();
        MemberId foreignTrainee = newMemberId();
        givenGroup("Žáci", trainer, 10, 12, trainee);
        givenGroup("Dorost", newMemberId(), 13, 15, foreignTrainee);

        AuthorizationSnapshot snapshot = snapshotLoader.loadFor(trainer.toUserId());

        assertThat(snapshot.has(Authority.EVENTS_REGISTER_MEMBER, TargetRef.member(trainee.uuid()))).isTrue();
        assertThat(snapshot.has(Authority.EVENTS_REGISTER_MEMBER, TargetRef.member(foreignTrainee.uuid()))).isFalse();
        assertThat(snapshot.overAll()).doesNotContain(Authority.EVENTS_REGISTER_MEMBER, Authority.EVENTS_MANAGE_REGISTRATIONS);
        assertThat(snapshot.targetsOf(Authority.EVENTS_MANAGE_REGISTRATIONS)).isEmpty();
    }

    @Test
    @DisplayName("a trainer loses the right over a trainee moved to another group")
    void shouldLoseRegistrationManagementAfterTraineeIsMoved() {
        MemberId trainer = newMemberId();
        MemberId otherTrainer = newMemberId();
        MemberId trainee = newMemberId();
        TrainingGroup from = givenGroup("Dorost", trainer, 13, 15, trainee);
        TrainingGroup to = givenGroup("Žáci", otherTrainer, 10, 12);
        TargetRef traineeRef = TargetRef.member(trainee.uuid());
        assertThat(snapshotLoader.loadFor(trainer.toUserId()).has(Authority.EVENTS_REGISTER_MEMBER, traineeRef)).isTrue();

        management.moveTrainingGroupMember(from.getId(), trainee, to.getId(), trainer.toUserId());

        assertThat(snapshotLoader.loadFor(trainer.toUserId()).has(Authority.EVENTS_REGISTER_MEMBER, traineeRef)).isFalse();
        assertThat(snapshotLoader.loadFor(otherTrainer.toUserId()).has(Authority.EVENTS_REGISTER_MEMBER, traineeRef)).isTrue();
    }
}
