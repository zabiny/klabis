package com.klabis.events;

import com.klabis.CleanupTestData;
import com.klabis.TestApplicationConfiguration;
import com.klabis.events.application.EventManagementPort;
import com.klabis.events.application.EventRegistrationPort;
import com.klabis.events.application.EventTransportPort;
import com.klabis.events.domain.CarId;
import com.klabis.events.domain.CarSeats;
import com.klabis.events.domain.Event;
import com.klabis.events.domain.EventCreateEventBuilder;
import com.klabis.events.domain.EventRegisterCommandBuilder;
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

import java.time.LocalDate;
import java.util.LinkedHashSet;
import java.util.List;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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

    private ResultActions transport() throws Exception {
        return mockMvc.perform(get("/api/events/{eventId}/transport", event.getId().value())
                .with(fixture.tokenFor(driver)).accept(MediaTypes.HAL_FORMS_JSON_VALUE)).andExpect(status().isOk());
    }

    private void unregister(Member member) throws Exception {
        mockMvc.perform(delete(REGISTRATION_URL, event.getId().value(), member.getId().uuid())
                        .with(fixture.tokenFor(member)))
                .andExpect(status().isNoContent());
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
}
