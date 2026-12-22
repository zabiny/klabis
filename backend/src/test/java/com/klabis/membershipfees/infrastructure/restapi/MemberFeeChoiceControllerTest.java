package com.klabis.membershipfees.infrastructure.restapi;

import com.klabis.common.SelfGrants;
import com.klabis.common.WithKlabisMockUser;
import com.klabis.membershipfees.MembershipFeesWebMvcTest;
import com.klabis.common.users.Authority;
import com.klabis.members.MemberId;
import com.klabis.membershipfees.MembershipFeeGroupId;
import com.klabis.membershipfees.application.FeeYearLifecyclePort;
import com.klabis.membershipfees.domain.VotingClosedException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.hateoas.MediaTypes;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@DisplayName("MemberFeeChoiceController API tests")
@MembershipFeesWebMvcTest
class MemberFeeChoiceControllerTest {

    private static final String MEMBER_ID_STR = "aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa";
    private static final UUID MEMBER_UUID = UUID.fromString(MEMBER_ID_STR);
    private static final String OTHER_MEMBER_ID = "bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb";
    private static final UUID GROUP_UUID = UUID.fromString("cccccccc-cccc-cccc-cccc-cccccccccccc");
    private static final int YEAR = 2026;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private FeeYearLifecyclePort feeYearLifecyclePort;

    @Nested
    @DisplayName("POST /api/members/{memberId}/fee-choice/{year}")
    class ChooseLevelTests {

        @Test
        @DisplayName("should return 204 when choice is successful")
        @WithKlabisMockUser(memberId = MEMBER_ID_STR, selfGrants = SelfGrants.MEMBER)
        void shouldReturn204OnSuccess() throws Exception {
            doNothing().when(feeYearLifecyclePort).chooseFeeLevel(any());

            mockMvc.perform(
                            post("/api/members/{memberId}/fee-choice/{year}", MEMBER_UUID, YEAR)
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("""
                                            {"membershipFeeGroupId": "%s"}
                                            """.formatted(GROUP_UUID)))
                    .andExpect(status().isNoContent());

            verify(feeYearLifecyclePort).chooseFeeLevel(new FeeYearLifecyclePort.ChooseFeeLevel(
                    new MemberId(MEMBER_UUID), new MembershipFeeGroupId(GROUP_UUID), YEAR));
        }

        @Test
        @DisplayName("should return 400 when voting is closed")
        @WithKlabisMockUser(memberId = MEMBER_ID_STR, selfGrants = SelfGrants.MEMBER)
        void shouldReturn400WhenVotingClosed() throws Exception {
            doThrow(new VotingClosedException()).when(feeYearLifecyclePort).chooseFeeLevel(any());

            mockMvc.perform(
                            post("/api/members/{memberId}/fee-choice/{year}", MEMBER_UUID, YEAR)
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("""
                                            {"membershipFeeGroupId": "%s"}
                                            """.formatted(GROUP_UUID)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.type").value("/errors/voting-closed"));
        }

        @Test
        @DisplayName("should return 400 when membershipFeeGroupId is missing")
        @WithKlabisMockUser(memberId = MEMBER_ID_STR, selfGrants = SelfGrants.MEMBER)
        void shouldReturn400WhenGroupIdMissing() throws Exception {
            mockMvc.perform(
                            post("/api/members/{memberId}/fee-choice/{year}", MEMBER_UUID, YEAR)
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("{}"))
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("should return 403 when member acts as another member")
        @WithKlabisMockUser(memberId = OTHER_MEMBER_ID)
        void shouldReturn403WhenOtherMember() throws Exception {
            mockMvc.perform(
                            post("/api/members/{memberId}/fee-choice/{year}", MEMBER_UUID, YEAR)
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("""
                                            {"membershipFeeGroupId": "%s"}
                                            """.formatted(GROUP_UUID)))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("should return 403 choosing for another member even with FINANCE:MANAGE")
        @WithKlabisMockUser(memberId = OTHER_MEMBER_ID, authorities = Authority.FINANCE_MANAGE)
        void shouldReturn403WhenManagerActsAsOtherMember() throws Exception {
            mockMvc.perform(
                            post("/api/members/{memberId}/fee-choice/{year}", MEMBER_UUID, YEAR)
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("""
                                            {"membershipFeeGroupId": "%s"}
                                            """.formatted(GROUP_UUID)))
                    .andExpect(status().isForbidden());
            verifyNoInteractions(feeYearLifecyclePort);
        }
    }

    @Nested
    @DisplayName("DELETE /api/members/{memberId}/fee-choice/{year}")
    class RemoveChoiceTests {

        @Test
        @DisplayName("should return 204 on successful removal")
        @WithKlabisMockUser(memberId = MEMBER_ID_STR, selfGrants = SelfGrants.MEMBER)
        void shouldReturn204OnSuccess() throws Exception {
            doNothing().when(feeYearLifecyclePort).removeFeeChoice(any(), eq(YEAR));

            mockMvc.perform(
                            delete("/api/members/{memberId}/fee-choice/{year}", MEMBER_UUID, YEAR)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isNoContent());

            verify(feeYearLifecyclePort).removeFeeChoice(new MemberId(MEMBER_UUID), YEAR);
        }

        @Test
        @DisplayName("should return 400 when voting is closed")
        @WithKlabisMockUser(memberId = MEMBER_ID_STR, selfGrants = SelfGrants.MEMBER)
        void shouldReturn400WhenVotingClosed() throws Exception {
            doThrow(new VotingClosedException()).when(feeYearLifecyclePort).removeFeeChoice(any(), eq(YEAR));

            mockMvc.perform(
                            delete("/api/members/{memberId}/fee-choice/{year}", MEMBER_UUID, YEAR)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("should return 403 when member acts as another member")
        @WithKlabisMockUser(memberId = OTHER_MEMBER_ID)
        void shouldReturn403WhenOtherMember() throws Exception {
            mockMvc.perform(
                            delete("/api/members/{memberId}/fee-choice/{year}", MEMBER_UUID, YEAR)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("should return 403 removing another member's choice even with FINANCE:MANAGE")
        @WithKlabisMockUser(memberId = OTHER_MEMBER_ID, authorities = Authority.FINANCE_MANAGE)
        void shouldReturn403WhenManagerActsAsOtherMember() throws Exception {
            mockMvc.perform(
                            delete("/api/members/{memberId}/fee-choice/{year}", MEMBER_UUID, YEAR)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isForbidden());
            verifyNoInteractions(feeYearLifecyclePort);
        }
    }
}
