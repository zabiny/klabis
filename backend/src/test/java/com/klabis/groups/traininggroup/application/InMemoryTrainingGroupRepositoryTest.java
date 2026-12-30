package com.klabis.groups.traininggroup.application;

import com.klabis.groups.traininggroup.PlacementKind;
import com.klabis.groups.traininggroup.TrainingGroupId;
import com.klabis.groups.traininggroup.domain.AgeRange;
import com.klabis.groups.traininggroup.domain.TrainingGroup;
import com.klabis.groups.traininggroup.domain.TrainingGroupFilter;
import com.klabis.members.MemberId;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("InMemoryTrainingGroupRepository")
class InMemoryTrainingGroupRepositoryTest {

    private static final MemberId TRAINER = memberId();
    private static final MemberId OTHER_TRAINER = memberId();
    private static final MemberId TRAINEE = memberId();

    private final InMemoryTrainingGroupRepository repository = new InMemoryTrainingGroupRepository();

    private static MemberId memberId() {
        return new MemberId(UUID.randomUUID());
    }

    private static TrainingGroup group(MemberId trainer, MemberId... trainees) {
        TrainingGroup group = TrainingGroup.create(
                new TrainingGroup.CreateTrainingGroup("Žáci", trainer, new AgeRange(10, 12)));
        for (MemberId trainee : trainees) {
            group.addTrainee(trainee, PlacementKind.MANUAL_ADD, null);
        }
        return group;
    }

    @Test
    @DisplayName("finds a saved group by id until it is deleted")
    void savesFindsAndDeletes() {
        TrainingGroup group = group(TRAINER);

        repository.save(group);
        repository.save(group);

        assertThat(repository.findById(group.getId())).contains(group);
        assertThat(repository.findAll(TrainingGroupFilter.all())).containsExactly(group);

        repository.delete(group.getId());

        assertThat(repository.findById(group.getId())).isEmpty();
        assertThat(repository.findById(new TrainingGroupId(UUID.randomUUID()))).isEmpty();
    }

    @Test
    @DisplayName("filters by trainee and by trainer")
    void filtersByTraineeAndTrainer() {
        TrainingGroup withTrainee = repository.save(group(TRAINER, TRAINEE));
        TrainingGroup other = repository.save(group(OTHER_TRAINER));

        assertThat(repository.findAll(TrainingGroupFilter.all())).containsExactly(withTrainee, other);
        assertThat(repository.findAll(TrainingGroupFilter.all().withMemberIs(TRAINEE))).containsExactly(withTrainee);
        assertThat(repository.findOne(TrainingGroupFilter.all().withTrainerIs(OTHER_TRAINER))).contains(other);
        assertThat(repository.exists(TrainingGroupFilter.all().withMemberIs(OTHER_TRAINER))).isFalse();
    }

    @Test
    @DisplayName("findOne fails when more than one group matches, like the JDBC adapter")
    void findOneFailsOnMoreThanOneMatch() {
        repository.save(group(TRAINER, TRAINEE));
        repository.save(group(OTHER_TRAINER, TRAINEE));

        assertThatThrownBy(() -> repository.findOne(TrainingGroupFilter.all().withMemberIs(TRAINEE)))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    @DisplayName("finds copies, so an unsaved change is not visible, like the JDBC adapter")
    void unsavedChangeIsNotVisible() {
        TrainingGroup given = group(TRAINER);
        TrainingGroup saved = group(OTHER_TRAINER);
        repository.given(given);
        repository.save(saved);

        given.addTrainee(TRAINEE, PlacementKind.MANUAL_ADD, null);
        saved.addTrainee(TRAINEE, PlacementKind.MANUAL_ADD, null);
        repository.findById(given.getId()).orElseThrow().rename("Dorost");

        assertThat(repository.findAll(TrainingGroupFilter.all().withMemberIs(TRAINEE))).isEmpty();
        assertThat(repository.findById(given.getId()).orElseThrow().getName()).isEqualTo("Žáci");
    }

    @Test
    @DisplayName("rejects a filter combining trainee and trainer, like the JDBC adapter")
    void rejectsCombinedTraineeAndTrainerFilter() {
        TrainingGroupFilter combined = TrainingGroupFilter.all().withMemberIs(TRAINEE).withTrainerIs(TRAINER);

        assertThatThrownBy(() -> repository.findAll(combined))
                .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    @DisplayName("records saved groups but not the given ones")
    void recordsSavedGroups() {
        TrainingGroup given = group(TRAINER);
        TrainingGroup saved = group(OTHER_TRAINER);
        repository.given(given);

        repository.save(saved);

        assertThat(repository.savedGroups()).containsExactly(saved);
        assertThat(repository.findById(given.getId())).contains(given);
    }
}
