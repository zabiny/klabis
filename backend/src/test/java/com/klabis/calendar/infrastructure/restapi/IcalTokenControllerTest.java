package com.klabis.calendar.infrastructure.restapi;

import com.klabis.calendar.CalendarWebMvcTest;
import com.klabis.calendar.application.IcalTokenPort;
import com.klabis.common.security.JwtParams;
import com.klabis.common.users.UserId;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.hateoas.MediaTypes;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static com.klabis.common.security.KlabisMvcRequestBuilders.klabisAuthentication;
import static org.hamcrest.Matchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@DisplayName("IcalTokenController API tests")
@CalendarWebMvcTest
class IcalTokenControllerTest {

    private static final UserId USER_ID = new UserId(UUID.fromString("bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb"));
    private static final Instant LAST_SET_AT = Instant.parse("2026-03-01T10:00:00Z");

    private final JwtParams userAuth = JwtParams.jwtTokenParams("ZBM8200", USER_ID);

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private IcalTokenPort icalTokenPort;

    @Nested
    @DisplayName("GET /api/me/ical-token")
    class GetTokenStateTests {

        @Test
        @DisplayName("no token yet → 200 with url=null and no lastSetAt")
        void noToken_returnsNullUrl() throws Exception {
            when(icalTokenPort.getTokenState(USER_ID)).thenReturn(Optional.empty());

            mockMvc.perform(get("/api/me/ical-token")
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                            .with(klabisAuthentication(userAuth)))
                    .andExpect(status().isOk())
                    .andExpect(content().contentTypeCompatibleWith(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(jsonPath("$.url").doesNotExist())
                    .andExpect(jsonPath("$.lastSetAt").doesNotExist())
                    .andExpect(jsonPath("$._links.self.href").exists());
        }

        @Test
        @DisplayName("token exists → 200 with masked url and lastSetAt, without any part of the token")
        void tokenExists_returnsMaskedUrlAndLastSetAt() throws Exception {
            when(icalTokenPort.getTokenState(USER_ID))
                    .thenReturn(Optional.of(new IcalTokenPort.TokenState("lookup12", LAST_SET_AT)));

            mockMvc.perform(get("/api/me/ical-token")
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                            .with(klabisAuthentication(userAuth)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.url", containsString("/ical/my-schedule.ics?token=••••")))
                    .andExpect(jsonPath("$.lastSetAt").value(LAST_SET_AT.toString()))
                    .andExpect(jsonPath("$._links.self.href").exists())
                    .andExpect(content().string(not(containsString("lookup12"))));
        }

        @Test
        @DisplayName("response includes regenerate affordance on self link")
        void response_includesRegenerateAffordance() throws Exception {
            when(icalTokenPort.getTokenState(USER_ID)).thenReturn(Optional.empty());

            mockMvc.perform(get("/api/me/ical-token")
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                            .with(klabisAuthentication(userAuth)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._templates.generateToken.method", equalToIgnoringCase("POST")));
        }

        @Test
        @DisplayName("unauthenticated request → 401")
        void unauthenticated_returns401() throws Exception {
            mockMvc.perform(get("/api/me/ical-token"))
                    .andExpect(status().isUnauthorized());
        }
    }

    @Nested
    @DisplayName("POST /api/me/ical-token")
    class GenerateTokenTests {

        @Test
        @DisplayName("returns the full subscribe URL with the raw token once")
        void post_returnsFullUrlWithRawToken() throws Exception {
            when(icalTokenPort.generateOrRotate(USER_ID))
                    .thenReturn(new IcalTokenPort.GenerateResult("new-raw-token", LAST_SET_AT));

            mockMvc.perform(post("/api/me/ical-token")
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                            .with(klabisAuthentication(userAuth)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.url", endsWith("/ical/my-schedule.ics?token=new-raw-token")))
                    .andExpect(jsonPath("$.lastSetAt").value(LAST_SET_AT.toString()))
                    .andExpect(jsonPath("$._links.self.href").exists());
        }

        @Test
        @DisplayName("unauthenticated POST → 401")
        void unauthenticated_returns401() throws Exception {
            mockMvc.perform(post("/api/me/ical-token"))
                    .andExpect(status().isUnauthorized());
        }
    }
}
