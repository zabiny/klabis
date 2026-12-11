package com.klabis.groups.traininggroup.application;

import com.klabis.groups.traininggroup.PlacementKind;
import com.klabis.groups.traininggroup.TrainingGroupId;
import com.klabis.groups.traininggroup.domain.AgeRange;
import com.klabis.groups.traininggroup.domain.TrainingGroup;
import com.klabis.groups.traininggroup.domain.TrainingGroupFilter;
import com.klabis.groups.traininggroup.domain.TrainingGroupRepository;
import com.klabis.members.MemberId;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("Training group of members")
class TrainingGroupOfMembersServiceTest {

    @Mock
    private TrainingGroupRepository groups;

    private TrainingGroupOfMembersService service;

    private static MemberId newMemberId() {
        return new MemberId(UUID.randomUUID());
    }

    private static TrainingGroup group(String name, int minAge, int maxAge, MemberId... trainees) {
        TrainingGroup group = TrainingGroup.create(
                new TrainingGroup.CreateTrainingGroup(name, newMemberId(), new AgeRange(minAge, maxAge)));
        for (MemberId trainee : trainees) {
            group.addTrainee(trainee, PlacementKind.MANUAL_ADD, null);
        }
        return group;
    }

    private void givenGroups(TrainingGroup... existing) {
        when(groups.findAll(any(TrainingGroupFilter.class))).thenReturn(List.of(existing));
        service = new TrainingGroupOfMembersService(groups);
    }

    @Test
    @DisplayName("maps each trainee to the id and name of the group they train in")
    void shouldMapTraineesToTheirGroups() {
        MemberId inZaci = newMemberId();
        MemberId inDorost = newMemberId();
        TrainingGroup zaci = group("Žáci", 10, 12, inZaci);
        TrainingGroup dorost = group("Dorost", 13, 15, inDorost);
        givenGroups(zaci, dorost);

        var result = service.trainingGroupsOf(List.of(inZaci, inDorost));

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
        givenGroups(group("Žáci", 10, 12, placed, notAsked));

        var result = service.trainingGroupsOf(List.of(placed, unplaced));

        assertThat(result).containsOnlyKeys(placed);
    }

    @Test
    @DisplayName("answers an empty map for no members")
    void shouldAnswerEmptyForNoMembers() {
        givenGroups(group("Žáci", 10, 12, newMemberId()));

        assertThat(service.trainingGroupsOf(List.of())).isEmpty();
    }

    @Test
    @DisplayName("lists the trainees of one group and none for an unknown group")
    void shouldListTraineesOfOneGroup() {
        MemberId inZaci = newMemberId();
        TrainingGroup zaci = group("Žáci", 10, 12, inZaci);
        when(groups.findById(zaci.getId())).thenReturn(java.util.Optional.of(zaci));
        TrainingGroupId unknown = new TrainingGroupId(UUID.randomUUID());
        when(groups.findById(unknown)).thenReturn(java.util.Optional.empty());
        service = new TrainingGroupOfMembersService(groups);

        assertThat(service.traineesOf(zaci.getId())).containsExactly(inZaci);
        assertThat(service.traineesOf(unknown)).isEmpty();
    }

    @Test
    @DisplayName("lists id and name of every training group")
    void shouldListAllTrainingGroups() {
        TrainingGroup zaci = group("Žáci", 10, 12);
        TrainingGroup dorost = group("Dorost", 13, 15);
        givenGroups(zaci, dorost);

        assertThat(service.allTrainingGroups()).containsExactlyInAnyOrder(
                new TrainingGroupOfMembers.TrainingGroupSummary(zaci.getId(), "Žáci"),
                new TrainingGroupOfMembers.TrainingGroupSummary(dorost.getId(), "Dorost"));
    }
}
