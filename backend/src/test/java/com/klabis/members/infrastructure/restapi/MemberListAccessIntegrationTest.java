package com.klabis.members.infrastructure.restapi;

import com.klabis.CleanupTestData;
import com.klabis.TestApplicationConfiguration;
import com.klabis.common.security.JwtParams;
import com.klabis.common.security.KlabisAuthenticationFactory;
import com.klabis.common.users.Authority;
import com.klabis.common.users.UserId;
import com.klabis.members.AccessTestFixture;
import com.klabis.members.domain.Member;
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
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.util.UUID;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({TestApplicationConfiguration.class, AccessTestFixture.class})
@CleanupTestData
@DisplayName("Member list filter access - full-stack integration")
class MemberListAccessIntegrationTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private AccessTestFixture fixture;

    private Member listed;

    @BeforeEach
    void setUp() {
        listed = fixture.adult("Listed");
    }

    private ResultActions listWithStatus(String status, RequestPostProcessor user) throws Exception {
        return mockMvc.perform(get("/api/members").param("status", status).param("size", "100")
                .with(user).accept(MediaTypes.HAL_FORMS_JSON_VALUE)).andExpect(status().isOk());
    }

    private String listedItem() {
        return "$._embedded.memberSummaryResponseList[?(@.id=='%s')]".formatted(listed.getId().uuid());
    }

    private static RequestPostProcessor callerWith(Authority... authorities) {
        return authentication(KlabisAuthenticationFactory.createAuthenticationToken(
                JwtParams.jwtTokenParams("CALLER", new UserId(UUID.randomUUID())).withAuthorities(authorities)));
    }

    @Test
    @DisplayName("caller without MEMBERS:MANAGE asking for inactive members is silently shown active members")
    void regularCallerIsForcedToActive() throws Exception {
        listWithStatus("INACTIVE", callerWith(Authority.MEMBERS_READ))
                .andExpect(jsonPath(listedItem()).isNotEmpty());
    }

    @Test
    @DisplayName("caller with MEMBERS:MANAGE asking for inactive members does not get active ones")
    void managerGetsRequestedStatus() throws Exception {
        listWithStatus("INACTIVE", callerWith(Authority.MEMBERS_READ, Authority.MEMBERS_MANAGE))
                .andExpect(jsonPath(listedItem()).doesNotExist());
    }
}
