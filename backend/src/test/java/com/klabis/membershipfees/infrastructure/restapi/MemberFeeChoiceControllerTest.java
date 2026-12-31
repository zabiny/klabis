package com.klabis.membershipfees.infrastructure.restapi;

import com.klabis.common.security.JwtParams;
import com.klabis.common.security.KlabisAuthenticationFactory;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import java.util.stream.Stream;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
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

    }

    static Stream<Arguments> choiceRequestsForAnotherMember() {
        var choose = Named.of("choose", post("/api/members/{memberId}/fee-choice/{year}", MEMBER_UUID, YEAR)
                .contentType("application/json")
                .content("""
                        {"membershipFeeGroupId": "%s"}
                        """.formatted(GROUP_UUID)));
        var withdraw = Named.of("withdraw", delete("/api/members/{memberId}/fee-choice/{year}", MEMBER_UUID, YEAR));
        Authority[] none = {};
        Authority[] financeManager = {Authority.FINANCE_MANAGE};
        return Stream.of(
                Arguments.of(choose, none),
                Arguments.of(choose, financeManager),
                Arguments.of(withdraw, none),
                Arguments.of(withdraw, financeManager));
    }

    @ParameterizedTest(name = "{0} with authorities {1}")
    @MethodSource("choiceRequestsForAnotherMember")
    @DisplayName("should return 403 when acting as another member")
    void shouldReturn403ForAnotherMember(MockHttpServletRequestBuilder request, Authority[] authorities) throws Exception {
        UUID caller = UUID.fromString(OTHER_MEMBER_ID);

        mockMvc.perform(request
                        .with(authentication(KlabisAuthenticationFactory.createAuthenticationToken(
                                JwtParams.jwtTokenParams("ZBM8001", caller)
                                        .withMemberId(caller)
                                        .withAuthorities(authorities))))
                        .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                .andExpect(status().isForbidden());

        verifyNoInteractions(feeYearLifecyclePort);
    }
}
