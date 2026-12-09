package com.klabis.groups.traininggroup;

import com.klabis.CleanupTestData;
import com.klabis.TestApplicationConfiguration;
import com.klabis.common.WithKlabisMockUser;
import com.klabis.common.users.Authority;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestApplicationConfiguration.class)
@CleanupTestData
@DisplayName("Training group creation integration via REST API")
class TrainingGroupCreationIntegrationTest {

    private static final String TRAINER_UUID = "bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb";

    @Autowired
    private MockMvc mockMvc;

    @Test
    @WithKlabisMockUser(memberId = TRAINER_UUID, authorities = {Authority.GROUPS_TRAINING})
    @DisplayName("1.4 user with GROUPS:TRAINING creates TrainingGroup via POST /api/training-groups — expect 201")
    void shouldCreateTrainingGroupAndReturn201() throws Exception {
        mockMvc.perform(post("/api/training-groups")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "Test training", "trainerId": "%s", "minAge": 10, "maxAge": 14}
                                """.formatted(TRAINER_UUID)))
                .andExpect(status().isCreated());
    }
}
