package com.klabis.events;

import com.klabis.events.domain.TransportOffer;

import com.klabis.CleanupTestData;
import com.klabis.TestApplicationConfiguration;
import com.klabis.common.authorization.TargetRef;
import com.klabis.common.authorization.TestSnapshots;
import com.klabis.common.security.JwtParams;
import com.klabis.common.security.KlabisAuthenticationFactory;
import com.klabis.common.users.Authority;
import com.klabis.common.users.UserId;
import com.klabis.events.application.EventManagementPort;
import com.klabis.events.application.EventRegistrationPort;
import com.klabis.events.domain.Event;
import com.klabis.events.domain.EventCreateEventBuilder;
import com.klabis.events.domain.EventRegisterCommandBuilder;
import com.klabis.events.domain.RegistrationDeadlines;
import com.klabis.members.AccessTestFixture;
import com.klabis.members.domain.Member;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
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
import java.util.Map;
import java.util.Set;

import static org.hamcrest.Matchers.contains;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({TestApplicationConfiguration.class, AccessTestFixture.class})
@CleanupTestData
@DisplayName("Registration defaults and list sort access - full-stack integration")
class RegistrationDefaultsAccessIntegrationTest {

    private static final String REGISTRATION_URL = "/api/events/{eventId}/registrations/{memberId}";

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private AccessTestFixture fixture;
    @Autowired
    private EventManagementPort eventManagement;
    @Autowired
    private EventRegistrationPort eventRegistration;

    private Member alfa;
    private Member beta;
    private Member coordinator;
    private Event event;

    @BeforeEach
    void setUp() {
        alfa = fixture.adult("Alfa");
        beta = fixture.adult("Beta");
        coordinator = fixture.adult("Koordinator");

        event = eventManagement.createEvent(EventCreateEventBuilder.builder()
                .name("Defaults event")
                .eventDate(LocalDate.now().plusDays(30))
                .organizer("ZBM")
                .coordinators(new LinkedHashSet<>())
                .registrationDeadlines(RegistrationDeadlines.none())
                .categories(List.of())
                .sharedAccommodationEnabled(false)
                .transportOffer(TransportOffer.none())
                .build());
        eventManagement.publishEvent(event.getId());
        eventRegistration.registerMember(event.getId(), alfa.getId(),
                EventRegisterCommandBuilder.builder().siCardNumber("111111").build(), alfa.getId().toUserId());
        eventRegistration.registerMember(event.getId(), beta.getId(),
                EventRegisterCommandBuilder.builder().siCardNumber("222222").build(), beta.getId().toUserId());
    }

    private RequestPostProcessor coordinatorOfEventToken() {
        UserId userId = coordinator.getId().toUserId();
        return authentication(KlabisAuthenticationFactory.createAuthenticationToken(
                JwtParams.jwtTokenParams("COORD", userId).withMemberId(coordinator.getId()),
                TestSnapshots.of(Set.of(), Map.of(Authority.EVENTS_MANAGE_REGISTRATIONS,
                        Set.of(TargetRef.event(event.getId().value()))))));
    }

    private RequestPostProcessor registrationsManagerToken() {
        return authentication(KlabisAuthenticationFactory.createAuthenticationToken(
                JwtParams.jwtTokenParams("MANAGER", new UserId(java.util.UUID.randomUUID()))
                        .withAuthorities(Authority.EVENTS_READ, Authority.EVENTS_REGISTER_MEMBER)));
    }

    private ResultActions defaultsOf(Member member, RequestPostProcessor user) throws Exception {
        return mockMvc.perform(get(REGISTRATION_URL, event.getId().value(), member.getId().uuid())
                .param("newRegistration", "true")
                .with(user).accept(MediaTypes.HAL_FORMS_JSON_VALUE));
    }

    private ResultActions listSortedDescByRegistrationTime(RequestPostProcessor user) throws Exception {
        return mockMvc.perform(get("/api/events/{eventId}/registrations", event.getId().value())
                .param("sort", "registrationTime,desc")
                .with(user).accept(MediaTypes.HAL_FORMS_JSON_VALUE));
    }

    @Test
    @DisplayName("event coordinator is denied registration defaults of a member")
    void coordinatorIsDeniedDefaultsOfMember() throws Exception {
        defaultsOf(alfa, coordinatorOfEventToken()).andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("a member is denied registration defaults of a different member")
    void memberIsDeniedDefaultsOfAnotherMember() throws Exception {
        defaultsOf(beta, fixture.tokenFor(alfa)).andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("a member gets their own registration defaults")
    void memberGetsOwnDefaults() throws Exception {
        defaultsOf(alfa, fixture.tokenFor(alfa)).andExpect(status().isOk())
                .andExpect(jsonPath("$.firstName").value("Alfa"));
    }

    @Test
    @DisplayName("caller without registrations overview keeps registrationTime ascending when asking for descending")
    void sortByRegistrationTimeDescIgnoredWithoutOverviewAccess() throws Exception {
        listSortedDescByRegistrationTime(fixture.tokenFor(alfa)).andExpect(status().isOk())
                .andExpect(jsonPath("$._embedded.registrationDtoList[*].firstName", contains("Alfa", "Beta")));

        listSortedDescByRegistrationTime(registrationsManagerToken()).andExpect(status().isOk())
                .andExpect(jsonPath("$._embedded.registrationDtoList[*].firstName", contains("Beta", "Alfa")));
    }
}
