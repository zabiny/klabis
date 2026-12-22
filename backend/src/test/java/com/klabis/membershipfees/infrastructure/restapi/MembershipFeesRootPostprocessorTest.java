package com.klabis.membershipfees.infrastructure.restapi;

import com.klabis.common.WithKlabisMockUser;
import com.klabis.common.users.Authority;
import com.klabis.membershipfees.MembershipFeesWebMvcTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.hateoas.MediaTypes;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.endsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@DisplayName("Root link to membership fees")
@MembershipFeesWebMvcTest
class MembershipFeesRootPostprocessorTest {

    private static final String MEMBER_ID = "bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb";

    @Autowired
    private MockMvc mockMvc;

    @Test
    @DisplayName("is offered to a viewer with FINANCE:MANAGE")
    @WithKlabisMockUser(memberId = MEMBER_ID, authorities = {Authority.FINANCE_MANAGE})
    void offeredToFinanceManager() throws Exception {
        mockMvc.perform(get("/api").accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$._links.membership-fees.href").value(endsWith("/api/membership-fee-types")));
    }

    @Test
    @DisplayName("is not offered to a viewer with MEMBERS:READ only")
    @WithKlabisMockUser(memberId = MEMBER_ID, authorities = {Authority.MEMBERS_READ})
    void notOfferedToMemberReader() throws Exception {
        mockMvc.perform(get("/api").accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$._links.membership-fees").doesNotExist());
    }

    @Test
    @DisplayName("is not offered to a member administrator without FINANCE:MANAGE")
    @WithKlabisMockUser(memberId = MEMBER_ID, authorities = {Authority.MEMBERS_MANAGE})
    void notOfferedToMemberAdministrator() throws Exception {
        mockMvc.perform(get("/api").accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$._links.membership-fees").doesNotExist());
    }
}
