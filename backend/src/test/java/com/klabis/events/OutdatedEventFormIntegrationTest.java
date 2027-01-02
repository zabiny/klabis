package com.klabis.events;

import com.klabis.CleanupTestData;
import com.klabis.TestApplicationConfiguration;
import com.klabis.common.concurrency.ConcurrencyConflicts;
import com.klabis.common.domain.Money;
import com.klabis.common.mvc.etag.EntityTag;
import com.klabis.events.application.EventManagementPort;
import com.klabis.events.domain.Capacity;
import com.klabis.events.application.RankingLevelSource;
import com.klabis.events.domain.Event;
import com.klabis.events.domain.EventCreateEventBuilder;
import com.klabis.events.domain.EventRepository;
import com.klabis.events.domain.RegistrationDeadlines;
import com.klabis.events.domain.SiPolicy;
import com.klabis.events.domain.SiUsage;
import com.klabis.events.domain.Substitutes;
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
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({TestApplicationConfiguration.class, AccessTestFixture.class})
@CleanupTestData
@ExtendWith(OutputCaptureExtension.class)
@DisplayName("Saving an event edit form opened before the event changed")
class OutdatedEventFormIntegrationTest {

    private static final String URL = "/api/events/{id}";

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private AccessTestFixture fixture;
    @Autowired
    private EventManagementPort eventManagement;
    @Autowired
    private EventRepository eventRepository;
    @Autowired
    private MeterRegistry meterRegistry;
    @MockitoSpyBean
    private RankingLevelSource rankingLevelSource;

    private Member coordinator;
    private Event event;

    @BeforeEach
    void setUp() {
        coordinator = fixture.adult("Koordinator");
        event = eventManagement.createEvent(anEvent()
                .location("Forest")
                .build());
    }

    private EventCreateEventBuilder anEvent() {
        return EventCreateEventBuilder.builder()
                .name("Race")
                .eventDate(LocalDate.now().plusDays(30))
                .organizer("ZBM")
                .coordinators(new LinkedHashSet<>(List.of(coordinator.getId())))
                .registrationDeadlines(RegistrationDeadlines.none())
                .categories(List.of())
                .sharedAccommodationEnabled(true)
                .transportOffer(TransportOffer.of(TransportMode.CARPOOL));
    }

    private ResultActions detail(UUID id) throws Exception {
        return mockMvc.perform(get(URL, id).with(fixture.tokenFor(coordinator)).accept(MediaTypes.HAL_FORMS_JSON_VALUE));
    }

    private String etag() throws Exception {
        return detail(event.getId().value()).andExpect(status().isOk())
                .andReturn().getResponse().getHeader(HttpHeaders.ETAG);
    }

    private ResultActions edit(UUID id, String json, String ifMatch) throws Exception {
        var request = patch(URL, id).with(fixture.tokenFor(coordinator)).contentType("application/json").content(json);
        if (ifMatch != null) {
            request.header(HttpHeaders.IF_MATCH, ifMatch);
        }
        return mockMvc.perform(request);
    }

    private ResultActions rename(String ifMatch) throws Exception {
        return edit(event.getId().value(), """
                {"name": "Renamed"}
                """, ifMatch);
    }

    private Event stored() {
        return eventManagement.getEvent(event.getId(), true);
    }

    private static EntityTag formTag(Event event) {
        return EntityTag.fingerprintOf(Event.UpdateEvent.from(event));
    }

    private double outdatedForms() {
        return meterRegistry.get(ConcurrencyConflicts.METRIC_NAME)
                .tag("area", "event").tag("kind", "outdated-form")
                .counter().count();
    }

    @Test
    @DisplayName("the detail has an ETag, which the edit form does not offer as a field")
    void detailCarriesFingerprint() throws Exception {
        assertThat(etag()).matches("\"[0-9a-f]{64}\"");
        detail(event.getId().value())
                .andExpect(jsonPath("$._templates..properties[?(@.name =~ /(?i)if-?match/)]").isEmpty());
    }

    @Test
    @DisplayName("the fingerprint is the same after the event is saved and loaded again")
    void sameAfterReload() {
        var full = eventManagement.createEvent(anEvent()
                .location("Forest")
                .websiteUrl("https://race.example")
                .coordinators(new LinkedHashSet<>(List.of(coordinator.getId(), fixture.adult("Druhy").getId())))
                .registrationDeadlines(RegistrationDeadlines.single(LocalDate.now().plusDays(10)))
                .categories(List.of(EventCategory.create("H21", Money.ofCzk(new BigDecimal("100.00"))),
                        EventCategory.create("D21"), EventCategory.create("H35")))
                .transportOffer(TransportOffer.of(TransportMode.CLUB_BUS,
                        Capacity.limited(30, Substitutes.limited(3))))
                .accommodationCapacity(Capacity.limited(20, Substitutes.unlimited()))
                .siPolicy(new SiPolicy(SiUsage.NOT_USED, true))
                .memberInfo("Bring a map")
                .baseEntryFee(Money.ofCzk(new BigDecimal("150.50")))
                .build());
        var blank = eventManagement.createEvent(anEvent()
                .location("")
                .memberInfo("   ")
                .coordinators(new LinkedHashSet<>())
                .registrationDeadlines(null)
                .categories(null)
                .transportOffer(null)
                .sharedAccommodationEnabled(null)
                .build());

        assertThat(List.of(full, blank)).allSatisfy(saved ->
                assertThat(formTag(eventManagement.getEvent(saved.getId(), true)))
                        .isEqualTo(formTag(saved)));
    }

    @Test
    @DisplayName("an outdated form is refused with 412, changes nothing and is counted once")
    void outdatedFormIsRefused(CapturedOutput output) throws Exception {
        String opened = etag();
        edit(event.getId().value(), """
                {"location": "Hill"}
                """, opened).andExpect(status().isNoContent());
        double counted = outdatedForms();

        rename(opened)
                .andExpect(status().isPreconditionFailed())
                .andExpect(jsonPath("$.type").value("/errors/concurrent-update"));

        assertThat(stored().getName()).isEqualTo("Race");
        assertThat(stored().getLocation()).isEqualTo("Hill");
        assertThat(outdatedForms()).isEqualTo(counted + 1);
        assertThat(output).contains("id=" + event.getId().value());
        assertThat(etag()).isNotEqualTo(opened);
        rename(etag()).andExpect(status().isNoContent());
    }

    @Test
    @DisplayName("an outdated form with a new ranking is refused without asking ORIS")
    void outdatedFormIsRefusedBeforeTheRankingLookup() throws Exception {
        String opened = etag();
        edit(event.getId().value(), """
                {"location": "Hill"}
                """, opened).andExpect(status().isNoContent());
        doReturn(List.of()).when(rankingLevelSource).listLevels();
        clearInvocations(rankingLevelSource);
        double counted = outdatedForms();

        edit(event.getId().value(), """
                {"ranking": "XX"}
                """, opened).andExpect(status().isPreconditionFailed());

        assertThat(outdatedForms()).isEqualTo(counted + 1);
        verify(rankingLevelSource, never()).listLevels();
    }

    @Test
    @DisplayName("a form is refused after ORIS changed the date and the date stays")
    void changeFromOrisRefusesTheForm() throws Exception {
        String opened = etag();
        Event synced = stored();
        LocalDate newDate = synced.getEventDate().plusDays(1);
        synced.syncFromOris(new Event.SyncFromOris(synced.getName(), newDate, synced.getLocation(),
                synced.getOrganizer(), null, synced.getRegistrationDeadlines(), List.of(), null, null));
        eventRepository.save(synced);

        rename(opened).andExpect(status().isPreconditionFailed());

        assertThat(stored().getEventDate()).isEqualTo(newDate);
        assertThat(stored().getName()).isEqualTo("Race");
    }

    @Test
    @DisplayName("is accepted after publishing, a registration and a car offered meanwhile")
    void registrationsAndPublishingDoNotRefuse() throws Exception {
        String opened = etag();
        eventManagement.publishEvent(event.getId());
        Member member = fixture.adult("Prihlaseny");
        mockMvc.perform(post("/api/events/{eventId}/registrations/{memberId}",
                        event.getId().value(), member.getId().uuid())
                        .with(fixture.tokenFor(member)).contentType("application/json")
                        .content("""
                                {"siCardNumber": "999999", "transportChoice": "OFFERS_CAR", "offeredCarSeats": 3}
                                """))
                .andExpect(status().isCreated());

        rename(opened).andExpect(status().isNoContent());

        assertThat(stored().getName()).isEqualTo("Renamed");
        assertThat(stored().getRegistrations()).hasSize(1);
        assertThat(stored().getCars()).hasSize(1);
    }

    @Test
    @DisplayName("an edit without If-Match is refused with 428 and changes nothing")
    void missingIfMatchIsRefused() throws Exception {
        double counted = outdatedForms();

        rename(null)
                .andExpect(status().isPreconditionRequired())
                .andExpect(jsonPath("$.type").value("/errors/invalid-request"));

        assertThat(stored().getName()).isEqualTo("Race");
        assertThat(outdatedForms()).isEqualTo(counted);
    }
}
