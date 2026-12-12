package com.klabis.groups.traininggroup.infrastructure.restapi;

import com.klabis.common.WithKlabisMockUser;
import com.klabis.groups.traininggroup.TrainingGroupWebMvcTest;
import com.klabis.groups.traininggroup.application.TrainingGroupViewPort;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.hateoas.MediaTypes;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@DisplayName("Root link to training groups")
@TrainingGroupWebMvcTest
class TrainingGroupsRootLinkTest {

    private static final String MEMBER_ID = "bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TrainingGroupViewPort trainingGroupViewService;

    @Test
    @DisplayName("is offered when the viewer may list training groups")
    @WithKlabisMockUser(memberId = MEMBER_ID)
    void offeredWhenViewerMayList() throws Exception {
        when(trainingGroupViewService.mayListTrainingGroups()).thenReturn(true);
        mockMvc.perform(get("/api").accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$._links.training-groups.href").exists());
    }

    @Test
    @DisplayName("is not offered when the viewer may not list training groups")
    @WithKlabisMockUser(memberId = MEMBER_ID)
    void notOfferedWhenViewerMayNotList() throws Exception {
        when(trainingGroupViewService.mayListTrainingGroups()).thenReturn(false);
        mockMvc.perform(get("/api").accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$._links.training-groups").doesNotExist());
    }
}
