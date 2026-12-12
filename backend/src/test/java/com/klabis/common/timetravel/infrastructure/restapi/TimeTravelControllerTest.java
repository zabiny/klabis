package com.klabis.common.timetravel.infrastructure.restapi;

import com.klabis.common.WithKlabisMockUser;
import com.klabis.common.CommonWebMvcMockitoBeans;
import com.klabis.common.KlabisWebMvcSliceConfiguration;
import com.klabis.common.timetravel.application.TimeTravel;
import com.klabis.common.timetravel.application.TimeTravelState;
import com.klabis.common.timetravel.domain.TimeOffset;
import com.klabis.common.users.Authority;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.hateoas.MediaTypes;
import org.springframework.modulith.test.ApplicationModuleTest;
import org.springframework.modulith.test.ModuleSlicing;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;

import static org.hamcrest.Matchers.endsWith;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest
@ModuleSlicing(module = "common", mode = ApplicationModuleTest.BootstrapMode.STANDALONE, verifyAutomatically = false)
@ActiveProfiles({"test", "time-travel"})
@Import(KlabisWebMvcSliceConfiguration.class)
@CommonWebMvcMockitoBeans
@MockitoBean(types = TimeTravel.class)
@DisplayName("TimeTravelController")
class TimeTravelControllerTest {

    private static final Instant THREE_DAYS_AHEAD = Instant.parse("2026-03-17T10:30:00Z");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TimeTravel timeTravel;

    private TimeOffset threeDays() {
        return new TimeOffset(3);
    }

    @Nested
    @DisplayName("GET /api/time-travel")
    class GetState {

        @Test
        @WithKlabisMockUser
        @DisplayName("any authenticated user reads the application time and offset, without the advance action")
        void shouldReturnStateWithoutAdvanceActionForOrdinaryUser() throws Exception {
            when(timeTravel.currentState()).thenReturn(new TimeTravelState(THREE_DAYS_AHEAD, threeDays()));

            mockMvc.perform(get("/api/time-travel").accept(MediaTypes.HAL_FORMS_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.applicationTime").value("2026-03-17T10:30:00Z"))
                    .andExpect(jsonPath("$.offset").value("P3D"))
                    .andExpect(jsonPath("$._links.self.href").value(endsWith("/api/time-travel")))
                    .andExpect(jsonPath("$._templates.advanceTime").doesNotExist());
        }

        @Test
        @WithKlabisMockUser(authorities = Authority.SYSTEM_ADMINISTRATOR)
        @DisplayName("the system administrator is offered the advanceTime action")
        void shouldOfferAdvanceTimeToSystemAdministrator() throws Exception {
            when(timeTravel.currentState()).thenReturn(new TimeTravelState(THREE_DAYS_AHEAD, threeDays()));

            mockMvc.perform(get("/api/time-travel").accept(MediaTypes.HAL_FORMS_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._templates.advanceTime.method").value("POST"));
        }

        @Test
        @DisplayName("is unauthorized without authentication")
        void shouldRejectUnauthenticated() throws Exception {
            mockMvc.perform(get("/api/time-travel").accept(MediaTypes.HAL_FORMS_JSON))
                    .andExpect(status().isUnauthorized());
        }
    }

    @Nested
    @DisplayName("POST /api/time-travel")
    class Advance {

        @Test
        @WithKlabisMockUser(authorities = Authority.SYSTEM_ADMINISTRATOR)
        @DisplayName("moves time one day forward and returns the new time and offset")
        void shouldAdvanceAndReturnNewState() throws Exception {
            TimeOffset oneDay = new TimeOffset(1);
            when(timeTravel.advanceOneDay())
                    .thenReturn(new TimeTravelState(Instant.parse("2026-03-15T10:30:00Z"), oneDay));

            mockMvc.perform(post("/api/time-travel").accept(MediaTypes.HAL_FORMS_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.applicationTime").value("2026-03-15T10:30:00Z"))
                    .andExpect(jsonPath("$.offset").value("P1D"))
                    .andExpect(jsonPath("$._links.self.href").value(endsWith("/api/time-travel")))
                    .andExpect(jsonPath("$._templates.advanceTime").exists());
        }

        @Test
        @WithKlabisMockUser(authorities = Authority.MEMBERS_MANAGE)
        @DisplayName("is forbidden for a user who is not the system administrator")
        void shouldRejectNonAdministrator() throws Exception {
            mockMvc.perform(post("/api/time-travel").accept(MediaTypes.HAL_FORMS_JSON))
                    .andExpect(status().isForbidden());

            verify(timeTravel, never()).advanceOneDay();
        }
    }

    @Nested
    @DisplayName("GET /api (root)")
    class RootLink {

        @Test
        @WithKlabisMockUser
        @DisplayName("links the time-travel resource for every authenticated user")
        void shouldLinkTimeTravel() throws Exception {
            mockMvc.perform(get("/api").accept(MediaTypes.HAL_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._links.timeTravel.href").value(endsWith("/api/time-travel")));
        }
    }
}
