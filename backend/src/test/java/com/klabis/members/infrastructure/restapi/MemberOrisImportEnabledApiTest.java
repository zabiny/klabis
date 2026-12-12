package com.klabis.members.infrastructure.restapi;

import com.klabis.common.WithKlabisMockUser;
import com.klabis.common.settings.OrisClubKeyManagementPort;
import com.klabis.common.users.Authority;
import com.klabis.members.MembersWebMvcTest;
import com.klabis.members.application.MemberDiscoveryPort;
import com.klabis.members.application.MemberListQuery;
import com.klabis.members.application.MemberViewPort;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import com.klabis.common.security.JwtParams;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageImpl;
import org.springframework.hateoas.MediaTypes;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

import static com.klabis.common.security.KlabisMvcRequestBuilders.klabisAuthentication;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * ORIS-enabled variant: {@link MemberDiscoveryPort} exists only under the {@code oris} profile, so the mock is
 * declared here (own Spring context) while the "disabled" behaviour is covered by
 * {@code MemberOrisImportDisabledApiTest} in the shared context.
 */
@MembersWebMvcTest
@MockitoBean(types = MemberDiscoveryPort.class)
class MemberOrisImportEnabledApiTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private MemberViewPort memberViewPort;

    @Autowired
    private MemberDiscoveryPort memberDiscoveryPort;

    @Autowired
    private OrisClubKeyManagementPort orisClubKeyManagementPort;

    @Nested
    @DisplayName("POST /api/members/oris-import")
    class ImportFromOrisTests {

        @Test
        @DisplayName("SYNC:MANAGE holder -> runs the same discovery job, 204")
        @WithKlabisMockUser(authorities = Authority.SYNC_MANAGE)
        void runsTheSameDiscoveryJob() throws Exception {
            mockMvc.perform(post("/api/members/oris-import").accept(MediaTypes.HAL_FORMS_JSON))
                    .andExpect(status().isNoContent());

            Mockito.verify(memberDiscoveryPort).discoverNewMembers();
        }

        @Test
        @DisplayName("user without SYNC:MANAGE -> 403, job never invoked")
        @WithKlabisMockUser(authorities = Authority.MEMBERS_MANAGE)
        void withoutSyncManageAuthority_returns403() throws Exception {
            mockMvc.perform(post("/api/members/oris-import").accept(MediaTypes.HAL_FORMS_JSON))
                    .andExpect(status().isForbidden());

            Mockito.verify(memberDiscoveryPort, Mockito.times(0)).discoverNewMembers();
        }
    }

    @Nested
    @DisplayName("importFromOris affordance on GET /api/members")
    class ImportFromOrisAffordanceTests {

        private void givenEmptyMemberList() {
            when(memberViewPort.listMembers(any(MemberListQuery.class), any(org.springframework.data.domain.Pageable.class)))
                    .thenReturn(new PageImpl<>(List.of()));
        }

        static Stream<Arguments> authorityAndKey() {
            return Stream.of(
                    argumentSet("SYNC:MANAGE and club key held", Authority.SYNC_MANAGE, true, true),
                    argumentSet("SYNC:MANAGE held, no club key", Authority.SYNC_MANAGE, false, false),
                    argumentSet("club key held, no SYNC:MANAGE", Authority.MEMBERS_READ, true, false),
                    argumentSet("neither SYNC:MANAGE nor club key", Authority.MEMBERS_READ, false, false));
        }

        @ParameterizedTest
        @MethodSource("authorityAndKey")
        void importFromOrisAffordanceFollowsAuthorityAndKey(Authority extra, boolean keySet, boolean expectedPresent)
                throws Exception {
            givenEmptyMemberList();
            when(orisClubKeyManagementPort.isSet()).thenReturn(keySet);

            var result = mockMvc.perform(get("/api/members").accept(MediaTypes.HAL_FORMS_JSON)
                            .with(klabisAuthentication(JwtParams.jwtTokenParams("ZBM0102", UUID.randomUUID())
                                    .withAuthorities(Authority.MEMBERS_READ, extra))))
                    .andExpect(status().isOk());

            if (expectedPresent) {
                result.andExpect(jsonPath("$._templates.importFromOris.method").value("POST"));
            } else {
                result.andExpect(jsonPath("$._templates.importFromOris").doesNotExist());
            }
        }
    }
}
