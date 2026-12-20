package com.klabis.events.infrastructure.restapi;

import com.klabis.members.MemberId;
import com.klabis.common.TargetGrant;
import com.klabis.common.WithKlabisMockUser;
import com.klabis.common.authorization.TargetType;
import com.klabis.common.users.Authority;
import com.klabis.events.EventId;
import com.klabis.events.EventTestDataBuilder;
import com.klabis.events.EventsWebMvcTest;
import com.klabis.events.application.EventManagementPort;
import com.klabis.events.application.EventRegistrationPort;
import com.klabis.events.application.RegisteredList;
import com.klabis.events.application.RegisteredListPort;
import com.klabis.events.application.TransportList;
import com.klabis.events.application.TransportListPort;
import com.klabis.events.domain.Event;
import com.klabis.events.domain.ParticipationState;
import com.klabis.sync.application.SyncPairingLookup;
import com.klabis.sync.domain.SyncPairing;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.hateoas.MediaTypes;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.startsWith;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@DisplayName("Event registered list and transport list API")
@EventsWebMvcTest
class EventListsControllerTest {

    private static final String MEMBER_ID = "11111111-1111-1111-1111-111111111111";
    private static final String TRAINER_ID = "44444444-4444-4444-4444-444444444444";
    private static final String COORDINATOR_ID = "cccccccc-cccc-cccc-cccc-cccccccccccc";
    private static final String MANAGER_ID = "dddddddd-dddd-dddd-dddd-dddddddddddd";
    private static final String EVENT_ID = "00000000-0000-0000-0000-0000000000e1";
    private static final String OTHER_EVENT_ID = "00000000-0000-0000-0000-0000000000e2";
    private static final byte[] BOM = {(byte) 0xEF, (byte) 0xBB, (byte) 0xBF};

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private EventManagementPort eventManagement;
    @Autowired
    private EventRegistrationPort registrationService;
    @Autowired
    private RegisteredListPort registeredListPort;
    @Autowired
    private TransportListPort transportListPort;
    @Autowired
    private SyncPairingLookup pairingLookup;

    private final EventId eventId = new EventId(UUID.fromString(EVENT_ID));

    @BeforeEach
    void stubPairingNone() {
        com.klabis.events.EventDetailStubs.delegateToGetEvent(eventManagement);
        when(pairingLookup.pairingOf(any())).thenReturn(SyncPairing.NONE);
    }

    private void stubEvent(boolean sharedTransport) {
        Event event = EventTestDataBuilder.anEventWithId(eventId)
                .withName("Zimní soustředění")
                .withSharedTransportEnabled(sharedTransport)
                .buildPublished();
        when(eventManagement.getEvent(eq(eventId), anyBoolean())).thenReturn(event);
        when(registrationService.listRegistrations(any())).thenReturn(List.of());
    }

    private void stubRegisteredList() {
        stubEvent(false);
        when(registeredListPort.getRegisteredList(eventId)).thenReturn(new RegisteredList(eventId,
                "Zimní soustředění", List.of(
                new RegisteredList.Row(eventId, new MemberId(UUID.fromString(MEMBER_ID)), "Jan", "Novák", "ZBM0001",
                        "M21", null, true, ParticipationState.PRESENT, null, "Odvoz"),
                new RegisteredList.Row(eventId, new MemberId(UUID.randomUUID()), "Eva", "Svobodová", "ZBM0002",
                        null, "8000123", false, ParticipationState.EXCUSED, "Nemoc", null))));
    }

    private void stubTransportList(boolean sharedTransport) {
        stubEvent(sharedTransport);
        when(transportListPort.getTransportList(eventId)).thenReturn(new TransportList(eventId,
                "Zimní soustředění", List.of(
                new TransportList.Row("Jan", "Novák", "+420777888999", false, TransportList.Group.CAR, "Petr Dlouhý"),
                new TransportList.Row("Eva", "Svobodová", null, true, TransportList.Group.BUS, null),
                new TransportList.Row("Karel", "Zeman", null, false, TransportList.Group.NOT_SEATED, null))));
    }

    @Nested
    @DisplayName("GET /api/events/{eventId}/registered-list")
    class RegisteredListEndpoint {

        @Test
        @DisplayName("event coordinator reads every row with participation state and excuse reason")
        @WithKlabisMockUser(memberId = COORDINATOR_ID, targetGrants = @TargetGrant(authority = Authority.EVENTS_MANAGE_REGISTRATIONS, type = TargetType.EVENT, ids = EVENT_ID))
        void coordinatorReadsList() throws Exception {
            stubRegisteredList();

            mockMvc.perform(get("/api/events/{eventId}/registered-list", EVENT_ID)
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._embedded.registeredList.length()").value(2))
                    .andExpect(jsonPath("$._embedded.registeredList[0].firstName").value("Jan"))
                    .andExpect(jsonPath("$._embedded.registeredList[0].registrationNumber").value("ZBM0001"))
                    .andExpect(jsonPath("$._embedded.registeredList[0].category").value("M21"))
                    .andExpect(jsonPath("$._embedded.registeredList[0].wantsToRentSi").value(true))
                    .andExpect(jsonPath("$._embedded.registeredList[0].participationState").value("PRESENT"))
                    .andExpect(jsonPath("$._embedded.registeredList[0].internalNote").value("Odvoz"))
                    .andExpect(jsonPath("$._embedded.registeredList[1].siCardNumber").value("8000123"))
                    .andExpect(jsonPath("$._embedded.registeredList[1].participationState").value("EXCUSED"))
                    .andExpect(jsonPath("$._embedded.registeredList[1].excuseReason").value("Nemoc"));
        }

        @Test
        @DisplayName("registrations manager reads the list as CSV with BOM, Czech header, rental marker and event-named file")
        @WithKlabisMockUser(memberId = MANAGER_ID, authorities = {Authority.EVENTS_READ, Authority.EVENTS_REGISTER_MEMBER})
        void managerReadsCsv() throws Exception {
            stubRegisteredList();

            byte[] body = mockMvc.perform(get("/api/events/{eventId}/registered-list", EVENT_ID)
                            .accept("text/csv"))
                    .andExpect(status().isOk())
                    .andExpect(header().string("Content-Type", startsWith("text/csv")))
                    .andExpect(header().string("Content-Type", containsString("UTF-8")))
                    .andExpect(header().string("Content-Disposition", containsString("attachment")))
                    .andExpect(header().string("Content-Disposition", containsString("prihlaseni-zimni-soustredeni.csv")))
                    .andReturn().getResponse().getContentAsByteArray();

            assertThat(body).startsWith(BOM);
            String csv = new String(body, 3, body.length - 3, StandardCharsets.UTF_8);
            String[] lines = csv.split("\r?\n");
            assertThat(lines[0]).isEqualTo(
                    "Jméno;Příjmení;Registrační číslo;Kategorie;Číslo čipu;Stav účasti;Důvod omluvy;Poznámka");
            assertThat(lines[1]).isEqualTo("Jan;Novák;ZBM0001;M21;půjčit;přítomen;;Odvoz");
            assertThat(lines[2]).isEqualTo("Eva;Svobodová;ZBM0002;;8000123;omluven;Nemoc;");
        }

        @Test
        @DisplayName("coordinator of another event is refused")
        @WithKlabisMockUser(memberId = COORDINATOR_ID, targetGrants = @TargetGrant(authority = Authority.EVENTS_MANAGE_REGISTRATIONS, type = TargetType.EVENT, ids = OTHER_EVENT_ID))
        void coordinatorOfOtherEventRefused() throws Exception {
            mockMvc.perform(get("/api/events/{eventId}/registered-list", EVENT_ID)
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isForbidden());
            verifyNoInteractions(registeredListPort);
        }

        @Test
        @DisplayName("trainer holding the registration authority over a trainee only is refused")
        @WithKlabisMockUser(memberId = TRAINER_ID, targetGrants = @TargetGrant(authority = Authority.EVENTS_REGISTER_MEMBER, type = TargetType.MEMBER, ids = MEMBER_ID))
        void trainerRefused() throws Exception {
            mockMvc.perform(get("/api/events/{eventId}/registered-list", EVENT_ID)
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isForbidden());
            verifyNoInteractions(registeredListPort);
        }

        @Test
        @DisplayName("ordinary member is refused for the CSV as well")
        @WithKlabisMockUser(memberId = MEMBER_ID)
        void memberRefusedCsv() throws Exception {
            mockMvc.perform(get("/api/events/{eventId}/registered-list", EVENT_ID).accept("text/csv"))
                    .andExpect(status().isForbidden());
            verifyNoInteractions(registeredListPort);
        }
    }

    @Nested
    @DisplayName("GET /api/events/{eventId}/transport-list")
    class TransportListEndpoint {

        @Test
        @DisplayName("event coordinator reads the count and the rows")
        @WithKlabisMockUser(memberId = COORDINATOR_ID, targetGrants = @TargetGrant(authority = Authority.EVENTS_MANAGE_REGISTRATIONS, type = TargetType.EVENT, ids = EVENT_ID))
        void coordinatorReadsList() throws Exception {
            stubTransportList(true);

            mockMvc.perform(get("/api/events/{eventId}/transport-list", EVENT_ID)
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.count").value(1))
                    .andExpect(jsonPath("$.rows[0].firstName").value("Jan"))
                    .andExpect(jsonPath("$.rows[0].lastName").value("Novák"))
                    .andExpect(jsonPath("$.rows[0].telephone").value("+420777888999"))
                    .andExpect(jsonPath("$.rows[0].substitute").value(false))
                    .andExpect(jsonPath("$.rows[0].group").value("CAR"))
                    .andExpect(jsonPath("$.rows[0].driverName").value("Petr Dlouhý"))
                    .andExpect(jsonPath("$.rows[1].substitute").value(true))
                    .andExpect(jsonPath("$.rows[1].group").value("BUS"))
                    .andExpect(jsonPath("$.rows[1].driverName").doesNotExist())
                    .andExpect(jsonPath("$.rows[2].group").value("NOT_SEATED"))
                    .andExpect(jsonPath("$._links.self.href").exists());
        }

        @Test
        @DisplayName("registrations manager reads the list as CSV with BOM, Czech header and event-named file")
        @WithKlabisMockUser(memberId = MANAGER_ID, authorities = {Authority.EVENTS_READ, Authority.EVENTS_REGISTER_MEMBER})
        void managerReadsCsv() throws Exception {
            stubTransportList(true);

            byte[] body = mockMvc.perform(get("/api/events/{eventId}/transport-list", EVENT_ID)
                            .accept("text/csv"))
                    .andExpect(status().isOk())
                    .andExpect(header().string("Content-Type", startsWith("text/csv")))
                    .andExpect(header().string("Content-Type", containsString("UTF-8")))
                    .andExpect(header().string("Content-Disposition", containsString("doprava-zimni-soustredeni.csv")))
                    .andReturn().getResponse().getContentAsByteArray();

            assertThat(body).startsWith(BOM);
            String csv = new String(body, 3, body.length - 3, StandardCharsets.UTF_8);
            String[] lines = csv.split("\r?\n");
            assertThat(lines[0]).isEqualTo("Jméno;Příjmení;Telefon;Doprava;Náhradník");
            assertThat(lines[1]).isEqualTo("Jan;Novák;+420777888999;Auto: Petr Dlouhý;Ne");
            assertThat(lines[2]).isEqualTo("Eva;Svobodová;;Autobus;Ano");
            assertThat(lines[3]).isEqualTo("Karel;Zeman;;;Ne");
        }

        @Test
        @DisplayName("is refused when the event does not offer shared transport")
        @WithKlabisMockUser(memberId = MANAGER_ID, authorities = {Authority.EVENTS_READ, Authority.EVENTS_REGISTER_MEMBER})
        void refusedWithoutOffer() throws Exception {
            when(transportListPort.getTransportList(eventId))
                    .thenThrow(new AccessDeniedException("Transport list is available only when the event offers shared transport"));

            mockMvc.perform(get("/api/events/{eventId}/transport-list", EVENT_ID)
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("coordinator of another event is refused")
        @WithKlabisMockUser(memberId = COORDINATOR_ID, targetGrants = @TargetGrant(authority = Authority.EVENTS_MANAGE_REGISTRATIONS, type = TargetType.EVENT, ids = OTHER_EVENT_ID))
        void coordinatorOfOtherEventRefused() throws Exception {
            stubTransportList(true);

            mockMvc.perform(get("/api/events/{eventId}/transport-list", EVENT_ID)
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isForbidden());
            verifyNoInteractions(transportListPort);
        }

        @Test
        @DisplayName("trainer holding the registration authority over a trainee only is refused")
        @WithKlabisMockUser(memberId = TRAINER_ID, targetGrants = @TargetGrant(authority = Authority.EVENTS_REGISTER_MEMBER, type = TargetType.MEMBER, ids = MEMBER_ID))
        void trainerRefused() throws Exception {
            stubTransportList(true);

            mockMvc.perform(get("/api/events/{eventId}/transport-list", EVENT_ID)
                            .accept("text/csv"))
                    .andExpect(status().isForbidden());
            verifyNoInteractions(transportListPort);
        }
    }

    @Nested
    @DisplayName("registeredList and transportList links on the event detail")
    class Links {

        private org.springframework.test.web.servlet.ResultActions getDetail(boolean sharedTransport) throws Exception {
            stubEvent(sharedTransport);
            return mockMvc.perform(get("/api/events/{id}", EVENT_ID).accept(MediaTypes.HAL_FORMS_JSON_VALUE));
        }

        @Test
        @DisplayName("coordinator sees registeredList, and transportList when the event offers shared transport")
        @WithKlabisMockUser(memberId = COORDINATOR_ID, authorities = {Authority.EVENTS_READ}, targetGrants = @TargetGrant(authority = Authority.EVENTS_MANAGE_REGISTRATIONS, type = TargetType.EVENT, ids = EVENT_ID))
        void coordinatorSeesLinks() throws Exception {
            getDetail(true)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._links.registeredList.href").exists())
                    .andExpect(jsonPath("$._links.transportList.href").exists());
        }

        @Test
        @DisplayName("coordinator sees transportList in the carpool mode without a bus")
        @WithKlabisMockUser(memberId = COORDINATOR_ID, authorities = {Authority.EVENTS_READ}, targetGrants = @TargetGrant(authority = Authority.EVENTS_MANAGE_REGISTRATIONS, type = TargetType.EVENT, ids = EVENT_ID))
        void transportLinkInCarpoolMode() throws Exception {
            Event event = EventTestDataBuilder.anEventWithId(eventId)
                    .withName("Zimní soustředění")
                    .withTransportMode(com.klabis.events.domain.TransportMode.CARPOOL)
                    .buildPublished();
            when(eventManagement.getEvent(eq(eventId), anyBoolean())).thenReturn(event);
            when(registrationService.listRegistrations(any())).thenReturn(List.of());

            mockMvc.perform(get("/api/events/{id}", EVENT_ID).accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._links.transportList.href").exists());
        }

        @Test
        @DisplayName("registrations manager does not see transportList without the shared transport offer")
        @WithKlabisMockUser(memberId = MANAGER_ID, authorities = {Authority.EVENTS_READ, Authority.EVENTS_REGISTER_MEMBER})
        void transportLinkHiddenWithoutOffer() throws Exception {
            getDetail(false)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._links.registeredList.href").exists())
                    .andExpect(jsonPath("$._links.transportList").doesNotExist());
        }

        @Test
        @DisplayName("trainer holding the registration authority over trainees only sees neither link")
        @WithKlabisMockUser(memberId = TRAINER_ID, authorities = {Authority.EVENTS_READ}, targetGrants = @TargetGrant(authority = Authority.EVENTS_REGISTER_MEMBER, type = TargetType.MEMBER, ids = MEMBER_ID))
        void hiddenFromTrainer() throws Exception {
            getDetail(true)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._links.registeredList").doesNotExist())
                    .andExpect(jsonPath("$._links.transportList").doesNotExist());
        }
    }
}
