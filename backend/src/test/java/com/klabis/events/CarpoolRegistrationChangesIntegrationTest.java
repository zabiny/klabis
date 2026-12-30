package com.klabis.events;

import com.klabis.CleanupTestData;
import com.klabis.TestApplicationConfiguration;
import com.klabis.common.security.JwtParams;
import com.klabis.common.security.KlabisAuthenticationFactory;
import com.klabis.common.users.Authority;
import com.klabis.common.users.UserId;
import com.klabis.events.application.EventManagementPort;
import com.klabis.events.application.EventRegistrationPort;
import com.klabis.events.application.EventTransportPort;
import com.klabis.events.domain.CarId;
import com.klabis.events.domain.CarSeats;
import com.klabis.events.domain.Event;
import com.klabis.events.domain.EventCreateEventBuilder;
import com.klabis.events.domain.EventRegisterCommandBuilder;
import com.klabis.events.domain.EventUpdateEventBuilder;
import com.klabis.events.domain.RegistrationDeadlines;
import com.klabis.events.domain.TransportMode;
import com.klabis.events.domain.TransportOffer;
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
import java.util.UUID;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({TestApplicationConfiguration.class, AccessTestFixture.class})
@CleanupTestData
@DisplayName("Registration changes release car seats - full-stack integration")
class CarpoolRegistrationChangesIntegrationTest {

    private static final String REGISTRATION_URL = "/api/events/{eventId}/registrations/{memberId}";
    private static final String EXCUSE_URL = REGISTRATION_URL + "/excuse";

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private AccessTestFixture fixture;
    @Autowired
    private EventManagementPort eventManagement;
    @Autowired
    private EventRegistrationPort eventRegistration;
    @Autowired
    private EventTransportPort eventTransport;

    private Member driver;
    private Member first;
    private Member second;
    private Event event;

    @BeforeEach
    void setUp() {
        driver = fixture.adult("Ridic");
        first = fixture.adult("Prvni");
        second = fixture.adult("Druhy");

        event = eventManagement.createEvent(EventCreateEventBuilder.builder()
                .name("Carpool event")
                .eventDate(LocalDate.now().plusDays(30))
                .organizer("ZBM")
                .coordinators(new LinkedHashSet<>())
                .registrationDeadlines(RegistrationDeadlines.none())
                .categories(List.of())
                .sharedAccommodationEnabled(false)
                .transportOffer(TransportOffer.of(TransportMode.CARPOOL))
                .build());
        eventManagement.publishEvent(event.getId());
        register(driver, false);
        register(first, true);
        register(second, true);

        eventTransport.offerCar(event.getId(), driver.getId().toUserId(), new CarSeats(2), null);
        CarId carId = eventManagement.getEvent(event.getId(), true).getCars().getFirst().id();
        eventTransport.seatPassenger(event.getId(), carId, first.getId(), driver.getId().toUserId());
        eventTransport.seatPassenger(event.getId(), carId, second.getId(), driver.getId().toUserId());
    }

    private void register(Member member, boolean wantsTransport) {
        eventRegistration.registerMember(event.getId(), member.getId(),
                EventRegisterCommandBuilder.builder().siCardNumber("111111").transport(wantsTransport
                        ? new com.klabis.events.domain.TransportChoice.WantsTransport()
                        : new com.klabis.events.domain.TransportChoice.NoTransport())
                        .build(), member.getId().toUserId());
    }

    private void closeRegistrations() {
        eventManagement.updateEvent(event.getId(), EventUpdateEventBuilder.builder(Event.UpdateEvent.from(
                        eventManagement.getEvent(event.getId(), true)))
                .registrationDeadlines(RegistrationDeadlines.single(LocalDate.now().minusDays(1))).build());
    }

    private RequestPostProcessor managerToken() {
        return authentication(KlabisAuthenticationFactory.createAuthenticationToken(
                JwtParams.jwtTokenParams("MANAGER", new UserId(UUID.randomUUID()))
                        .withAuthorities(Authority.EVENTS_READ, Authority.EVENTS_REGISTER_MEMBER)));
    }

    private String carId() {
        return eventManagement.getEvent(event.getId(), true).getCars().getFirst().id().value().toString();
    }

    private ResultActions transport() throws Exception {
        return mockMvc.perform(get("/api/events/{eventId}/transport", event.getId().value())
                .with(fixture.tokenFor(driver)).accept(MediaTypes.HAL_FORMS_JSON_VALUE)).andExpect(status().isOk());
    }

    private void edit(Member member, RequestPostProcessor user, String transportChoice) throws Exception {
        mockMvc.perform(put(REGISTRATION_URL, event.getId().value(), member.getId().uuid()).with(user)
                        .contentType("application/json")
                        .content("{\"siCardNumber\":\"111111\",\"transportChoice\":\"" + transportChoice + "\"}"))
                .andExpect(status().isNoContent());
    }

    private void unregister(Member member) throws Exception {
        mockMvc.perform(delete(REGISTRATION_URL, event.getId().value(), member.getId().uuid())
                        .with(fixture.tokenFor(member)))
                .andExpect(status().isNoContent());
    }

    private void excuse(Member member) throws Exception {
        mockMvc.perform(put(EXCUSE_URL, event.getId().value(), member.getId().uuid()).with(managerToken())
                        .contentType("application/json").content("{\"reason\":\"Nemoc\"}"))
                .andExpect(status().isNoContent());
    }

    private void withdrawExcuse(Member member) throws Exception {
        mockMvc.perform(delete(EXCUSE_URL, event.getId().value(), member.getId().uuid()).with(managerToken()))
                .andExpect(status().isNoContent());
    }

    @Test
    @DisplayName("a passenger who unregisters leaves the car and frees the seat")
    void passengerUnregisters() throws Exception {
        transport().andExpect(jsonPath("$.cars[0].passengers.length()").value(2))
                .andExpect(jsonPath("$.cars[0].freeSeats").value(0))
                .andExpect(jsonPath("$.members[?(@.carId=='" + carId() + "')]", org.hamcrest.Matchers.hasSize(2)));

        unregister(first);

        transport().andExpect(jsonPath("$.cars[0].passengers.length()").value(1))
                .andExpect(jsonPath("$.cars[0].freeSeats").value(1))
                .andExpect(jsonPath("$.members.length()").value(1));
    }

    @Test
    @DisplayName("a passenger who chooses no transport leaves the car")
    void passengerChoosesNoTransport() throws Exception {
        edit(first, fixture.tokenFor(first), "NONE");

        transport().andExpect(jsonPath("$.cars[0].passengers.length()").value(1))
                .andExpect(jsonPath("$.cars[0].freeSeats").value(1))
                .andExpect(jsonPath("$.members.length()").value(1));
    }

    @Test
    @DisplayName("saving the registrations management with no transport takes the passenger out of the car")
    void managementSaveWithNoTransport() throws Exception {
        edit(first, managerToken(), "NONE");

        transport().andExpect(jsonPath("$.cars[0].passengers.length()").value(1))
                .andExpect(jsonPath("$.cars[0].freeSeats").value(1));
    }

    private void resendCarOffer(RequestPostProcessor user) throws Exception {
        mockMvc.perform(put(REGISTRATION_URL, event.getId().value(), driver.getId().uuid()).with(user)
                        .contentType("application/json")
                        .content("{\"siCardNumber\":\"111111\",\"transportChoice\":\"OFFERS_CAR\",\"offeredCarSeats\":2}"))
                .andExpect(status().isNoContent());
    }

    @Test
    @DisplayName("a driver saving their own row of the registrations table keeps the car and its passengers")
    void driverSavesOwnTableRow() throws Exception {
        resendCarOffer(fixture.tokenFor(driver));

        transport().andExpect(jsonPath("$.cars.length()").value(1))
                .andExpect(jsonPath("$.cars[0].passengers.length()").value(2))
                .andExpect(jsonPath("$.cars[0].freeSeats").value(0));
    }

    @Test
    @DisplayName("somebody else saving a driver's row with the read-only car offer keeps the car")
    void managerSavesDriverRow() throws Exception {
        resendCarOffer(managerToken());

        transport().andExpect(jsonPath("$.cars.length()").value(1))
                .andExpect(jsonPath("$.cars[0].passengers.length()").value(2));
    }

    @Test
    @DisplayName("an excused passenger leaves the car and is not seated again when the excuse is withdrawn")
    void passengerExcusedAndWithdrawn() throws Exception {
        closeRegistrations();

        excuse(first);
        transport().andExpect(jsonPath("$.cars[0].passengers.length()").value(1))
                .andExpect(jsonPath("$.cars[0].freeSeats").value(1))
                .andExpect(jsonPath("$.members.length()").value(1));

        withdrawExcuse(first);
        transport().andExpect(jsonPath("$.cars[0].passengers.length()").value(1))
                .andExpect(jsonPath("$.members.length()").value(2))
                .andExpect(jsonPath("$.cars[0].freeSeats").value(1));
    }

    @Test
    @DisplayName("a registered driver who unregisters loses the car and the passengers are unseated")
    void driverUnregisters() throws Exception {
        unregister(driver);

        transport().andExpect(jsonPath("$.cars.length()").value(0))
                .andExpect(jsonPath("$.members.length()").value(2))
                .andExpect(jsonPath("$.members[0].carId").doesNotExist())
                .andExpect(jsonPath("$.members[1].carId").doesNotExist());
    }

    @Test
    @DisplayName("an excused driver loses the car and withdrawing the excuse does not bring it back")
    void driverExcusedAndWithdrawn() throws Exception {
        closeRegistrations();

        excuse(driver);
        transport().andExpect(jsonPath("$.cars.length()").value(0))
                .andExpect(jsonPath("$.members.length()").value(2))
                .andExpect(jsonPath("$.members[0].carId").doesNotExist());

        withdrawExcuse(driver);
        transport().andExpect(jsonPath("$.cars.length()").value(0))
                .andExpect(jsonPath("$.members.length()").value(2));
    }
}
