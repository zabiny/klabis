package com.klabis.events;

import com.klabis.CrossModuleTest;
import com.klabis.common.SelfGrants;
import com.klabis.common.WithKlabisMockUser;
import com.klabis.common.security.JwtParams;
import com.klabis.common.users.Authority;
import com.klabis.common.users.UserId;
import com.klabis.events.domain.Event;
import com.klabis.events.domain.EventRegisterCommandBuilder;
import com.klabis.members.legalguardiangroup.domain.LegalGuardianGroupRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.hateoas.MediaTypes;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.klabis.common.security.KlabisMvcRequestBuilders.klabisAuthentication;
import static com.klabis.common.security.KlabisMvcRequestBuilders.klabisMemberWithSelfGrants;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultHandlers.print;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@CrossModuleTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Sql(scripts = "/sql/test-members-setup.sql", executionPhase = Sql.ExecutionPhase.BEFORE_TEST_METHOD)
@DisplayName("Event Registration Cross-Module Tests")
class EventRegistrationCrossModuleTest {

    @MockitoBean
    @SuppressWarnings("unused")
    private com.klabis.groups.traininggroup.domain.TrainingGroupRepository trainingGroupRepository;

    @MockitoBean
    @SuppressWarnings("unused")
    private LegalGuardianGroupRepository legalGuardianGroupRepository;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    private static final String ADMIN_USERNAME = "admin";
    private static final String TEST_MEMBER_ID_STRING = "11111111-1111-1111-1111-111111111111";
    private static final UUID TEST_MEMBER_ID = UUID.fromString(TEST_MEMBER_ID_STRING);

    RequestPostProcessor eventsManageUserAuthentication() {
        return klabisAuthentication(
                JwtParams.jwtTokenParams(ADMIN_USERNAME, UserId.fromString("14ad69f4-8fd0-4314-9cf2-d57e9e6f64a6"))
                        .withAuthorities(Authority.EVENTS_MANAGE)
        );
    }

    @Test
    @DisplayName("Complete registration flow: register → view own → list all → unregister")
    @WithKlabisMockUser(selfGrants = SelfGrants.MEMBER, memberId = "11111111-1111-1111-1111-111111111111", authorities = {})
    void shouldCompleteRegistrationFlow() throws Exception {
        // Given: Create an PUBLISHED event
        String publishedEventId = createPublishedEvent("Registration flow test event", LocalDate.now().plusDays(10));

        // When: Register for the event
        Event.RegisterCommand registerCommand = EventRegisterCommandBuilder.builder().siCardNumber("123456").build();

        mockMvc.perform(
                        post("/api/events/{id}/registrations/{memberId}", publishedEventId, TEST_MEMBER_ID)
                                .contentType("application/json")
                                .content(objectMapper.writeValueAsString(registerCommand))
                                .with(klabisMemberWithSelfGrants(TEST_MEMBER_ID))
                )
                .andDo(print())
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"));

        mockMvc.perform(
                        get("/api/events/{id}", publishedEventId)
                                .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                .with(klabisMemberWithSelfGrants(TEST_MEMBER_ID, Authority.EVENTS_READ))
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$._links.ownRegistration.href").value(
                        org.hamcrest.Matchers.containsString("/registrations/" + TEST_MEMBER_ID)));

        // Then: View own registration (should include SI card)
        mockMvc.perform(
                        get("/api/events/{id}/registrations/{memberId}", publishedEventId, TEST_MEMBER_ID)
                                .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                .with(klabisMemberWithSelfGrants(TEST_MEMBER_ID, Authority.EVENTS_MANAGE))
                )
                .andDo(print())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.firstName").value("Test"))
                .andExpect(jsonPath("$.lastName").value("User"))
                .andExpect(jsonPath("$.siCardNumber").value("123456"))
                .andExpect(jsonPath("$.registeredAt").exists());

        // Then: List all registrations (should NOT include SI cards)
        mockMvc.perform(
                        get("/api/events/{id}/registrations", publishedEventId)
                                .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                .with(klabisMemberWithSelfGrants(TEST_MEMBER_ID, Authority.EVENTS_MANAGE))
                )
                .andDo(print())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$._embedded.registrationDtoList[0].firstName").value("Test"))
                .andExpect(jsonPath("$._embedded.registrationDtoList[0].lastName").value("User"))
                .andExpect(jsonPath("$._embedded.registrationDtoList[0].registrationTime").doesNotExist())
                .andExpect(jsonPath("$._embedded.registrationDtoList[0].siCardNumber").doesNotExist());

        // When: Unregister from event (before event date)
        mockMvc.perform(
                        delete("/api/events/{id}/registrations/{memberId}", publishedEventId, TEST_MEMBER_ID)
                                .contentType("application/json")
                                .with(klabisMemberWithSelfGrants(TEST_MEMBER_ID, Authority.EVENTS_MANAGE))
                )
                .andDo(print())
                .andExpect(status().isNoContent());

        // Then: Verify registration is removed
        mockMvc.perform(
                        get("/api/events/{id}/registrations/{memberId}", publishedEventId, TEST_MEMBER_ID)
                                .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                .with(klabisMemberWithSelfGrants(TEST_MEMBER_ID, Authority.EVENTS_MANAGE))
                )
                .andExpect(status().isNotFound());
    }

    private String createPublishedEvent(String name, LocalDate date) throws Exception {
        Map<String, Object> event = Map.of(
                "name", name,
                "eventDate", date.toString(),
                "location", "Test Location",
                "organizer", "TEST",
                "siUsage", "REQUIRED");

        MvcResult result = mockMvc.perform(
                        post("/api/events")
                                .contentType("application/json")
                                .content(objectMapper.writeValueAsString(event))
                                .with(eventsManageUserAuthentication())
                )
                .andExpect(status().isCreated())
                .andReturn();

        String location = result.getResponse().getHeader("Location");
        String eventId = location.substring(location.lastIndexOf('/') + 1);

        mockMvc.perform(
                        post("/api/events/{id}/publish", eventId)
                                .with(eventsManageUserAuthentication())
                )
                .andExpect(status().isNoContent());

        return eventId;
    }
}
