package com.klabis.groups.traininggroup;

import com.klabis.CleanupTestData;
import com.klabis.TestApplicationConfiguration;
import com.klabis.common.authorization.AuthorizationSnapshot;
import com.klabis.common.authorization.AuthorizationSnapshotLoader;
import com.klabis.common.authorization.TargetRef;
import com.klabis.common.users.Authority;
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
    @DisplayName("a trainer manages registrations of own trainee, not of everybody")
    void shouldGrantRegistrationManagementOverOwnTraineeOnly() {
        MemberId trainer = newMemberId();
        MemberId trainee = newMemberId();
        givenGroup("Žáci", trainer, 10, 12, trainee);

        AuthorizationSnapshot snapshot = snapshotLoader.loadFor(trainer.toUserId());

        assertThat(snapshot.has(Authority.EVENTS_REGISTER_MEMBER, TargetRef.member(trainee.uuid()))).isTrue();
        assertThat(snapshot.overAll()).doesNotContain(Authority.EVENTS_REGISTER_MEMBER);
    }
}
