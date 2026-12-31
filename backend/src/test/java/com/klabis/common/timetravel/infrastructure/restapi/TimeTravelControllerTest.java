package com.klabis.common.timetravel.infrastructure.restapi;

import org.junit.jupiter.api.Named;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import java.util.stream.Stream;
import com.klabis.common.WithKlabisMockUser;
import com.klabis.common.CommonWebMvcMockitoBeans;
import com.klabis.common.KlabisWebMvcSliceConfiguration;
import com.klabis.common.timetravel.application.TimeTravel;
import com.klabis.common.timetravel.application.TimeTravelNotActiveException;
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
import com.klabis.CommonSliceTest;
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
@CommonSliceTest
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
        @WithKlabisMockUser
        @DisplayName("reports active to every user while time travels")
        void shouldReportActiveWhileTravelling() throws Exception {
            when(timeTravel.currentState()).thenReturn(new TimeTravelState(THREE_DAYS_AHEAD, threeDays()));

            mockMvc.perform(get("/api/time-travel").accept(MediaTypes.HAL_FORMS_JSON))
                    .andExpect(jsonPath("$.active").value(true));
        }

        @Test
        @WithKlabisMockUser(authorities = Authority.SYSTEM_ADMINISTRATOR)
        @DisplayName("offers resetTime to the system administrator while active")
        void shouldOfferResetWhileActive() throws Exception {
            when(timeTravel.currentState()).thenReturn(new TimeTravelState(THREE_DAYS_AHEAD, threeDays()));

            mockMvc.perform(get("/api/time-travel").accept(MediaTypes.HAL_FORMS_JSON))
                    .andExpect(jsonPath("$._templates.resetTime.method").value("POST"))
                    .andExpect(jsonPath("$._templates.resetTime.target").value(endsWith("/api/time-travel/reset")));
        }

        @Test
        @WithKlabisMockUser
        @DisplayName("does not offer resetTime to an ordinary user")
        void shouldNotOfferResetToOrdinaryUser() throws Exception {
            when(timeTravel.currentState()).thenReturn(new TimeTravelState(THREE_DAYS_AHEAD, threeDays()));

            mockMvc.perform(get("/api/time-travel").accept(MediaTypes.HAL_FORMS_JSON))
                    .andExpect(jsonPath("$._templates.resetTime").doesNotExist());
        }

        @Test
        @WithKlabisMockUser(authorities = Authority.SYSTEM_ADMINISTRATOR)
        @DisplayName("does not offer resetTime on real time and reports active false")
        void shouldNotOfferResetOnRealTime() throws Exception {
            when(timeTravel.currentState()).thenReturn(new TimeTravelState(THREE_DAYS_AHEAD, TimeOffset.none()));

            mockMvc.perform(get("/api/time-travel").accept(MediaTypes.HAL_FORMS_JSON))
                    .andExpect(jsonPath("$.active").value(false))
                    .andExpect(jsonPath("$._templates.resetTime").doesNotExist())
                    .andExpect(jsonPath("$._templates.advanceTime").exists());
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

    }

    @Nested
    @DisplayName("POST /api/time-travel/reset")
    class Reset {

        @Test
        @WithKlabisMockUser(authorities = Authority.SYSTEM_ADMINISTRATOR)
        @DisplayName("returns real time with zero offset and inactive state")
        void shouldResetAndReturnInactiveState() throws Exception {
            when(timeTravel.reset())
                    .thenReturn(new TimeTravelState(Instant.parse("2026-03-14T10:30:00Z"), TimeOffset.none()));

            mockMvc.perform(post("/api/time-travel/reset").accept(MediaTypes.HAL_FORMS_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.offset").value("P0D"))
                    .andExpect(jsonPath("$.active").value(false))
                    .andExpect(jsonPath("$._templates.resetTime").doesNotExist());
        }


        @Test
        @WithKlabisMockUser(authorities = Authority.SYSTEM_ADMINISTRATOR)
        @DisplayName("answers 409 when time travel is not active")
        void shouldAnswerConflictWhenNotActive() throws Exception {
            when(timeTravel.reset()).thenThrow(new TimeTravelNotActiveException());

            mockMvc.perform(post("/api/time-travel/reset").accept(MediaTypes.HAL_FORMS_JSON))
                    .andExpect(status().isConflict());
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

    static Stream<Arguments> administratorEndpoints() {
        return Stream.of(
                Arguments.of(Named.of("advance", post("/api/time-travel"))),
                Arguments.of(Named.of("reset", post("/api/time-travel/reset"))));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("administratorEndpoints")
    @WithKlabisMockUser(authorities = Authority.MEMBERS_MANAGE)
    @DisplayName("is forbidden for a user who is not the system administrator")
    void shouldRejectNonAdministrator(MockHttpServletRequestBuilder request) throws Exception {
        mockMvc.perform(request.accept(MediaTypes.HAL_FORMS_JSON))
                .andExpect(status().isForbidden());

        verify(timeTravel, never()).advanceOneDay();
        verify(timeTravel, never()).reset();
    }
}
