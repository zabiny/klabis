package com.klabis.groups.traininggroup;

import com.jayway.jsonpath.JsonPath;
import com.klabis.CleanupTestData;
import com.klabis.TestApplicationConfiguration;
import com.klabis.groups.traininggroup.application.TrainingGroupManagementPort;
import com.klabis.groups.traininggroup.domain.AgeRange;
import com.klabis.groups.traininggroup.domain.TrainingGroup;
import com.klabis.members.AccessTestFixture;
import com.klabis.members.domain.Member;
import com.klabis.members.legalguardian.application.LegalGuardianPort.GuardianInput;
import com.klabis.notifications.domain.TrainingGroupPlacementNotification;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.hateoas.MediaTypes;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({TestApplicationConfiguration.class, AccessTestFixture.class})
@CleanupTestData
@DisplayName("A legal guardian opens their ward's group from the placement notification - full-stack integration")
class GuardianTrainingGroupDetailIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AccessTestFixture fixture;

    @Autowired
    private TrainingGroupManagementPort trainingGroups;

    private AccessTestFixture.ExtGuardian guardian;
    private Member trainer;
    private TrainingGroup movedTo;

    @BeforeEach
    void moveTheMinorBetweenGroups() {
        guardian = fixture.extGuardian("ext");
        Member minor = fixture.minor("Dítě", GuardianInput.existing(guardian.id()));
        trainer = fixture.adult("Petr");

        TrainingGroup movedFrom = trainingGroups.createTrainingGroup(new TrainingGroup.CreateTrainingGroup(
                "Pulci", trainer.getId(), new AgeRange(6, 8)));
        movedTo = trainingGroups.createTrainingGroup(new TrainingGroup.CreateTrainingGroup(
                "Dorost", trainer.getId(), new AgeRange(13, 15)));

        trainingGroups.addMemberToTrainingGroup(movedFrom.getId(), minor.getId(), trainer.getId().toUserId());
        trainingGroups.moveTrainingGroupMember(movedFrom.getId(), minor.getId(), movedTo.getId(),
                trainer.getId().toUserId());
    }

    private RequestPostProcessor guardianToken() {
        return fixture.tokenFor(guardian);
    }

    @Test
    @DisplayName("the notification copy in the guardian's feed links the moved-to group, which the guardian can open")
    void guardianFollowsThePlacementNotification() throws Exception {
        MvcResult feed = mockMvc.perform(get("/api/notifications/feed").with(guardianToken())
                        .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                .andExpect(status().isOk())
                .andReturn();
        String feedBody = feed.getResponse().getContentAsString(StandardCharsets.UTF_8);

        String targetPath = moveTargetPath(feedBody);
        assertThat(targetPath)
                .as("link of the placement notification in the guardian's feed %s", feedBody)
                .isEqualTo("/training-groups/" + movedTo.getId().uuid());

        mockMvc.perform(get("/api" + targetPath).with(guardianToken())
                        .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Dorost"))
                .andExpect(jsonPath("$.trainers[0].memberId").value(trainer.getId().uuid().toString()))
                .andExpect(jsonPath("$.members").doesNotExist())
                .andExpect(jsonPath("$.ageRange").doesNotExist());
    }

    private static String moveTargetPath(String feedBody) {
        List<Map<String, Object>> notifications = JsonPath.read(feedBody, "$._embedded.notifications[*]");
        assertThat(notifications)
                .as("the guardian's feed holds only the placement copy of the move, feed was %s", feedBody)
                .hasSize(1);
        Map<String, Object> notification = notifications.getFirst();
        assertThat(notification.get("type"))
                .as("type of the only notification in the guardian's feed %s", feedBody)
                .isEqualTo(TrainingGroupPlacementNotification.TYPE.key());
        return (String) notification.get("targetPath");
    }
}
