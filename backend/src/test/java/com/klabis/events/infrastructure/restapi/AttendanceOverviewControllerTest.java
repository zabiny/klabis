package com.klabis.events.infrastructure.restapi;

import com.klabis.common.TargetGrant;
import com.klabis.common.WithKlabisMockUser;
import com.klabis.common.authorization.TargetType;
import com.klabis.common.users.Authority;
import com.klabis.events.EventsWebMvcTest;
import com.klabis.events.application.AttendanceOverviewQuery;
import com.klabis.events.application.EventTypeManagementPort;
import com.klabis.events.domain.EventType;
import com.klabis.groups.traininggroup.application.TrainingGroupOfMembers;
import com.klabis.events.EventTypeId;
import com.klabis.groups.traininggroup.TrainingGroupId;
import com.klabis.members.MemberId;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.hateoas.MediaTypes;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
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
    @Autowired
    private EventTypeManagementPort eventTypeManagementPort;
    @Autowired
    private TrainingGroupOfMembers trainingGroupOfMembers;

    private static AttendanceOverviewQuery.Result result(List<AttendanceOverviewQuery.Row> rows) {
        return new AttendanceOverviewQuery.Result(2026, rows);
    }

    private void stubRows() {
        when(attendanceOverviewQuery.forYear(new AttendanceOverviewQuery.Criteria(2026, null, null, null))).thenReturn(result(List.of(
                new AttendanceOverviewQuery.Row(new MemberId(UUID.fromString(MEMBER_ID)), "Jan", "Novák", "ZBM0001", 2, 1, 1))));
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

        @ParameterizedTest
        @ValueSource(strings = {"1999", "2101", "1000000000"})
        @DisplayName("year outside 2000..2100 is a bad request")
        @WithKlabisMockUser(authorities = {Authority.FINANCE_MANAGE})
        void yearOutOfRangeRejected(String year) throws Exception {
            mockMvc.perform(get("/api/attendance-overview").param("year", year)
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isBadRequest());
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
    @DisplayName("filters, sorting and options")
    class FiltersAndOptions {

        private static final String TYPE_ID = "33333333-3333-3333-3333-333333333333";
        private static final String GROUP_ID = "44444444-4444-4444-4444-444444444444";

        @Test
        @DisplayName("passes filters and sort to the query")
        @WithKlabisMockUser(authorities = {Authority.FINANCE_MANAGE})
        void passesCriteria() throws Exception {
            var criteria = new AttendanceOverviewQuery.Criteria(2026, new EventTypeId(UUID.fromString(TYPE_ID)),
                    new TrainingGroupId(UUID.fromString(GROUP_ID)),
                    new AttendanceOverviewQuery.Order(AttendanceOverviewQuery.Column.ATTENDED, true));
            when(attendanceOverviewQuery.forYear(criteria)).thenReturn(result(List.of(
                    new AttendanceOverviewQuery.Row(new MemberId(UUID.fromString(MEMBER_ID)), "Jan", "Novák", "ZBM0001", 2, 1, 1))));

            mockMvc.perform(get("/api/attendance-overview").param("year", "2026").param("eventTypeId", TYPE_ID)
                            .param("trainingGroupId", GROUP_ID).param("sort", "attended,desc")
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._embedded.attendanceOverview[0].attended").value(2));
        }

        @Test
        @DisplayName("sorts ascending by default and ignores an unknown sort column")
        @WithKlabisMockUser(authorities = {Authority.FINANCE_MANAGE})
        void unknownSortFallsBackToDefault() throws Exception {
            when(attendanceOverviewQuery.forYear(new AttendanceOverviewQuery.Criteria(2026, null, null, null))).thenReturn(result(List.of()));

            mockMvc.perform(get("/api/attendance-overview").param("year", "2026").param("sort", "bogus")
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk());
        }

        @Test
        @DisplayName("sort without direction is ascending")
        @WithKlabisMockUser(authorities = {Authority.FINANCE_MANAGE})
        void sortWithoutDirection() throws Exception {
            when(attendanceOverviewQuery.forYear(new AttendanceOverviewQuery.Criteria(2026, null, null,
                    new AttendanceOverviewQuery.Order(AttendanceOverviewQuery.Column.LAST_NAME, false)))).thenReturn(result(List.of()));

            mockMvc.perform(get("/api/attendance-overview").param("year", "2026").param("sort", "lastName")
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk());
        }

        @Test
        @DisplayName("offers links to the overview's own option endpoints")
        @WithKlabisMockUser(authorities = {Authority.FINANCE_MANAGE})
        void offersOptionLinks() throws Exception {
            when(attendanceOverviewQuery.forYear(new AttendanceOverviewQuery.Criteria(null, null, null, null))).thenReturn(result(List.of()));

            mockMvc.perform(get("/api/attendance-overview").accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(jsonPath("$._links.self.href", containsString("/api/attendance-overview")))
                    .andExpect(jsonPath("$._links.eventTypeOptions.href", containsString("/api/attendance-overview/event-type-options")))
                    .andExpect(jsonPath("$._links.trainingGroupOptions.href", containsString("/api/attendance-overview/training-group-options")));
        }
    }

    @Nested
    @DisplayName("GET /api/attendance-overview as CSV")
    class Csv {

        @Test
        @DisplayName("renders the rows with Czech header, BOM and attachment file name")
        @WithKlabisMockUser(authorities = {Authority.FINANCE_MANAGE})
        void rendersCsv() throws Exception {
            stubRows();

            byte[] body = mockMvc.perform(get("/api/attendance-overview").param("year", "2026").accept("text/csv"))
                    .andExpect(status().isOk())
                    .andExpect(header().string("Content-Disposition", "attachment; filename=\"prehled-ucasti-2026.csv\""))
                    .andExpect(header().string("Content-Type", "text/csv; charset=UTF-8"))
                    .andReturn().getResponse().getContentAsByteArray();

            assertThat(Arrays.copyOf(body, 3)).containsExactly((byte) 0xEF, (byte) 0xBB, (byte) 0xBF);
            String text = new String(body, 3, body.length - 3, StandardCharsets.UTF_8);
            assertThat(text.lines().toList()).containsExactly(
                    "Příjmení;Jméno;Registrační číslo;Účast;Omluveno;Absence",
                    "Novák;Jan;ZBM0001;2;1;1");
        }

        @Test
        @DisplayName("uses the same filters and sort as the JSON variant")
        @WithKlabisMockUser(authorities = {Authority.EVENTS_REGISTER_MEMBER})
        void sameCriteria() throws Exception {
            when(attendanceOverviewQuery.forYear(new AttendanceOverviewQuery.Criteria(2026, null, null,
                    new AttendanceOverviewQuery.Order(AttendanceOverviewQuery.Column.ABSENT, true)))).thenReturn(result(List.of()));

            mockMvc.perform(get("/api/attendance-overview").param("year", "2026").param("sort", "absent,desc")
                            .accept("text/csv"))
                    .andExpect(status().isOk());
        }

        @Test
        @DisplayName("is refused for an event manager without the other authorities")
        @WithKlabisMockUser(authorities = {Authority.EVENTS_MANAGE})
        void refusedForEventManager() throws Exception {
            mockMvc.perform(get("/api/attendance-overview").accept("text/csv"))
                    .andExpect(status().isForbidden());
        }

        @ParameterizedTest
        @ValueSource(strings = {"1999", "2101", "1000000000"})
        @DisplayName("year outside 2000..2100 is a bad request")
        @WithKlabisMockUser(authorities = {Authority.FINANCE_MANAGE})
        void yearOutOfRangeRejected(String year) throws Exception {
            mockMvc.perform(get("/api/attendance-overview").param("year", year).accept("text/csv"))
                    .andExpect(status().isBadRequest());
        }
    }

    @Nested
    @DisplayName("guardian holding EVENTS:REGISTER_MEMBER over a child")
    class GuardianRefusal {

        @ParameterizedTest
        @ValueSource(strings = {"/api/attendance-overview", "/api/attendance-overview/event-type-options",
                "/api/attendance-overview/training-group-options"})
        @DisplayName("is refused by every endpoint")
        @WithKlabisMockUser(memberId = MEMBER_ID, targetGrants = @TargetGrant(authority = Authority.EVENTS_REGISTER_MEMBER, type = TargetType.MEMBER, ids = CHILD_ID))
        void refused(String path) throws Exception {
            mockMvc.perform(get(path).accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("is refused the CSV variant")
        @WithKlabisMockUser(memberId = MEMBER_ID, targetGrants = @TargetGrant(authority = Authority.EVENTS_REGISTER_MEMBER, type = TargetType.MEMBER, ids = CHILD_ID))
        void csvRefused() throws Exception {
            mockMvc.perform(get("/api/attendance-overview").accept("text/csv"))
                    .andExpect(status().isForbidden());
        }
    }

    @Nested
    @DisplayName("filter option endpoints")
    class Options {

        private void stubOptions() {
            when(eventTypeManagementPort.listAllSorted()).thenReturn(List.of(
                    EventType.create(new EventType.CreateEventType("Trénink", "#aabbcc", 1, Set.of()), 1)));
            when(trainingGroupOfMembers.allTrainingGroups()).thenReturn(List.of(
                    new TrainingGroupOfMembers.TrainingGroupSummary(
                            new TrainingGroupId(UUID.fromString("44444444-4444-4444-4444-444444444444")), "Žáci")));
        }

        @Test
        @DisplayName("finance manager gets event type and training group options")
        @WithKlabisMockUser(authorities = {Authority.FINANCE_MANAGE})
        void financeManagerGetsOptions() throws Exception {
            stubOptions();

            mockMvc.perform(get("/api/attendance-overview/event-type-options").accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[0].prompt").value("Trénink"))
                    .andExpect(jsonPath("$[0].value").isNotEmpty());
            mockMvc.perform(get("/api/attendance-overview/training-group-options").accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[0].value").value("44444444-4444-4444-4444-444444444444"))
                    .andExpect(jsonPath("$[0].prompt").value("Žáci"));
        }

        @Test
        @DisplayName("registrations manager gets the options")
        @WithKlabisMockUser(authorities = {Authority.EVENTS_REGISTER_MEMBER})
        void registrationsManagerGetsOptions() throws Exception {
            stubOptions();

            mockMvc.perform(get("/api/attendance-overview/event-type-options").accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk());
            mockMvc.perform(get("/api/attendance-overview/training-group-options").accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk());
        }

        @Test
        @DisplayName("event manager without the other authorities is refused")
        @WithKlabisMockUser(authorities = {Authority.EVENTS_MANAGE})
        void eventManagerRefused() throws Exception {
            mockMvc.perform(get("/api/attendance-overview/event-type-options").accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isForbidden());
            mockMvc.perform(get("/api/attendance-overview/training-group-options").accept(MediaTypes.HAL_FORMS_JSON_VALUE))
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
