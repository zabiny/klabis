package com.klabis.events;

import com.klabis.CleanupTestData;
import com.klabis.TestApplicationConfiguration;
import com.klabis.common.concurrency.ConcurrencyConflicts;
import com.klabis.events.application.EventManagementPort;
import com.klabis.events.application.EventRegistrationPort;
import com.klabis.events.application.EventTransportPort;
import com.klabis.events.domain.CarSeats;
import com.klabis.events.domain.Event;
import com.klabis.events.domain.EventCreateEventBuilder;
import com.klabis.events.domain.EventRegistration;
import com.klabis.events.domain.EventUpdateEventBuilder;
import com.klabis.events.domain.ExcuseReason;
import com.klabis.events.domain.RegistrationDeadlines;
import com.klabis.events.domain.TransportMode;
import com.klabis.events.domain.TransportOffer;
import com.klabis.members.AccessTestFixture;
import com.klabis.members.domain.Member;
import io.micrometer.core.instrument.MeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.time.LocalDate;
import java.util.LinkedHashSet;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({TestApplicationConfiguration.class, AccessTestFixture.class})
@CleanupTestData
@ExtendWith(OutputCaptureExtension.class)
@DisplayName("Saving a registration edit form opened before the registration changed")
class OutdatedRegistrationFormIntegrationTest {

    private static final String URL = "/api/events/{eventId}/registrations/{memberId}";

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private AccessTestFixture fixture;
    @Autowired
    private EventManagementPort eventManagement;
    @Autowired
    private EventTransportPort eventTransport;
    @Autowired
    private EventRegistrationPort eventRegistration;
    @Autowired
    private MeterRegistry meterRegistry;

    private Member member;
    private Member other;
    private Event event;

    @BeforeEach
    void setUp() throws Exception {
        member = fixture.adult("Prihlaseny");
        other = fixture.adult("Jiny");
        event = eventManagement.createEvent(EventCreateEventBuilder.builder()
                .name("Race")
                .eventDate(LocalDate.now().plusDays(30))
                .organizer("ZBM")
                .coordinators(new LinkedHashSet<>())
                .registrationDeadlines(RegistrationDeadlines.none())
                .categories(List.of())
                .sharedAccommodationEnabled(true)
                .transportOffer(TransportOffer.of(TransportMode.CARPOOL))
                .build());
        eventManagement.publishEvent(event.getId());
        register(member, body("111111", "  first note  ")).andExpect(status().isCreated());
    }

    private static String body(String siCardNumber, String note) {
        return """
                {"siCardNumber": "%s", "transportChoice": "WANTS_TRANSPORT", "internalNote": "%s", "orisNote": "   "}
                """.formatted(siCardNumber, note);
    }

    private ResultActions register(Member who, String json) throws Exception {
        return mockMvc.perform(post(URL, event.getId().value(), who.getId().uuid())
                .with(fixture.tokenFor(who)).contentType("application/json").content(json));
    }

    private ResultActions getRegistration(Member who, boolean defaults) throws Exception {
        return mockMvc.perform(get(URL, event.getId().value(), who.getId().uuid())
                .param("newRegistration", String.valueOf(defaults))
                .with(fixture.tokenFor(who)).accept(MediaTypes.HAL_FORMS_JSON_VALUE));
    }

    private String etag() throws Exception {
        return getRegistration(member, false).andExpect(status().isOk())
                .andReturn().getResponse().getHeader(HttpHeaders.ETAG);
    }

    private ResultActions edit(String siCardNumber, String note, String ifMatch) throws Exception {
        return edit(body(siCardNumber, note), ifMatch);
    }

    private ResultActions edit(String json, String ifMatch) throws Exception {
        var request = put(URL, event.getId().value(), member.getId().uuid())
                .with(fixture.tokenFor(member)).contentType("application/json").content(json);
        if (ifMatch != null) {
            request.header(HttpHeaders.IF_MATCH, ifMatch);
        }
        return mockMvc.perform(request);
    }

    private EventRegistration stored() {
        return eventManagement.getEvent(event.getId(), true).findRegistration(member.getId()).orElseThrow();
    }

    private double outdatedForms() {
        return meterRegistry.get(ConcurrencyConflicts.METRIC_NAME)
                .tag("area", "registration").tag("kind", "outdated-form")
                .counter().count();
    }

    @Test
    @DisplayName("the detail has an ETag which is the same after the values are saved and loaded again")
    void detailCarriesFingerprint() throws Exception {
        String opened = etag();

        assertThat(opened).matches("\"[0-9a-f]{64}\"");
        edit("111111", "first note", opened).andExpect(status().isNoContent());
        assertThat(etag()).isEqualTo(opened);
        getRegistration(member, false)
                .andExpect(jsonPath("$._templates..properties[?(@.name =~ /(?i)if-?match/)]").isEmpty());
    }

    @Test
    @DisplayName("there is no ETag for a member who is not registered")
    void noEtagWithoutRegistration() throws Exception {
        getRegistration(other, true).andExpect(status().isOk()).andExpect(header().doesNotExist(HttpHeaders.ETAG));
        getRegistration(other, false).andExpect(status().isNotFound()).andExpect(header().doesNotExist(HttpHeaders.ETAG));
    }

    @Test
    @DisplayName("an outdated form is refused with 412, changes nothing and is counted once")
    void outdatedFormIsRefused(CapturedOutput output) throws Exception {
        String opened = etag();
        edit("222222", "changed meanwhile", null).andExpect(status().isNoContent());
        double counted = outdatedForms();

        edit("333333", "outdated", opened)
                .andExpect(status().isPreconditionFailed())
                .andExpect(jsonPath("$.type").value("/errors/concurrent-update"));

        assertThat(stored().siCardNumber().value()).isEqualTo("222222");
        assertThat(stored().internalNote().text()).isEqualTo("changed meanwhile");
        assertThat(outdatedForms()).isEqualTo(counted + 1);
        assertThat(output).contains("id=" + event.getId().value() + "/" + member.getId().uuid());
    }

    @Test
    @DisplayName("an outdated form is refused as outdated even when a value of it is invalid")
    void outdatedFormWinsOverInvalidValue() throws Exception {
        String opened = etag();
        edit("222222", "changed meanwhile", null).andExpect(status().isNoContent());
        double counted = outdatedForms();

        offerCarWithoutSeats(opened).andExpect(status().isPreconditionFailed());

        assertThat(outdatedForms()).isEqualTo(counted + 1);
        offerCarWithoutSeats(etag()).andExpect(status().isBadRequest());
        offerCarWithoutSeats(null).andExpect(status().isBadRequest());
    }

    // Refused when the command is built from the request, not by the validation of the request itself
    private ResultActions offerCarWithoutSeats(String ifMatch) throws Exception {
        return edit("""
                {"siCardNumber": "111111", "transportChoice": "OFFERS_CAR"}
                """, ifMatch);
    }

    @Test
    @DisplayName("a car offered elsewhere while the form is open refuses it and the car stays")
    void carOfferedElsewhereRefusesTheForm() throws Exception {
        String opened = etag();
        eventTransport.offerCar(event.getId(), member.getId().toUserId(), new CarSeats(3), null);

        edit("111111", "first note", opened).andExpect(status().isPreconditionFailed());

        assertThat(eventManagement.getEvent(event.getId(), true).getCars()).hasSize(1);
    }

    @Test
    @DisplayName("a driver excused while the form is open refuses it and the car stays cancelled")
    void excuseOfDriverRefusesTheForm() throws Exception {
        eventTransport.offerCar(event.getId(), member.getId().toUserId(), new CarSeats(3), null);
        String opened = etag();
        moveEventToToday();
        eventRegistration.excuseRegistration(event.getId(), member.getId(), ExcuseReason.of("Ill"));

        edit("111111", "first note", opened).andExpect(status().isPreconditionFailed());

        assertThat(eventManagement.getEvent(event.getId(), true).getCars()).isEmpty();
    }

    // An excuse is possible only from the event day or after the deadlines
    private void moveEventToToday() {
        eventManagement.updateEvent(event.getId(), current ->
                EventUpdateEventBuilder.builder(Event.UpdateEvent.from(current)).eventDate(LocalDate.now()).build());
    }

    @Test
    @DisplayName("is accepted after other members registered and the member was seated in a car")
    void othersAndSeatingDoNotRefuse() throws Exception {
        String opened = etag();
        register(other, """
                {"siCardNumber": "999999"}
                """).andExpect(status().isCreated());
        eventTransport.offerCar(event.getId(), other.getId().toUserId(), new CarSeats(2), null);
        var carId = eventManagement.getEvent(event.getId(), true).getCars().getFirst().id();
        eventTransport.seatPassenger(event.getId(), carId, member.getId(), other.getId().toUserId());

        edit("111111", "new note", opened).andExpect(status().isNoContent());

        assertThat(stored().internalNote().text()).isEqualTo("new note");
        assertThat(stored().transportRequest().orElseThrow().carId()).isEqualTo(carId);
    }

    @Test
    @DisplayName("an edit without If-Match is accepted")
    void editWithoutIfMatchIsAccepted() throws Exception {
        edit("444444", "no header", null).andExpect(status().isNoContent());

        assertThat(stored().siCardNumber().value()).isEqualTo("444444");
    }

    @Test
    @DisplayName("an edit of a missing registration stays not found, whatever If-Match says")
    void missingRegistrationIsNotFound() throws Exception {
        double counted = outdatedForms();

        mockMvc.perform(put(URL, event.getId().value(), other.getId().uuid())
                        .with(fixture.tokenFor(other)).header(HttpHeaders.IF_MATCH, "\"abc\"")
                        .contentType("application/json").content(body("111111", "x")))
                .andExpect(status().isNotFound());

        assertThat(outdatedForms()).isEqualTo(counted);
    }
}
