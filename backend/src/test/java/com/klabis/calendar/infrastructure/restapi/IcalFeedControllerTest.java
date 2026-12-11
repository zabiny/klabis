package com.klabis.calendar.infrastructure.restapi;

import com.klabis.CrossModuleTest;
import com.klabis.calendar.application.IcalTokenPort;
import com.klabis.common.FixedApplicationClock;
import com.klabis.common.users.UserId;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.http.MediaType.TEXT_HTML_VALUE;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Integration tests for GET /ical/my-schedule.ics.
 * <p>
 * Uses full Spring Boot context to test the complete flow: token auth filter → controller → iCal renderer.
 * The iCal token is generated via IcalTokenPort and used as the ?token= parameter.
 */
@CrossModuleTest
@DisplayName("IcalFeedController Integration Tests")
class IcalFeedControllerTest {

    private static final UUID USER_UUID = UUID.fromString("cccccccc-cccc-cccc-cccc-cccccccccccc");
    private static final UserId USER_ID = new UserId(USER_UUID);

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private IcalTokenPort icalTokenPort;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private String validRawToken;

    @BeforeEach
    void setUpUserAndToken() {
        jdbcTemplate.execute("DELETE FROM calendar.calendar_feed_token WHERE user_id = 'cccccccc-cccc-cccc-cccc-cccccccccccc'");
        jdbcTemplate.execute("DELETE FROM members.members WHERE id = 'cccccccc-cccc-cccc-cccc-cccccccccccc'");
        jdbcTemplate.execute("DELETE FROM common.users WHERE id = 'cccccccc-cccc-cccc-cccc-cccccccccccc'");
        jdbcTemplate.execute("INSERT INTO common.users (id, user_name, password_hash, account_status, created_at, modified_at, version) " +
                "VALUES ('cccccccc-cccc-cccc-cccc-cccccccccccc', 'ZBM8100', 'hash', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0)");
        jdbcTemplate.execute("INSERT INTO members.members (id, registration_number, first_name, last_name, date_of_birth, nationality, gender, email, phone, street, city, postal_code, country, is_active, created_at, created_by, modified_at, modified_by, version) " +
                "VALUES ('cccccccc-cccc-cccc-cccc-cccccccccccc', 'ZBM8100', 'Test', 'Member', '1990-01-01', 'CZ', 'MALE', 'test@test.cz', '+420111111111', 'Street 1', 'City', '10000', 'CZ', true, CURRENT_TIMESTAMP, 'test', CURRENT_TIMESTAMP, 'test', 0)");
        validRawToken = icalTokenPort.generateOrRotate(USER_ID).rawToken();
    }

    @Nested
    @DisplayName("Authentication")
    class AuthenticationTests {

        @Test
        @DisplayName("valid token → 200 with Content-Type: text/calendar")
        void validToken_returns200WithCalendarContentType() throws Exception {
            mockMvc.perform(get("/ical/my-schedule.ics").param("token", validRawToken))
                    .andExpect(status().isOk())
                    .andExpect(content().contentTypeCompatibleWith("text/calendar"))
                    .andExpect(content().string(containsString("BEGIN:VCALENDAR")))
                    .andExpect(content().string(containsString("END:VCALENDAR")));
        }

        @Test
        @DisplayName("invalid token → 401 Unauthorized")
        void invalidToken_returns401() throws Exception {
            mockMvc.perform(get("/ical/my-schedule.ics").param("token", "thisisaninvalidtoken1234567890"))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("missing token → 401 Unauthorized (falls through to OAuth2, rejects unauthenticated)")
        void missingToken_returns401() throws Exception {
            mockMvc.perform(get("/ical/my-schedule.ics"))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("token param on /api/** → does not bypass OAuth2 (401 without Bearer)")
        void tokenOnApiPath_doesNotBypassOAuth2() throws Exception {
            mockMvc.perform(get("/api/calendar-items").param("token", validRawToken))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("valid token with Accept: */* (browser default) → 200 text/calendar")
        void validToken_withWildcardAccept_returns200() throws Exception {
            // Browsers open iCal subscription URLs with Accept: */* or Accept: text/html.
            // The /{path1}/{path2} SPA route pattern would match /ical/my-schedule.ics —
            // this test verifies the spaFilterChain exclusion keeps /ical/** in the resource-server chain
            // so IcalTokenAuthenticationFilter can authenticate the request.
            mockMvc.perform(get("/ical/my-schedule.ics")
                            .param("token", validRawToken)
                            .header("Accept", "*/*"))
                    .andExpect(status().isOk())
                    .andExpect(content().contentTypeCompatibleWith("text/calendar"));
        }

        @Test
        @DisplayName("invalid token with Accept: text/html → 401, resource-server chain rejects it (not SPA 200)")
        void invalidToken_withTextHtmlAccept_returns401() throws Exception {
            // Before the fix, the SPA chain (Order 4) would claim /ical/my-schedule.ics when
            // Accept: text/html is present (matching /{path1}/{path2}), returning 200 HTML instead
            // of delegating to IcalTokenAuthenticationFilter. After the fix, the invalid token
            // must reach the resource-server chain and be rejected with 401.
            mockMvc.perform(get("/ical/my-schedule.ics")
                            .param("token", "thisisaninvalidtoken1234567890")
                            .header("Accept", TEXT_HTML_VALUE))
                    .andExpect(status().isUnauthorized());
        }
    }

    @Nested
    @DisplayName("Response")
    class ResponseTests {

        @Test
        @DisplayName("Cache-Control header → max-age=600, public, no-transform")
        void response_includesCacheControlHeader() throws Exception {
            mockMvc.perform(get("/ical/my-schedule.ics").param("token", validRawToken))
                    .andExpect(status().isOk())
                    .andExpect(header().string("Cache-Control", containsString("max-age=600")))
                    .andExpect(header().string("Cache-Control", containsString("public")))
                    .andExpect(header().string("Cache-Control", containsString("no-transform")));
        }

        @Test
        @DisplayName("user with empty schedule → 200 with empty calendar (no VEVENTs)")
        void emptySchedule_returns200WithEmptyCalendar() throws Exception {
            String body = mockMvc.perform(get("/ical/my-schedule.ics").param("token", validRawToken))
                    .andExpect(status().isOk())
                    .andReturn().getResponse().getContentAsString();

            assertThat(body).contains("BEGIN:VCALENDAR");
            assertThat(body).contains("END:VCALENDAR");
            assertThat(body).doesNotContain("BEGIN:VEVENT");
        }
    }

    @Nested
    @DisplayName("Feed content with events")
    class WithEventsTests {

        @BeforeEach
        void insertEvents() {
            jdbcTemplate.execute("DELETE FROM events.event_registrations WHERE member_id = 'cccccccc-cccc-cccc-cccc-cccccccccccc'");
            jdbcTemplate.execute("DELETE FROM events.events WHERE id IN ('ffffffff-ffff-ffff-ffff-ffffffffffff', 'dddddddd-dddd-dddd-dddd-dddddddddddd')");
            // Coordinator event (2 months from now, within the 12-month future window)
            jdbcTemplate.execute("INSERT INTO events.events (id, name, event_date, location, organizer, status, created_at, created_by, modified_at, modified_by, version) " +
                    "VALUES ('ffffffff-ffff-ffff-ffff-ffffffffffff', 'Koordinovaná akce', DATEADD(MONTH, 2, CURRENT_DATE), 'Praha', 'ZBM', 'ACTIVE', CURRENT_TIMESTAMP, 'system', CURRENT_TIMESTAMP, 'system', 0)");
            jdbcTemplate.execute("INSERT INTO events.event_coordinators (event_id, member_id, position) " +
                    "VALUES ('ffffffff-ffff-ffff-ffff-ffffffffffff', 'cccccccc-cccc-cccc-cccc-cccccccccccc', 0)");
            // Cancelled event with registration (3 months from now, within the 12-month future window)
            jdbcTemplate.execute("INSERT INTO events.events (id, name, event_date, location, organizer, status, created_at, created_by, modified_at, modified_by, version) " +
                    "VALUES ('dddddddd-dddd-dddd-dddd-dddddddddddd', 'Zrušená akce', DATEADD(MONTH, 3, CURRENT_DATE), 'Brno', 'ZBM', 'CANCELLED', CURRENT_TIMESTAMP, 'system', CURRENT_TIMESTAMP, 'system', 0)");
            jdbcTemplate.execute("INSERT INTO events.event_registrations (id, event_id, member_id, si_card_number) " +
                    "VALUES ('11111111-1111-1111-1111-111111111111', 'dddddddd-dddd-dddd-dddd-dddddddddddd', 'cccccccc-cccc-cccc-cccc-cccccccccccc', '0000000')");
        }

        @AfterEach
        void deleteEvents() {
            jdbcTemplate.execute("DELETE FROM events.event_registrations WHERE id = '11111111-1111-1111-1111-111111111111'");
            jdbcTemplate.execute("DELETE FROM events.events WHERE id IN ('ffffffff-ffff-ffff-ffff-ffffffffffff', 'dddddddd-dddd-dddd-dddd-dddddddddddd')");
        }

        @Test
        @DisplayName("coordinator event → VEVENT with Role: koordinátor in DESCRIPTION")
        void coordinatorEvent_appearsWithCoordinatorRoleInDescription() throws Exception {
            String body = mockMvc.perform(get("/ical/my-schedule.ics").param("token", validRawToken))
                    .andExpect(status().isOk())
                    .andReturn().getResponse().getContentAsString();

            assertThat(body).contains("BEGIN:VEVENT");
            assertThat(body).contains("Koordinovaná akce");
            assertThat(body).contains("Role: koordinátor");
        }

        @Test
        @DisplayName("cancelled event with registration → STATUS:CANCELLED in VEVENT")
        void cancelledEvent_hasStatusCancelledInVEvent() throws Exception {
            String body = mockMvc.perform(get("/ical/my-schedule.ics").param("token", validRawToken))
                    .andExpect(status().isOk())
                    .andReturn().getResponse().getContentAsString();

            assertThat(body).contains("Zrušená akce");
            assertThat(body).contains("STATUS:CANCELLED");
        }

        @Test
        @DisplayName("schedule window comes from the injected clock (fixed 2099 excludes real-dated events)")
        @FixedApplicationClock("2099-01-01T00:00:00Z")
        void scheduleWindow_usesInjectedClock() throws Exception {
            String body = mockMvc.perform(get("/ical/my-schedule.ics").param("token", validRawToken))
                    .andExpect(status().isOk())
                    .andReturn().getResponse().getContentAsString();

            assertThat(body).doesNotContain("BEGIN:VEVENT");
        }
    }
}
