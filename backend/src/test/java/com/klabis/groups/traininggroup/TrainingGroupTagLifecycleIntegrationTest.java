package com.klabis.groups.traininggroup;

import com.klabis.CleanupTestData;
import com.klabis.KlabisModuleTest;
import com.klabis.common.tagging.TaggableType;
import com.klabis.common.tagging.application.TaggingPort;
import com.klabis.common.tagging.domain.Tag;
import com.klabis.groups.traininggroup.application.TrainingGroupManagementPort;
import com.klabis.groups.traininggroup.application.UpdateTrainingGroupCommandBuilder;
import com.klabis.groups.traininggroup.application.UpdateTrainingGroupCommand;
import com.klabis.groups.traininggroup.domain.AgeRange;
import com.klabis.groups.traininggroup.domain.TrainingGroup;
import com.klabis.members.ActiveMembersByAgeProvider;
import com.klabis.members.MemberId;
import com.klabis.members.LegalGuardians;
import com.klabis.members.Members;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@KlabisModuleTest
@CleanupTestData
@DisplayName("Training group tag lifecycle")
class TrainingGroupTagLifecycleIntegrationTest {

    private static final MemberId TRAINER = new MemberId(UUID.fromString("11111111-1111-1111-1111-111111111111"));

    @MockitoBean
    @SuppressWarnings("unused")
    private Members members;

    @MockitoBean
    private ActiveMembersByAgeProvider activeMembersByAgeProvider;

    @MockitoBean
    @SuppressWarnings("unused")
    private LegalGuardians legalGuardians;

    @Autowired
    private TrainingGroupManagementPort groups;

    @Autowired
    private TaggingPort tagging;

    @Test
    @DisplayName("creating, renaming and deleting a group is reflected in the tag list")
    void shouldKeepTagInStepWithGroup() {
        TrainingGroup group = groups.createTrainingGroup(
                new TrainingGroup.CreateTrainingGroup("Žáci", TRAINER, new AgeRange(10, 12)));

        List<Tag> created = tagging.listTags();
        assertThat(created).singleElement().satisfies(tag -> {
            assertThat(tag.getName()).isEqualTo("Žáci");
            assertThat(tag.getSource()).isEqualTo(TrainingGroupTagSource.of(group.getId()));
            assertThat(tag.getObjectTypes()).containsExactlyInAnyOrder(TaggableType.EVENT, TaggableType.CALENDAR_ITEM);
        });

        UpdateTrainingGroupCommand rename = UpdateTrainingGroupCommandBuilder
                .builder(groups.prefilledUpdateCommand(group.getId()))
                .name("Mladší žáci")
                .build();
        groups.updateTrainingGroup(group.getId(), rename);

        assertThat(tagging.listTags()).extracting(Tag::getName).containsExactly("Mladší žáci");

        groups.deleteTrainingGroup(group.getId());

        assertThat(tagging.listTags()).isEmpty();
    }
}
