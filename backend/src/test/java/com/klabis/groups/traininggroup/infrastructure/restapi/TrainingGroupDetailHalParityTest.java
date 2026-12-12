package com.klabis.groups.traininggroup.infrastructure.restapi;

import com.klabis.common.HalShape;
import com.klabis.common.WithKlabisMockUser;
import com.klabis.common.groups.domain.GroupMembership;
import com.klabis.common.users.Authority;
import com.klabis.groups.traininggroup.TrainingGroupWebMvcTest;
import com.klabis.groups.traininggroup.TrainingGroupId;
import com.klabis.groups.traininggroup.application.TrainingGroupDetail;
import com.klabis.groups.traininggroup.application.TrainingGroupViewPort;
import com.klabis.groups.traininggroup.domain.AgeRange;
import com.klabis.groups.traininggroup.domain.TrainingGroup;
import com.klabis.members.MemberId;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.hateoas.MediaTypes;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@DisplayName("Training group detail HAL parity (trainers, members)")
@TrainingGroupWebMvcTest
class TrainingGroupDetailHalParityTest {

    private static final String TRAINER_ID = "bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb";
    private static final String SECOND_TRAINER_ID = "eeeeeeee-eeee-eeee-eeee-eeeeeeeeeeee";
    private static final String MEMBER_ID = "aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa";
    private static final String GUARDIAN_ID = "ffffffff-ffff-ffff-ffff-ffffffffffff";
    private static final UUID GROUP_UUID = UUID.fromString("cccccccc-cccc-cccc-cccc-cccccccccccc");
    private static final String GROUP = "/api/training-groups/" + GROUP_UUID;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TrainingGroupViewPort trainingGroupViewService;

    private static MemberId member(String id) {
        return new MemberId(UUID.fromString(id));
    }

    private String getGroupBody(Set<MemberId> trainers) throws Exception {
        return getGroupBody(trainers, true);
    }

    private String getGroupBody(Set<MemberId> trainers, boolean fullView) throws Exception {
        TrainingGroup group = TrainingGroup.reconstruct(new TrainingGroupId(GROUP_UUID), "Juniors", trainers,
                Set.of(GroupMembership.of(member(MEMBER_ID))), new AgeRange(10, 18), null);
        List<TrainingGroupDetail.Trainee> trainees = fullView
                ? List.of(new TrainingGroupDetail.Trainee(member(MEMBER_ID), null, null, null, null,
                Instant.parse("2026-01-01T10:00:00Z")))
                : List.of();
        when(trainingGroupViewService.getTrainingGroupDetail(any(TrainingGroupId.class), any(), any()))
                .thenReturn(new TrainingGroupDetail(group, fullView, fullView, trainees));
        return mockMvc.perform(get("/api/training-groups/{id}", GROUP_UUID).accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
    }

    private static List<String> item(String body, String property, String memberId) {
        int index = com.jayway.jsonpath.JsonPath.<List<String>>read(body, "$." + property + "[*].memberId")
                .indexOf(memberId);
        return HalShape.of(body, "$." + property + "[" + index + "]");
    }

    @Test
    @DisplayName("training manager sees removal affordances on trainers (when more than one) and removal and move affordances on members")
    @WithKlabisMockUser(memberId = TRAINER_ID, authorities = {Authority.MEMBERS_READ, Authority.GROUPS_TRAINING})
    void itemsForTrainingManager() throws Exception {
        String body = getGroupBody(Set.of(member(TRAINER_ID), member(SECOND_TRAINER_ID)));

        assertThat(item(body, "trainers", SECOND_TRAINER_ID)).isEqualTo(List.of("link member -> /api/members/" + SECOND_TRAINER_ID, "link self -> " + GROUP + "/trainers/" + SECOND_TRAINER_ID, "template removeTrainer DELETE []"));
        assertThat(item(body, "members", MEMBER_ID)).isEqualTo(List.of("link member -> /api/members/" + MEMBER_ID, "link self -> " + GROUP + "/members/" + MEMBER_ID, "template moveTrainingGroupMember POST " + GROUP + "/members/" + MEMBER_ID + "/move [targetGroupId]", "template removeTrainingGroupMember DELETE []"));
    }

    @Test
    @DisplayName("training manager sees no removal affordance on the only trainer")
    @WithKlabisMockUser(memberId = TRAINER_ID, authorities = {Authority.MEMBERS_READ, Authority.GROUPS_TRAINING})
    void singleTrainerHasNoRemoval() throws Exception {
        String body = getGroupBody(Set.of(member(TRAINER_ID)));

        assertThat(item(body, "trainers", TRAINER_ID)).isEqualTo(List.of("link member -> /api/members/" + TRAINER_ID));
    }

    @Test
    @DisplayName("training manager without MEMBERS:READ loses only the member links")
    @WithKlabisMockUser(memberId = TRAINER_ID, authorities = {Authority.GROUPS_TRAINING})
    void managerWithoutMembersRead() throws Exception {
        String body = getGroupBody(Set.of(member(TRAINER_ID), member(SECOND_TRAINER_ID)));

        assertThat(item(body, "trainers", SECOND_TRAINER_ID)).isEqualTo(List.of("link self -> " + GROUP + "/trainers/" + SECOND_TRAINER_ID, "template removeTrainer DELETE []"));
        assertThat(item(body, "members", MEMBER_ID)).isEqualTo(List.of("link self -> " + GROUP + "/members/" + MEMBER_ID, "template moveTrainingGroupMember POST " + GROUP + "/members/" + MEMBER_ID + "/move [targetGroupId]", "template removeTrainingGroupMember DELETE []"));
    }

    @Test
    @DisplayName("plain group member gets the limited response: trainers with member links only, no members")
    @WithKlabisMockUser(memberId = MEMBER_ID, authorities = {Authority.MEMBERS_READ})
    void limitedResponseForGroupMember() throws Exception {
        String body = getGroupBody(Set.of(member(TRAINER_ID), member(SECOND_TRAINER_ID)), false);

        assertThat(item(body, "trainers", SECOND_TRAINER_ID)).isEqualTo(List.of("link member -> /api/members/" + SECOND_TRAINER_ID));
        assertThat(com.jayway.jsonpath.JsonPath.<java.util.Map<String, Object>>read(body, "$"))
                .doesNotContainKeys("members", "ageRange");
    }

    @Test
    @DisplayName("legal guardian of a trainee gets the trainee's shape: trainer member links, no members, no range, no templates, no collection")
    @WithKlabisMockUser(memberId = GUARDIAN_ID, authorities = {Authority.MEMBERS_READ})
    void limitedResponseForGuardian() throws Exception {
        String body = getGroupBody(Set.of(member(TRAINER_ID), member(SECOND_TRAINER_ID)), false);

        assertThat(item(body, "trainers", SECOND_TRAINER_ID)).isEqualTo(List.of("link member -> /api/members/" + SECOND_TRAINER_ID));
        assertThat(com.jayway.jsonpath.JsonPath.<java.util.Map<String, Object>>read(body, "$"))
                .doesNotContainKeys("members", "ageRange", "_templates");
        assertThat(HalShape.of(body, "$")).isEqualTo(List.of("link self -> " + GROUP));
    }
}
