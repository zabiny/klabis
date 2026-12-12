package com.klabis.oris.infrastructure.restapi;

import com.klabis.common.WithKlabisMockUser;
import com.klabis.common.users.Authority;
import com.klabis.oris.OrisEventSummary;
import com.klabis.oris.OrisEventSummaryBuilder;
import com.klabis.oris.OrisWebMvcTest;
import com.klabis.oris.application.OrisEventImportQuery;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.util.List;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@DisplayName("OrisController — GET /api/oris/events")
@OrisWebMvcTest
@ActiveProfiles({"test", "oris"})
class OrisControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private OrisEventImportQuery orisEventImportQuery;

    @Test
    @DisplayName("should return the importable events from the port")
    @WithKlabisMockUser(username = "admin", authorities = {Authority.EVENTS_MANAGE})
    void shouldReturnImportableEvents() throws Exception {
        when(orisEventImportQuery.listImportableEvents(null)).thenReturn(List.of(
                summary(202, "New Race", LocalDate.of(2026, 8, 10)),
                summary(203, "Other Race", LocalDate.of(2026, 8, 12))));

        mockMvc.perform(get("/api/oris/events").accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].id").value(202))
                .andExpect(jsonPath("$[0].name").value("New Race"));
    }

    @Test
    @DisplayName("should pass requested regions to the port")
    @WithKlabisMockUser(username = "admin", authorities = {Authority.EVENTS_MANAGE})
    void shouldPassRegionsToPort() throws Exception {
        when(orisEventImportQuery.listImportableEvents(List.of("MORAVSKOSLEZSKA", "PRAHA"))).thenReturn(List.of());

        mockMvc.perform(get("/api/oris/events")
                        .param("region", "MORAVSKOSLEZSKA", "PRAHA")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));

        verify(orisEventImportQuery).listImportableEvents(List.of("MORAVSKOSLEZSKA", "PRAHA"));
    }

    @Test
    @DisplayName("should return 400 when the port rejects an unknown region")
    @WithKlabisMockUser(username = "admin", authorities = {Authority.EVENTS_MANAGE})
    void shouldReturn400ForUnknownRegion() throws Exception {
        when(orisEventImportQuery.listImportableEvents(List.of("NOWHERE")))
                .thenThrow(new IllegalArgumentException("No enum constant OrisRegion.NOWHERE"));

        mockMvc.perform(get("/api/oris/events")
                        .param("region", "NOWHERE")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("should return 403 when user lacks EVENTS:MANAGE authority")
    @WithKlabisMockUser(username = "member", authorities = {Authority.EVENTS_READ})
    void shouldReturn403WithoutEventsManageAuthority() throws Exception {
        mockMvc.perform(get("/api/oris/events").accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden());

        verifyNoInteractions(orisEventImportQuery);
    }

    private OrisEventSummary summary(int id, String name, LocalDate date) {
        return OrisEventSummaryBuilder.builder().id(id).name(name).date(date).location("Test Location").build();
    }
}
