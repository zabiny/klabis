package com.klabis.groups.traininggroup;

import com.klabis.CleanupTestData;
import com.klabis.TestApplicationConfiguration;
import com.klabis.groups.traininggroup.application.TrainingGroupOfMembers;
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

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
@Import(TestApplicationConfiguration.class)
@CleanupTestData
@DisplayName("Training group of members")
class TrainingGroupOfMembersIntegrationTest {

    @Autowired
    private TrainingGroupOfMembers trainingGroupOfMembers;

    @Autowired
    private TrainingGroupRepository groups;

    private static MemberId newMemberId() {
        return new MemberId(UUID.randomUUID());
    }

    private TrainingGroup givenGroup(String name, int minAge, int maxAge, MemberId... trainees) {
        TrainingGroup group = TrainingGroup.create(
                new TrainingGroup.CreateTrainingGroup(name, newMemberId(), new AgeRange(minAge, maxAge)));
        for (MemberId trainee : trainees) {
            group.addTrainee(trainee, PlacementKind.MANUAL_ADD, null);
        }
        group.clearDomainEvents();
        return groups.save(group);
    }

    @Test
    @DisplayName("maps each trainee to the id and name of the group they train in")
    void shouldMapTraineesToTheirGroups() {
        MemberId inZaci = newMemberId();
        MemberId inDorost = newMemberId();
        TrainingGroup zaci = givenGroup("Žáci", 10, 12, inZaci);
        TrainingGroup dorost = givenGroup("Dorost", 13, 15, inDorost);

        var result = trainingGroupOfMembers.trainingGroupsOf(List.of(inZaci, inDorost));

        assertThat(result).containsOnlyKeys(inZaci, inDorost);
        assertThat(result.get(inZaci).id()).isEqualTo(zaci.getId());
        assertThat(result.get(inZaci).name()).isEqualTo("Žáci");
        assertThat(result.get(inDorost).id()).isEqualTo(dorost.getId());
    }

    @Test
    @DisplayName("omits members who are in no training group and members that were not asked for")
    void shouldOmitUnplacedAndUnrequestedMembers() {
        MemberId placed = newMemberId();
        MemberId unplaced = newMemberId();
        MemberId notAsked = newMemberId();
        givenGroup("Žáci", 10, 12, placed, notAsked);

        var result = trainingGroupOfMembers.trainingGroupsOf(List.of(placed, unplaced));

        assertThat(result).containsOnlyKeys(placed);
    }

    @Test
    @DisplayName("answers an empty map for no members")
    void shouldAnswerEmptyForNoMembers() {
        assertThat(trainingGroupOfMembers.trainingGroupsOf(List.of())).isEmpty();
    }
}
