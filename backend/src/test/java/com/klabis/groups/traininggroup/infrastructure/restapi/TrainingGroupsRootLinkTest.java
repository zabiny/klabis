package com.klabis.groups.traininggroup.infrastructure.restapi;

import com.klabis.common.TargetGrant;
import com.klabis.common.WithKlabisMockUser;
import com.klabis.common.authorization.TargetType;
import com.klabis.common.users.Authority;
import com.klabis.groups.traininggroup.TrainingGroupWebMvcTest;
import com.klabis.groups.traininggroup.TrainingGroupId;
import com.klabis.groups.traininggroup.application.TrainingGroupManagementPort;
import com.klabis.groups.traininggroup.domain.AgeRange;
import com.klabis.groups.traininggroup.domain.TrainingGroup;
import com.klabis.members.MemberId;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.hateoas.MediaTypes;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@DisplayName("Root link to training groups")
@TrainingGroupWebMvcTest
class TrainingGroupsRootLinkTest {

    private static final String TRAINER_ID = "bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb";
    private static final UUID GROUP_UUID = UUID.fromString("cccccccc-cccc-cccc-cccc-cccccccccccc");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TrainingGroupManagementPort trainingGroupManagementService;

    private void stubGroup() {
        when(trainingGroupManagementService.existsAnyTrainingGroup(Set.of(new TrainingGroupId(GROUP_UUID)))).thenReturn(true);
        when(trainingGroupManagementService.listTrainingGroups()).thenReturn(List.of(
                TrainingGroup.reconstruct(new TrainingGroupId(GROUP_UUID), "Juniors",
                        Set.of(new MemberId(UUID.fromString(TRAINER_ID))), Set.of(), new AgeRange(10, 18), null)));
    }

    @Test
    @DisplayName("is offered to GROUPS:TRAINING")
    @WithKlabisMockUser(memberId = TRAINER_ID, authorities = {Authority.GROUPS_TRAINING})
    void offeredToTrainingAuthority() throws Exception {
        stubGroup();
        mockMvc.perform(get("/api").accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$._links.training-groups.href").exists());
    }

    @Test
    @DisplayName("is offered to a trainer of a training group")
    @WithKlabisMockUser(memberId = TRAINER_ID,
            targetGrants = @TargetGrant(authority = Authority.GROUPS_OWNER, type = TargetType.GROUP,
                    ids = "cccccccc-cccc-cccc-cccc-cccccccccccc"))
    void offeredToTrainer() throws Exception {
        stubGroup();
        mockMvc.perform(get("/api").accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$._links.training-groups.href").exists());
    }

    @Test
    @DisplayName("is not offered to anybody else")
    @WithKlabisMockUser(memberId = TRAINER_ID)
    void notOfferedToOthers() throws Exception {
        stubGroup();
        mockMvc.perform(get("/api").accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$._links.training-groups").doesNotExist());
    }

    @Test
    @DisplayName("is not offered to an owner of a free group only")
    @WithKlabisMockUser(memberId = TRAINER_ID,
            targetGrants = @TargetGrant(authority = Authority.GROUPS_OWNER, type = TargetType.GROUP,
                    ids = "dddddddd-dddd-dddd-dddd-dddddddddddd"))
    void notOfferedToOwnerOfFreeGroup() throws Exception {
        stubGroup();
        mockMvc.perform(get("/api").accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$._links.training-groups").doesNotExist());
    }
}
