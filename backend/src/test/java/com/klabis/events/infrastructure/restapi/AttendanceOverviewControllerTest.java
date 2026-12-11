package com.klabis.events.infrastructure.restapi;

import com.klabis.common.TargetGrant;
import com.klabis.common.WithKlabisMockUser;
import com.klabis.common.authorization.TargetType;
import com.klabis.common.users.Authority;
import com.klabis.events.EventsWebMvcTest;
import com.klabis.events.application.AttendanceOverviewQuery;
import com.klabis.members.MemberId;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.hateoas.MediaTypes;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@DisplayName("Attendance overview API")
@EventsWebMvcTest
class AttendanceOverviewControllerTest {

    private static final String MEMBER_ID = "11111111-1111-1111-1111-111111111111";
    private static final String CHILD_ID = "22222222-2222-2222-2222-222222222222";

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private AttendanceOverviewQuery attendanceOverviewQuery;

    private void stubRows() {
        when(attendanceOverviewQuery.forYear(new AttendanceOverviewQuery.Criteria(2026))).thenReturn(List.of(
                new AttendanceOverviewQuery.Row(new MemberId(UUID.fromString(MEMBER_ID)), "Jan", "Novák", "ZBM0001", 2, 1, 1)));
    }

    @Nested
    @DisplayName("GET /api/attendance-overview")
    class GetOverview {

        @Test
        @DisplayName("finance manager gets the rows of the requested year")
        @WithKlabisMockUser(authorities = {Authority.FINANCE_MANAGE})
        void financeManagerGetsRows() throws Exception {
            stubRows();

            mockMvc.perform(get("/api/attendance-overview").param("year", "2026")
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._embedded.attendanceOverview[0].memberId").value(MEMBER_ID))
                    .andExpect(jsonPath("$._embedded.attendanceOverview[0].firstName").value("Jan"))
                    .andExpect(jsonPath("$._embedded.attendanceOverview[0].lastName").value("Novák"))
                    .andExpect(jsonPath("$._embedded.attendanceOverview[0].registrationNumber").value("ZBM0001"))
                    .andExpect(jsonPath("$._embedded.attendanceOverview[0].attended").value(2))
                    .andExpect(jsonPath("$._embedded.attendanceOverview[0].excused").value(1))
                    .andExpect(jsonPath("$._embedded.attendanceOverview[0].absent").value(1));
        }

        @Test
        @DisplayName("registrations manager gets the rows")
        @WithKlabisMockUser(authorities = {Authority.EVENTS_REGISTER_MEMBER})
        void registrationsManagerGetsRows() throws Exception {
            stubRows();

            mockMvc.perform(get("/api/attendance-overview").param("year", "2026")
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._embedded.attendanceOverview[0].attended").value(2));
        }

        @Test
        @DisplayName("event manager without the other authorities is refused")
        @WithKlabisMockUser(authorities = {Authority.EVENTS_MANAGE})
        void eventManagerRefused() throws Exception {
            mockMvc.perform(get("/api/attendance-overview").accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("guardian holding EVENTS:REGISTER_MEMBER over a child is refused")
        @WithKlabisMockUser(memberId = MEMBER_ID, targetGrants = @TargetGrant(authority = Authority.EVENTS_REGISTER_MEMBER, type = TargetType.MEMBER, ids = CHILD_ID))
        void guardianRefused() throws Exception {
            mockMvc.perform(get("/api/attendance-overview").accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isForbidden());
        }
    }

    @Nested
    @DisplayName("GET /api - attendanceOverview link")
    class RootLink {

        @Test
        @DisplayName("offered to the finance manager")
        @WithKlabisMockUser(authorities = {Authority.FINANCE_MANAGE})
        void offeredToFinanceManager() throws Exception {
            mockMvc.perform(get("/api").accept(MediaTypes.HAL_JSON_VALUE))
                    .andExpect(jsonPath("$._links.attendanceOverview.href", containsString("/api/attendance-overview")));
        }

        @Test
        @DisplayName("offered to the registrations manager")
        @WithKlabisMockUser(authorities = {Authority.EVENTS_REGISTER_MEMBER})
        void offeredToRegistrationsManager() throws Exception {
            mockMvc.perform(get("/api").accept(MediaTypes.HAL_JSON_VALUE))
                    .andExpect(jsonPath("$._links.attendanceOverview.href", containsString("/api/attendance-overview")));
        }

        @Test
        @DisplayName("not offered to an event manager")
        @WithKlabisMockUser(authorities = {Authority.EVENTS_MANAGE})
        void notOfferedToEventManager() throws Exception {
            mockMvc.perform(get("/api").accept(MediaTypes.HAL_JSON_VALUE))
                    .andExpect(jsonPath("$._links.attendanceOverview").doesNotExist());
        }

        @Test
        @DisplayName("not offered to a guardian holding EVENTS:REGISTER_MEMBER over a child")
        @WithKlabisMockUser(memberId = MEMBER_ID, targetGrants = @TargetGrant(authority = Authority.EVENTS_REGISTER_MEMBER, type = TargetType.MEMBER, ids = CHILD_ID))
        void notOfferedToGuardian() throws Exception {
            mockMvc.perform(get("/api").accept(MediaTypes.HAL_JSON_VALUE))
                    .andExpect(jsonPath("$._links.attendanceOverview").doesNotExist());
        }
    }
}
