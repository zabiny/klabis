package com.klabis.events;

import com.klabis.events.domain.TransportOffer;

import com.klabis.TestApplicationConfiguration;
import com.klabis.CleanupTestData;
import com.klabis.events.application.EventManagementPort;
import com.klabis.events.application.EventRegistrationPort;
import com.klabis.events.domain.Event;
import com.klabis.events.domain.EventCreateEventBuilder;
import com.klabis.events.domain.EventRegisterCommandBuilder;
import com.klabis.events.domain.RegistrationDeadlines;
import com.klabis.members.AccessTestFixture;
import com.klabis.members.domain.Member;
import com.klabis.members.legalguardian.application.LegalGuardianPort;
import com.klabis.members.legalguardian.application.LegalGuardianPort.GuardianInput;
import com.klabis.members.legalguardiangroup.application.LegalGuardianGroupPort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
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

import java.time.LocalDate;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({TestApplicationConfiguration.class, AccessTestFixture.class})
@CleanupTestData
@DisplayName("Legal guardian manages their minor's event registration - full-stack integration")
class GuardianEventRegistrationIntegrationTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private AccessTestFixture fixture;
    @Autowired
    private LegalGuardianPort legalGuardianPort;
    @Autowired
    private LegalGuardianGroupPort legalGuardianGroupPort;
    @Autowired
    private EventManagementPort eventManagement;
    @Autowired
    private EventRegistrationPort eventRegistration;

    private Member memberGuardian;
    private AccessTestFixture.ExtGuardian extGuardian;
    private Member minor;
    private Member unrelatedMinor;
    private Event event;

    @BeforeEach
    void setUp() {
        memberGuardian = fixture.adult("Jan");
        extGuardian = fixture.extGuardian("ext");
        minor = fixture.minor("Dítě", GuardianInput.existing(memberGuardian.getId().toUserId()),
                GuardianInput.existing(extGuardian.id()));
        unrelatedMinor = fixture.minor("Cizí", GuardianInput.created(
                new LegalGuardianPort.NewLegalGuardian("Jiný", "Zástupce", AccessTestFixture.unique("other") + "@example.com",
                        "+420777111333")));

        event = eventManagement.createEvent(EventCreateEventBuilder.builder()
                .name("Guardian event")
                .eventDate(LocalDate.now().plusDays(30))
                .organizer("ZBM")
                .coordinators(new LinkedHashSet<>())
                .registrationDeadlines(RegistrationDeadlines.none())
                .categories(List.of())
                .sharedAccommodationEnabled(true)
                .transportOffer(TransportOffer.none())
                .build());
        eventManagement.publishEvent(event.getId());
        eventRegistration.registerMember(event.getId(), unrelatedMinor.getId(),
                EventRegisterCommandBuilder.builder().siCardNumber("111111").build(), unrelatedMinor.getId().toUserId());
    }

    private RequestPostProcessor memberGuardianToken() {
        return fixture.tokenFor(memberGuardian);
    }

    private RequestPostProcessor extGuardianToken() {
        return fixture.tokenFor(extGuardian);
    }

    private static final String REGISTRATION_URL = "/api/events/{eventId}/registrations/{memberId}";

    private UUID eventId() {
        return event.getId().value();
    }

    private ResultActions getRegistration(Member of, RequestPostProcessor user, String query) throws Exception {
        return mockMvc.perform(get(REGISTRATION_URL + query, eventId(), of.getId().uuid())
                .with(user).accept(MediaTypes.HAL_FORMS_JSON_VALUE));
    }

    private ResultActions register(Member of, RequestPostProcessor user) throws Exception {
        return mockMvc.perform(post(REGISTRATION_URL, eventId(), of.getId().uuid())
                .with(user).contentType("application/json").content("{\"siCardNumber\":\"222222\"}"));
    }

    private ResultActions edit(Member of, RequestPostProcessor user) throws Exception {
        return mockMvc.perform(put(REGISTRATION_URL, eventId(), of.getId().uuid())
                .with(user).contentType("application/json").content("{\"siCardNumber\":\"333333\"}"));
    }

    private ResultActions unregister(Member of, RequestPostProcessor user) throws Exception {
        return mockMvc.perform(delete(REGISTRATION_URL, eventId(), of.getId().uuid()).with(user));
    }

    private ResultActions list(RequestPostProcessor user) throws Exception {
        return mockMvc.perform(get("/api/events/{eventId}/registrations", eventId())
                .with(user).accept(MediaTypes.HAL_FORMS_JSON_VALUE));
    }

    private void assertManagesMinorRegistration(RequestPostProcessor user) throws Exception {
        getRegistration(minor, user, "?newRegistration=true").andExpect(status().isOk())
                .andExpect(jsonPath("$.firstName").value("Dítě"))
                .andExpect(jsonPath("$._templates.registerForEvent").exists());

        register(minor, user).andExpect(status().isCreated());

        getRegistration(minor, user, "").andExpect(status().isOk())
                .andExpect(jsonPath("$.siCardNumber").value("222222"))
                .andExpect(jsonPath("$._templates.editRegistration").exists())
                .andExpect(jsonPath("$._templates.unregisterFromEvent").exists());

        edit(minor, user).andExpect(status().isNoContent());
        getRegistration(minor, user, "").andExpect(jsonPath("$.siCardNumber").value("333333"));

        list(user).andExpect(status().isOk())
                .andExpect(jsonPath("$._embedded.registrationDtoList.length()").value(2))
                .andExpect(jsonPath("$._embedded.registrationDtoList[?(@.firstName=='Dítě')]._templates.editRegistration").exists())
                .andExpect(jsonPath("$._embedded.registrationDtoList[?(@.firstName=='Cizí')]._templates.editRegistration").doesNotExist())
                .andExpect(jsonPath("$._embedded.registrationDtoList[?(@.firstName=='Dítě')]._links.self").exists())
                .andExpect(jsonPath("$._embedded.registrationDtoList[?(@.firstName=='Cizí')]._links.self").doesNotExist())
                .andExpect(jsonPath("$._embedded.registrationDtoList[*].registrationTime").doesNotExist());

        unregister(minor, user).andExpect(status().isNoContent());
        getRegistration(minor, user, "").andExpect(status().isNotFound());
    }

    @Nested
    @DisplayName("member guardian")
    class MemberGuardian {

        @Test
        @DisplayName("registers, gets, edits and unregisters their minor")
        void managesMinorRegistration() throws Exception {
            assertManagesMinorRegistration(memberGuardianToken());
        }

        @Test
        @DisplayName("loses access when the minor leaves the legal guardian group")
        void losesAccess() throws Exception {
            legalGuardianGroupPort.removeMinor(minor.getId());

            register(minor, memberGuardianToken()).andExpect(status().isForbidden());
        }
    }

    @Nested
    @DisplayName("non-member (EXT) guardian")
    class ExtGuardian {

        @Test
        @DisplayName("registers, gets, edits and unregisters their minor")
        void managesMinorRegistration() throws Exception {
            assertManagesMinorRegistration(extGuardianToken());
        }
    }
}
