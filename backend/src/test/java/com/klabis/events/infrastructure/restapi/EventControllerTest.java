package com.klabis.events.infrastructure.restapi;

import com.klabis.common.domain.Money;
import com.klabis.common.SelfGrants;
import com.klabis.common.TargetGrant;
import com.klabis.common.WithKlabisMockUser;
import com.klabis.common.authorization.TargetType;
import com.klabis.common.tagging.TagId;
import com.klabis.common.users.Authority;
import com.klabis.events.*;
import com.klabis.events.application.*;
import com.klabis.events.domain.*;
import com.klabis.events.domain.EventStatus;
import com.klabis.members.MemberAccommodationDto;
import com.klabis.members.MemberDto;
import com.klabis.members.MemberId;
import com.klabis.members.Members;
import com.klabis.sync.application.SyncPairingLookup;
import com.klabis.sync.domain.SyncPairing;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.hateoas.MediaTypes;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.klabis.events.EventTestDataBuilder.aRegistrationWithSharedServices;
import static org.hamcrest.Matchers.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@DisplayName("EventController API tests")
@EventsWebMvcTest
class EventControllerTest {

    private static final com.klabis.events.domain.TransportMode DOMAIN_CLUB_BUS = com.klabis.events.domain.TransportMode.CLUB_BUS;
    private static final com.klabis.events.domain.TransportMode DOMAIN_NO_TRANSPORT = com.klabis.events.domain.TransportMode.NONE;


    private static final String ADMIN_USERNAME = "admin";
    private static final String COORDINATED_EVENT_ID = AsEventCoordinator.EVENT_ID;

    private static EventTestDataBuilder aCoordinatedEvent() {
        return EventTestDataBuilder.anEventWithId(new EventId(UUID.fromString(COORDINATED_EVENT_ID)));
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private EventManagementPort eventManagementService;

    @Autowired
    private EventRegistrationPort eventRegistrationService;

    @Autowired
    private Members members;

    @Autowired
    private AccommodationListPort accommodationListService;

    @Autowired
    private SyncPairingLookup pairingLookup;

    @Autowired
    private MemberRegistrationSanctionPort memberRegistrationSanctionPort;

    @Autowired
    private RankingLevelSource rankingLevelSource;

    private void stubEventForAccommodationAuthorization(UUID eventId, boolean sharedAccommodationEnabled) {
        Event event = EventTestDataBuilder.anEventWithId(new EventId(eventId))
                .withSharedAccommodationEnabled(sharedAccommodationEnabled)
                .buildPublished();
        when(eventManagementService.getEvent(new EventId(eventId), false)).thenReturn(event);
    }

    private void stubAccommodationList(UUID eventId, Event event, Map<MemberId, MemberAccommodationDto> memberData) {
        when(eventManagementService.getEvent(new EventId(eventId), false)).thenReturn(event);
        List<AccommodationList.AccommodationListRow> rows = event.getRegistrations().stream()
                .map(registration -> new AccommodationList.AccommodationListRow(
                        eventId, registration, memberData.get(registration.memberId()), false))
                .toList();
        when(accommodationListService.getAccommodationList(new EventId(eventId)))
                .thenReturn(new AccommodationList(eventId, event.getName(), rows));
    }

    @BeforeEach
    void stubPairingNoneByDefault() {
        when(pairingLookup.pairingOf(any())).thenReturn(SyncPairing.NONE);
        when(eventManagementService.getEventDetail(any(), anyBoolean())).thenAnswer(invocation ->
                new EventDetail(eventManagementService.getEvent(invocation.getArgument(0), invocation.getArgument(1)), null));
    }

    @Nested
    @DisplayName("POST /api/events")
    class CreateEventTests {

        @Test
        @DisplayName("should return 201 with Location header and no body")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_MANAGE})
        void shouldCreateEventWithValidData() throws Exception {
            Event createdEvent = EventTestDataBuilder.anEvent().withName("Spring Cup 2026").build();

            when(eventManagementService.createEvent(any(Event.CreateEvent.class))).thenReturn(createdEvent);

            mockMvc.perform(
                            post("/api/events")
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("{\"name\":\"Spring Cup 2026\",\"eventDate\":\"2026-03-15\",\"location\":\"Forest Park\",\"organizer\":\"OOB\",\"siUsage\":\"REQUIRED\"}")
                    )
                    .andExpect(status().isCreated())
                    .andExpect(header().exists("Location"));
        }

        @Test
        @DisplayName("should pass member info to the create command")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_MANAGE})
        void shouldPassMemberInfoToCreateCommand() throws Exception {
            when(eventManagementService.createEvent(any(Event.CreateEvent.class)))
                    .thenReturn(EventTestDataBuilder.anEvent().build());

            mockMvc.perform(
                            post("/api/events")
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("{\"name\":\"Spring Cup\",\"eventDate\":\"2026-03-15\",\"organizer\":\"OOB\",\"siUsage\":\"REQUIRED\",\"memberInfo\":\"Sraz v 8:00\"}"))
                    .andExpect(status().isCreated());

            verify(eventManagementService).createEvent(argThat((Event.CreateEvent cmd) ->
                    "Sraz v 8:00".equals(cmd.memberInfo())));
        }

        @Test
        @DisplayName("should return 400 for member info longer than 2000 characters")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_MANAGE})
        void shouldReturn400ForTooLongMemberInfo() throws Exception {
            mockMvc.perform(
                            post("/api/events")
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("{\"name\":\"Spring Cup\",\"eventDate\":\"2026-03-15\",\"organizer\":\"OOB\",\"siUsage\":\"REQUIRED\",\"memberInfo\":\"" + "x".repeat(2001) + "\"}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.fieldErrors.memberInfo").exists());
        }

        @Test
        @DisplayName("should return 403 without EVENTS:MANAGE authority")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.MEMBERS_READ})
        void shouldReturn403WithoutEventsManageAuthority() throws Exception {
            when(eventManagementService.createEvent(any())).thenReturn(EventTestDataBuilder.anEvent().build());

            mockMvc.perform(
                            post("/api/events")
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("{\"name\":\"Test Event\",\"eventDate\":\"2026-05-01\",\"location\":\"Location\",\"organizer\":\"OOB\",\"siUsage\":\"REQUIRED\"}")
                    )
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("should return 400 with invalid data")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_MANAGE})
        void shouldReturn400WithInvalidData() throws Exception {
            mockMvc.perform(
                            post("/api/events")
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("{\"name\":\"\",\"eventDate\":\"2026-05-01\",\"location\":\"Location\",\"organizer\":\"OOB\",\"siUsage\":\"REQUIRED\"}")
                    )
                    .andExpect(status().isBadRequest());
        }

        /**
         * The hand-written CreateEventRequest had no @Valid on categories, so nested constraints
         * never ran: a blank name reached the domain and failed Assert.hasText as a 500, and a
         * negative fee amount was not rejected anywhere. Generating the record from the spec fixed
         * both — this pins that they stay 400s.
         */
        @Test
        @DisplayName("should return 400 for a blank category name")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_MANAGE})
        void shouldReturn400ForBlankCategoryName() throws Exception {
            mockMvc.perform(
                            post("/api/events")
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("{\"name\":\"Test Event\",\"eventDate\":\"2026-05-01\",\"organizer\":\"OOB\",\"siUsage\":\"REQUIRED\","
                                             + "\"categories\":[{\"name\":\"  \"}]}")
                    )
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("should return 400 for a negative category fee")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_MANAGE})
        void shouldReturn400ForNegativeCategoryFee() throws Exception {
            mockMvc.perform(
                            post("/api/events")
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("{\"name\":\"Test Event\",\"eventDate\":\"2026-05-01\",\"organizer\":\"OOB\",\"siUsage\":\"REQUIRED\","
                                             + "\"categories\":[{\"name\":\"H21\",\"fee\":{\"amount\":-1,\"currency\":\"CZK\"}}]}")
                    )
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("should pass the shared-service offer flags to the service on create")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_MANAGE})
        void shouldPassSharedServiceFlagsOnCreate() throws Exception {
            Event createdEvent = EventTestDataBuilder.anEvent()
                    .withName("Spring Cup 2026")
                    .withSharedTransportEnabled(true)
                    .withSharedAccommodationEnabled(true)
                    .build();
            when(eventManagementService.createEvent(any(Event.CreateEvent.class))).thenReturn(createdEvent);

            mockMvc.perform(
                            post("/api/events")
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("{\"name\":\"Spring Cup 2026\",\"eventDate\":\"2026-03-15\",\"organizer\":\"OOB\",\"siUsage\":\"REQUIRED\","
                                             + "\"transportMode\":\"CLUB_BUS\",\"sharedAccommodationEnabled\":true}")
                    )
                    .andExpect(status().isCreated());

            verify(eventManagementService).createEvent(argThat((Event.CreateEvent cmd) ->
                    cmd.transportOffer().hasBus()
                    && Boolean.TRUE.equals(cmd.sharedAccommodationEnabled())));
        }

        @ParameterizedTest
        @ValueSource(strings = {"CARPOOL", "COMBINED"})
        @DisplayName("should accept the car transport modes on create")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_MANAGE})
        void shouldCreateEventWithCarTransportMode(String mode) throws Exception {
            Event createdEvent = EventTestDataBuilder.anEvent().withName("Spring Cup 2026").build();
            when(eventManagementService.createEvent(any(Event.CreateEvent.class))).thenReturn(createdEvent);

            mockMvc.perform(post("/api/events")
                            .contentType("application/json")
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                            .content("{\"name\":\"Spring Cup 2026\",\"eventDate\":\"2026-03-15\",\"organizer\":\"OOB\","
                                     + "\"siUsage\":\"REQUIRED\",\"transportMode\":\"" + mode + "\"}"))
                    .andExpect(status().isCreated());

            verify(eventManagementService).createEvent(argThat((Event.CreateEvent cmd) ->
                    cmd.transportOffer().mode() == com.klabis.events.domain.TransportMode.valueOf(mode)));
        }

        private String createBody(String busFields) {
            return "{\"name\":\"Spring Cup 2026\",\"eventDate\":\"2026-03-15\",\"organizer\":\"OOB\",\"siUsage\":\"REQUIRED\","
                   + "\"transportMode\":\"CLUB_BUS\"" + busFields + "}";
        }

        private org.springframework.test.web.servlet.ResultActions postCreate(String busFields) throws Exception {
            return mockMvc.perform(post("/api/events")
                    .contentType("application/json")
                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    .content(createBody(busFields)));
        }

        @Test
        @DisplayName("should pass bus capacity and substitutes to the service on create")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_MANAGE})
        void shouldPassBusCapacityOnCreate() throws Exception {
            when(eventManagementService.createEvent(any(Event.CreateEvent.class)))
                    .thenReturn(EventTestDataBuilder.anEvent().build());

            postCreate(",\"busCapacity\":15,\"busSubstitutes\":3").andExpect(status().isCreated());

            verify(eventManagementService).createEvent(argThat((Event.CreateEvent cmd) ->
                    Capacity.limited(15, Substitutes.limited(3)).equals(cmd.transportOffer().busCapacity())));
        }

        @Test
        @DisplayName("should create the event without a limit when capacity and substitutes are empty")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_MANAGE})
        void shouldCreateWithoutBusCapacity() throws Exception {
            when(eventManagementService.createEvent(any(Event.CreateEvent.class)))
                    .thenReturn(EventTestDataBuilder.anEvent().build());

            postCreate("").andExpect(status().isCreated());

            verify(eventManagementService).createEvent(argThat((Event.CreateEvent cmd) ->
                    Capacity.unlimited().equals(cmd.transportOffer().busCapacity())));
        }

        @Test
        @DisplayName("should treat empty substitutes of a limited capacity as unlimited substitutes")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_MANAGE})
        void shouldTreatEmptySubstitutesAsUnlimited() throws Exception {
            when(eventManagementService.createEvent(any(Event.CreateEvent.class)))
                    .thenReturn(EventTestDataBuilder.anEvent().build());

            postCreate(",\"busCapacity\":15").andExpect(status().isCreated());

            verify(eventManagementService).createEvent(argThat((Event.CreateEvent cmd) ->
                    Capacity.limited(15, Substitutes.unlimited()).equals(cmd.transportOffer().busCapacity())));
        }

        @Test
        @DisplayName("should reject capacity lower than 1")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_MANAGE})
        void shouldRejectCapacityBelowOne() throws Exception {
            postCreate(",\"busCapacity\":0").andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.fieldErrors.busCapacity").exists());
            postCreate(",\"busCapacity\":-3").andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.fieldErrors.busCapacity").exists());
        }

        @Test
        @DisplayName("should reject a fractional capacity")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_MANAGE})
        void shouldRejectFractionalCapacity() throws Exception {
            postCreate(",\"busCapacity\":2.5").andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("should reject negative or fractional substitutes")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_MANAGE})
        void shouldRejectInvalidSubstitutes() throws Exception {
            postCreate(",\"busCapacity\":15,\"busSubstitutes\":-1").andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.fieldErrors.busSubstitutes").exists());
            postCreate(",\"busCapacity\":15,\"busSubstitutes\":1.5").andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("should reject substitutes without a capacity")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_MANAGE})
        void shouldRejectSubstitutesWithoutCapacity() throws Exception {
            postCreate(",\"busSubstitutes\":3").andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.type").value("/errors/substitutes-without-capacity"))
                    .andExpect(jsonPath("$.field").value("busSubstitutes"));
        }

        @Test
        @DisplayName("should pass accommodation capacity and substitutes to the service on create")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_MANAGE})
        void shouldPassAccommodationCapacityOnCreate() throws Exception {
            when(eventManagementService.createEvent(any(Event.CreateEvent.class)))
                    .thenReturn(EventTestDataBuilder.anEvent().build());

            postCreate(",\"sharedAccommodationEnabled\":true,\"accommodationCapacity\":20,\"accommodationSubstitutes\":3")
                    .andExpect(status().isCreated());

            verify(eventManagementService).createEvent(argThat((Event.CreateEvent cmd) ->
                    Capacity.limited(20, Substitutes.limited(3)).equals(cmd.accommodationCapacity())));
        }

        @Test
        @DisplayName("should create the event without an accommodation limit when capacity is empty")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_MANAGE})
        void shouldCreateWithoutAccommodationCapacity() throws Exception {
            when(eventManagementService.createEvent(any(Event.CreateEvent.class)))
                    .thenReturn(EventTestDataBuilder.anEvent().build());

            postCreate(",\"sharedAccommodationEnabled\":true").andExpect(status().isCreated());

            verify(eventManagementService).createEvent(argThat((Event.CreateEvent cmd) ->
                    Capacity.unlimited().equals(cmd.accommodationCapacity())));
        }

        @Test
        @DisplayName("should reject invalid accommodation capacity and substitutes on create")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_MANAGE})
        void shouldRejectInvalidAccommodationValuesOnCreate() throws Exception {
            postCreate(",\"accommodationCapacity\":0").andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.fieldErrors.accommodationCapacity").exists());
            postCreate(",\"accommodationCapacity\":-3").andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.fieldErrors.accommodationCapacity").exists());
            postCreate(",\"accommodationCapacity\":2.5").andExpect(status().isBadRequest());
            postCreate(",\"accommodationCapacity\":10,\"accommodationSubstitutes\":-1")
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.fieldErrors.accommodationSubstitutes").exists());
        }

        @Test
        @DisplayName("should reject accommodation substitutes without a capacity")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_MANAGE})
        void shouldRejectAccommodationSubstitutesWithoutCapacity() throws Exception {
            postCreate(",\"accommodationSubstitutes\":3").andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.type").value("/errors/substitutes-without-capacity"))
                    .andExpect(jsonPath("$.field").value("accommodationSubstitutes"));
        }

        @Test
        @DisplayName("should create the event without transport when the request omits the transport mode")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_MANAGE})
        void shouldDefaultTransportModeToNoneOnCreate() throws Exception {
            Event createdEvent = EventTestDataBuilder.anEvent().withName("Spring Cup 2026").build();
            when(eventManagementService.createEvent(any(Event.CreateEvent.class))).thenReturn(createdEvent);

            mockMvc.perform(
                            post("/api/events")
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("{\"name\":\"Spring Cup 2026\",\"eventDate\":\"2026-03-15\",\"organizer\":\"OOB\",\"siUsage\":\"REQUIRED\"}")
                    )
                    .andExpect(status().isCreated());

            verify(eventManagementService).createEvent(argThat((Event.CreateEvent cmd) ->
                    TransportOffer.none().equals(cmd.transportOffer())));
        }

        @Test
        @DisplayName("should return 400 when siUsage is missing")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_MANAGE})
        void shouldReturn400WhenSiUsageMissing() throws Exception {
            mockMvc.perform(
                            post("/api/events")
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("{\"name\":\"Spring Cup 2026\",\"eventDate\":\"2026-03-15\",\"organizer\":\"OOB\"}")
                    )
                    .andExpect(status().isBadRequest());

            verifyNoInteractions(eventManagementService);
        }

        @Test
        @DisplayName("should pass the SI policy to the service on create, with rental off by default")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_MANAGE})
        void shouldPassSiPolicyOnCreate() throws Exception {
            when(eventManagementService.createEvent(any(Event.CreateEvent.class)))
                    .thenReturn(EventTestDataBuilder.anEvent().build());

            mockMvc.perform(
                            post("/api/events")
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("{\"name\":\"Spring Cup 2026\",\"eventDate\":\"2026-03-15\",\"organizer\":\"OOB\",\"siUsage\":\"OPTIONAL\"}")
                    )
                    .andExpect(status().isCreated());

            verify(eventManagementService).createEvent(argThat((Event.CreateEvent cmd) ->
                    SiPolicy.of(SiUsage.OPTIONAL, false).equals(cmd.siPolicy())));
        }

        @Test
        @DisplayName("should pass rental allowed to the service on create")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_MANAGE})
        void shouldPassSiRentalAllowedOnCreate() throws Exception {
            when(eventManagementService.createEvent(any(Event.CreateEvent.class)))
                    .thenReturn(EventTestDataBuilder.anEvent().build());

            mockMvc.perform(
                            post("/api/events")
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("{\"name\":\"Spring Cup 2026\",\"eventDate\":\"2026-03-15\",\"organizer\":\"OOB\",\"siUsage\":\"REQUIRED\",\"siRentalAllowed\":true}")
                    )
                    .andExpect(status().isCreated());

            verify(eventManagementService).createEvent(argThat((Event.CreateEvent cmd) ->
                    SiPolicy.of(SiUsage.REQUIRED, true).equals(cmd.siPolicy())));
        }

        @Test
        @DisplayName("should return 400 for an unknown siUsage")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_MANAGE})
        void shouldReturn400ForUnknownSiUsage() throws Exception {
            mockMvc.perform(
                            post("/api/events")
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("{\"name\":\"Spring Cup 2026\",\"eventDate\":\"2026-03-15\",\"organizer\":\"OOB\",\"siUsage\":\"SOMETIMES\"}")
                    )
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("should pass the base entry fee with its currency to the service on create")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_MANAGE})
        void shouldPassBaseEntryFeeOnCreate() throws Exception {
            when(eventManagementService.createEvent(any(Event.CreateEvent.class)))
                    .thenReturn(EventTestDataBuilder.anEvent().build());

            mockMvc.perform(
                            post("/api/events")
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("{\"name\":\"Spring Cup 2026\",\"eventDate\":\"2026-03-15\",\"organizer\":\"OOB\",\"siUsage\":\"REQUIRED\","
                                             + "\"baseEntryFee\":\"20 EUR\"}")
                    )
                    .andExpect(status().isCreated());

            verify(eventManagementService).createEvent(argThat((Event.CreateEvent cmd) ->
                    Money.of(new java.math.BigDecimal("20"), java.util.Currency.getInstance("EUR")).equals(cmd.baseEntryFee())));
        }

        @ParameterizedTest
        @ValueSource(strings = {"-1 CZK", "100 XYZ"})
        @DisplayName("should return a field error for a negative or invalid base entry fee on create")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_MANAGE})
        void shouldReturnFieldErrorForRefusedBaseEntryFeeOnCreate(String fee) throws Exception {
            mockMvc.perform(
                            post("/api/events")
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("{\"name\":\"Spring Cup 2026\",\"eventDate\":\"2026-03-15\",\"organizer\":\"OOB\",\"siUsage\":\"REQUIRED\","
                                             + "\"baseEntryFee\":\"" + fee + "\"}")
                    )
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.fieldErrors.baseEntryFee").exists());
        }

        @Test
        @DisplayName("should return a field error with the row path for a refused category fee on create")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_MANAGE})
        void shouldReturnFieldErrorForRefusedCategoryFeeOnCreate() throws Exception {
            mockMvc.perform(
                            post("/api/events")
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("""
                                            {"name":"Category Event","eventDate":"2026-08-20","organizer":"OOB","siUsage":"REQUIRED",
                                             "categories":[{"name":"M21","fee":"200"},{"name":"W21","fee":"-5"}]}
                                            """)
                    )
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.fieldErrors['categories[1].fee']").value("Částka nesmí být záporná"));
        }

        @Test
        @DisplayName("should return 201 when location is omitted")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_MANAGE})
        void shouldCreateEventWithoutLocation() throws Exception {
            Event createdEvent = EventTestDataBuilder.anEvent().withName("Event No Location").build();
            when(eventManagementService.createEvent(any(Event.CreateEvent.class))).thenReturn(createdEvent);

            mockMvc.perform(
                            post("/api/events")
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("{\"name\":\"Event No Location\",\"eventDate\":\"2026-08-20\",\"organizer\":\"OOB\",\"siUsage\":\"REQUIRED\"}")
                    )
                    .andExpect(status().isCreated())
                    .andExpect(header().exists("Location"));
        }

        @Test
        @DisplayName("should return 201 when single deadline is provided in deadlines array")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_MANAGE})
        void shouldCreateEventWithSingleDeadline() throws Exception {
            Event createdEvent = EventTestDataBuilder.anEvent().withName("Deadline Event 2026").build();
            when(eventManagementService.createEvent(any(Event.CreateEvent.class))).thenReturn(createdEvent);

            mockMvc.perform(
                            post("/api/events")
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("{\"name\":\"Deadline Event 2026\",\"eventDate\":\"2026-08-20\",\"location\":\"Forest Park\",\"organizer\":\"OOB\",\"siUsage\":\"REQUIRED\",\"deadlines\":[\"2026-08-10\"]}")
                    )
                    .andExpect(status().isCreated())
                    .andExpect(header().exists("Location"));

            verify(eventManagementService).createEvent(argThat((Event.CreateEvent cmd) ->
                    cmd.registrationDeadlines().deadline1().map(d -> d.equals(LocalDate.of(2026, 8, 10))).orElse(false)
                    && cmd.registrationDeadlines().deadline2().isEmpty()
            ));
        }

        @Test
        @DisplayName("should return 201 when three deadlines are provided in deadlines array")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_MANAGE})
        void shouldCreateEventWithThreeDeadlines() throws Exception {
            Event createdEvent = EventTestDataBuilder.anEvent().withName("Multi-Deadline Event").build();
            when(eventManagementService.createEvent(any(Event.CreateEvent.class))).thenReturn(createdEvent);

            mockMvc.perform(
                            post("/api/events")
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("{\"name\":\"Multi-Deadline Event\",\"eventDate\":\"2026-09-20\",\"organizer\":\"OOB\",\"siUsage\":\"REQUIRED\",\"deadlines\":[\"2026-08-01\",\"2026-08-15\",\"2026-09-01\"]}")
                    )
                    .andExpect(status().isCreated());

            verify(eventManagementService).createEvent(argThat((Event.CreateEvent cmd) ->
                    cmd.registrationDeadlines().deadline1().map(d -> d.equals(LocalDate.of(2026, 8, 1))).orElse(false)
                    && cmd.registrationDeadlines().deadline2().map(d -> d.equals(LocalDate.of(2026, 8, 15))).orElse(false)
                    && cmd.registrationDeadlines().deadline3().map(d -> d.equals(LocalDate.of(2026, 9, 1))).orElse(false)
            ));
        }

        @Test
        @DisplayName("should return 400 when deadlines are out of order")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_MANAGE})
        void shouldRejectOutOfOrderDeadlines() throws Exception {
            mockMvc.perform(
                            post("/api/events")
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("{\"name\":\"Bad Deadlines\",\"eventDate\":\"2026-09-20\",\"organizer\":\"OOB\",\"siUsage\":\"REQUIRED\",\"deadlines\":[\"2026-08-15\",\"2026-08-01\"]}")
                    )
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.type").value("/errors/validation-failed"))
                    .andExpect(jsonPath("$.fieldErrors.deadlines").value("Termíny uzávěrek musí jít po sobě"));
        }

        @Test
        @DisplayName("should return 400 when more than 3 deadlines are provided")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_MANAGE})
        void shouldRejectMoreThanThreeDeadlines() throws Exception {
            mockMvc.perform(
                            post("/api/events")
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("{\"name\":\"Too Many Deadlines\",\"eventDate\":\"2026-10-20\",\"organizer\":\"OOB\",\"siUsage\":\"REQUIRED\",\"deadlines\":[\"2026-08-01\",\"2026-08-15\",\"2026-09-01\",\"2026-09-15\"]}")
                    )
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("should create categories with generated ids and optional fee")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_MANAGE})
        void shouldCreateEventWithStructuredCategories() throws Exception {
            Event createdEvent = EventTestDataBuilder.anEvent().withName("Category Event").build();
            when(eventManagementService.createEvent(any(Event.CreateEvent.class))).thenReturn(createdEvent);

            mockMvc.perform(
                            post("/api/events")
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("""
                                            {"name":"Category Event","eventDate":"2026-08-20","organizer":"OOB","siUsage":"REQUIRED",
                                             "categories":[
                                               {"name":"M21","fee":"200"},
                                               {"name":"W21"}
                                             ]}
                                            """)
                    )
                    .andExpect(status().isCreated());

            verify(eventManagementService).createEvent(argThat((Event.CreateEvent cmd) ->
                    cmd.categories().size() == 2
                    && cmd.categories().stream().allMatch(c -> c.id() != null && c.orisId() == null)
                    && cmd.categories().stream().anyMatch(c -> c.name().equals("M21")
                            && c.fee().equals(java.util.Optional.of(Money.ofCzk(new java.math.BigDecimal("200")))))
                    && cmd.categories().stream().anyMatch(c -> c.name().equals("W21") && c.fee().isEmpty())
            ));
        }
    }

    @Nested
    @DisplayName("PATCH /api/events/{id}")
    class UpdateEventTests {

        private Event defaultExistingEvent;

        @org.junit.jupiter.api.BeforeEach
        void setUpExistingEvent() {
            defaultExistingEvent = EventTestDataBuilder.anEvent()
                    .withName("Existing Event")
                    .withDate(LocalDate.of(2026, 5, 1))
                    .withLocation("Existing Location")
                    .withOrganizer("OOB")
                    .build();
            when(eventManagementService.getEvent(any(), eq(true))).thenReturn(defaultExistingEvent);
        }

        private UUID eventWithCategories(EventCategory... categories) {
            defaultExistingEvent = EventTestDataBuilder.anEvent()
                    .withName("Existing Event")
                    .withDate(LocalDate.of(2026, 5, 1))
                    .withOrganizer("OOB")
                    .withCategories(List.of(categories))
                    .build();
            when(eventManagementService.getEvent(any(), eq(true))).thenReturn(defaultExistingEvent);
            return defaultExistingEvent.getId().value();
        }

        @Test
        @DisplayName("should return 204 No Content")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_MANAGE})
        void shouldUpdateEventSuccessfully() throws Exception {
            UUID eventId = UUID.randomUUID();

            mockMvc.perform(
                            patch("/api/events/{id}", eventId)
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("{\"name\":\"Updated Event\",\"eventDate\":\"2026-05-15\",\"location\":\"Updated Location\",\"organizer\":\"PRG\",\"websiteUrl\":\"https://updated.com\"}")
                    )
                    .andExpect(status().isNoContent());
        }

        @Test
        @DisplayName("should return 403 without EVENTS:MANAGE authority")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.MEMBERS_READ})
        void shouldReturn403WhenUpdatingWithoutAuthority() throws Exception {
            when(eventManagementService.getEvent(any(), anyBoolean())).thenReturn(EventTestDataBuilder.anEvent().build());

            UUID eventId = UUID.randomUUID();

            mockMvc.perform(
                            patch("/api/events/{id}", eventId)
                                    .contentType("application/json")
                                    .content("{\"name\":\"Updated Event\",\"eventDate\":\"2026-05-01\",\"location\":\"Location\",\"organizer\":\"OOB\",\"siUsage\":\"REQUIRED\"}")
                    )
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("should return 204 when location is absent — location kept from existing event")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_MANAGE})
        void shouldUpdateEventWithNullLocation() throws Exception {
            UUID eventId = UUID.randomUUID();

            mockMvc.perform(
                            patch("/api/events/{id}", eventId)
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("{\"name\":\"Updated Event No Location\",\"eventDate\":\"2026-05-15\",\"organizer\":\"PRG\"}")
                    )
                    .andExpect(status().isNoContent());
        }

        @Test
        @DisplayName("should return 204 when updating with two deadlines")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_MANAGE})
        void shouldUpdateEventWithTwoDeadlines() throws Exception {
            UUID eventId = UUID.randomUUID();

            mockMvc.perform(
                            patch("/api/events/{id}", eventId)
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("{\"name\":\"Updated Race\",\"eventDate\":\"2026-09-20\",\"location\":\"Forest\",\"organizer\":\"OOB\",\"deadlines\":[\"2026-09-01\",\"2026-09-10\"]}")
                    )
                    .andExpect(status().isNoContent());

            verify(eventManagementService).updateEvent(any(), argThat((Event.UpdateEvent cmd) ->
                    cmd.registrationDeadlines().deadline1().map(d -> d.equals(LocalDate.of(2026, 9, 1))).orElse(false)
                    && cmd.registrationDeadlines().deadline2().map(d -> d.equals(LocalDate.of(2026, 9, 10))).orElse(false)
            ));
        }

        @Test
        @DisplayName("should pass a present shared-service flag to the service and keep an absent one unchanged")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_MANAGE})
        void shouldOverlaySharedServiceFlagsOnUpdate() throws Exception {
            UUID eventId = UUID.randomUUID();
            defaultExistingEvent = EventTestDataBuilder.anEvent()
                    .withName("Existing Event")
                    .withDate(LocalDate.of(2026, 5, 1))
                    .withOrganizer("OOB")
                    .withSharedTransportEnabled(true)
                    .withSharedAccommodationEnabled(false)
                    .build();
            when(eventManagementService.getEvent(any(), eq(true))).thenReturn(defaultExistingEvent);

            mockMvc.perform(
                            patch("/api/events/{id}", eventId)
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("{\"sharedAccommodationEnabled\":true}")
                    )
                    .andExpect(status().isNoContent());

            verify(eventManagementService).updateEvent(any(), argThat((Event.UpdateEvent cmd) ->
                    Boolean.TRUE.equals(cmd.sharedAccommodationEnabled())
                    && cmd.transportOffer().hasBus()));
        }

        @Test
        @DisplayName("should pass a present transport mode to the service")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_MANAGE})
        void shouldApplyTransportModeOnUpdate() throws Exception {
            UUID eventId = UUID.randomUUID();
            defaultExistingEvent = EventTestDataBuilder.anEvent()
                    .withName("Existing Event")
                    .withDate(LocalDate.of(2026, 5, 1))
                    .withOrganizer("OOB")
                    .withSharedTransportEnabled(false)
                    .build();
            when(eventManagementService.getEvent(any(), eq(true))).thenReturn(defaultExistingEvent);

            mockMvc.perform(
                            patch("/api/events/{id}", eventId)
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("{\"transportMode\":\"CLUB_BUS\"}")
                    )
                    .andExpect(status().isNoContent());

            verify(eventManagementService).updateEvent(any(), argThat((Event.UpdateEvent cmd) ->
                    cmd.transportOffer().hasBus()));
        }

        @ParameterizedTest
        @ValueSource(strings = {"CARPOOL", "COMBINED"})
        @DisplayName("should accept the car transport modes on update")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_MANAGE})
        void shouldUpdateEventWithCarTransportMode(String mode) throws Exception {
            givenEventWithBus(TransportOffer.none());

            patchBus("{\"transportMode\":\"" + mode + "\"}").andExpect(status().isNoContent());

            verify(eventManagementService).updateEvent(any(), argThat((Event.UpdateEvent cmd) ->
                    cmd.transportOffer().mode() == com.klabis.events.domain.TransportMode.valueOf(mode)));
        }

        private org.springframework.test.web.servlet.ResultActions patchBus(String body) throws Exception {
            return mockMvc.perform(patch("/api/events/{id}", UUID.randomUUID())
                    .contentType("application/json")
                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    .content(body));
        }

        private void givenEventWithBus(TransportOffer offer) {
            defaultExistingEvent = EventTestDataBuilder.anEvent()
                    .withName("Existing Event")
                    .withDate(LocalDate.of(2026, 5, 1))
                    .withOrganizer("OOB")
                    .withTransportOffer(offer)
                    .build();
            when(eventManagementService.getEvent(any(), eq(true))).thenReturn(defaultExistingEvent);
        }

        private void verifyUpdatedOffer(TransportOffer expected) {
            verify(eventManagementService).updateEvent(any(), argThat((Event.UpdateEvent cmd) ->
                    expected.equals(cmd.transportOffer())));
        }

        @Test
        @DisplayName("should set bus capacity and substitutes on update")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_MANAGE})
        void shouldSetBusCapacityOnUpdate() throws Exception {
            givenEventWithBus(TransportOffer.of(DOMAIN_CLUB_BUS));

            patchBus("{\"busCapacity\":15,\"busSubstitutes\":3}").andExpect(status().isNoContent());

            verifyUpdatedOffer(TransportOffer.of(DOMAIN_CLUB_BUS, Capacity.limited(15, Substitutes.limited(3))));
        }

        @Test
        @DisplayName("should keep capacity and substitutes when the request does not mention them")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_MANAGE})
        void shouldKeepBusCapacityWhenAbsent() throws Exception {
            TransportOffer offer = TransportOffer.of(DOMAIN_CLUB_BUS, Capacity.limited(15, Substitutes.limited(3)));
            givenEventWithBus(offer);

            patchBus("{\"name\":\"Renamed\"}").andExpect(status().isNoContent());

            verifyUpdatedOffer(offer);
        }

        @Test
        @DisplayName("should change only the capacity and keep the substitutes")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_MANAGE})
        void shouldChangeOnlyCapacity() throws Exception {
            givenEventWithBus(TransportOffer.of(DOMAIN_CLUB_BUS, Capacity.limited(15, Substitutes.limited(3))));

            patchBus("{\"busCapacity\":10}").andExpect(status().isNoContent());

            verifyUpdatedOffer(TransportOffer.of(DOMAIN_CLUB_BUS, Capacity.limited(10, Substitutes.limited(3))));
        }

        @Test
        @DisplayName("should clear capacity and its substitutes when capacity is null")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_MANAGE})
        void shouldClearBusCapacity() throws Exception {
            givenEventWithBus(TransportOffer.of(DOMAIN_CLUB_BUS, Capacity.limited(15, Substitutes.limited(3))));

            patchBus("{\"busCapacity\":null}").andExpect(status().isNoContent());

            verifyUpdatedOffer(TransportOffer.of(DOMAIN_CLUB_BUS));
        }

        @Test
        @DisplayName("should make substitutes unlimited when substitutes are null")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_MANAGE})
        void shouldClearSubstitutes() throws Exception {
            givenEventWithBus(TransportOffer.of(DOMAIN_CLUB_BUS, Capacity.limited(15, Substitutes.limited(3))));

            patchBus("{\"busSubstitutes\":null}").andExpect(status().isNoContent());

            verifyUpdatedOffer(TransportOffer.of(DOMAIN_CLUB_BUS, Capacity.limited(15, Substitutes.unlimited())));
        }

        @Test
        @DisplayName("should set capacity on an event that had none, with unlimited substitutes")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_MANAGE})
        void shouldSetCapacityOnUnlimitedEvent() throws Exception {
            givenEventWithBus(TransportOffer.of(DOMAIN_CLUB_BUS));

            patchBus("{\"busCapacity\":5}").andExpect(status().isNoContent());

            verifyUpdatedOffer(TransportOffer.of(DOMAIN_CLUB_BUS, Capacity.limited(5, Substitutes.unlimited())));
        }

        @Test
        @DisplayName("should keep capacity when only the transport mode changes")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_MANAGE})
        void shouldKeepCapacityWhenModeChanges() throws Exception {
            Capacity capacity = Capacity.limited(15, Substitutes.limited(3));
            givenEventWithBus(TransportOffer.of(DOMAIN_CLUB_BUS, capacity));

            patchBus("{\"transportMode\":\"NONE\"}").andExpect(status().isNoContent());

            verifyUpdatedOffer(TransportOffer.of(DOMAIN_NO_TRANSPORT, capacity));
        }

        @Test
        @DisplayName("should reject invalid capacity and substitutes on update")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_MANAGE})
        void shouldRejectInvalidBusValuesOnUpdate() throws Exception {
            patchBus("{\"busCapacity\":0}").andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.fieldErrors.busCapacity").exists());
            patchBus("{\"busCapacity\":1.5}").andExpect(status().isBadRequest());
            patchBus("{\"busSubstitutes\":-1}").andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.fieldErrors.busSubstitutes").exists());
        }

        @Test
        @DisplayName("should reject substitutes sent without any resulting capacity")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_MANAGE})
        void shouldRejectSubstitutesWithoutCapacityOnUpdate() throws Exception {
            givenEventWithBus(TransportOffer.of(DOMAIN_CLUB_BUS));

            patchBus("{\"busSubstitutes\":3}").andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.type").value("/errors/substitutes-without-capacity"));
            patchBus("{\"busCapacity\":null,\"busSubstitutes\":3}").andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.type").value("/errors/substitutes-without-capacity"));
        }

        private void givenEventWithAccommodation(Capacity capacity) {
            defaultExistingEvent = EventTestDataBuilder.anEvent()
                    .withName("Existing Event")
                    .withDate(LocalDate.of(2026, 5, 1))
                    .withOrganizer("OOB")
                    .withSharedAccommodationEnabled(true)
                    .withAccommodationCapacity(capacity)
                    .build();
            when(eventManagementService.getEvent(any(), eq(true))).thenReturn(defaultExistingEvent);
        }

        private void verifyUpdatedAccommodation(Capacity expected) {
            verify(eventManagementService).updateEvent(any(), argThat((Event.UpdateEvent cmd) ->
                    expected.equals(cmd.accommodationCapacity())));
        }

        @Test
        @DisplayName("should set accommodation capacity and substitutes on update")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_MANAGE})
        void shouldSetAccommodationCapacityOnUpdate() throws Exception {
            givenEventWithAccommodation(Capacity.unlimited());

            patchBus("{\"accommodationCapacity\":20,\"accommodationSubstitutes\":3}")
                    .andExpect(status().isNoContent());

            verifyUpdatedAccommodation(Capacity.limited(20, Substitutes.limited(3)));
        }

        @Test
        @DisplayName("should keep accommodation capacity when the request does not mention it")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_MANAGE})
        void shouldKeepAccommodationCapacityWhenAbsent() throws Exception {
            Capacity capacity = Capacity.limited(20, Substitutes.limited(3));
            givenEventWithAccommodation(capacity);

            patchBus("{\"sharedAccommodationEnabled\":false}").andExpect(status().isNoContent());

            verifyUpdatedAccommodation(capacity);
        }

        @Test
        @DisplayName("should clear accommodation capacity and its substitutes when capacity is null")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_MANAGE})
        void shouldClearAccommodationCapacity() throws Exception {
            givenEventWithAccommodation(Capacity.limited(20, Substitutes.limited(3)));

            patchBus("{\"accommodationCapacity\":null}").andExpect(status().isNoContent());

            verifyUpdatedAccommodation(Capacity.unlimited());
        }

        @Test
        @DisplayName("should make accommodation substitutes unlimited when substitutes are null")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_MANAGE})
        void shouldClearAccommodationSubstitutes() throws Exception {
            givenEventWithAccommodation(Capacity.limited(20, Substitutes.limited(3)));

            patchBus("{\"accommodationSubstitutes\":null}").andExpect(status().isNoContent());

            verifyUpdatedAccommodation(Capacity.limited(20, Substitutes.unlimited()));
        }

        @Test
        @DisplayName("should reject invalid accommodation values and substitutes without capacity on update")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_MANAGE})
        void shouldRejectInvalidAccommodationValuesOnUpdate() throws Exception {
            givenEventWithAccommodation(Capacity.unlimited());

            patchBus("{\"accommodationCapacity\":0}").andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.fieldErrors.accommodationCapacity").exists());
            patchBus("{\"accommodationCapacity\":1.5}").andExpect(status().isBadRequest());
            patchBus("{\"accommodationSubstitutes\":-1}").andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.fieldErrors.accommodationSubstitutes").exists());
            patchBus("{\"accommodationSubstitutes\":3}").andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.type").value("/errors/substitutes-without-capacity"))
                    .andExpect(jsonPath("$.field").value("accommodationSubstitutes"));
        }

        @Test
        @DisplayName("should apply a present siUsage and siRentalAllowed to the command")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_MANAGE})
        void shouldOverlaySiPolicyOnUpdate() throws Exception {
            mockMvc.perform(
                            patch("/api/events/{id}", UUID.randomUUID())
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("{\"siUsage\":\"OPTIONAL\",\"siRentalAllowed\":false}")
                    )
                    .andExpect(status().isNoContent());

            verify(eventManagementService).updateEvent(any(), argThat((Event.UpdateEvent cmd) ->
                    SiPolicy.of(SiUsage.OPTIONAL, false).equals(cmd.siPolicy())));
        }

        @Test
        @DisplayName("should keep the current SI policy when siUsage is absent")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_MANAGE})
        void shouldKeepSiPolicyWhenSiUsageAbsent() throws Exception {
            defaultExistingEvent = EventTestDataBuilder.anEvent()
                    .withSiPolicy(SiPolicy.of(SiUsage.OPTIONAL, true))
                    .build();
            when(eventManagementService.getEvent(any(), eq(true))).thenReturn(defaultExistingEvent);

            mockMvc.perform(
                            patch("/api/events/{id}", UUID.randomUUID())
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("{\"name\":\"Renamed\"}")
                    )
                    .andExpect(status().isNoContent());

            verify(eventManagementService).updateEvent(any(), argThat((Event.UpdateEvent cmd) ->
                    SiPolicy.of(SiUsage.OPTIONAL, true).equals(cmd.siPolicy())));
        }

        @Test
        @DisplayName("should keep the current usage when siUsage is explicitly null")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_MANAGE})
        void shouldKeepSiUsageWhenExplicitNull() throws Exception {
            defaultExistingEvent = EventTestDataBuilder.anEvent()
                    .withSiPolicy(SiPolicy.of(SiUsage.OPTIONAL, true))
                    .build();
            when(eventManagementService.getEvent(any(), eq(true))).thenReturn(defaultExistingEvent);

            mockMvc.perform(
                            patch("/api/events/{id}", UUID.randomUUID())
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("{\"siUsage\":null,\"siRentalAllowed\":false}")
                    )
                    .andExpect(status().isNoContent());

            verify(eventManagementService).updateEvent(any(), argThat((Event.UpdateEvent cmd) ->
                    SiPolicy.of(SiUsage.OPTIONAL, false).equals(cmd.siPolicy())));
        }

        @Test
        @DisplayName("should keep the current rental setting when only siUsage is sent")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_MANAGE})
        void shouldKeepRentalWhenOnlySiUsageSent() throws Exception {
            defaultExistingEvent = EventTestDataBuilder.anEvent()
                    .withSiPolicy(SiPolicy.of(SiUsage.REQUIRED, true))
                    .build();
            when(eventManagementService.getEvent(any(), eq(true))).thenReturn(defaultExistingEvent);

            mockMvc.perform(
                            patch("/api/events/{id}", UUID.randomUUID())
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("{\"siUsage\":\"OPTIONAL\"}")
                    )
                    .andExpect(status().isNoContent());

            verify(eventManagementService).updateEvent(any(), argThat((Event.UpdateEvent cmd) ->
                    SiPolicy.of(SiUsage.OPTIONAL, true).equals(cmd.siPolicy())));
        }

        @Test
        @DisplayName("coordinator can change the SI policy without EVENTS:MANAGE")
        @AsEventCoordinator
        void coordinatorCanChangeSiPolicy() throws Exception {
            Event coordinatorEvent = aCoordinatedEvent().build();
            when(eventManagementService.getEvent(any(), eq(true))).thenReturn(coordinatorEvent);

            mockMvc.perform(
                            patch("/api/events/{id}", coordinatorEvent.getId().value())
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("{\"siUsage\":\"NOT_USED\"}")
                    )
                    .andExpect(status().isNoContent());

            verify(eventManagementService).updateEvent(any(), argThat((Event.UpdateEvent cmd) ->
                    SiPolicy.of(SiUsage.NOT_USED, false).equals(cmd.siPolicy())));
        }

        @Test
        @DisplayName("coordinator can change the member info without EVENTS:MANAGE")
        @AsEventCoordinator
        void coordinatorCanChangeMemberInfo() throws Exception {
            Event coordinatorEvent = aCoordinatedEvent().build();
            when(eventManagementService.getEvent(any(), eq(true))).thenReturn(coordinatorEvent);

            mockMvc.perform(
                            patch("/api/events/{id}", coordinatorEvent.getId().value())
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("{\"memberInfo\":\"Sraz v 8:00\"}")
                    )
                    .andExpect(status().isNoContent());

            verify(eventManagementService).updateEvent(any(), argThat((Event.UpdateEvent cmd) ->
                    "Sraz v 8:00".equals(cmd.memberInfo())));
        }

        @Test
        @DisplayName("PATCH without memberInfo keeps it, null clears it")
        @AsEventCoordinator
        void patchKeepsOrClearsMemberInfo() throws Exception {
            Event coordinatorEvent = aCoordinatedEvent().withMemberInfo("Původní").build();
            when(eventManagementService.getEvent(any(), eq(true))).thenReturn(coordinatorEvent);

            mockMvc.perform(
                            patch("/api/events/{id}", coordinatorEvent.getId().value())
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("{\"location\":\"Les\"}"))
                    .andExpect(status().isNoContent());
            verify(eventManagementService).updateEvent(any(), argThat((Event.UpdateEvent cmd) ->
                    "Původní".equals(cmd.memberInfo())));

            mockMvc.perform(
                            patch("/api/events/{id}", coordinatorEvent.getId().value())
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("{\"memberInfo\":null}"))
                    .andExpect(status().isNoContent());
            verify(eventManagementService).updateEvent(any(), argThat((Event.UpdateEvent cmd) ->
                    cmd.memberInfo() == null));
        }

        @Test
        @DisplayName("member info longer than 2000 characters is rejected with a field error")
        @AsEventCoordinator
        void tooLongMemberInfoIsRejected() throws Exception {
            Event coordinatorEvent = aCoordinatedEvent().build();
            when(eventManagementService.getEvent(any(), eq(true))).thenReturn(coordinatorEvent);

            mockMvc.perform(
                            patch("/api/events/{id}", coordinatorEvent.getId().value())
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("{\"memberInfo\":\"" + "x".repeat(2001) + "\"}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.fieldErrors.memberInfo").exists());
        }

        @Test
        @DisplayName("regression: PATCH with eventTypeId field must return 204 (not 405)")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_MANAGE})
        void shouldAcceptPatchWithEventTypeId() throws Exception {
            UUID eventId = UUID.randomUUID();
            UUID typeId = UUID.randomUUID();

            mockMvc.perform(
                            patch("/api/events/{id}", eventId)
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("{\"name\":\"Typed Event\",\"eventDate\":\"2026-06-01\",\"organizer\":\"OOB\",\"eventTypeId\":\"" + typeId + "\"}")
                    )
                    .andExpect(status().isNoContent());
        }

        @Test
        @DisplayName("should return 400 when update deadlines are out of order")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_MANAGE})
        void shouldRejectOutOfOrderDeadlinesOnUpdate() throws Exception {
            UUID eventId = UUID.randomUUID();

            mockMvc.perform(
                            patch("/api/events/{id}", eventId)
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("{\"name\":\"Bad Deadlines\",\"eventDate\":\"2026-09-20\",\"organizer\":\"OOB\",\"deadlines\":[\"2026-09-10\",\"2026-09-01\"]}")
                    )
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("regression: PATCH with only eventTypeId succeeds and passes eventTypeId to service")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_MANAGE})
        void shouldPatchOnlyEventTypeId() throws Exception {
            UUID eventId = UUID.randomUUID();
            UUID typeId = UUID.randomUUID();

            mockMvc.perform(
                            patch("/api/events/{id}", eventId)
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("{\"eventTypeId\":\"" + typeId + "\"}")
                    )
                    .andExpect(status().isNoContent());

            verify(eventManagementService).updateEvent(any(), argThat((Event.UpdateEvent cmd) ->
                    new com.klabis.events.EventTypeId(typeId).equals(cmd.eventTypeId())
                    && "Existing Event".equals(cmd.name())
                    && "OOB".equals(cmd.organizer())
            ));
        }

        @Test
        @DisplayName("should return 204 and pass ranking and baseEntryFee to service when provided")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_MANAGE})
        void shouldUpdateEventWithRankingAndBaseEntryFee() throws Exception {
            UUID eventId = UUID.randomUUID();
            when(rankingLevelSource.listLevels()).thenReturn(List.of(EventRanking.of(3, "A", "Národní závod")));

            mockMvc.perform(
                            patch("/api/events/{id}", eventId)
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("{\"ranking\":\"A\",\"baseEntryFee\":\"350\"}")
                    )
                    .andExpect(status().isNoContent());

            verify(eventManagementService).updateEvent(any(), argThat((Event.UpdateEvent cmd) ->
                    cmd.ranking() != null
                    && cmd.ranking().levelId() == 3
                    && "A".equals(cmd.ranking().shortName())
                    && "Národní závod".equals(cmd.ranking().name())
                    && cmd.baseEntryFee() != null
                    && new java.math.BigDecimal("350").compareTo(cmd.baseEntryFee().amount()) == 0
                    && "CZK".equals(cmd.baseEntryFee().currency().getCurrencyCode())
            ));
        }

        private void givenExistingEventWithBaseEntryFee() {
            defaultExistingEvent = EventTestDataBuilder.anEvent()
                    .withBaseEntryFee(Money.of(new java.math.BigDecimal("20"), java.util.Currency.getInstance("EUR")))
                    .build();
            when(eventManagementService.getEvent(any(), eq(true))).thenReturn(defaultExistingEvent);
        }

        @Test
        @DisplayName("an absent base entry fee keeps the stored one")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_MANAGE})
        void shouldKeepBaseEntryFeeWhenAbsent() throws Exception {
            givenExistingEventWithBaseEntryFee();

            patchEvent("{\"location\":\"Brno\"}").andExpect(status().isNoContent());

            org.assertj.core.api.Assertions.assertThat(updatedEventCommand().baseEntryFee())
                    .isEqualTo(defaultExistingEvent.getBaseEntryFee());
        }

        @Test
        @DisplayName("a null base entry fee clears it")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_MANAGE})
        void shouldClearBaseEntryFee() throws Exception {
            givenExistingEventWithBaseEntryFee();

            patchEvent("{\"baseEntryFee\":null}").andExpect(status().isNoContent());

            org.assertj.core.api.Assertions.assertThat(updatedEventCommand().baseEntryFee()).isNull();
        }

        @ParameterizedTest
        @ValueSource(strings = {"-1 CZK", "12.345 EUR"})
        @DisplayName("a negative or invalid base entry fee is a field error")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_MANAGE})
        void shouldReturnFieldErrorForRefusedBaseEntryFee(String fee) throws Exception {
            patchEvent("{\"baseEntryFee\":\"" + fee + "\"}")
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.fieldErrors.baseEntryFee").exists());

            verify(eventManagementService, never()).updateEvent(any(), any());
        }

        @Test
        @DisplayName("a refused category fee is a field error with the row path")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_MANAGE})
        void shouldReturnFieldErrorForRefusedCategoryFee() throws Exception {
            patchEvent("{\"categories\":[{\"name\":\"M21\",\"fee\":\"abc\"}]}")
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.fieldErrors['categories[0].fee']").exists());
        }

        private static final EventRanking STORED_RANKING = EventRanking.of(3, "ŽB", "Žebříček B");
        private static final EventRanking OTHER_RANKING = EventRanking.of(4, "OŽ", "Oblastní žebříček");

        private void givenExistingEventWithRanking() {
            defaultExistingEvent = EventTestDataBuilder.anEvent()
                    .withName("Existing Event")
                    .withDate(LocalDate.of(2026, 5, 1))
                    .withOrganizer("OOB")
                    .withRanking(STORED_RANKING)
                    .build();
            when(eventManagementService.getEvent(any(), eq(true))).thenReturn(defaultExistingEvent);
        }

        private org.springframework.test.web.servlet.ResultActions patchEvent(String body) throws Exception {
            return mockMvc.perform(
                    patch("/api/events/{id}", UUID.randomUUID())
                            .contentType("application/json")
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                            .content(body));
        }

        private Event.UpdateEvent updatedEventCommand() {
            var command = org.mockito.ArgumentCaptor.forClass(Event.UpdateEvent.class);
            verify(eventManagementService).updateEvent(any(), command.capture());
            return command.getValue();
        }

        @Test
        @DisplayName("a new ranking short name stores the ORIS level with that short name")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_MANAGE})
        void shouldStoreRankingOfSubmittedShortName() throws Exception {
            givenExistingEventWithRanking();
            when(rankingLevelSource.listLevels()).thenReturn(List.of(STORED_RANKING, OTHER_RANKING));

            patchEvent("{\"ranking\":\"OŽ\"}").andExpect(status().isNoContent());

            org.assertj.core.api.Assertions.assertThat(updatedEventCommand().ranking()).isEqualTo(OTHER_RANKING);
        }

        @ParameterizedTest
        @ValueSource(strings = {"{\"ranking\":\"ŽB\"}", "{\"location\":\"Brno\"}"})
        @DisplayName("an unchanged or absent ranking keeps the stored one without asking ORIS")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_MANAGE})
        void shouldKeepStoredRankingWithoutAskingOris(String body) throws Exception {
            givenExistingEventWithRanking();

            patchEvent(body).andExpect(status().isNoContent());

            org.assertj.core.api.Assertions.assertThat(updatedEventCommand().ranking()).isEqualTo(STORED_RANKING);
            verify(rankingLevelSource, never()).listLevels();
        }

        @Test
        @DisplayName("a null ranking clears it")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_MANAGE})
        void shouldClearRanking() throws Exception {
            givenExistingEventWithRanking();

            patchEvent("{\"ranking\":null}").andExpect(status().isNoContent());

            org.assertj.core.api.Assertions.assertThat(updatedEventCommand().ranking()).isNull();
            verify(rankingLevelSource, never()).listLevels();
        }

        @ParameterizedTest
        @ValueSource(booleans = {true, false})
        @DisplayName("an unknown short name or an unreadable ORIS list is refused on the ranking field")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_MANAGE})
        void shouldRefuseUnverifiableRanking(boolean orisReadable) throws Exception {
            givenExistingEventWithRanking();
            when(rankingLevelSource.listLevels())
                    .thenReturn(orisReadable ? List.of(STORED_RANKING, OTHER_RANKING) : List.of());

            patchEvent("{\"ranking\":\"XX\"}")
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.type").value("/errors/ranking-not-verified"))
                    .andExpect(jsonPath("$.field").value("ranking"))
                    .andExpect(com.klabis.common.ProblemDetailAssertions.noIdentifiersInParameters());

            verify(eventManagementService, never()).updateEvent(any(), any());
        }

        @Test
        @DisplayName("regression: PATCH with empty body is a no-op and returns 204")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_MANAGE})
        void shouldAcceptEmptyBodyAsNoOp() throws Exception {
            UUID eventId = UUID.randomUUID();

            mockMvc.perform(
                            patch("/api/events/{id}", eventId)
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("{}")
                    )
                    .andExpect(status().isNoContent());

            verify(eventManagementService).updateEvent(any(), argThat((Event.UpdateEvent cmd) ->
                    "Existing Event".equals(cmd.name())
                    && LocalDate.of(2026, 5, 1).equals(cmd.eventDate())
                    && "OOB".equals(cmd.organizer())
            ));
        }

        @Test
        @DisplayName("coordinator of the event can update it without EVENTS:MANAGE — returns 204")
        @AsEventCoordinator
        void coordinatorCanUpdateEventWithoutEventsManage() throws Exception {
            Event coordinatorEvent = aCoordinatedEvent()
                    .build();
            when(eventManagementService.getEvent(any(), eq(true))).thenReturn(coordinatorEvent);

            mockMvc.perform(
                            patch("/api/events/{id}", coordinatorEvent.getId().value())
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("{\"name\":\"Updated By Coordinator\"}")
                    )
                    .andExpect(status().isNoContent());
        }

        @Test
        @DisplayName("coordinator of event A cannot update event B — returns 403")
        @AsEventCoordinator
        void coordinatorOfOtherEventIsRejected() throws Exception {
            Event eventWithDifferentCoordinator = EventTestDataBuilder.anEvent().build();
            when(eventManagementService.getEvent(any(), eq(true))).thenReturn(eventWithDifferentCoordinator);

            mockMvc.perform(
                            patch("/api/events/{id}", eventWithDifferentCoordinator.getId().value())
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("{\"name\":\"Should Be Rejected\"}")
                    )
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("member without EVENTS:MANAGE who is not a coordinator is rejected — returns 403")
        @WithKlabisMockUser(username = ADMIN_USERNAME, memberId = "00000000-0000-0000-0000-000000000099", authorities = {Authority.EVENTS_READ})
        void nonCoordinatorMemberWithoutManageIsRejected() throws Exception {
            Event eventWithDifferentCoordinator = EventTestDataBuilder.anEvent().build();
            when(eventManagementService.getEvent(any(), eq(true))).thenReturn(eventWithDifferentCoordinator);

            mockMvc.perform(
                            patch("/api/events/{id}", eventWithDifferentCoordinator.getId().value())
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("{\"name\":\"Should Be Rejected\"}")
                    )
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("coordinator changing the coordinators is refused — returns 403 and nothing is saved")
        @AsEventCoordinator
        void coordinatorCannotChangeCoordinators() throws Exception {
            Event event = aCoordinatedEvent().build();
            when(eventManagementService.getEvent(any(), eq(true))).thenReturn(event);

            mockMvc.perform(
                            patch("/api/events/{id}", COORDINATED_EVENT_ID)
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("{\"coordinators\":[\"" + UUID.randomUUID() + "\"]}")
                    )
                    .andExpect(status().isForbidden());

            verify(eventManagementService, never()).updateEvent(any(), any());
        }

        @Test
        @DisplayName("user with EVENTS:MANAGE can change the coordinators — returns 204")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_MANAGE})
        void managerCanChangeCoordinators() throws Exception {
            Event event = EventTestDataBuilder.anEvent().build();
            when(eventManagementService.getEvent(any(), eq(true))).thenReturn(event);

            mockMvc.perform(
                            patch("/api/events/{id}", event.getId().value())
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("{\"coordinators\":[\"" + UUID.randomUUID() + "\"]}")
                    )
                    .andExpect(status().isNoContent());
        }

        @Test
        @DisplayName("category with id updates the existing category, preserving its id")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_MANAGE})
        void categoryWithIdUpdatesExisting() throws Exception {
            EventCategory existingCategory = EventCategory.create("M21");
            UUID eventId = eventWithCategories(existingCategory);

            mockMvc.perform(
                            patch("/api/events/{id}", eventId)
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("""
                                            {"name":"Existing Event","eventDate":"2026-05-01","organizer":"OOB",
                                             "categories":[{"id":"%s","name":"M21-renamed"}]}
                                            """.formatted(existingCategory.id().value()))
                    )
                    .andExpect(status().isNoContent());

            verify(eventManagementService).updateEvent(any(), argThat((Event.UpdateEvent cmd) ->
                    cmd.categoryChanges().size() == 1
                    && cmd.categoryChanges().get(0).id().equals(existingCategory.id())
                    && cmd.categoryChanges().get(0).name().equals("M21-renamed")
            ));
        }

        @Test
        @DisplayName("category without id is passed as a new change")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_MANAGE})
        void categoryWithoutIdIsPassedAsNewChange() throws Exception {
            UUID eventId = eventWithCategories();

            mockMvc.perform(
                            patch("/api/events/{id}", eventId)
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("""
                                            {"name":"Existing Event","eventDate":"2026-05-01","organizer":"OOB",
                                             "categories":[{"name":"W21"}]}
                                            """)
                    )
                    .andExpect(status().isNoContent());

            verify(eventManagementService).updateEvent(any(), argThat((Event.UpdateEvent cmd) ->
                    cmd.categoryChanges().size() == 1
                    && cmd.categoryChanges().get(0).id() == null
                    && cmd.categoryChanges().get(0).name().equals("W21")
            ));
        }

        @Test
        @DisplayName("absent categories field keeps the baseline changes")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_MANAGE})
        void absentCategoriesKeepsBaselineChanges() throws Exception {
            EventCategory existingCategory = EventCategory.create("M21");
            UUID eventId = eventWithCategories(existingCategory);

            mockMvc.perform(
                            patch("/api/events/{id}", eventId)
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("""
                                            {"name":"Existing Event","eventDate":"2026-05-01","organizer":"OOB"}
                                            """)
                    )
                    .andExpect(status().isNoContent());

            verify(eventManagementService).updateEvent(any(), argThat((Event.UpdateEvent cmd) ->
                    cmd.categoryChanges().size() == 1
                    && cmd.categoryChanges().get(0).id().equals(existingCategory.id())
                    && cmd.categoryChanges().get(0).name().equals("M21")
            ));
        }
    }

    @Nested
    @DisplayName("GET /api/events")
    class ListEventsTests {

        @Test
        @DisplayName("should return paginated list with HAL+FORMS for manager with EVENTS:MANAGE")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_READ, Authority.EVENTS_MANAGE})
        void shouldListEventsWithPaginationForManager() throws Exception {
            Event event1 = Event.create(EventCreateEventBuilder.builder().name("Event 1").eventDate(LocalDate.of(2026, 6, 1)).location("Location 1").organizer("OOB").build());
            Event event2 = Event.create(EventCreateEventBuilder.builder().name("Event 2").eventDate(LocalDate.of(2026, 7, 1)).location("Location 2").organizer("PRG").build());
            event2.publish();

            when(eventManagementService.listEvents(any(EventFilter.class), anyBoolean(), anyBoolean(), any(), any()))
                    .thenReturn(new PageImpl<>(List.of(event1, event2), PageRequest.of(0, 10), 2));

            mockMvc.perform(
                            get("/api/events")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._embedded.eventSummaryDtoList").isArray())
                    .andExpect(jsonPath("$.page").exists());
        }

        @Test
        @DisplayName("detail returns the member info")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_READ})
        void detailReturnsMemberInfo() throws Exception {
            when(eventManagementService.getEvent(any(), anyBoolean()))
                    .thenReturn(EventTestDataBuilder.anEvent().withMemberInfo("Sraz v 8:00").build());

            mockMvc.perform(get("/api/events/{id}", UUID.randomUUID()).accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.memberInfo").value("Sraz v 8:00"));
        }

        @Test
        @DisplayName("should expose categoryPresets link to member with only EVENTS:READ")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_READ})
        void shouldExposeCategoryPresetsLink() throws Exception {
            when(eventManagementService.listEvents(any(EventFilter.class), anyBoolean(), anyBoolean(), any(), any()))
                    .thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 10), 0));

            mockMvc.perform(get("/api/events").accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._links.categoryPresets.href").value("http://localhost/api/category-presets"));
        }

        @Test
        @DisplayName("should expose coordinatorOptions link to member holding MEMBERS:READ")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_READ, Authority.MEMBERS_READ})
        void shouldExposeCoordinatorOptionsLinkWithMembersRead() throws Exception {
            when(eventManagementService.listEvents(any(EventFilter.class), anyBoolean(), anyBoolean(), any(), any()))
                    .thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 10), 0));

            mockMvc.perform(get("/api/events").accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._links.coordinatorOptions.href").value("http://localhost/api/members/options"));
        }

        @Test
        @DisplayName("should expose tagOptions link for events to every reader")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_READ})
        void shouldExposeTagOptionsLink() throws Exception {
            when(eventManagementService.listEvents(any(EventFilter.class), anyBoolean(), anyBoolean(), any(), any()))
                    .thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 10), 0));

            mockMvc.perform(get("/api/events").accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._links.tagOptions.href",
                            org.hamcrest.Matchers.startsWith("http://localhost/api/tags/options")))
                    .andExpect(jsonPath("$._links.tagOptions.href",
                            org.hamcrest.Matchers.containsString("objectType=EVENT")));
        }

        @Test
        @DisplayName("tag param is passed to the filter")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_READ})
        void tagParamIsPassedToFilter() throws Exception {
            UUID tagUuid = UUID.fromString("aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee");

            when(eventManagementService.listEvents(any(EventFilter.class), anyBoolean(), anyBoolean(), any(), any()))
                    .thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 10), 0));

            mockMvc.perform(get("/api/events").param("tag", tagUuid.toString())
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk());

            verify(eventManagementService).listEvents(
                    eq(EventFilter.all().withTag(new TagId(tagUuid))), eq(false), eq(false), any(), any());
        }

        @Test
        @DisplayName("malformed tag param is rejected with 400")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_READ})
        void malformedTagParamIsRejected() throws Exception {
            mockMvc.perform(get("/api/events").param("tag", "not-a-uuid")
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("should not expose coordinatorOptions link without MEMBERS:READ")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_READ})
        void shouldNotExposeCoordinatorOptionsLinkWithoutMembersRead() throws Exception {
            when(eventManagementService.listEvents(any(EventFilter.class), anyBoolean(), anyBoolean(), any(), any()))
                    .thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 10), 0));

            mockMvc.perform(get("/api/events").accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._links.coordinatorOptions").doesNotExist());
        }

        @Test
        @DisplayName("createEvent template should expose coordinators as MemberId and categories as CategoryRequest")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_READ, Authority.EVENTS_MANAGE})
        void shouldExposeCoordinatorsOptionsLinkOnCreateTemplate() throws Exception {
            when(eventManagementService.listEvents(any(EventFilter.class), anyBoolean(), anyBoolean(), any(), any()))
                    .thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 10), 0));

            mockMvc.perform(
                            get("/api/events")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._templates.createEvent.properties[?(@.name=='coordinators')].options.link.href")
                            .value("http://localhost/api/members/options"))
                    .andExpect(jsonPath("$._templates.createEvent.properties[?(@.name=='coordinators')].type")
                            .value("MemberId"))
                    // x-hal-input-type maps the generated CreateEventCategoryRequest element type to
                    // the frontend category-row factory record.
                    .andExpect(jsonPath("$._templates.createEvent.properties[?(@.name=='categories')].type")
                            .value("CategoryRequest"))
                    .andExpect(jsonPath("$._templates.createEvent.properties[?(@.name=='baseEntryFee')].type")
                            .value("Money"));
        }

        @Test
        @DisplayName("createEvent template exposes siUsage as a required SiUsage select and siRentalAllowed")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_READ, Authority.EVENTS_MANAGE})
        void createTemplateExposesSiPolicy() throws Exception {
            when(eventManagementService.listEvents(any(EventFilter.class), anyBoolean(), anyBoolean(), any(), any()))
                    .thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 10), 0));

            mockMvc.perform(
                            get("/api/events")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._templates.createEvent.properties[?(@.name=='siUsage')].type").value("SiUsage"))
                    .andExpect(jsonPath("$._templates.createEvent.properties[?(@.name=='siUsage')].required").value(true))
                    .andExpect(jsonPath("$._templates.createEvent.properties[?(@.name=='siUsage')].options.inline")
                            .value(org.hamcrest.Matchers.hasItem(org.hamcrest.Matchers.contains("NOT_USED", "OPTIONAL", "REQUIRED"))))
                    .andExpect(jsonPath("$._templates.createEvent.properties[?(@.name=='siRentalAllowed')]").exists());
        }

        @Test
        @DisplayName("regular user with EVENTS:READ only should not see DRAFT events — calls listEvents with none() and draftsLimitedTo=empty")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_READ})
        void shouldExcludeDraftEventsForRegularUser() throws Exception {
            Event activeEvent = EventTestDataBuilder.anEvent().build();
            activeEvent.publish();

            when(eventManagementService.listEvents(any(EventFilter.class), anyBoolean(), anyBoolean(), any(), any()))
                    .thenReturn(new PageImpl<>(List.of(activeEvent), PageRequest.of(0, 10), 1));

            mockMvc.perform(
                            get("/api/events")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._embedded.eventSummaryDtoList").isArray());

            verify(eventManagementService).listEvents(eq(EventFilter.all()), eq(false), eq(false), any(), any());
        }

        @Test
        @DisplayName("manager with EVENTS:MANAGE should see all events including DRAFT — calls listEvents with none() and draftsLimitedTo=null (unrestricted)")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_READ, Authority.EVENTS_MANAGE})
        void shouldCallListEventsForManager() throws Exception {
            Event draftEvent = EventTestDataBuilder.anEvent().build();
            Event activeEvent = EventTestDataBuilder.anEvent().buildPublished();

            when(eventManagementService.listEvents(any(EventFilter.class), anyBoolean(), anyBoolean(), any(), any()))
                    .thenReturn(new PageImpl<>(List.of(draftEvent, activeEvent), PageRequest.of(0, 10), 2));

            mockMvc.perform(
                            get("/api/events")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._embedded.eventSummaryDtoList").isArray());

            verify(eventManagementService).listEvents(eq(EventFilter.all()), eq(false), eq(false), any(), any());
        }

        @Test
        @DisplayName("should NOT include importFromOris affordance when oris profile is inactive")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_READ, Authority.EVENTS_MANAGE})
        void shouldNotIncludeImportAffordanceWhenOrisInactive() throws Exception {
            when(eventManagementService.listEvents(any(EventFilter.class), anyBoolean(), anyBoolean(), any(), any()))
                    .thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 10), 0));

            mockMvc.perform(
                            get("/api/events")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._templates.importEvent").doesNotExist());
        }

        @Test
        @DisplayName("regular user filtering by DRAFT status should get empty results — service called with draftsLimitedTo=empty")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_READ})
        void shouldReturnEmptyForDraftStatusFilterWithoutManageAuthority() throws Exception {
            when(eventManagementService.listEvents(any(EventFilter.class), anyBoolean(), anyBoolean(), any(), any()))
                    .thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 10), 0));

            mockMvc.perform(
                            get("/api/events")
                                    .param("status", "DRAFT")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.page.totalElements").value(0));

            verify(eventManagementService).listEvents(eq(EventFilter.byStatus(EventStatus.DRAFT)), eq(false), eq(false), any(), any());
        }

        @Test
        @DisplayName("manager filtering by DRAFT status should get DRAFT events — draftsLimitedTo=null (unrestricted)")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_READ, Authority.EVENTS_MANAGE})
        void shouldReturnDraftEventsForDraftStatusFilterWithManageAuthority() throws Exception {
            Event draftEvent = EventTestDataBuilder.anEvent().build();

            when(eventManagementService.listEvents(any(EventFilter.class), anyBoolean(), anyBoolean(), any(), any()))
                    .thenReturn(new PageImpl<>(List.of(draftEvent), PageRequest.of(0, 10), 1));

            mockMvc.perform(
                            get("/api/events")
                                    .param("status", "DRAFT")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._embedded.eventSummaryDtoList[0].status").value("DRAFT"));

            verify(eventManagementService).listEvents(eq(EventFilter.byStatus(EventStatus.DRAFT)), eq(false), eq(false), any(), any());
        }

        @Test
        @DisplayName("should filter by status")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_READ})
        void shouldFilterEventsByStatus() throws Exception {
            Event event = Event.create(EventCreateEventBuilder.builder().name("Active Event").eventDate(LocalDate.of(2026, 6, 1)).location("Location").organizer("OOB").build());
            event.publish();

            when(eventManagementService.listEvents(any(EventFilter.class), anyBoolean(), anyBoolean(), any(), any()))
                    .thenReturn(new PageImpl<>(List.of(event), PageRequest.of(0, 10), 1));

            mockMvc.perform(
                            get("/api/events")
                                    .param("status", "ACTIVE")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._embedded.eventSummaryDtoList[0].status").value("ACTIVE"));

            verify(eventManagementService).listEvents(eq(EventFilter.byStatus(EventStatus.ACTIVE)), eq(false), eq(false), any(), any());
        }
    }

    private static final String OTHER_EVENT_ID = "00000000-0000-0000-0000-0000000000c2";

    @Nested
    @DisplayName("DRAFT visibility for event coordinators")
    class CoordinatorDraftVisibilityTests {

        @Test
        @DisplayName("coordinator gets the DRAFT detail of their event")
        @WithKlabisMockUser(authorities = {Authority.EVENTS_READ}, targetGrants = @TargetGrant(
                authority = Authority.EVENTS_EDIT, type = TargetType.EVENT, ids = COORDINATED_EVENT_ID))
        void coordinatorSeesDraftDetail() throws Exception {
            stubDraftVisibleOnlyWhenAllowed();

            mockMvc.perform(get("/api/events/{id}", COORDINATED_EVENT_ID).accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value("DRAFT"));
        }

        @Test
        @DisplayName("coordinator of another event gets 404 for the DRAFT detail")
        @WithKlabisMockUser(authorities = {Authority.EVENTS_READ}, targetGrants = @TargetGrant(
                authority = Authority.EVENTS_EDIT, type = TargetType.EVENT, ids = OTHER_EVENT_ID))
        void nonCoordinatorGets404() throws Exception {
            stubDraftVisibleOnlyWhenAllowed();

            mockMvc.perform(get("/api/events/{id}", COORDINATED_EVENT_ID).accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isNotFound());
        }

        private void stubDraftVisibleOnlyWhenAllowed() {
            when(eventManagementService.getEvent(any(), anyBoolean())).thenAnswer(invocation -> {
                if (!(boolean) invocation.getArgument(1)) {
                    throw new EventNotFoundException(invocation.getArgument(0));
                }
                return EventTestDataBuilder.anEvent().build();
            });
        }
    }

    @Nested
    @DisplayName("GET /api/events/{id}")
    class GetEventTests {

        @Test
        @DisplayName("regular user should get 404 for DRAFT event — service enforces visibility")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_READ})
        void shouldReturn404ForDraftEventWithoutManageAuthority() throws Exception {
            UUID eventId = UUID.randomUUID();

            when(eventManagementService.getEvent(any(), eq(false)))
                    .thenThrow(new EventNotFoundException(new EventId(eventId)));

            mockMvc.perform(
                            get("/api/events/{id}", eventId)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isNotFound());
        }

        @Test
        @DisplayName("should expose categoryPresets link to member with only EVENTS:READ")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_READ})
        void shouldExposeCategoryPresetsLink() throws Exception {
            when(eventManagementService.getEvent(any(), anyBoolean())).thenReturn(EventTestDataBuilder.anEvent().build());

            mockMvc.perform(get("/api/events/{id}", UUID.randomUUID()).accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._links.categoryPresets.href").value("http://localhost/api/category-presets"));
        }

        @Test
        @DisplayName("manager should see DRAFT event detail")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_READ, Authority.EVENTS_MANAGE})
        void shouldReturnDraftEventForManager() throws Exception {
            UUID eventId = UUID.randomUUID();
            Event draftEvent = EventTestDataBuilder.anEvent().build();

            when(eventManagementService.getEvent(any(), anyBoolean())).thenReturn(draftEvent);

            mockMvc.perform(
                            get("/api/events/{id}", eventId)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value("DRAFT"));
        }

        @Test
        @DisplayName("event detail echoes the shared-service offer flags")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_READ, Authority.EVENTS_MANAGE})
        void shouldEchoSharedServiceFlagsOnEventDetail() throws Exception {
            UUID eventId = UUID.randomUUID();
            Event event = EventTestDataBuilder.anEvent()
                    .withSharedTransportEnabled(true)
                    .withSharedAccommodationEnabled(false)
                    .build();
            when(eventManagementService.getEvent(any(), anyBoolean())).thenReturn(event);

            mockMvc.perform(
                            get("/api/events/{id}", eventId)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.transportMode").value("CLUB_BUS"))
                    .andExpect(jsonPath("$.sharedAccommodationEnabled").value(false));
        }

        @Test
        @DisplayName("event detail echoes bus capacity and substitutes")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_READ, Authority.EVENTS_MANAGE})
        void shouldEchoBusCapacityOnEventDetail() throws Exception {
            Event event = EventTestDataBuilder.anEvent()
                    .withTransportOffer(TransportOffer.of(DOMAIN_CLUB_BUS,
                            Capacity.limited(15, Substitutes.limited(3))))
                    .build();
            when(eventManagementService.getEvent(any(), anyBoolean())).thenReturn(event);

            mockMvc.perform(get("/api/events/{id}", UUID.randomUUID()).accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.busCapacity").value(15))
                    .andExpect(jsonPath("$.busSubstitutes").value(3));
        }

        @Test
        @DisplayName("event detail omits bus capacity and substitutes when the capacity is unlimited")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_READ, Authority.EVENTS_MANAGE})
        void shouldOmitBusCapacityWhenUnlimited() throws Exception {
            Event event = EventTestDataBuilder.anEvent().withSharedTransportEnabled(true).build();
            when(eventManagementService.getEvent(any(), anyBoolean())).thenReturn(event);

            mockMvc.perform(get("/api/events/{id}", UUID.randomUUID()).accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.busCapacity").doesNotExist())
                    .andExpect(jsonPath("$.busSubstitutes").doesNotExist());
        }

        @Test
        @DisplayName("event detail omits substitutes when the capacity has unlimited substitutes")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_READ, Authority.EVENTS_MANAGE})
        void shouldOmitUnlimitedSubstitutes() throws Exception {
            Event event = EventTestDataBuilder.anEvent()
                    .withTransportOffer(TransportOffer.of(DOMAIN_CLUB_BUS,
                            Capacity.limited(15, Substitutes.unlimited())))
                    .build();
            when(eventManagementService.getEvent(any(), anyBoolean())).thenReturn(event);

            mockMvc.perform(get("/api/events/{id}", UUID.randomUUID()).accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(jsonPath("$.busCapacity").value(15))
                    .andExpect(jsonPath("$.busSubstitutes").doesNotExist());
        }

        @Test
        @DisplayName("event detail echoes accommodation capacity and substitutes")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_READ, Authority.EVENTS_MANAGE})
        void shouldEchoAccommodationCapacityOnEventDetail() throws Exception {
            Event event = EventTestDataBuilder.anEvent().withSharedAccommodationEnabled(true)
                    .withAccommodationCapacity(Capacity.limited(20, Substitutes.limited(3))).build();
            when(eventManagementService.getEvent(any(), anyBoolean())).thenReturn(event);

            mockMvc.perform(get("/api/events/{id}", UUID.randomUUID()).accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.accommodationCapacity").value(20))
                    .andExpect(jsonPath("$.accommodationSubstitutes").value(3));
        }

        @Test
        @DisplayName("event detail omits accommodation capacity and substitutes when the capacity is unlimited")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_READ, Authority.EVENTS_MANAGE})
        void shouldOmitAccommodationCapacityWhenUnlimited() throws Exception {
            Event event = EventTestDataBuilder.anEvent().withSharedAccommodationEnabled(true).build();
            when(eventManagementService.getEvent(any(), anyBoolean())).thenReturn(event);

            mockMvc.perform(get("/api/events/{id}", UUID.randomUUID()).accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(jsonPath("$.accommodationCapacity").doesNotExist())
                    .andExpect(jsonPath("$.accommodationSubstitutes").doesNotExist());
        }

        @Test
        @DisplayName("event detail echoes the SI policy")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_READ, Authority.EVENTS_MANAGE})
        void shouldEchoSiPolicyOnEventDetail() throws Exception {
            Event event = EventTestDataBuilder.anEvent()
                    .withSiPolicy(SiPolicy.of(SiUsage.OPTIONAL, true))
                    .build();
            when(eventManagementService.getEvent(any(), anyBoolean())).thenReturn(event);

            mockMvc.perform(
                            get("/api/events/{id}", UUID.randomUUID())
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.siUsage").value("OPTIONAL"))
                    .andExpect(jsonPath("$.siRentalAllowed").value(true));
        }

        @Test
        @DisplayName("updateEvent template exposes the SI policy properties for the manager")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_READ, Authority.EVENTS_MANAGE})
        void updateTemplateExposesSiPolicyForManager() throws Exception {
            when(eventManagementService.getEvent(any(), anyBoolean())).thenReturn(EventTestDataBuilder.anEvent().build());
            when(eventRegistrationService.listRegistrations(any())).thenReturn(List.of());

            mockMvc.perform(
                            get("/api/events/{id}", UUID.randomUUID())
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._templates.updateEvent.properties[?(@.name=='siUsage')]").exists())
                    .andExpect(jsonPath("$._templates.updateEvent.properties[?(@.name=='siUsage')].type").value("SiUsage"))
                    .andExpect(jsonPath("$._templates.updateEvent.properties[?(@.name=='siUsage')].options.inline")
                            .value(org.hamcrest.Matchers.hasItem(org.hamcrest.Matchers.contains("NOT_USED", "OPTIONAL", "REQUIRED"))))
                    .andExpect(jsonPath("$._templates.updateEvent.properties[?(@.name=='siRentalAllowed')]").exists());
        }

        @Test
        @DisplayName("updateEvent template exposes the SI policy properties for the coordinator")
        @AsEventCoordinator
        void updateTemplateExposesSiPolicyForCoordinator() throws Exception {
            when(eventManagementService.getEvent(any(), anyBoolean())).thenReturn(aCoordinatedEvent().build());
            when(eventRegistrationService.listRegistrations(any())).thenReturn(List.of());

            mockMvc.perform(
                            get("/api/events/{id}", COORDINATED_EVENT_ID)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._templates.updateEvent.properties[?(@.name=='siUsage')]").exists())
                    .andExpect(jsonPath("$._templates.updateEvent.properties[?(@.name=='siRentalAllowed')]").exists());
        }

        @Test
        @DisplayName("regular user should see ACTIVE event detail")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_READ})
        void shouldReturnActiveEventForRegularUser() throws Exception {
            UUID eventId = UUID.randomUUID();
            Event activeEvent = EventTestDataBuilder.anEvent().buildPublished();

            when(eventManagementService.getEvent(any(), anyBoolean())).thenReturn(activeEvent);

            mockMvc.perform(
                            get("/api/events/{id}", eventId)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value("ACTIVE"));
        }

        @Test
        @DisplayName("should return event detail with status-appropriate links")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_READ, Authority.EVENTS_MANAGE})
        void shouldGetEventWithHateoasLinks() throws Exception {
            UUID eventId = UUID.randomUUID();
            Event event = Event.create(EventCreateEventBuilder.builder().name("Test Event").eventDate(LocalDate.of(2026, 6, 1)).location("Location").organizer("OOB").build());

            when(eventManagementService.getEvent(any(), anyBoolean())).thenReturn(event);

            mockMvc.perform(
                            get("/api/events/{id}", eventId)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._links.self.href").exists())
                    .andExpect(jsonPath("$._templates.updateEvent.method").value("PATCH"))  // EDIT
                    .andExpect(jsonPath("$._templates.updateEvent.properties[?(@.name == 'ranking')].type").value("text"))
                    .andExpect(jsonPath("$._templates.updateEvent.properties[?(@.name == 'categories')].type").value("CategoryRequest"))
                    .andExpect(jsonPath("$._templates.updateEvent.properties[?(@.name == 'baseEntryFee')].type").value("Money"))
                    .andExpect(jsonPath("$._templates.updateEvent.properties[?(@.name == 'baseEntryFee')].regex").doesNotExist())
                    .andExpect(jsonPath("$._templates.publishEvent.target").exists())   // PUBLISH
                    .andExpect(jsonPath("$._templates.cancelEvent.target").exists());   // CANCEL
        }

        @Test
        @DisplayName("updateEvent template should expose coordinators property with an options.link pointing at the member options endpoint")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_READ, Authority.EVENTS_MANAGE})
        void shouldExposeCoordinatorsOptionsLinkOnUpdateTemplate() throws Exception {
            UUID eventId = UUID.randomUUID();
            Event event = Event.create(EventCreateEventBuilder.builder().name("Test Event").eventDate(LocalDate.of(2026, 6, 1)).location("Location").organizer("OOB").build());

            when(eventManagementService.getEvent(any(), anyBoolean())).thenReturn(event);

            mockMvc.perform(
                            get("/api/events/{id}", eventId)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._templates.updateEvent.properties[?(@.name=='coordinators')].options.link.href")
                            .value("http://localhost/api/members/options"))
                    .andExpect(jsonPath("$._templates.updateEvent.properties[?(@.name=='coordinators')].type")
                            .value("MemberId"));
        }

        @Test
        @DisplayName("should include sync link when the event is enrolled in synchronisation")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_READ, Authority.EVENTS_MANAGE, Authority.SYNC_MANAGE})
        void shouldIncludeSyncLinkWhenEnrolled() throws Exception {
            UUID eventId = UUID.randomUUID();
            Event event = EventTestDataBuilder.anEvent().build();

            when(eventManagementService.getEvent(any(), anyBoolean())).thenReturn(event);
            when(pairingLookup.pairingOf(any())).thenReturn(SyncPairing.ACTIVE);

            mockMvc.perform(
                            get("/api/events/{id}", eventId)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._links.sync.href").exists());

            verify(pairingLookup, times(1)).pairingOf(any());
        }

        @Test
        @DisplayName("should omit sync link when the event is not enrolled in synchronisation")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_READ, Authority.EVENTS_MANAGE})
        void shouldOmitSyncLinkWhenNotEnrolled() throws Exception {
            UUID eventId = UUID.randomUUID();
            Event event = EventTestDataBuilder.anEvent().build();

            when(eventManagementService.getEvent(any(), anyBoolean())).thenReturn(event);

            mockMvc.perform(
                            get("/api/events/{id}", eventId)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._links.sync").doesNotExist());
        }

        @Test
        @DisplayName("should return 404 for non-existent event")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_READ})
        void shouldReturn404ForNonExistentEvent() throws Exception {
            UUID nonExistentId = UUID.randomUUID();

            when(eventManagementService.getEvent(any(), anyBoolean())).thenThrow(new EventNotFoundException(new EventId(nonExistentId)));

            mockMvc.perform(
                            get("/api/events/{id}", nonExistentId)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isNotFound());
        }

        @Test
        @DisplayName("should include POST affordance targeting the caller's member path for ACTIVE event with future date")
        @WithKlabisMockUser(selfGrants = SelfGrants.MEMBER, username = ADMIN_USERNAME, memberId = "00000000-0000-0000-0000-000000000099", authorities = {Authority.EVENTS_READ})
        void shouldIncludeRegisterAffordanceForActiveEvent() throws Exception {
            UUID eventId = UUID.randomUUID();
            Event activeEvent = EventTestDataBuilder.anEvent()
                    .withDate(LocalDate.now().plusDays(30))
                    .build();
            activeEvent.publish();

            when(eventManagementService.getEvent(any(), anyBoolean())).thenReturn(activeEvent);

            mockMvc.perform(
                            get("/api/events/{id}", eventId)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._links.registrations.href").exists())
                    .andExpect(jsonPath("$._templates.registerForEvent.method").value("POST"))
                    .andExpect(jsonPath("$._templates.registerForEvent.target",
                            org.hamcrest.Matchers.endsWith("/registrations/00000000-0000-0000-0000-000000000099")));
        }

        @Test
        @DisplayName("should not include registerForEvent affordance for a user without a member profile")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_READ, Authority.EVENTS_REGISTER_MEMBER})
        void shouldNotIncludeRegisterAffordanceWithoutMemberProfile() throws Exception {
            UUID eventId = UUID.randomUUID();
            Event activeEvent = EventTestDataBuilder.anEvent()
                    .withDate(LocalDate.now().plusDays(30))
                    .build();
            activeEvent.publish();

            when(eventManagementService.getEvent(any(), anyBoolean())).thenReturn(activeEvent);

            mockMvc.perform(
                            get("/api/events/{id}", eventId)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._links.registrations.href").exists())
                    .andExpect(jsonPath("$._templates.registerForEvent").doesNotExist());
        }

        @Test
        @DisplayName("should not include registrations link for DRAFT event")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_READ, Authority.EVENTS_MANAGE})
        void shouldNotIncludeRegistrationsLinkForDraftEvent() throws Exception {
            UUID eventId = UUID.randomUUID();
            Event draftEvent = EventTestDataBuilder.anEvent()
                    .withDate(LocalDate.now().plusDays(30))
                    .build();

            when(eventManagementService.getEvent(any(), anyBoolean())).thenReturn(draftEvent);

            mockMvc.perform(
                            get("/api/events/{id}", eventId)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._links.registrations").doesNotExist())
                    .andExpect(jsonPath("$._templates.registerForEvent").doesNotExist());
        }

        @Test
        @DisplayName("should not include POST affordance on registrations link for FINISHED event")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_READ})
        void shouldNotIncludeRegisterAffordanceForFinishedEvent() throws Exception {
            UUID eventId = UUID.randomUUID();
            Event finishedEvent = EventTestDataBuilder.anEvent()
                    .withDate(LocalDate.now().minusDays(5))
                    .build();
            finishedEvent.publish();
            finishedEvent.finish();

            when(eventManagementService.getEvent(any(), anyBoolean())).thenReturn(finishedEvent);

            mockMvc.perform(
                            get("/api/events/{id}", eventId)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._links.registrations.href").exists())
                    .andExpect(jsonPath("$._templates.registerForEvent").doesNotExist());
        }

        @Test
        @DisplayName("registrations link href must not contain URI template syntax")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_READ})
        void registrationsLinkHrefMustNotContainUriTemplateSyntax() throws Exception {
            UUID eventId = UUID.randomUUID();
            Event activeEvent = EventTestDataBuilder.anEvent()
                    .withDate(LocalDate.now().plusDays(30))
                    .build();
            activeEvent.publish();

            when(eventManagementService.getEvent(any(), anyBoolean())).thenReturn(activeEvent);

            mockMvc.perform(
                            get("/api/events/{id}", eventId)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._links.registrations.href").exists())
                    .andExpect(jsonPath("$._links.registrations.href").value(not(containsString("{?sort}"))));
        }

        @Test
        @DisplayName("should not include registration edit and unregister templates on detail when user is registered")
        @WithKlabisMockUser(selfGrants = SelfGrants.MEMBER, username = ADMIN_USERNAME, memberId = "00000000-0000-0000-0000-000000000001", authorities = {Authority.EVENTS_READ})
        void shouldNotIncludeEditAndUnregisterTemplatesWhenUserIsRegistered() throws Exception {
            UUID eventId = UUID.randomUUID();
            MemberId memberId = new MemberId(UUID.fromString("00000000-0000-0000-0000-000000000001"));
            Event activeEvent = spy(EventTestDataBuilder.anEvent()
                    .withDate(LocalDate.now().plusDays(30))
                    .build());
            activeEvent.publish();

            EventRegistration registration = EventRegistration.create(
                    EventRegistrationCreateEventRegistrationBuilder.builder()
                            .memberId(memberId).siCardNumber(new SiCardNumber("12345")).build());
            doReturn(java.util.Optional.of(registration)).when(activeEvent).findRegistration(memberId);

            when(eventManagementService.getEvent(any(), anyBoolean())).thenReturn(activeEvent);

            mockMvc.perform(
                            get("/api/events/{id}", eventId)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._templates.unregisterFromEvent").doesNotExist())
                    .andExpect(jsonPath("$._templates.editRegistration").doesNotExist())
                    .andExpect(jsonPath("$._templates.registerForEvent").doesNotExist());
        }
        @Test
        @DisplayName("event detail includes newRegistration link with ?newRegistration=true when user eligible and not registered")
        @WithKlabisMockUser(selfGrants = SelfGrants.MEMBER, username = ADMIN_USERNAME, memberId = "00000000-0000-0000-0000-000000000002", authorities = {Authority.EVENTS_READ})
        void shouldIncludeNewRegistrationLinkForEligibleUnregisteredMember() throws Exception {
            UUID eventId = UUID.randomUUID();
            MemberId memberId = new MemberId(UUID.fromString("00000000-0000-0000-0000-000000000002"));
            Event activeEvent = spy(EventTestDataBuilder.anEvent()
                    .withDate(LocalDate.now().plusDays(30))
                    .build());
            activeEvent.publish();

            doReturn(java.util.Optional.empty()).when(activeEvent).findRegistration(memberId);

            when(eventManagementService.getEvent(any(), anyBoolean())).thenReturn(activeEvent);

            mockMvc.perform(
                            get("/api/events/{id}", eventId)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._links.newRegistration.href").value(
                            containsString("newRegistration=true")));
        }

        @Test
        @DisplayName("event detail does NOT include newRegistration link when user is already registered")
        @WithKlabisMockUser(username = ADMIN_USERNAME, memberId = "00000000-0000-0000-0000-000000000001", authorities = {Authority.EVENTS_READ})
        void shouldNotIncludeNewRegistrationLinkWhenUserAlreadyRegistered() throws Exception {
            UUID eventId = UUID.randomUUID();
            MemberId memberId = new MemberId(UUID.fromString("00000000-0000-0000-0000-000000000001"));
            Event activeEvent = spy(EventTestDataBuilder.anEvent()
                    .withDate(LocalDate.now().plusDays(30))
                    .build());
            activeEvent.publish();

            EventRegistration registration = EventRegistration.create(
                    EventRegistrationCreateEventRegistrationBuilder.builder()
                            .memberId(memberId).siCardNumber(new SiCardNumber("12345")).build());
            doReturn(java.util.Optional.of(registration)).when(activeEvent).findRegistration(memberId);

            when(eventManagementService.getEvent(any(), anyBoolean())).thenReturn(activeEvent);

            mockMvc.perform(
                            get("/api/events/{id}", eventId)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._links.newRegistration").doesNotExist());
        }

        @Test
        @DisplayName("event detail includes ownRegistration link for registered member")
        @WithKlabisMockUser(selfGrants = SelfGrants.MEMBER, username = ADMIN_USERNAME, memberId = "00000000-0000-0000-0000-000000000001", authorities = {Authority.EVENTS_READ})
        void shouldIncludeOwnRegistrationLinkForRegisteredMember() throws Exception {
            UUID eventId = UUID.randomUUID();
            Event activeEvent = registeredEventSpy(LocalDate.now().plusDays(30), null);
            when(eventManagementService.getEvent(any(), anyBoolean())).thenReturn(activeEvent);

            mockMvc.perform(get("/api/events/{id}", eventId).accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._links.ownRegistration.href").value(
                            containsString("/registrations/00000000-0000-0000-0000-000000000001")));
        }

        @Test
        @DisplayName("event detail keeps ownRegistration link after the registration deadline")
        @WithKlabisMockUser(selfGrants = SelfGrants.MEMBER, username = ADMIN_USERNAME, memberId = "00000000-0000-0000-0000-000000000001", authorities = {Authority.EVENTS_READ})
        void shouldKeepOwnRegistrationLinkAfterRegistrationDeadline() throws Exception {
            UUID eventId = UUID.randomUUID();
            Event activeEvent = registeredEventSpy(LocalDate.now().plusDays(30), LocalDate.now().minusDays(1));
            when(eventManagementService.getEvent(any(), anyBoolean())).thenReturn(activeEvent);

            mockMvc.perform(get("/api/events/{id}", eventId).accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._links.ownRegistration.href").exists())
                    .andExpect(jsonPath("$._templates.unregisterFromEvent").doesNotExist());
        }

        @Test
        @DisplayName("event detail keeps ownRegistration link after the event date")
        @WithKlabisMockUser(selfGrants = SelfGrants.MEMBER, username = ADMIN_USERNAME, memberId = "00000000-0000-0000-0000-000000000001", authorities = {Authority.EVENTS_READ})
        void shouldKeepOwnRegistrationLinkAfterEventDate() throws Exception {
            UUID eventId = UUID.randomUUID();
            Event activeEvent = registeredEventSpy(LocalDate.now().minusDays(3), null);
            when(eventManagementService.getEvent(any(), anyBoolean())).thenReturn(activeEvent);

            mockMvc.perform(get("/api/events/{id}", eventId).accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._links.ownRegistration.href").exists());
        }

        @Test
        @DisplayName("event detail does NOT include ownRegistration link for member who is not registered")
        @WithKlabisMockUser(selfGrants = SelfGrants.MEMBER, username = ADMIN_USERNAME, memberId = "00000000-0000-0000-0000-000000000002", authorities = {Authority.EVENTS_READ})
        void shouldNotIncludeOwnRegistrationLinkWhenNotRegistered() throws Exception {
            UUID eventId = UUID.randomUUID();
            Event activeEvent = spy(EventTestDataBuilder.anEvent().withDate(LocalDate.now().plusDays(30)).build());
            activeEvent.publish();
            doReturn(java.util.Optional.empty()).when(activeEvent).findRegistration(any());
            when(eventManagementService.getEvent(any(), anyBoolean())).thenReturn(activeEvent);

            mockMvc.perform(get("/api/events/{id}", eventId).accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._links.ownRegistration").doesNotExist());
        }

        @Test
        @DisplayName("event detail does NOT include ownRegistration link for DRAFT event")
        @WithKlabisMockUser(selfGrants = SelfGrants.MEMBER, username = ADMIN_USERNAME, memberId = "00000000-0000-0000-0000-000000000001", authorities = {Authority.EVENTS_READ})
        void shouldNotIncludeOwnRegistrationLinkForDraftEvent() throws Exception {
            UUID eventId = UUID.randomUUID();
            MemberId memberId = new MemberId(UUID.fromString("00000000-0000-0000-0000-000000000001"));
            Event draftEvent = spy(EventTestDataBuilder.anEvent().withDate(LocalDate.now().plusDays(30)).build());
            EventRegistration registration = EventRegistration.create(
                    EventRegistrationCreateEventRegistrationBuilder.builder()
                            .memberId(memberId).siCardNumber(new SiCardNumber("12345")).build());
            doReturn(java.util.Optional.of(registration)).when(draftEvent).findRegistration(memberId);
            when(eventManagementService.getEvent(any(), anyBoolean())).thenReturn(draftEvent);

            mockMvc.perform(get("/api/events/{id}", eventId).accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._links.ownRegistration").doesNotExist());
        }

        private Event registeredEventSpy(LocalDate eventDate, LocalDate registrationDeadline) {
            MemberId memberId = new MemberId(UUID.fromString("00000000-0000-0000-0000-000000000001"));
            EventTestDataBuilder builder = EventTestDataBuilder.anEvent().withDate(eventDate);
            if (registrationDeadline != null) {
                builder.withRegistrationDeadline(registrationDeadline);
            }
            Event event = spy(builder.build());
            event.publish();
            EventRegistration registration = EventRegistration.create(
                    EventRegistrationCreateEventRegistrationBuilder.builder()
                            .memberId(memberId).siCardNumber(new SiCardNumber("12345")).build());
            doReturn(java.util.Optional.of(registration)).when(event).findRegistration(memberId);
            return event;
        }

        @Test
        @DisplayName("event detail does NOT include newRegistration link when no member profile")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_READ})
        void shouldNotIncludeNewRegistrationLinkWhenNoMemberProfile() throws Exception {
            UUID eventId = UUID.randomUUID();
            Event activeEvent = EventTestDataBuilder.anEvent()
                    .withDate(LocalDate.now().plusDays(30))
                    .buildPublished();

            when(eventManagementService.getEvent(any(), anyBoolean())).thenReturn(activeEvent);
            when(eventRegistrationService.listRegistrations(any())).thenReturn(List.of());

            mockMvc.perform(
                            get("/api/events/{id}", eventId)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._links.newRegistration").doesNotExist());
        }

        @Test
        @DisplayName("should embed registrationDtoList in response")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_READ})
        void shouldEmbedRegistrationsInEventResponse() throws Exception {
            UUID eventId = UUID.randomUUID();
            MemberId memberId = new MemberId(UUID.randomUUID());
            Event event = EventTestDataBuilder.anEvent().buildPublished();

            EventRegistration registration = EventRegistration.create(
                    EventRegistrationCreateEventRegistrationBuilder.builder()
                            .memberId(memberId).siCardNumber(new SiCardNumber("12345")).build());
            MemberDto memberDto = new MemberDto(memberId.value(), "Jan", "Novak", "jan@example.com", null, LocalDateTime.now(), null);

            when(eventManagementService.getEvent(any(), anyBoolean())).thenReturn(event);
            when(eventRegistrationService.listRegistrations(any())).thenReturn(List.of(registration));
            when(members.findByIds(any())).thenReturn(Map.of(memberId, memberDto));

            mockMvc.perform(
                            get("/api/events/{id}", eventId)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._embedded.registrationDtoList").isArray())
                    .andExpect(jsonPath("$._embedded.registrationDtoList[0].firstName").value("Jan"))
                    .andExpect(jsonPath("$._embedded.registrationDtoList[0].lastName").value("Novak"));
        }

        @Test
        @DisplayName("should include coordinator link when event has a coordinator")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_READ, Authority.MEMBERS_READ})
        void shouldIncludeCoordinatorLinkWhenCoordinatorIsSet() throws Exception {
            UUID eventId = UUID.randomUUID();
            MemberId coordinatorId = new MemberId(UUID.randomUUID());
            Event event = EventTestDataBuilder.anEvent()
                    .withCoordinator(coordinatorId)
                    .buildPublished();

            when(eventManagementService.getEvent(any(), anyBoolean())).thenReturn(event);
            when(eventRegistrationService.listRegistrations(any())).thenReturn(List.of());

            mockMvc.perform(
                            get("/api/events/{id}", eventId)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._links.coordinator.href").value(
                            containsString("/api/members/" + coordinatorId.value())));
        }

        @Test
        @DisplayName("should include coordinator links as array when event has multiple coordinators")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_READ, Authority.MEMBERS_READ})
        void shouldIncludeCoordinatorLinksAsArrayWhenMultipleCoordinatorsAreSet() throws Exception {
            UUID eventId = UUID.randomUUID();
            MemberId coordA = new MemberId(UUID.randomUUID());
            MemberId coordB = new MemberId(UUID.randomUUID());
            Event event = EventTestDataBuilder.anEvent()
                    .withCoordinators(new LinkedHashSet<>(List.of(coordA, coordB)))
                    .buildPublished();

            when(eventManagementService.getEvent(any(), anyBoolean())).thenReturn(event);
            when(eventRegistrationService.listRegistrations(any())).thenReturn(List.of());

            mockMvc.perform(
                            get("/api/events/{id}", eventId)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.coordinators").isArray())
                    .andExpect(jsonPath("$.coordinators", hasSize(2)))
                    .andExpect(jsonPath("$._links.coordinator").isArray())
                    .andExpect(jsonPath("$._links.coordinator", hasSize(2)))
                    .andExpect(jsonPath("$._links.coordinator[0].href").value(
                            containsString("/api/members/" + coordA.value())))
                    .andExpect(jsonPath("$._links.coordinator[1].href").value(
                            containsString("/api/members/" + coordB.value())));
        }

        @Test
        @DisplayName("should not include coordinator link when event has no coordinator")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_READ})
        void shouldNotIncludeCoordinatorLinkWhenCoordinatorIsNotSet() throws Exception {
            UUID eventId = UUID.randomUUID();
            Event event = EventTestDataBuilder.anEvent().buildPublished();

            when(eventManagementService.getEvent(any(), anyBoolean())).thenReturn(event);
            when(eventRegistrationService.listRegistrations(any())).thenReturn(List.of());

            mockMvc.perform(
                            get("/api/events/{id}", eventId)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._links.coordinator").doesNotExist());
        }

        @Test
        @DisplayName("accommodation-list link present for EVENTS:REGISTER_MEMBER user")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_READ, Authority.EVENTS_REGISTER_MEMBER})
        void accommodationListLinkPresentForEventsRegistrationsUser() throws Exception {
            UUID eventId = UUID.randomUUID();
            Event event = EventTestDataBuilder.anEvent().withSharedAccommodationEnabled(true).buildPublished();

            when(eventManagementService.getEvent(any(), anyBoolean())).thenReturn(event);
            when(eventRegistrationService.listRegistrations(any())).thenReturn(List.of());

            mockMvc.perform(
                            get("/api/events/{id}", eventId)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._links['accommodation-list'].href").exists());
        }

        @Test
        @DisplayName("accommodation-list link present for event coordinator")
        @AsEventCoordinator
        void accommodationListLinkPresentForEventCoordinator() throws Exception {
            UUID eventId = UUID.fromString(COORDINATED_EVENT_ID);
            Event event = aCoordinatedEvent()
                    .withSharedAccommodationEnabled(true)
                    .buildPublished();

            when(eventManagementService.getEvent(any(), anyBoolean())).thenReturn(event);
            when(eventRegistrationService.listRegistrations(any())).thenReturn(List.of());

            mockMvc.perform(
                            get("/api/events/{id}", eventId)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._links['accommodation-list'].href").exists());
        }

        @Test
        @DisplayName("accommodation-list link absent for regular member")
        @WithKlabisMockUser(username = ADMIN_USERNAME, memberId = "00000000-0000-0000-0000-000000000099", authorities = {Authority.EVENTS_READ})
        void accommodationListLinkAbsentForRegularMember() throws Exception {
            UUID eventId = UUID.randomUUID();
            Event event = EventTestDataBuilder.anEvent()
                    .withSharedAccommodationEnabled(true)
                    .buildPublished();

            when(eventManagementService.getEvent(any(), anyBoolean())).thenReturn(event);
            when(eventRegistrationService.listRegistrations(any())).thenReturn(List.of());

            mockMvc.perform(
                            get("/api/events/{id}", eventId)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._links['accommodation-list']").doesNotExist());
        }

        @Test
        @DisplayName("should return empty embedded registrationDtoList when no registrations")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_READ})
        void shouldEmbedEmptyRegistrationsListWhenNoRegistrations() throws Exception {
            UUID eventId = UUID.randomUUID();
            Event event = EventTestDataBuilder.anEvent().buildPublished();

            when(eventManagementService.getEvent(any(), anyBoolean())).thenReturn(event);
            when(eventRegistrationService.listRegistrations(any())).thenReturn(List.of());
            when(members.findByIds(any())).thenReturn(Map.of());

            mockMvc.perform(
                            get("/api/events/{id}", eventId)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._embedded.registrationDtoList").isArray())
                    .andExpect(jsonPath("$._embedded.registrationDtoList").isEmpty());
        }

        @Test
        @DisplayName("should include deadlines array in event detail response")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_READ, Authority.EVENTS_MANAGE})
        void shouldIncludeDeadlinesInEventDetail() throws Exception {
            UUID eventId = UUID.randomUUID();
            LocalDate deadline = LocalDate.of(2026, 8, 10);
            Event event = EventTestDataBuilder.anEvent()
                    .withRegistrationDeadline(deadline)
                    .build();

            when(eventManagementService.getEvent(any(), anyBoolean())).thenReturn(event);
            when(eventRegistrationService.listRegistrations(any())).thenReturn(List.of());

            mockMvc.perform(
                            get("/api/events/{id}", eventId)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.deadlines").isArray())
                    .andExpect(jsonPath("$.deadlines[0]").value("2026-08-10"));
        }

        @Test
        @DisplayName("should include all three deadlines in event detail response when all are set")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_READ, Authority.EVENTS_MANAGE})
        void shouldIncludeAllThreeDeadlinesInEventDetail() throws Exception {
            UUID eventId = UUID.randomUUID();
            Event event = EventTestDataBuilder.anEvent()
                    .withRegistrationDeadlines(RegistrationDeadlines.of(
                            LocalDate.of(2026, 7, 1),
                            LocalDate.of(2026, 7, 15),
                            LocalDate.of(2026, 8, 1)))
                    .build();

            when(eventManagementService.getEvent(any(), anyBoolean())).thenReturn(event);
            when(eventRegistrationService.listRegistrations(any())).thenReturn(List.of());

            mockMvc.perform(
                            get("/api/events/{id}", eventId)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.deadlines").isArray())
                    .andExpect(jsonPath("$.deadlines[0]").value("2026-07-01"))
                    .andExpect(jsonPath("$.deadlines[1]").value("2026-07-15"))
                    .andExpect(jsonPath("$.deadlines[2]").value("2026-08-01"));
        }

        @Test
        @DisplayName("registerForEvent template should include categoryId property with inline value/prompt options when event has categories")
        @WithKlabisMockUser(selfGrants = SelfGrants.MEMBER, username = ADMIN_USERNAME, memberId = "00000000-0000-0000-0000-000000000099", authorities = {Authority.EVENTS_READ})
        void shouldIncludeCategoryPropertyWithInlineOptionsInRegisterForEventTemplate() throws Exception {
            UUID eventId = UUID.randomUUID();
            Event activeEvent = EventTestDataBuilder.anEvent()
                    .withDate(LocalDate.now().plusDays(30))
                    .withCategoryNames("M21", "W21", "M35")
                    .buildPublished();
            List<EventCategory> categories = activeEvent.getCategories();

            when(eventManagementService.getEvent(any(), anyBoolean())).thenReturn(activeEvent);
            when(eventRegistrationService.listRegistrations(any())).thenReturn(List.of());

            mockMvc.perform(
                            get("/api/events/{id}", eventId)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._templates.registerForEvent.properties[?(@.name=='categoryId')]").exists())
                    .andExpect(jsonPath("$._templates.registerForEvent.properties[?(@.name=='categoryId')].options.inline").isArray())
                    .andExpect(jsonPath("$._templates.registerForEvent.properties[?(@.name=='categoryId')].options.inline[0].value").value(categories.get(0).id().toString()))
                    .andExpect(jsonPath("$._templates.registerForEvent.properties[?(@.name=='categoryId')].options.inline[0].prompt").value("M21"))
                    .andExpect(jsonPath("$._templates.registerForEvent.properties[?(@.name=='categoryId')].options.inline[1].prompt").value("W21"))
                    .andExpect(jsonPath("$._templates.registerForEvent.properties[?(@.name=='categoryId')].options.inline[2].prompt").value("M35"));
        }

        @Test
        @DisplayName("registerForEvent template should have no category options when event has no categories")
        @WithKlabisMockUser(selfGrants = SelfGrants.MEMBER, username = ADMIN_USERNAME, memberId = "00000000-0000-0000-0000-000000000099", authorities = {Authority.EVENTS_READ})
        void shouldHaveNoCategoryOptionsWhenEventHasNoCategories() throws Exception {
            UUID eventId = UUID.randomUUID();
            Event activeEvent = EventTestDataBuilder.anEvent()
                    .withDate(LocalDate.now().plusDays(30))
                    .buildPublished();

            when(eventManagementService.getEvent(any(), anyBoolean())).thenReturn(activeEvent);
            when(eventRegistrationService.listRegistrations(any())).thenReturn(List.of());

            mockMvc.perform(
                            get("/api/events/{id}", eventId)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._templates.registerForEvent.properties[?(@.name=='categoryId')].options.inline[0]").doesNotExist());
        }

        @Test
        @DisplayName("the detail's registerForEvent template is tailored to the member themself")
        @WithKlabisMockUser(selfGrants = SelfGrants.MEMBER, memberId = "00000000-0000-0000-0000-000000000099", authorities = {Authority.EVENTS_READ})
        void detailRegisterTemplateIsTailored() throws Exception {
            Event carpoolEvent = EventTestDataBuilder.anEvent()
                    .withDate(LocalDate.now().plusDays(30))
                    .withTransportMode(com.klabis.events.domain.TransportMode.CARPOOL)
                    .buildPublished();
            when(eventManagementService.getEvent(any(), anyBoolean())).thenReturn(carpoolEvent);
            when(eventRegistrationService.listRegistrations(any())).thenReturn(List.of());

            mockMvc.perform(get("/api/events/{id}", UUID.randomUUID()).accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._templates.registerForEvent.properties[?(@.name=='transportChoice')].options.inline")
                            .value(org.hamcrest.Matchers.contains(org.hamcrest.Matchers.hasItem("OFFERS_CAR"))))
                    .andExpect(jsonPath("$._templates.registerForEvent.properties[?(@.name=='accommodationChoice')]").isEmpty());
        }

        @Test
        @DisplayName("ACTIVE event detail should NOT contain finishEvent affordance")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_READ, Authority.EVENTS_MANAGE})
        void activeEventDetailShouldNotContainFinishEventAffordance() throws Exception {
            UUID eventId = UUID.randomUUID();
            Event activeEvent = EventTestDataBuilder.anEvent()
                    .withDate(LocalDate.now().plusDays(30))
                    .build();
            activeEvent.publish();

            when(eventManagementService.getEvent(any(), anyBoolean())).thenReturn(activeEvent);
            when(eventRegistrationService.listRegistrations(any())).thenReturn(List.of());

            mockMvc.perform(
                            get("/api/events/{id}", eventId)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._templates.finishEvent").doesNotExist());
        }

        @Test
        @DisplayName("event detail includes ranking shortName and name when event has ranking")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_READ, Authority.EVENTS_MANAGE})
        void shouldIncludeRankingInEventDetail() throws Exception {
            UUID eventId = UUID.randomUUID();
            Event event = EventTestDataBuilder.anEvent()
                    .withRanking(new EventRanking(3, "A", "Národní závod"))
                    .build();

            when(eventManagementService.getEvent(any(), anyBoolean())).thenReturn(event);
            when(eventRegistrationService.listRegistrations(any())).thenReturn(List.of());

            mockMvc.perform(
                            get("/api/events/{id}", eventId)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.ranking.shortName").value("A"))
                    .andExpect(jsonPath("$.ranking.name").value("Národní závod"));
        }

        @Test
        @DisplayName("event detail returns the base entry fee and category fee as text")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_READ, Authority.EVENTS_MANAGE})
        void shouldIncludeBaseEntryFeeInEventDetail() throws Exception {
            UUID eventId = UUID.randomUUID();
            Event event = EventTestDataBuilder.anEvent()
                    .withBaseEntryFee(Money.ofCzk(new java.math.BigDecimal("250.00")))
                    .withCategories(List.of(EventCategory.create("M21",
                            Money.of(new java.math.BigDecimal("12.50"), java.util.Currency.getInstance("EUR")))))
                    .build();

            when(eventManagementService.getEvent(any(), anyBoolean())).thenReturn(event);
            when(eventRegistrationService.listRegistrations(any())).thenReturn(List.of());

            mockMvc.perform(
                            get("/api/events/{id}", eventId)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.baseEntryFee").value("250 CZK"))
                    .andExpect(jsonPath("$.categories[0].fee").value("12.5 EUR"));
        }

        @Test
        @DisplayName("event detail omits ranking and baseEntryFee when they are null")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_READ, Authority.EVENTS_MANAGE})
        void shouldOmitRankingAndFeeWhenNull() throws Exception {
            UUID eventId = UUID.randomUUID();
            Event event = EventTestDataBuilder.anEvent().build();

            when(eventManagementService.getEvent(any(), anyBoolean())).thenReturn(event);
            when(eventRegistrationService.listRegistrations(any())).thenReturn(List.of());

            mockMvc.perform(
                            get("/api/events/{id}", eventId)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.ranking").doesNotExist())
                    .andExpect(jsonPath("$.baseEntryFee").doesNotExist());
        }

        @Test
        @DisplayName("updateEvent HAL-Forms template should have deadlines property with multi=true, max=3, type=date (deadlines are optional)")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_READ, Authority.EVENTS_MANAGE})
        void updateEventTemplateShouldHaveDeadlinesPropertyMetadata() throws Exception {
            UUID eventId = UUID.randomUUID();
            Event draftEvent = EventTestDataBuilder.anEvent().build();

            when(eventManagementService.getEvent(any(), anyBoolean())).thenReturn(draftEvent);
            when(eventRegistrationService.listRegistrations(any())).thenReturn(List.of());

            mockMvc.perform(
                            get("/api/events/{id}", eventId)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._templates.updateEvent.properties[?(@.name=='deadlines')]").exists())
                    .andExpect(jsonPath("$._templates.updateEvent.properties[?(@.name=='deadlines')].type").value("date"))
                    .andExpect(jsonPath("$._templates.updateEvent.properties[?(@.name=='deadlines')].multi").value(true))
                    .andExpect(jsonPath("$._templates.updateEvent.properties[?(@.name=='deadlines')].max").value(3));
        }

        @Test
        @DisplayName("update affordance present in DRAFT event detail for event coordinator without EVENTS:MANAGE")
        @AsEventCoordinator
        void updateAffordancePresentForCoordinator() throws Exception {
            UUID eventId = UUID.fromString(COORDINATED_EVENT_ID);
            MemberId coordinatorId = new MemberId(UUID.fromString("00000000-0000-0000-0000-000000000042"));
            Event draftEvent = aCoordinatedEvent()
                    .build();

            when(eventManagementService.getEvent(any(), anyBoolean())).thenReturn(draftEvent);
            when(eventRegistrationService.listRegistrations(any())).thenReturn(List.of());

            mockMvc.perform(
                            get("/api/events/{id}", eventId)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._templates.updateEvent.method").value("PATCH"));
        }

        @Test
        @DisplayName("updateEvent template marks coordinators read-only for the event coordinator")
        @AsEventCoordinator
        void updateTemplateMarksCoordinatorsReadOnlyForCoordinator() throws Exception {
            Event draftEvent = aCoordinatedEvent().build();
            when(eventManagementService.getEvent(any(), anyBoolean())).thenReturn(draftEvent);
            when(eventRegistrationService.listRegistrations(any())).thenReturn(List.of());

            mockMvc.perform(
                            get("/api/events/{id}", COORDINATED_EVENT_ID)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._templates.updateEvent.properties[?(@.name=='coordinators')].readOnly").value(true))
                    .andExpect(jsonPath("$._templates.updateEvent.properties[?(@.name=='name')].readOnly").doesNotExist());
        }

        @Test
        @DisplayName("coordinator is offered publish and cancel for the coordinated DRAFT event")
        @AsEventCoordinator
        void publishAndCancelOfferedToCoordinator() throws Exception {
            Event draftEvent = aCoordinatedEvent().build();
            when(eventManagementService.getEvent(any(), anyBoolean())).thenReturn(draftEvent);
            when(eventRegistrationService.listRegistrations(any())).thenReturn(List.of());

            mockMvc.perform(
                            get("/api/events/{id}", COORDINATED_EVENT_ID)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._templates.updateEvent").exists())
                    .andExpect(jsonPath("$._templates.publishEvent.target").exists())
                    .andExpect(jsonPath("$._templates.cancelEvent.target").exists());
        }

        @Test
        @DisplayName("update affordance absent in DRAFT event detail for unrelated member without EVENTS:MANAGE")
        @WithKlabisMockUser(username = ADMIN_USERNAME, memberId = "00000000-0000-0000-0000-000000000099", authorities = {Authority.EVENTS_READ})
        void updateAffordanceAbsentForNonCoordinator() throws Exception {
            UUID eventId = UUID.randomUUID();
            Event draftEvent = EventTestDataBuilder.anEvent().build();

            when(eventManagementService.getEvent(any(), anyBoolean())).thenReturn(draftEvent);
            when(eventRegistrationService.listRegistrations(any())).thenReturn(List.of());

            mockMvc.perform(
                            get("/api/events/{id}", eventId)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._templates.updateEvent").doesNotExist());
        }

        @Test
        @DisplayName("registrationTime visible for the event coordinator")
        @AsEventCoordinator
        void registrationTimeVisibleForCoordinator() throws Exception {
            UUID eventId = UUID.fromString(COORDINATED_EVENT_ID);
            MemberId registeredMember = new MemberId(UUID.randomUUID());
            Event activeEvent = aCoordinatedEvent()
                    .withDate(LocalDate.now().plusDays(30))
                    .buildPublished();

            EventRegistration registration = EventRegistration.create(
                    EventRegistrationCreateEventRegistrationBuilder.builder()
                            .memberId(registeredMember)
                            .siCardNumber(new SiCardNumber("99001"))
                            .build());

            when(eventManagementService.getEvent(any(), anyBoolean())).thenReturn(activeEvent);
            when(eventRegistrationService.listRegistrations(any())).thenReturn(List.of(registration));
            when(members.findByIds(any())).thenReturn(Map.of(registeredMember, new MemberDto(registeredMember.value(), "Jan", "Novak", null, null, LocalDateTime.now(), null)));

            mockMvc.perform(
                            get("/api/events/{id}", eventId)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._embedded.registrationDtoList[0].registrationTime").exists());
        }
    }

    @Nested
    @DisplayName("GET /api/events/{id} — sharedServicesSummary count summary (Section 4)")
    class SharedServicesSummaryTests {

        private static final String COORDINATOR_ID = "00000000-0000-0000-0000-0000000000c0";

        private void stubDetailWithSummary(EventDetail.SharedServicesSummary summary) {
            Event event = aCoordinatedEvent().buildPublished();
            doReturn(new EventDetail(event, summary)).when(eventManagementService).getEventDetail(any(), anyBoolean());
            when(eventRegistrationService.listRegistrations(any())).thenReturn(List.of());
        }

        @Test
        @DisplayName("summary of the view is rendered with a count for each enabled offer")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_READ})
        void rendersBothCounts() throws Exception {
            stubDetailWithSummary(new EventDetail.SharedServicesSummary(new ServiceTotals(2, null, 0, 2, null, 0), new ServiceTotals(0, null, 0, 0, null, 0)));

            mockMvc.perform(get("/api/events/{id}", UUID.randomUUID()).accept(MediaTypes.HAL_FORMS_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.sharedServicesSummary.sharedTransport.count").value(2))
                    .andExpect(jsonPath("$.sharedServicesSummary.sharedAccommodation.count").value(0));
        }

        @Test
        @DisplayName("accommodation line renders beds taken, capacity and substitutes waiting")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_READ})
        void rendersAccommodationCapacityAndSubstitutes() throws Exception {
            stubDetailWithSummary(new EventDetail.SharedServicesSummary(null, new ServiceTotals(20, 20, 3, 23, 0, 3)));

            mockMvc.perform(get("/api/events/{id}", UUID.randomUUID()).accept(MediaTypes.HAL_FORMS_JSON))
                    .andExpect(jsonPath("$.sharedServicesSummary.sharedAccommodation.count").value(20))
                    .andExpect(jsonPath("$.sharedServicesSummary.sharedAccommodation.capacity").value(20))
                    .andExpect(jsonPath("$.sharedServicesSummary.sharedAccommodation.substitutesWaiting").value(3))
                    .andExpect(jsonPath("$.sharedServicesSummary.sharedAccommodation.missing").value(3));
        }

        @Test
        @DisplayName("an offer without a count has no sub-object")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_READ})
        void omitsOfferWithoutCount() throws Exception {
            stubDetailWithSummary(new EventDetail.SharedServicesSummary(new ServiceTotals(2, null, 0, 2, null, 0), null));

            mockMvc.perform(get("/api/events/{id}", UUID.randomUUID()).accept(MediaTypes.HAL_FORMS_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.sharedServicesSummary.sharedTransport.count").value(2))
                    .andExpect(jsonPath("$.sharedServicesSummary.sharedAccommodation").doesNotExist());
        }

        @Test
        @DisplayName("limited capacity renders count, capacity and substitutes waiting")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_READ})
        void rendersCapacityAndSubstitutes() throws Exception {
            stubDetailWithSummary(new EventDetail.SharedServicesSummary(new ServiceTotals(15, 15, 2, 17, 0, 2), null));

            mockMvc.perform(get("/api/events/{id}", UUID.randomUUID()).accept(MediaTypes.HAL_FORMS_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.sharedServicesSummary.sharedTransport.count").value(15))
                    .andExpect(jsonPath("$.sharedServicesSummary.sharedTransport.capacity").value(15))
                    .andExpect(jsonPath("$.sharedServicesSummary.sharedTransport.substitutesWaiting").value(2));
        }

        @Test
        @DisplayName("places left render count below capacity without substitutes")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_READ})
        void rendersPlacesLeft() throws Exception {
            stubDetailWithSummary(new EventDetail.SharedServicesSummary(new ServiceTotals(12, 15, 0, 14, 3, 0), null));

            mockMvc.perform(get("/api/events/{id}", UUID.randomUUID()).accept(MediaTypes.HAL_FORMS_JSON))
                    .andExpect(jsonPath("$.sharedServicesSummary.sharedTransport.count").value(12))
                    .andExpect(jsonPath("$.sharedServicesSummary.sharedTransport.capacity").value(15))
                    .andExpect(jsonPath("$.sharedServicesSummary.sharedTransport.substitutesWaiting").value(0))
                    .andExpect(jsonPath("$.sharedServicesSummary.sharedTransport.interested").value(14))
                    .andExpect(jsonPath("$.sharedServicesSummary.sharedTransport.free").value(3));
        }

        @Test
        @DisplayName("unlimited capacity renders no capacity")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_READ})
        void omitsCapacityWhenUnlimited() throws Exception {
            stubDetailWithSummary(new EventDetail.SharedServicesSummary(new ServiceTotals(4, null, 0, 4, null, 0), null));

            mockMvc.perform(get("/api/events/{id}", UUID.randomUUID()).accept(MediaTypes.HAL_FORMS_JSON))
                    .andExpect(jsonPath("$.sharedServicesSummary.sharedTransport.count").value(4))
                    .andExpect(jsonPath("$.sharedServicesSummary.sharedTransport.capacity").doesNotExist())
                    .andExpect(jsonPath("$.sharedServicesSummary.sharedTransport.free").doesNotExist())
                    .andExpect(jsonPath("$.sharedServicesSummary.sharedTransport.interested").value(4))
                    .andExpect(jsonPath("$.sharedServicesSummary.sharedTransport.substitutesWaiting").value(0));
        }

        @Test
        @DisplayName("zero count is rendered")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_READ})
        void rendersZero() throws Exception {
            stubDetailWithSummary(new EventDetail.SharedServicesSummary(new ServiceTotals(0, null, 0, 0, null, 0), null));

            mockMvc.perform(get("/api/events/{id}", UUID.randomUUID()).accept(MediaTypes.HAL_FORMS_JSON))
                    .andExpect(jsonPath("$.sharedServicesSummary.sharedTransport.count").value(0));
        }

        @Test
        @DisplayName("zero seats offered render capacity 0 (carpool before any car)")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_READ})
        void rendersZeroCapacity() throws Exception {
            stubDetailWithSummary(new EventDetail.SharedServicesSummary(new ServiceTotals(0, 0, 0, 0, 0, 0), null));

            mockMvc.perform(get("/api/events/{id}", UUID.randomUUID()).accept(MediaTypes.HAL_FORMS_JSON))
                    .andExpect(jsonPath("$.sharedServicesSummary.sharedTransport.count").value(0))
                    .andExpect(jsonPath("$.sharedServicesSummary.sharedTransport.capacity").value(0));
        }

        @Test
        @DisplayName("view without a summary renders no sharedServicesSummary")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_READ})
        void omitsSummaryWhenViewHasNone() throws Exception {
            stubDetailWithSummary(null);

            mockMvc.perform(get("/api/events/{id}", UUID.randomUUID()).accept(MediaTypes.HAL_FORMS_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.sharedServicesSummary").doesNotExist());
        }
    }

    @Nested
    @DisplayName("GET /api/events/{id} — registrationDtoList shared-service choices")
    class RegistrationListSharedChoicesTests {

        private static final String VIEWER_ID = "00000000-0000-0000-0000-0000000000d1";
        private static final String REGISTERED_MEMBER_ID = "00000000-0000-0000-0000-0000000000d2";

        private EventRegistration registration(boolean wantsTransport, boolean wantsAccommodation) {
            return aRegistrationWithSharedServices(new MemberId(UUID.fromString(REGISTERED_MEMBER_ID)), SiCardNumber.of("123456"), wantsTransport, wantsAccommodation);
        }

        private void mockRegisteredMember() {
            MemberId memberId = new MemberId(UUID.fromString(REGISTERED_MEMBER_ID));
            when(members.findByIds(any())).thenReturn(Map.of(memberId,
                    new MemberDto(memberId.value(), "Petr", "Zeleny", null, null, LocalDateTime.now(), null)));
        }

        @Test
        @DisplayName("(a) both offers on → every row carries both choices with real values")
        @WithKlabisMockUser(username = ADMIN_USERNAME, memberId = VIEWER_ID, authorities = {Authority.EVENTS_READ})
        void bothOffersCarryBothChoices() throws Exception {
            Event event = EventTestDataBuilder.anEvent()
                    .withCoordinator(new MemberId(UUID.randomUUID()))
                    .withDate(LocalDate.now().plusDays(30))
                    .withSharedTransportEnabled(true)
                    .withSharedAccommodationEnabled(true)
                    .buildPublished();
            when(eventManagementService.getEvent(any(), anyBoolean())).thenReturn(event);
            when(eventRegistrationService.listRegistrations(any())).thenReturn(List.of(
                    registration(true, false),
                    registration(false, true)));
            mockRegisteredMember();

            mockMvc.perform(get("/api/events/{id}", UUID.randomUUID()).accept(MediaTypes.HAL_FORMS_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._embedded.registrationDtoList[0].transportChoice").value("WANTS_TRANSPORT"))
                    .andExpect(jsonPath("$._embedded.registrationDtoList[0].accommodationChoice").value("NONE"))
                    .andExpect(jsonPath("$._embedded.registrationDtoList[1].transportChoice").value("NONE"))
                    .andExpect(jsonPath("$._embedded.registrationDtoList[1].accommodationChoice").value("WANTS_ACCOMMODATION"));
        }

        @Test
        @DisplayName("(b) transport offer only → transport shown, accommodation property absent")
        @WithKlabisMockUser(username = ADMIN_USERNAME, memberId = VIEWER_ID, authorities = {Authority.EVENTS_READ})
        void transportOnlyOmitsAccommodation() throws Exception {
            Event event = EventTestDataBuilder.anEvent()
                    .withCoordinator(new MemberId(UUID.randomUUID()))
                    .withDate(LocalDate.now().plusDays(30))
                    .withSharedTransportEnabled(true)
                    .withSharedAccommodationEnabled(false)
                    .buildPublished();
            when(eventManagementService.getEvent(any(), anyBoolean())).thenReturn(event);
            when(eventRegistrationService.listRegistrations(any())).thenReturn(List.of(registration(false, false)));
            mockRegisteredMember();

            mockMvc.perform(get("/api/events/{id}", UUID.randomUUID()).accept(MediaTypes.HAL_FORMS_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._embedded.registrationDtoList[0].transportChoice").value("NONE"))
                    .andExpect(jsonPath("$._embedded.registrationDtoList[0].accommodationChoice").doesNotExist());
        }

        @Test
        @DisplayName("(c) accommodation offer only → accommodation shown, transport property absent")
        @WithKlabisMockUser(username = ADMIN_USERNAME, memberId = VIEWER_ID, authorities = {Authority.EVENTS_READ})
        void accommodationOnlyOmitsTransport() throws Exception {
            Event event = EventTestDataBuilder.anEvent()
                    .withCoordinator(new MemberId(UUID.randomUUID()))
                    .withDate(LocalDate.now().plusDays(30))
                    .withSharedTransportEnabled(false)
                    .withSharedAccommodationEnabled(true)
                    .buildPublished();
            when(eventManagementService.getEvent(any(), anyBoolean())).thenReturn(event);
            when(eventRegistrationService.listRegistrations(any())).thenReturn(List.of(registration(false, true)));
            mockRegisteredMember();

            mockMvc.perform(get("/api/events/{id}", UUID.randomUUID()).accept(MediaTypes.HAL_FORMS_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._embedded.registrationDtoList[0].accommodationChoice").value("WANTS_ACCOMMODATION"))
                    .andExpect(jsonPath("$._embedded.registrationDtoList[0].transportChoice").doesNotExist());
        }

        @Test
        @DisplayName("(d) no offers → neither property present even with stored choices")
        @WithKlabisMockUser(username = ADMIN_USERNAME, memberId = VIEWER_ID, authorities = {Authority.EVENTS_READ})
        void noOffersHideBothChoices() throws Exception {
            Event event = EventTestDataBuilder.anEvent()
                    .withCoordinator(new MemberId(UUID.randomUUID()))
                    .withDate(LocalDate.now().plusDays(30))
                    .withSharedTransportEnabled(false)
                    .withSharedAccommodationEnabled(false)
                    .buildPublished();
            when(eventManagementService.getEvent(any(), anyBoolean())).thenReturn(event);
            when(eventRegistrationService.listRegistrations(any())).thenReturn(List.of(registration(true, true)));
            mockRegisteredMember();

            mockMvc.perform(get("/api/events/{id}", UUID.randomUUID()).accept(MediaTypes.HAL_FORMS_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._embedded.registrationDtoList[0].transportChoice").doesNotExist())
                    .andExpect(jsonPath("$._embedded.registrationDtoList[0].accommodationChoice").doesNotExist());
        }
    }

    @Nested
    @DisplayName("Event ranking choice")
    class RankingChoiceTests {

        private static final String RANKING_OPTIONS_PATH = "/api/events/ranking-options";

        @Test
        @DisplayName("lists the ORIS levels as short name and Czech name to any signed-in user")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {})
        void shouldListRankingOptions() throws Exception {
            when(rankingLevelSource.listLevels()).thenReturn(List.of(
                    EventRanking.of(3, "ŽB", "Žebříček B"), EventRanking.of(4, "OŽ", "Oblastní žebříček")));

            mockMvc.perform(get(RANKING_OPTIONS_PATH).accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(2)))
                    .andExpect(jsonPath("$[0].value").value("ŽB"))
                    .andExpect(jsonPath("$[0].prompt").value("Žebříček B"))
                    .andExpect(jsonPath("$[1].value").value("OŽ"));
        }

        @Test
        @DisplayName("lists nothing when ORIS offers no levels")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {})
        void shouldListNoRankingOptions() throws Exception {
            when(rankingLevelSource.listLevels()).thenReturn(List.of());

            mockMvc.perform(get(RANKING_OPTIONS_PATH).accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(0)));
        }

        @Test
        @DisplayName("the edit template links to the options without asking ORIS")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_READ, Authority.EVENTS_MANAGE})
        void shouldLinkRankingOptionsFromEditTemplate() throws Exception {
            when(eventManagementService.getEvent(any(), anyBoolean()))
                    .thenReturn(EventTestDataBuilder.anEvent().buildPublished());

            mockMvc.perform(get("/api/events/{id}", UUID.randomUUID()).accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._templates.updateEvent.properties[?(@.name == 'ranking')].options.link.href",
                            contains(org.hamcrest.Matchers.endsWith(RANKING_OPTIONS_PATH))));

            verify(rankingLevelSource, never()).listLevels();
        }
    }

    @Nested
    @DisplayName("POST /api/events/{id}/publish")
    class PublishEventTests {

        @Test
        @DisplayName("should return 204 No Content")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_MANAGE})
        void shouldPublishEvent() throws Exception {
            UUID eventId = UUID.randomUUID();

            mockMvc.perform(
                            post("/api/events/{id}/publish", eventId)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isNoContent());
        }

        @Test
        @DisplayName("coordinator of the event can publish it — returns 204")
        @AsEventCoordinator
        void coordinatorCanPublish() throws Exception {
            mockMvc.perform(
                            post("/api/events/{id}/publish", COORDINATED_EVENT_ID)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isNoContent());
        }

        @Test
        @DisplayName("coordinator of another event cannot publish — returns 403")
        @AsEventCoordinator
        void coordinatorOfAnotherEventCannotPublish() throws Exception {
            mockMvc.perform(
                            post("/api/events/{id}/publish", UUID.randomUUID())
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isForbidden());
        }
    }

    @Nested
    @DisplayName("POST /api/events/{id}/cancel")
    class CancelEventTests {

        @Test
        @DisplayName("should return 204 No Content without body")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_MANAGE})
        void shouldCancelEvent() throws Exception {
            UUID eventId = UUID.randomUUID();

            mockMvc.perform(
                            post("/api/events/{id}/cancel", eventId)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isNoContent());
        }

        @Test
        @DisplayName("coordinator of the event can cancel it — returns 204")
        @AsEventCoordinator
        void coordinatorCanCancel() throws Exception {
            mockMvc.perform(
                            post("/api/events/{id}/cancel", COORDINATED_EVENT_ID)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isNoContent());
        }

        @Test
        @DisplayName("coordinator of another event cannot cancel — returns 403")
        @AsEventCoordinator
        void coordinatorOfAnotherEventCannotCancel() throws Exception {
            mockMvc.perform(
                            post("/api/events/{id}/cancel", UUID.randomUUID())
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("should accept cancellation reason and pass it to service")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_MANAGE})
        void shouldCancelEventWithReason() throws Exception {
            UUID eventId = UUID.randomUUID();
            String reason = "Bad weather forecast";

            mockMvc.perform(
                            post("/api/events/{id}/cancel", eventId)
                                    .contentType("application/json")
                                    .content("{\"cancellationReason\":\"" + reason + "\"}")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isNoContent());

            verify(eventManagementService).cancelEvent(
                    eq(new EventId(eventId)),
                    argThat((Event.CancelEvent cmd) -> reason.equals(cmd.cancellationReason()))
            );
        }

        @Test
        @DisplayName("should reject cancellation reason exceeding 500 characters")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_MANAGE})
        void shouldRejectTooLongCancellationReason() throws Exception {
            UUID eventId = UUID.randomUUID();
            String tooLong = "x".repeat(501);

            mockMvc.perform(
                            post("/api/events/{id}/cancel", eventId)
                                    .contentType("application/json")
                                    .content("{\"cancellationReason\":\"" + tooLong + "\"}")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("event detail exposes cancellationReason when event is cancelled with reason")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_READ, Authority.EVENTS_MANAGE})
        void shouldExposeReasonInEventDetail() throws Exception {
            Event event = EventTestDataBuilder.anEvent()
                    .withName("Cancelled Event")
                    .build();
            event.cancel(new Event.CancelEvent("Organizer is ill"));

            when(eventManagementService.getEvent(any(EventId.class), anyBoolean())).thenReturn(event);
            when(eventRegistrationService.listRegistrations(any(EventId.class))).thenReturn(List.of());

            mockMvc.perform(
                            get("/api/events/{id}", event.getId().value())
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.cancellationReason").value("Organizer is ill"));
        }

        @Test
        @DisplayName("cancelEvent HAL-Forms template should expose cancellationReason as textarea with maxLength 500")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_READ, Authority.EVENTS_MANAGE})
        void cancelEventTemplateShouldHaveCancellationReasonAsTextareaWithMaxLength() throws Exception {
            UUID eventId = UUID.randomUUID();
            Event draftEvent = EventTestDataBuilder.anEvent().build();

            when(eventManagementService.getEvent(any(), anyBoolean())).thenReturn(draftEvent);
            when(eventRegistrationService.listRegistrations(any())).thenReturn(List.of());

            mockMvc.perform(
                            get("/api/events/{id}", eventId)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._templates.cancelEvent.properties[?(@.name=='cancellationReason')]").exists())
                    .andExpect(jsonPath("$._templates.cancelEvent.properties[?(@.name=='cancellationReason')].type").value("textarea"))
                    .andExpect(jsonPath("$._templates.cancelEvent.properties[?(@.name=='cancellationReason')].max").value(500));
        }
    }

    @Nested
    @DisplayName("GET /api/events — list item extended fields and links")
    class ListEventsExtendedFieldsTests {

        @Test
        @DisplayName("list item includes websiteUrl and deadlines array")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_READ, Authority.EVENTS_MANAGE})
        void shouldIncludeWebsiteUrlAndDeadlinesInListItem() throws Exception {
            LocalDate deadline = LocalDate.of(2026, 8, 10);
            Event event = EventTestDataBuilder.anEvent()
                    .withWebsiteUrl("https://example.com/event")
                    .withRegistrationDeadline(deadline)
                    .buildPublished();

            when(eventManagementService.listEvents(any(EventFilter.class), anyBoolean(), anyBoolean(), any(), any()))
                    .thenReturn(new PageImpl<>(List.of(event), PageRequest.of(0, 10), 1));

            mockMvc.perform(
                            get("/api/events").accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._embedded.eventSummaryDtoList[0].websiteUrl").value("https://example.com/event"))
                    .andExpect(jsonPath("$._embedded.eventSummaryDtoList[0].deadlines[0]").value("2026-08-10"));
        }

        @Test
        @DisplayName("list item includes coordinator link when event has coordinator")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_READ, Authority.MEMBERS_READ})
        void shouldIncludeCoordinatorLinkInListItem() throws Exception {
            MemberId coordinatorId = new MemberId(UUID.fromString("aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee"));
            Event event = EventTestDataBuilder.anEvent()
                    .withCoordinator(coordinatorId)
                    .buildPublished();

            when(eventManagementService.listEvents(any(EventFilter.class), anyBoolean(), anyBoolean(), any(), any()))
                    .thenReturn(new PageImpl<>(List.of(event), PageRequest.of(0, 10), 1));

            mockMvc.perform(
                            get("/api/events").accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._embedded.eventSummaryDtoList[0]._links.coordinator.href")
                            .value(containsString("/api/members/" + coordinatorId.value())));
        }

        @Test
        @DisplayName("list item includes coordinators array with all coordinator UUIDs")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_READ, Authority.MEMBERS_READ})
        void shouldIncludeCoordinatorsArrayInListItem() throws Exception {
            MemberId coordA = new MemberId(UUID.fromString("aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa"));
            MemberId coordB = new MemberId(UUID.fromString("bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb"));
            Event event = EventTestDataBuilder.anEvent()
                    .withCoordinators(new LinkedHashSet<>(List.of(coordA, coordB)))
                    .buildPublished();

            when(eventManagementService.listEvents(any(EventFilter.class), anyBoolean(), anyBoolean(), any(), any()))
                    .thenReturn(new PageImpl<>(List.of(event), PageRequest.of(0, 10), 1));

            mockMvc.perform(
                            get("/api/events").accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._embedded.eventSummaryDtoList[0].coordinators",
                            org.hamcrest.Matchers.containsInAnyOrder(
                                    coordA.value().toString(),
                                    coordB.value().toString()
                            )));
        }

        @Test
        @DisplayName("list item does not include coordinator link when event has no coordinator")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_READ})
        void shouldNotIncludeCoordinatorLinkWhenNoCoordinator() throws Exception {
            Event event = EventTestDataBuilder.anEvent().buildPublished();

            when(eventManagementService.listEvents(any(EventFilter.class), anyBoolean(), anyBoolean(), any(), any()))
                    .thenReturn(new PageImpl<>(List.of(event), PageRequest.of(0, 10), 1));

            mockMvc.perform(
                            get("/api/events").accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._embedded.eventSummaryDtoList[0]._links.coordinator").doesNotExist());
        }

        @Test
        @DisplayName("list item includes registerForEvent affordance when registrations are open and user not registered")
        @WithKlabisMockUser(selfGrants = SelfGrants.MEMBER, username = ADMIN_USERNAME, memberId = "00000000-0000-0000-0000-000000000099",
                authorities = {Authority.EVENTS_READ})
        void shouldIncludeRegisterAffordanceOnListItemWhenRegistrationsOpen() throws Exception {
            Event event = EventTestDataBuilder.anEvent()
                    .withDate(LocalDate.now().plusDays(30))
                    .buildPublished();

            when(eventManagementService.listEvents(any(EventFilter.class), anyBoolean(), anyBoolean(), any(), any()))
                    .thenReturn(new PageImpl<>(List.of(event), PageRequest.of(0, 10), 1));

            mockMvc.perform(
                            get("/api/events").accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._embedded.eventSummaryDtoList[0]._templates.registerForEvent.method")
                            .value("POST"));
        }

        @Test
        @DisplayName("the list item's registerForEvent template is tailored to the member themself")
        @WithKlabisMockUser(selfGrants = SelfGrants.MEMBER, memberId = "00000000-0000-0000-0000-000000000099",
                authorities = {Authority.EVENTS_READ})
        void listItemRegisterTemplateIsTailored() throws Exception {
            Event event = EventTestDataBuilder.anEvent()
                    .withDate(LocalDate.now().plusDays(30))
                    .withTransportMode(com.klabis.events.domain.TransportMode.CARPOOL)
                    .buildPublished();

            when(eventManagementService.listEvents(any(EventFilter.class), anyBoolean(), anyBoolean(), any(), any()))
                    .thenReturn(new PageImpl<>(List.of(event), PageRequest.of(0, 10), 1));

            mockMvc.perform(get("/api/events").accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._embedded.eventSummaryDtoList[0]._templates.registerForEvent"
                            + ".properties[?(@.name=='transportChoice')].options.inline")
                            .value(org.hamcrest.Matchers.contains(org.hamcrest.Matchers.hasItem("OFFERS_CAR"))))
                    .andExpect(jsonPath("$._embedded.eventSummaryDtoList[0]._templates.registerForEvent"
                            + ".properties[?(@.name=='accommodationChoice')]").isEmpty());
        }

        @Test
        @DisplayName("list item includes newRegistration link targeting ?newRegistration=true when member not registered")
        @WithKlabisMockUser(selfGrants = SelfGrants.MEMBER, username = ADMIN_USERNAME, memberId = "00000000-0000-0000-0000-000000000099",
                authorities = {Authority.EVENTS_READ})
        void shouldIncludeNewRegistrationLinkOnListItemForUnregisteredMember() throws Exception {
            Event event = EventTestDataBuilder.anEvent()
                    .withDate(LocalDate.now().plusDays(30))
                    .buildPublished();

            when(eventManagementService.listEvents(any(EventFilter.class), anyBoolean(), anyBoolean(), any(), any()))
                    .thenReturn(new PageImpl<>(List.of(event), PageRequest.of(0, 10), 1));

            mockMvc.perform(
                            get("/api/events").accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._embedded.eventSummaryDtoList[0]._links.newRegistration.href")
                            .value(containsString("newRegistration=true")));
        }

        @Test
        @DisplayName("list item does not include registration affordance for closed registrations")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_READ})
        void shouldNotIncludeRegisterAffordanceWhenRegistrationsClosed() throws Exception {
            Event pastEvent = EventTestDataBuilder.anEvent()
                    .withDate(LocalDate.now().minusDays(5))
                    .buildPublished();

            when(eventManagementService.listEvents(any(EventFilter.class), anyBoolean(), anyBoolean(), any(), any()))
                    .thenReturn(new PageImpl<>(List.of(pastEvent), PageRequest.of(0, 10), 1));

            mockMvc.perform(
                            get("/api/events").accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._embedded.eventSummaryDtoList[0]._templates.registerForEvent").doesNotExist())
                    .andExpect(jsonPath("$._embedded.eventSummaryDtoList[0]._templates.unregisterFromEvent").doesNotExist());
        }
        @Test
        @DisplayName("status field returned for regular users without EVENTS:MANAGE — ungated")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_READ})
        void shouldShowStatusFieldForRegularUsers() throws Exception {
            Event event = EventTestDataBuilder.anEvent().buildPublished();

            when(eventManagementService.listEvents(any(EventFilter.class), anyBoolean(), anyBoolean(), any(), any()))
                    .thenReturn(new PageImpl<>(List.of(event), PageRequest.of(0, 10), 1));

            mockMvc.perform(
                            get("/api/events").accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._embedded.eventSummaryDtoList[0].status").value("ACTIVE"))
                    // The ungated status field must not change the list envelope, and the frontend
                    // still needs an authority signal to gate the status column.
                    .andExpect(jsonPath("$._embedded.eventSummaryDtoList").isArray())
                    .andExpect(jsonPath("$.page").exists())
                    .andExpect(jsonPath("$._links.self.href").exists())
                    .andExpect(jsonPath("$._templates.createEvent").doesNotExist());
        }

        @Test
        @DisplayName("status field visible for users with EVENTS:MANAGE")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_READ, Authority.EVENTS_MANAGE})
        void shouldShowStatusFieldForManagers() throws Exception {
            Event event = EventTestDataBuilder.anEvent().buildPublished();

            when(eventManagementService.listEvents(any(EventFilter.class), anyBoolean(), anyBoolean(), any(), any()))
                    .thenReturn(new PageImpl<>(List.of(event), PageRequest.of(0, 10), 1));

            mockMvc.perform(
                            get("/api/events").accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._embedded.eventSummaryDtoList[0].status").value("ACTIVE"))
                    .andExpect(jsonPath("$._links.self.href").exists())
                    .andExpect(jsonPath("$._templates.createEvent.method").value("POST"));
        }
    }

    @Nested
    @DisplayName("GET /api/events — filter parameter wiring")
    class ListEventsFilterParamTests {

        @Test
        @DisplayName("q param is passed to service as EventFilter.fulltextQuery")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_READ})
        void qParamIsPassedAsFulltextQuery() throws Exception {
            when(eventManagementService.listEvents(any(EventFilter.class), anyBoolean(), anyBoolean(), any(), any()))
                    .thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 10), 0));

            mockMvc.perform(
                            get("/api/events")
                                    .param("q", "jihlava")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk());

            verify(eventManagementService).listEvents(
                    eq(EventFilter.all().withFulltext("jihlava")), eq(false), eq(false), any(), any());
        }

        @Test
        @DisplayName("organizer param is passed to service as EventFilter.organizer")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_READ})
        void organizerParamIsPassedToFilter() throws Exception {
            when(eventManagementService.listEvents(any(EventFilter.class), anyBoolean(), anyBoolean(), any(), any()))
                    .thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 10), 0));

            mockMvc.perform(
                            get("/api/events")
                                    .param("organizer", "OOB")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk());

            verify(eventManagementService).listEvents(
                    eq(EventFilter.byOrganizer("OOB")), eq(false), eq(false), any(), any());
        }

        @Test
        @DisplayName("coordinator param is passed to service as EventFilter.coordinator")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_READ})
        void coordinatorParamIsPassedToFilter() throws Exception {
            UUID coordinatorUuid = UUID.fromString("aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee");
            MemberId coordinatorId = new MemberId(coordinatorUuid);

            when(eventManagementService.listEvents(any(EventFilter.class), anyBoolean(), anyBoolean(), any(), any()))
                    .thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 10), 0));

            mockMvc.perform(
                            get("/api/events")
                                    .param("coordinator", coordinatorUuid.toString())
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk());

            verify(eventManagementService).listEvents(
                    eq(EventFilter.all().withCoordinator(coordinatorId)), eq(false), eq(false), any(), any());
        }

        @Test
        @DisplayName("registeredBy=me is resolved to the current user's MemberId")
        @WithKlabisMockUser(username = ADMIN_USERNAME, memberId = "00000000-0000-0000-0000-000000000042",
                authorities = {Authority.EVENTS_READ})
        void registeredByMeIsResolvedToCurrentMemberId() throws Exception {
            MemberId memberId = new MemberId(UUID.fromString("00000000-0000-0000-0000-000000000042"));

            when(eventManagementService.listEvents(any(EventFilter.class), anyBoolean(), anyBoolean(), any(), any()))
                    .thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 10), 0));

            mockMvc.perform(
                            get("/api/events")
                                    .param("registeredBy", "me")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk());

            verify(eventManagementService).listEvents(
                    eq(EventFilter.all()), eq(true), eq(false), any(), eq(memberId));
        }

        @Test
        @DisplayName("viewer's MemberId is passed to the service for the cancelled-visibility rule")
        @WithKlabisMockUser(username = ADMIN_USERNAME, memberId = "00000000-0000-0000-0000-000000000042",
                authorities = {Authority.EVENTS_READ})
        void viewerMemberIdIsPassedToService() throws Exception {
            MemberId memberId = new MemberId(UUID.fromString("00000000-0000-0000-0000-000000000042"));

            when(eventManagementService.listEvents(any(EventFilter.class), anyBoolean(), anyBoolean(), any(), any()))
                    .thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 10), 0));

            mockMvc.perform(get("/api/events").accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk());

            verify(eventManagementService).listEvents(eq(EventFilter.all()), eq(false), eq(false), any(), eq(memberId));
        }

        @Test
        @DisplayName("a user without a member profile passes a null MemberId to the service")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_READ})
        void nullMemberIdIsPassedForUserWithoutMemberProfile() throws Exception {
            when(eventManagementService.listEvents(any(EventFilter.class), anyBoolean(), anyBoolean(), any(), any()))
                    .thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 10), 0));

            mockMvc.perform(get("/api/events").accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk());

            verify(eventManagementService).listEvents(eq(EventFilter.all()), eq(false), eq(false), any(), isNull());
        }

        @Test
        @DisplayName("registeredBy with value other than 'me' returns 400 Bad Request")
        @WithKlabisMockUser(username = ADMIN_USERNAME, memberId = "00000000-0000-0000-0000-000000000042",
                authorities = {Authority.EVENTS_READ})
        void registeredByWithUnknownValueReturns400() throws Exception {
            mockMvc.perform(
                            get("/api/events")
                                    .param("registeredBy", "someone-else")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("registeredBy=me for user without member profile returns 200 with empty page — silent no-op")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_READ})
        void registeredByMeForUserWithoutMemberProfileReturnsEmptyPage() throws Exception {
            when(eventManagementService.listEvents(any(EventFilter.class), anyBoolean(), anyBoolean(), any(), any()))
                    .thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 10), 0));

            mockMvc.perform(
                            get("/api/events")
                                    .param("registeredBy", "me")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.page.totalElements").value(0));

            verify(eventManagementService).listEvents(eq(EventFilter.all()), eq(true), eq(false), any(), isNull());
        }

        @Test
        @DisplayName("dateFrom param is passed to service as EventFilter.dateFrom")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_READ})
        void dateFromParamIsPassedToFilter() throws Exception {
            when(eventManagementService.listEvents(any(EventFilter.class), anyBoolean(), anyBoolean(), any(), any()))
                    .thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 10), 0));

            mockMvc.perform(
                            get("/api/events")
                                    .param("dateFrom", "2026-06-01")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk());

            verify(eventManagementService).listEvents(
                    eq(EventFilter.all().withDateRange(LocalDate.of(2026, 6, 1), null)), eq(false), eq(false), any(), any());
        }

        @Test
        @DisplayName("dateTo param is passed to service as EventFilter.dateTo")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_READ})
        void dateToParamIsPassedToFilter() throws Exception {
            when(eventManagementService.listEvents(any(EventFilter.class), anyBoolean(), anyBoolean(), any(), any()))
                    .thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 10), 0));

            mockMvc.perform(
                            get("/api/events")
                                    .param("dateTo", "2026-08-31")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk());

            verify(eventManagementService).listEvents(
                    eq(EventFilter.all().withDateRange(null, LocalDate.of(2026, 8, 31))), eq(false), eq(false), any(), any());
        }

        @Test
        @DisplayName("dateFrom and dateTo params together are passed as EventFilter date range")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_READ})
        void dateFromAndDateToParamsArePassedToFilter() throws Exception {
            when(eventManagementService.listEvents(any(EventFilter.class), anyBoolean(), anyBoolean(), any(), any()))
                    .thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 10), 0));

            mockMvc.perform(
                            get("/api/events")
                                    .param("dateFrom", "2026-06-01")
                                    .param("dateTo", "2026-08-31")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk());

            verify(eventManagementService).listEvents(
                    eq(EventFilter.all().withDateRange(LocalDate.of(2026, 6, 1), LocalDate.of(2026, 8, 31))),
                    eq(false), eq(false), any(), any());
        }
    }

    @Nested
    @DisplayName("GET /api/events — list row management affordances")
    class ListRowManagementAffordancesTests {

        private static String tpl(String name) {
            return "$._embedded.eventSummaryDtoList[0]._templates." + name;
        }

        @Test
        @DisplayName("DRAFT event row carries updateEvent, publishEvent, cancelEvent affordances")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_READ, Authority.EVENTS_MANAGE})
        void draftRowCarriesEditPublishCancelAffordances() throws Exception {
            Event draftEvent = EventTestDataBuilder.anEvent().build();

            when(eventManagementService.listEvents(any(EventFilter.class), anyBoolean(), anyBoolean(), any(), any()))
                    .thenReturn(new PageImpl<>(List.of(draftEvent), PageRequest.of(0, 10), 1));

            mockMvc.perform(get("/api/events").accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath(tpl("updateEvent.method")).value("PATCH"))
                    .andExpect(jsonPath(tpl("publishEvent.target")).exists())
                    .andExpect(jsonPath(tpl("cancelEvent.target")).exists());
        }

        @Test
        @DisplayName("ACTIVE event row carries updateEvent, cancelEvent affordances but NOT finishEvent")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_READ, Authority.EVENTS_MANAGE})
        void activeRowCarriesEditCancelButNotFinishAffordances() throws Exception {
            Event activeEvent = EventTestDataBuilder.anEvent().buildPublished();

            when(eventManagementService.listEvents(any(EventFilter.class), anyBoolean(), anyBoolean(), any(), any()))
                    .thenReturn(new PageImpl<>(List.of(activeEvent), PageRequest.of(0, 10), 1));

            mockMvc.perform(get("/api/events").accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath(tpl("updateEvent.method")).value("PATCH"))
                    .andExpect(jsonPath(tpl("cancelEvent.target")).exists())
                    .andExpect(jsonPath(tpl("publishEvent")).doesNotExist())
                    .andExpect(jsonPath(tpl("finishEvent")).doesNotExist());
        }

        @Test
        @DisplayName("FINISHED row carries no management affordances")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_READ, Authority.EVENTS_MANAGE})
        void finishedRowCarriesNoManagementAffordances() throws Exception {
            Event finishedEvent = EventTestDataBuilder.anEvent().buildFinished();

            when(eventManagementService.listEvents(any(EventFilter.class), anyBoolean(), anyBoolean(), any(), any()))
                    .thenReturn(new PageImpl<>(List.of(finishedEvent), PageRequest.of(0, 10), 1));

            mockMvc.perform(get("/api/events").accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath(tpl("updateEvent")).doesNotExist())
                    .andExpect(jsonPath(tpl("publishEvent")).doesNotExist())
                    .andExpect(jsonPath(tpl("cancelEvent")).doesNotExist());
        }

        @Test
        @DisplayName("CANCELLED row carries no management affordances")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_READ, Authority.EVENTS_MANAGE})
        void cancelledRowCarriesNoManagementAffordances() throws Exception {
            Event cancelledEvent = EventTestDataBuilder.anEvent().buildCancelled();

            when(eventManagementService.listEvents(any(EventFilter.class), anyBoolean(), anyBoolean(), any(), any()))
                    .thenReturn(new PageImpl<>(List.of(cancelledEvent), PageRequest.of(0, 10), 1));

            mockMvc.perform(get("/api/events").accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath(tpl("updateEvent")).doesNotExist())
                    .andExpect(jsonPath(tpl("publishEvent")).doesNotExist())
                    .andExpect(jsonPath(tpl("cancelEvent")).doesNotExist());
        }

        @Test
        @DisplayName("coordinated DRAFT event row carries publishEvent and cancelEvent affordances")
        @AsEventCoordinator
        void coordinatedDraftRowCarriesPublishAndCancel() throws Exception {
            Event draftEvent = aCoordinatedEvent().build();

            when(eventManagementService.listEvents(any(EventFilter.class), anyBoolean(), anyBoolean(), any(), any()))
                    .thenReturn(new PageImpl<>(List.of(draftEvent), PageRequest.of(0, 10), 1));

            mockMvc.perform(get("/api/events").accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath(tpl("publishEvent.target")).exists())
                    .andExpect(jsonPath(tpl("cancelEvent.target")).exists());
        }

        @Test
        @DisplayName("DRAFT event row of a non-coordinated event carries no publish or cancel affordance")
        @AsEventCoordinator
        void nonCoordinatedDraftRowCarriesNoPublishOrCancel() throws Exception {
            Event draftEvent = EventTestDataBuilder.anEvent().build();

            when(eventManagementService.listEvents(any(EventFilter.class), anyBoolean(), anyBoolean(), any(), any()))
                    .thenReturn(new PageImpl<>(List.of(draftEvent), PageRequest.of(0, 10), 1));

            mockMvc.perform(get("/api/events").accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath(tpl("publishEvent")).doesNotExist())
                    .andExpect(jsonPath(tpl("cancelEvent")).doesNotExist());
        }

        @Test
        @DisplayName("Regular member (no EVENTS:MANAGE) sees only register/unregister — no management actions")
        @WithKlabisMockUser(selfGrants = SelfGrants.MEMBER, username = ADMIN_USERNAME, memberId = "00000000-0000-0000-0000-000000000099",
                authorities = {Authority.EVENTS_READ})
        void regularMemberSeesOnlyRegisterUnregisterNotManagementActions() throws Exception {
            Event activeEvent = EventTestDataBuilder.anEvent()
                    .withDate(LocalDate.now().plusDays(30))
                    .buildPublished();

            when(eventManagementService.listEvents(any(EventFilter.class), anyBoolean(), anyBoolean(), any(), any()))
                    .thenReturn(new PageImpl<>(List.of(activeEvent), PageRequest.of(0, 10), 1));

            mockMvc.perform(get("/api/events").accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath(tpl("registerForEvent.method")).value("POST"))
                    .andExpect(jsonPath(tpl("updateEvent")).doesNotExist())
                    .andExpect(jsonPath(tpl("publishEvent")).doesNotExist())
                    .andExpect(jsonPath(tpl("cancelEvent")).doesNotExist());
        }
    }

    @Nested
    @DisplayName("GET /api/events — list row sync link")
    class ListRowSyncLinkTests {

        private static String link(String name) {
            return "$._embedded.eventSummaryDtoList[0]._links." + name + ".href";
        }

        @Test
        @DisplayName("ORIS-enrolled DRAFT/ACTIVE event row carries a sync link")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_READ, Authority.EVENTS_MANAGE})
        void enrolledRowCarriesSyncLink() throws Exception {
            EventId eventId = EventId.generate();
            Event orisEvent = EventTestDataBuilder.anEventWithId(eventId).build();

            when(eventManagementService.listEvents(any(EventFilter.class), anyBoolean(), anyBoolean(), any(), any()))
                    .thenReturn(new PageImpl<>(List.of(orisEvent), PageRequest.of(0, 10), 1));

            when(pairingLookup.pairingOf(new com.klabis.sync.domain.SyncTarget(
                    com.klabis.sync.domain.SyncEntityType.EVENT, eventId.value().toString())))
                    .thenReturn(SyncPairing.ACTIVE);

            mockMvc.perform(get("/api/events").accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath(link("sync")).exists());

            verify(pairingLookup, times(1)).pairingOf(any());
        }

        @Test
        @DisplayName("non-ORIS event row does NOT carry a sync link")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_READ, Authority.EVENTS_MANAGE})
        void nonEnrolledRowDoesNotCarrySyncLink() throws Exception {
            Event nonOrisEvent = EventTestDataBuilder.anEvent().build();

            when(eventManagementService.listEvents(any(EventFilter.class), anyBoolean(), anyBoolean(), any(), any()))
                    .thenReturn(new PageImpl<>(List.of(nonOrisEvent), PageRequest.of(0, 10), 1));

            mockMvc.perform(get("/api/events").accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._embedded.eventSummaryDtoList[0]._links.sync").doesNotExist());
        }
    }

    @Nested
    @DisplayName("GET /api/events/{eventId}/accommodation-list (N11)")
    class AccommodationListTests {

        private static final String COORDINATOR_ID = "cccccccc-cccc-cccc-cccc-cccccccccccc";
        private static final String REGULAR_MEMBER_ID = "eeeeeeee-eeee-eeee-eeee-eeeeeeeeeeee";

        @Test
        @DisplayName("event coordinator gets 200 with accommodation items")
        @WithKlabisMockUser(memberId = COORDINATOR_ID, targetGrants = {@TargetGrant(authority = Authority.EVENTS_EDIT, type = TargetType.EVENT, ids = COORDINATED_EVENT_ID), @TargetGrant(authority = Authority.EVENTS_MANAGE_REGISTRATIONS, type = TargetType.EVENT, ids = COORDINATED_EVENT_ID)})
        void coordinatorGets200WithAccommodationItems() throws Exception {
            UUID eventId = UUID.fromString(COORDINATED_EVENT_ID);
            MemberId memberId = new MemberId(UUID.randomUUID());
            MemberId coordinatorId = new MemberId(UUID.fromString(COORDINATOR_ID));

            List<EventRegistration> registrations = List.of(
                    aRegistrationWithSharedServices(memberId, SiCardNumber.of("1234"), false, true)
            );
            Event event = aCoordinatedEvent()
                    .withSharedAccommodationEnabled(true)
                    .addRegistrations(registrations)
                    .build();
            event.publish();

            MemberAccommodationDto accommodationDto = new MemberAccommodationDto(
                    "John", "Doe", "AB123456", java.time.LocalDate.of(2028, 1, 1),
                    java.time.LocalDate.of(1985, 5, 15), "Main St 1", "Prague", "11000", "CZ");

            stubAccommodationList(eventId, event, Map.of(memberId, accommodationDto));

            mockMvc.perform(
                            get("/api/events/{eventId}/accommodation-list", eventId)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._embedded.accommodationList[0].firstName").value("John"))
                    .andExpect(jsonPath("$._embedded.accommodationList[0].lastName").value("Doe"))
                    .andExpect(jsonPath("$._embedded.accommodationList[0].identityCardNumber").value("AB123456"))
                    .andExpect(jsonPath("$._embedded.accommodationList[0].dateOfBirth").value("1985-05-15"))
                    .andExpect(jsonPath("$._embedded.accommodationList[0]._links.self.href")
                            .value(org.hamcrest.Matchers.containsString(
                                    "/api/events/" + eventId + "/registrations/" + memberId.value())))
                    .andExpect(jsonPath("$._links.self.href")
                            .value(org.hamcrest.Matchers.containsString(
                                    "/api/events/" + eventId + "/accommodation-list")));
        }

        @Test
        @DisplayName("rows expose the substitute flag in JSON and the CSV")
        @WithKlabisMockUser(memberId = COORDINATOR_ID, targetGrants = {@TargetGrant(authority = Authority.EVENTS_EDIT, type = TargetType.EVENT, ids = COORDINATED_EVENT_ID), @TargetGrant(authority = Authority.EVENTS_MANAGE_REGISTRATIONS, type = TargetType.EVENT, ids = COORDINATED_EVENT_ID)})
        void rowsExposeSubstituteFlag() throws Exception {
            UUID eventId = UUID.fromString(COORDINATED_EVENT_ID);
            MemberId bed = new MemberId(UUID.randomUUID());
            MemberId substitute = new MemberId(UUID.randomUUID());
            Event event = aCoordinatedEvent().withSharedAccommodationEnabled(true)
                    .addRegistrations(List.of(
                            aRegistrationWithSharedServices(bed, SiCardNumber.of("1234"), false, true),
                            aRegistrationWithSharedServices(substitute, SiCardNumber.of("5678"), false, true)))
                    .build();
            event.publish();
            MemberAccommodationDto data = new MemberAccommodationDto(
                    "John", "Doe", "AB123456", java.time.LocalDate.of(2028, 1, 1),
                    java.time.LocalDate.of(1985, 5, 15), "Main St 1", "Prague", "11000", "CZ");
            when(eventManagementService.getEvent(new EventId(eventId), false)).thenReturn(event);
            List<AccommodationList.AccommodationListRow> rows = List.of(
                    new AccommodationList.AccommodationListRow(eventId, event.getRegistrations().get(0), data, false),
                    new AccommodationList.AccommodationListRow(eventId, event.getRegistrations().get(1), data, true));
            when(accommodationListService.getAccommodationList(new EventId(eventId)))
                    .thenReturn(new AccommodationList(eventId, event.getName(), rows));

            mockMvc.perform(get("/api/events/{eventId}/accommodation-list", eventId)
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._embedded.accommodationList[0].substitute").value(false))
                    .andExpect(jsonPath("$._embedded.accommodationList[1].substitute").value(true));

            mockMvc.perform(get("/api/events/{eventId}/accommodation-list", eventId).accept("text/csv"))
                    .andExpect(status().isOk())
                    .andExpect(content().string(org.hamcrest.Matchers.containsString("Náhradník")))
                    .andExpect(content().string(org.hamcrest.Matchers.containsString(";Ano")));
        }

        @Test
        @DisplayName("item self link is present for a caller with EVENTS:REGISTER_MEMBER who is neither the row member nor the coordinator")
        @WithKlabisMockUser(memberId = REGULAR_MEMBER_ID, authorities = {Authority.EVENTS_REGISTER_MEMBER})
        void itemSelfLinkPresentWhenCallerHasRegistrationsAuthority() throws Exception {
            UUID eventId = UUID.randomUUID();
            MemberId rowMemberId = new MemberId(UUID.randomUUID());
            MemberId coordinatorId = new MemberId(UUID.fromString(COORDINATOR_ID));

            Event event = EventTestDataBuilder.anEvent()
                    .withSharedAccommodationEnabled(true)
                    .withCoordinator(coordinatorId)
                    .addRegistrations(List.of(aRegistrationWithSharedServices(rowMemberId, SiCardNumber.of("1234"), false, true)))
                    .build();
            event.publish();

            MemberAccommodationDto accommodationDto = new MemberAccommodationDto(
                    "John", "Doe", "AB123456", java.time.LocalDate.of(2028, 1, 1),
                    java.time.LocalDate.of(1985, 5, 15), "Main St 1", "Prague", "11000", "CZ");

            stubAccommodationList(eventId, event, Map.of(rowMemberId, accommodationDto));

            mockMvc.perform(
                            get("/api/events/{eventId}/accommodation-list", eventId)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._embedded.accommodationList[0]._links.self.href")
                            .value(org.hamcrest.Matchers.containsString(
                                    "/api/events/" + eventId + "/registrations/" + rowMemberId.value())));
        }

        @Test
        @DisplayName("item self link is present for a caller who is the row's own member, with no authorities")
        @WithKlabisMockUser(memberId = COORDINATOR_ID, targetGrants = {@TargetGrant(authority = Authority.EVENTS_EDIT, type = TargetType.EVENT, ids = COORDINATED_EVENT_ID), @TargetGrant(authority = Authority.EVENTS_MANAGE_REGISTRATIONS, type = TargetType.EVENT, ids = COORDINATED_EVENT_ID)})
        void itemSelfLinkPresentWhenCallerIsTheRowMember() throws Exception {
            UUID eventId = UUID.fromString(COORDINATED_EVENT_ID);
            // The caller is the coordinator (so it may reach the accommodation list) AND is the row's
            // own member. It holds no EVENTS:REGISTER_MEMBER authority, so the getRegistration link can
            // only be offered through the caller's self-grant over its own member.
            MemberId callerId = new MemberId(UUID.fromString(COORDINATOR_ID));

            Event event = aCoordinatedEvent()
                    .withSharedAccommodationEnabled(true)
                    .addRegistrations(List.of(aRegistrationWithSharedServices(callerId, SiCardNumber.of("1234"), false, true)))
                    .build();
            event.publish();

            MemberAccommodationDto accommodationDto = new MemberAccommodationDto(
                    "John", "Doe", "AB123456", java.time.LocalDate.of(2028, 1, 1),
                    java.time.LocalDate.of(1985, 5, 15), "Main St 1", "Prague", "11000", "CZ");

            stubAccommodationList(eventId, event, Map.of(callerId, accommodationDto));

            mockMvc.perform(
                            get("/api/events/{eventId}/accommodation-list", eventId)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._embedded.accommodationList[0]._links.self.href")
                            .value(org.hamcrest.Matchers.containsString(
                                    "/api/events/" + eventId + "/registrations/" + callerId.value())));
        }

        @Test
        @DisplayName("item self link is offered to a coordinator who is not the row member")
        @WithKlabisMockUser(memberId = COORDINATOR_ID, targetGrants = {@TargetGrant(authority = Authority.EVENTS_EDIT, type = TargetType.EVENT, ids = COORDINATED_EVENT_ID), @TargetGrant(authority = Authority.EVENTS_MANAGE_REGISTRATIONS, type = TargetType.EVENT, ids = COORDINATED_EVENT_ID)})
        void itemSelfLinkPresentForCoordinatorWhoIsNotTheRowMember() throws Exception {
            UUID eventId = UUID.fromString(COORDINATED_EVENT_ID);
            MemberId rowMemberId = new MemberId(UUID.randomUUID());
            MemberId coordinatorId = new MemberId(UUID.fromString(COORDINATOR_ID));

            Event event = aCoordinatedEvent()
                    .withSharedAccommodationEnabled(true)
                    .addRegistrations(List.of(aRegistrationWithSharedServices(rowMemberId, SiCardNumber.of("1234"), false, true)))
                    .build();
            event.publish();

            MemberAccommodationDto accommodationDto = new MemberAccommodationDto(
                    "John", "Doe", "AB123456", java.time.LocalDate.of(2028, 1, 1),
                    java.time.LocalDate.of(1985, 5, 15), "Main St 1", "Prague", "11000", "CZ");

            stubAccommodationList(eventId, event, Map.of(rowMemberId, accommodationDto));

            mockMvc.perform(
                            get("/api/events/{eventId}/accommodation-list", eventId)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._embedded.accommodationList[0].firstName").value("John"))
                    .andExpect(jsonPath("$._embedded.accommodationList[0]._links.self.href")
                            .value(org.hamcrest.Matchers.containsString(
                                    "/api/events/" + eventId + "/registrations/" + rowMemberId.value())));
        }

        @Test
        @DisplayName("event link is offered to a caller who may read the event")
        @WithKlabisMockUser(memberId = COORDINATOR_ID, authorities = {Authority.EVENTS_READ}, targetGrants = {@TargetGrant(authority = Authority.EVENTS_EDIT, type = TargetType.EVENT, ids = COORDINATED_EVENT_ID), @TargetGrant(authority = Authority.EVENTS_MANAGE_REGISTRATIONS, type = TargetType.EVENT, ids = COORDINATED_EVENT_ID)})
        void eventLinkPresentWhenCallerMayReadTheEvent() throws Exception {
            UUID eventId = accommodationListFor(UUID.fromString(COORDINATED_EVENT_ID));

            mockMvc.perform(
                            get("/api/events/{eventId}/accommodation-list", eventId)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._links.event.href")
                            .value(org.hamcrest.Matchers.containsString("/api/events/" + eventId)));
        }

        @Test
        @DisplayName("event link is withheld from a coordinator who lacks EVENTS:READ")
        @WithKlabisMockUser(memberId = COORDINATOR_ID, targetGrants = {@TargetGrant(authority = Authority.EVENTS_EDIT, type = TargetType.EVENT, ids = COORDINATED_EVENT_ID), @TargetGrant(authority = Authority.EVENTS_MANAGE_REGISTRATIONS, type = TargetType.EVENT, ids = COORDINATED_EVENT_ID)})
        void eventLinkAbsentWhenCallerMayNotReadTheEvent() throws Exception {
            UUID eventId = accommodationListFor(UUID.fromString(COORDINATED_EVENT_ID));

            // Reaching this list needs EVENTS:REGISTER_MEMBER or being the coordinator; reading the
            // event itself needs EVENTS:READ. The two do not imply each other, so a coordinator
            // without EVENTS:READ would get 403 by following this link — hence it is not offered.
            mockMvc.perform(
                            get("/api/events/{eventId}/accommodation-list", eventId)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._embedded.accommodationList").exists())
                    .andExpect(jsonPath("$._links.event").doesNotExist());
        }

        private UUID accommodationListFor(UUID eventId) {
            MemberId memberId = new MemberId(UUID.randomUUID());
            Event event = EventTestDataBuilder.anEventWithId(new EventId(eventId))
                    .withSharedAccommodationEnabled(true)
                    .addRegistrations(List.of(aRegistrationWithSharedServices(memberId, SiCardNumber.of("1234"), false, true)))
                    .build();
            event.publish();

            MemberAccommodationDto accommodationDto = new MemberAccommodationDto(
                    "John", "Doe", "AB123456", java.time.LocalDate.of(2028, 1, 1),
                    java.time.LocalDate.of(1985, 5, 15), "Main St 1", "Prague", "11000", "CZ");

            stubAccommodationList(eventId, event, Map.of(memberId, accommodationDto));
            return eventId;
        }

        @Test
        @DisplayName("holder of EVENTS:REGISTER_MEMBER over specific members only is denied the accommodation list")
        @WithKlabisMockUser(memberId = REGULAR_MEMBER_ID, targetGrants = @TargetGrant(authority = Authority.EVENTS_REGISTER_MEMBER, type = TargetType.MEMBER, ids = REGULAR_MEMBER_ID))
        void registerMemberOverMembersOnlyGets403() throws Exception {
            UUID eventId = accommodationListFor(UUID.randomUUID());

            mockMvc.perform(get("/api/events/{id}/accommodation-list", eventId)
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("user with EVENTS:REGISTER_MEMBER authority gets 200")
        @WithKlabisMockUser(memberId = REGULAR_MEMBER_ID, authorities = {Authority.EVENTS_REGISTER_MEMBER})
        void eventsRegistrationsAuthorityGets200() throws Exception {
            UUID eventId = UUID.randomUUID();
            MemberId memberId = new MemberId(UUID.randomUUID());
            MemberId coordinatorId = new MemberId(UUID.fromString(COORDINATOR_ID));

            List<EventRegistration> registrations = List.of(
                    aRegistrationWithSharedServices(memberId, SiCardNumber.of("1234"), false, true)
            );
            Event event = EventTestDataBuilder.anEvent()
                    .withSharedAccommodationEnabled(true)
                    .withCoordinator(coordinatorId)
                    .addRegistrations(registrations)
                    .build();
            event.publish();

            MemberAccommodationDto accommodationDto = new MemberAccommodationDto(
                    "Jane", "Smith", null, null,
                    java.time.LocalDate.of(1990, 3, 10), "Oak Ave 5", "Brno", "60200", "CZ");

            stubAccommodationList(eventId, event, Map.of(memberId, accommodationDto));

            mockMvc.perform(
                            get("/api/events/{eventId}/accommodation-list", eventId)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._embedded.accommodationList[0].firstName").value("Jane"));
        }

        @Test
        @DisplayName("unauthorized member gets 403")
        @WithKlabisMockUser(memberId = REGULAR_MEMBER_ID)
        void unauthorizedMemberGets403() throws Exception {
            UUID eventId = UUID.randomUUID();
            stubEventForAccommodationAuthorization(eventId, true);

            mockMvc.perform(
                            get("/api/events/{eventId}/accommodation-list", eventId)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.type").value("/errors/accommodation-list-access-denied"));
        }

        @Test
        @DisplayName("unauthorized member asking for an unknown event gets 403 before the event is looked up")
        @WithKlabisMockUser(memberId = REGULAR_MEMBER_ID)
        void unauthorizedMemberGets403ForUnknownEvent() throws Exception {
            UUID unknownEventId = UUID.randomUUID();

            mockMvc.perform(
                            get("/api/events/{eventId}/accommodation-list", unknownEventId)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isForbidden());

            verifyNoInteractions(accommodationListService);
        }

        @Test
        @DisplayName("empty accommodation list still carries the event link")
        @WithKlabisMockUser(memberId = COORDINATOR_ID, authorities = {Authority.EVENTS_READ}, targetGrants = {@TargetGrant(authority = Authority.EVENTS_EDIT, type = TargetType.EVENT, ids = COORDINATED_EVENT_ID), @TargetGrant(authority = Authority.EVENTS_MANAGE_REGISTRATIONS, type = TargetType.EVENT, ids = COORDINATED_EVENT_ID)})
        void emptyListStillCarriesEventLink() throws Exception {
            UUID eventId = UUID.fromString(COORDINATED_EVENT_ID);
            stubEventForAccommodationAuthorization(eventId, true);
            when(accommodationListService.getAccommodationList(new EventId(eventId)))
                    .thenReturn(new AccommodationList(eventId, "Camp", List.of()));

            mockMvc.perform(
                            get("/api/events/{eventId}/accommodation-list", eventId)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._links.event.href")
                            .value(org.hamcrest.Matchers.containsString("/api/events/" + eventId)));
        }

        @Test
        @DisplayName("member with null identityCard has null identityCard fields in response")
        @WithKlabisMockUser(memberId = REGULAR_MEMBER_ID, authorities = {Authority.EVENTS_REGISTER_MEMBER})
        void memberWithNullIdentityCardHasNullFieldsInResponse() throws Exception {
            UUID eventId = UUID.randomUUID();
            MemberId memberId = new MemberId(UUID.randomUUID());

            List<EventRegistration> registrations = List.of(
                    aRegistrationWithSharedServices(memberId, SiCardNumber.of("1234"), false, true)
            );
            Event event = EventTestDataBuilder.anEvent()
                    .withSharedAccommodationEnabled(true)
                    .addRegistrations(registrations)
                    .build();
            event.publish();

            MemberAccommodationDto accommodationDto = new MemberAccommodationDto(
                    "Alice", "Brown", null, null,
                    java.time.LocalDate.of(1992, 7, 20), "Park Rd 3", "Ostrava", "70200", "CZ");

            stubAccommodationList(eventId, event, Map.of(memberId, accommodationDto));

            mockMvc.perform(
                            get("/api/events/{eventId}/accommodation-list", eventId)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._embedded.accommodationList[0].identityCardNumber").doesNotExist())
                    .andExpect(jsonPath("$._embedded.accommodationList[0].identityCardValidityDate").doesNotExist())
                    .andExpect(jsonPath("$._embedded.accommodationList[0].firstName").value("Alice"));
        }

        @Test
        @DisplayName("member with null address has null address fields in response")
        @WithKlabisMockUser(memberId = REGULAR_MEMBER_ID, authorities = {Authority.EVENTS_REGISTER_MEMBER})
        void memberWithNullAddressHasNullAddressFieldsInResponse() throws Exception {
            UUID eventId = UUID.randomUUID();
            MemberId memberId = new MemberId(UUID.randomUUID());

            List<EventRegistration> registrations = List.of(
                    aRegistrationWithSharedServices(memberId, SiCardNumber.of("1234"), false, true)
            );
            Event event = EventTestDataBuilder.anEvent()
                    .withSharedAccommodationEnabled(true)
                    .addRegistrations(registrations)
                    .build();
            event.publish();

            MemberAccommodationDto accommodationDto = new MemberAccommodationDto(
                    "Bob", "White", "XY999888", java.time.LocalDate.of(2026, 12, 31),
                    java.time.LocalDate.of(1995, 11, 5), null, null, null, null);

            stubAccommodationList(eventId, event, Map.of(memberId, accommodationDto));

            mockMvc.perform(
                            get("/api/events/{eventId}/accommodation-list", eventId)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._embedded.accommodationList[0].addressStreet").doesNotExist())
                    .andExpect(jsonPath("$._embedded.accommodationList[0].firstName").value("Bob"));
        }
    }

    @Nested
    @DisplayName("GET /api/events/{eventId}/accommodation-list — CSV content negotiation (iteration 2)")
    class AccommodationListCsvTests {

        private static final String COORDINATOR_ID = "cccccccc-cccc-cccc-cccc-cccccccccccc";
        private static final String REGULAR_MEMBER_ID = "eeeeeeee-eeee-eeee-eeee-eeeeeeeeeeee";

        @Test
        @DisplayName("2.1: Accept: text/csv returns 200, content type text/csv, Content-Disposition attachment with event slug filename, and CSV body")
        @WithKlabisMockUser(memberId = COORDINATOR_ID, authorities = {Authority.EVENTS_REGISTER_MEMBER})
        void csvAcceptHeaderReturnsCsvWithContentDispositionAndBody() throws Exception {
            UUID eventId = UUID.randomUUID();
            MemberId memberId = new MemberId(UUID.randomUUID());

            List<EventRegistration> registrations = List.of(
                    aRegistrationWithSharedServices(memberId, SiCardNumber.of("9876"), false, true)
            );
            Event event = EventTestDataBuilder.anEvent()
                    .withSharedAccommodationEnabled(true)
                    .withName("Zimní soustředění 2026")
                    .addRegistrations(registrations)
                    .build();
            event.publish();

            MemberAccommodationDto accommodationDto = new MemberAccommodationDto(
                    "Jan", "Novák", "AB123456", java.time.LocalDate.of(2028, 1, 1),
                    java.time.LocalDate.of(1990, 5, 10), "Hlavní 1", "Praha", "11000", "CZ");

            stubAccommodationList(eventId, event, Map.of(memberId, accommodationDto));

            mockMvc.perform(
                            get("/api/events/{eventId}/accommodation-list", eventId)
                                    .accept("text/csv")
                    )
                    .andExpect(status().isOk())
                    .andExpect(header().string("Content-Type", org.hamcrest.Matchers.startsWith("text/csv")))
                    .andExpect(header().string("Content-Disposition", org.hamcrest.Matchers.containsString("attachment")))
                    .andExpect(header().string("Content-Disposition", org.hamcrest.Matchers.containsString("ubytovani-zimni-soustredeni-2026.csv")))
                    .andExpect(content().string(org.hamcrest.Matchers.containsString("Jan")));
        }

        @Test
        @DisplayName("2.2: Accept: application/prs.hal-forms+json still returns existing HAL collection unchanged (regression guard)")
        @WithKlabisMockUser(memberId = COORDINATOR_ID, authorities = {Authority.EVENTS_REGISTER_MEMBER})
        void halAcceptHeaderReturnsHalCollectionUnchanged() throws Exception {
            UUID eventId = UUID.randomUUID();
            MemberId memberId = new MemberId(UUID.randomUUID());

            List<EventRegistration> registrations = List.of(
                    aRegistrationWithSharedServices(memberId, SiCardNumber.of("5555"), false, true)
            );
            Event event = EventTestDataBuilder.anEvent()
                    .withSharedAccommodationEnabled(true)
                    .withName("Test Event")
                    .addRegistrations(registrations)
                    .build();
            event.publish();

            MemberAccommodationDto accommodationDto = new MemberAccommodationDto(
                    "Jane", "Smith", null, null,
                    java.time.LocalDate.of(1985, 3, 20), "Oak Ave", "Brno", "60200", "CZ");

            stubAccommodationList(eventId, event, Map.of(memberId, accommodationDto));

            mockMvc.perform(
                            get("/api/events/{eventId}/accommodation-list", eventId)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk())
                    .andExpect(header().string("Content-Type", org.hamcrest.Matchers.startsWith("application/prs.hal-forms+json")))
                    .andExpect(jsonPath("$._embedded.accommodationList[0].firstName").value("Jane"))
                    .andExpect(jsonPath("$._embedded.accommodationList[0].lastName").value("Smith"));
        }

        @Test
        @DisplayName("unauthorized user gets 403 for text/csv request")
        @WithKlabisMockUser(memberId = REGULAR_MEMBER_ID)
        void unauthorizedUserGets403ForCsvRequest() throws Exception {
            UUID eventId = UUID.randomUUID();
            stubEventForAccommodationAuthorization(eventId, true);

            mockMvc.perform(
                            get("/api/events/{eventId}/accommodation-list", eventId)
                                    .accept("text/csv")
                    )
                    .andExpect(status().isForbidden());
        }
    }

    @Nested
    @DisplayName("Section 5 — accommodation list filtered to wantsSharedAccommodation & gated on sharedAccommodationEnabled")
    class AccommodationListSharedAccommodationGateTests {

        @Test
        @DisplayName("authorized caller gets 403 when the event does not offer shared accommodation")
        @WithKlabisMockUser(memberId = "cccccccc-cccc-cccc-cccc-cccccccccccc")
        void forbiddenWhenOfferOff() throws Exception {
            UUID eventId = UUID.randomUUID();
            stubEventForAccommodationAuthorization(eventId, false);

            mockMvc.perform(
                            get("/api/events/{eventId}/accommodation-list", eventId)
                                    .accept(MediaTypes.HAL_FORMS_JSON)
                    )
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("holder of EVENTS:REGISTER_MEMBER gets 403 typed as shared-accommodation-not-offered when the event does not offer it")
        @WithKlabisMockUser(memberId = "cccccccc-cccc-cccc-cccc-cccccccccccc", authorities = {Authority.EVENTS_REGISTER_MEMBER})
        void typedForbiddenWhenOfferOff() throws Exception {
            UUID eventId = UUID.randomUUID();
            when(accommodationListService.getAccommodationList(new EventId(eventId)))
                    .thenThrow(AccommodationListAccessDeniedException.sharedAccommodationNotOffered());

            mockMvc.perform(
                            get("/api/events/{eventId}/accommodation-list", eventId)
                                    .accept(MediaTypes.HAL_FORMS_JSON)
                    )
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.type").value("/errors/shared-accommodation-not-offered"));
        }

        @Test
        @DisplayName("5.4 accommodation-list link present on getEvent when offer on AND caller authorized")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_READ, Authority.EVENTS_REGISTER_MEMBER})
        void linkPresentWhenOfferOnAndAuthorized() throws Exception {
            UUID eventId = UUID.randomUUID();
            Event event = EventTestDataBuilder.anEvent()
                    .withSharedAccommodationEnabled(true)
                    .withSharedAccommodationEnabled(true)
                    .buildPublished();

            when(eventManagementService.getEvent(any(), anyBoolean())).thenReturn(event);
            when(eventRegistrationService.listRegistrations(any())).thenReturn(List.of());

            mockMvc.perform(
                            get("/api/events/{id}", eventId)
                                    .accept(MediaTypes.HAL_FORMS_JSON)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._links['accommodation-list'].href").exists());
        }

        @Test
        @DisplayName("5.4 accommodation-list link absent on getEvent when offer off even for authorized caller")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_READ, Authority.EVENTS_REGISTER_MEMBER})
        void linkAbsentWhenOfferOffEvenForAuthorized() throws Exception {
            UUID eventId = UUID.randomUUID();
            Event event = EventTestDataBuilder.anEvent()
                    .withSharedAccommodationEnabled(true)
                    .withSharedAccommodationEnabled(false)
                    .buildPublished();

            when(eventManagementService.getEvent(any(), anyBoolean())).thenReturn(event);
            when(eventRegistrationService.listRegistrations(any())).thenReturn(List.of());

            mockMvc.perform(
                            get("/api/events/{id}", eventId)
                                    .accept(MediaTypes.HAL_FORMS_JSON)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._links['accommodation-list']").doesNotExist());
        }

        @Test
        @DisplayName("5.4 accommodation-list link absent on getEvent for unauthorized caller even when offer on")
        @WithKlabisMockUser(username = ADMIN_USERNAME, memberId = "00000000-0000-0000-0000-000000000099", authorities = {Authority.EVENTS_READ})
        void linkAbsentForUnauthorizedCallerWhenOfferOn() throws Exception {
            UUID eventId = UUID.randomUUID();
            MemberId coordinatorId = new MemberId(UUID.fromString("00000000-0000-0000-0000-000000000042"));
            Event event = EventTestDataBuilder.anEvent()
                    .withSharedAccommodationEnabled(true)
                    .withCoordinator(coordinatorId)
                    .withSharedAccommodationEnabled(true)
                    .buildPublished();

            when(eventManagementService.getEvent(any(), anyBoolean())).thenReturn(event);
            when(eventRegistrationService.listRegistrations(any())).thenReturn(List.of());

            mockMvc.perform(
                            get("/api/events/{id}", eventId)
                                    .accept(MediaTypes.HAL_FORMS_JSON)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._links['accommodation-list']").doesNotExist());
        }
    }

    @Nested
    @DisplayName("GET /api/events/{id} — blocked member registration affordance")
    class BlockedMemberEventDetailAffordanceTests {

        @Test
        @DisplayName("blocked member does not receive registerForEvent affordance on event detail")
        @WithKlabisMockUser(username = ADMIN_USERNAME, memberId = "00000000-0000-0000-0000-000000000099", authorities = {Authority.EVENTS_READ})
        void blockedMemberDoesNotReceiveRegisterForEventAffordance() throws Exception {
            UUID eventId = UUID.randomUUID();
            MemberId memberId = new MemberId(UUID.fromString("00000000-0000-0000-0000-000000000099"));
            Event activeEvent = EventTestDataBuilder.anEvent()
                    .withDate(LocalDate.now().plusDays(30))
                    .buildPublished();

            when(eventManagementService.getEvent(any(), anyBoolean())).thenReturn(activeEvent);
            when(eventRegistrationService.listRegistrations(any())).thenReturn(List.of());
            when(memberRegistrationSanctionPort.isMemberBlocked(memberId)).thenReturn(true);

            mockMvc.perform(
                            get("/api/events/{id}", eventId)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._templates.registerForEvent").doesNotExist())
                    .andExpect(jsonPath("$._links.newRegistration").doesNotExist());
        }

        @Test
        @DisplayName("non-blocked member receives registerForEvent affordance on event detail")
        @WithKlabisMockUser(selfGrants = SelfGrants.MEMBER, username = ADMIN_USERNAME, memberId = "00000000-0000-0000-0000-000000000099", authorities = {Authority.EVENTS_READ})
        void nonBlockedMemberReceivesRegisterForEventAffordance() throws Exception {
            UUID eventId = UUID.randomUUID();
            MemberId memberId = new MemberId(UUID.fromString("00000000-0000-0000-0000-000000000099"));
            Event activeEvent = EventTestDataBuilder.anEvent()
                    .withDate(LocalDate.now().plusDays(30))
                    .buildPublished();

            when(eventManagementService.getEvent(any(), anyBoolean())).thenReturn(activeEvent);
            when(eventRegistrationService.listRegistrations(any())).thenReturn(List.of());
            when(memberRegistrationSanctionPort.isMemberBlocked(memberId)).thenReturn(false);

            mockMvc.perform(
                            get("/api/events/{id}", eventId)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._templates.registerForEvent.method").value("POST"));
        }

        @Test
        @DisplayName("user without member profile receives no registerForEvent affordance on ACTIVE event with open registration")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_READ})
        void userWithoutMemberProfileReceivesNoRegisterForEventAffordance() throws Exception {
            UUID eventId = UUID.randomUUID();
            Event activeEvent = EventTestDataBuilder.anEvent()
                    .withDate(LocalDate.now().plusDays(30))
                    .buildPublished();

            when(eventManagementService.getEvent(any(), anyBoolean())).thenReturn(activeEvent);
            when(eventRegistrationService.listRegistrations(any())).thenReturn(List.of());

            mockMvc.perform(
                            get("/api/events/{id}", eventId)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._templates.registerForEvent").doesNotExist());

            // currentMemberId == null path must not call sanctionPort — no member to check
            verify(memberRegistrationSanctionPort, never()).isMemberBlocked(any());
        }
    }

    @Nested
    @DisplayName("GET /api/events — blocked member registration affordance on list items")
    class BlockedMemberEventListAffordanceTests {

        @Test
        @DisplayName("blocked member does not receive registerForEvent affordance on list items")
        @WithKlabisMockUser(username = ADMIN_USERNAME, memberId = "00000000-0000-0000-0000-000000000099", authorities = {Authority.EVENTS_READ})
        void blockedMemberDoesNotReceiveRegisterForEventAffordanceOnListItems() throws Exception {
            MemberId memberId = new MemberId(UUID.fromString("00000000-0000-0000-0000-000000000099"));
            Event activeEvent = EventTestDataBuilder.anEvent()
                    .withDate(LocalDate.now().plusDays(30))
                    .buildPublished();

            when(eventManagementService.listEvents(any(EventFilter.class), anyBoolean(), anyBoolean(), any(), any()))
                    .thenReturn(new PageImpl<>(List.of(activeEvent), PageRequest.of(0, 10), 1));
            when(memberRegistrationSanctionPort.isMemberBlocked(memberId)).thenReturn(true);

            mockMvc.perform(
                            get("/api/events").accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._embedded.eventSummaryDtoList[0]._templates.registerForEvent").doesNotExist())
                    .andExpect(jsonPath("$._embedded.eventSummaryDtoList[0]._links.newRegistration").doesNotExist());
        }

        @Test
        @DisplayName("non-blocked member receives registerForEvent affordance on list items")
        @WithKlabisMockUser(selfGrants = SelfGrants.MEMBER, username = ADMIN_USERNAME, memberId = "00000000-0000-0000-0000-000000000099", authorities = {Authority.EVENTS_READ})
        void nonBlockedMemberReceivesRegisterForEventAffordanceOnListItems() throws Exception {
            MemberId memberId = new MemberId(UUID.fromString("00000000-0000-0000-0000-000000000099"));
            Event activeEvent = EventTestDataBuilder.anEvent()
                    .withDate(LocalDate.now().plusDays(30))
                    .buildPublished();

            when(eventManagementService.listEvents(any(EventFilter.class), anyBoolean(), anyBoolean(), any(), any()))
                    .thenReturn(new PageImpl<>(List.of(activeEvent), PageRequest.of(0, 10), 1));
            when(memberRegistrationSanctionPort.isMemberBlocked(memberId)).thenReturn(false);

            mockMvc.perform(
                            get("/api/events").accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._embedded.eventSummaryDtoList[0]._templates.registerForEvent.method").value("POST"));
        }

        @Test
        @DisplayName("all events in list receive registerForEvent affordance when member is not blocked")
        @WithKlabisMockUser(selfGrants = SelfGrants.MEMBER, username = ADMIN_USERNAME, memberId = "00000000-0000-0000-0000-000000000099", authorities = {Authority.EVENTS_READ})
        void allEventsReceiveRegisterForEventAffordanceWhenMemberIsNotBlocked() throws Exception {
            MemberId memberId = new MemberId(UUID.fromString("00000000-0000-0000-0000-000000000099"));
            Event event1 = EventTestDataBuilder.anEvent().withDate(LocalDate.now().plusDays(30)).buildPublished();
            Event event2 = EventTestDataBuilder.anEvent().withDate(LocalDate.now().plusDays(60)).buildPublished();

            when(eventManagementService.listEvents(any(EventFilter.class), anyBoolean(), anyBoolean(), any(), any()))
                    .thenReturn(new PageImpl<>(List.of(event1, event2), PageRequest.of(0, 10), 2));
            when(memberRegistrationSanctionPort.isMemberBlocked(memberId)).thenReturn(false);

            mockMvc.perform(
                            get("/api/events").accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._embedded.eventSummaryDtoList[0]._templates.registerForEvent.method").value("POST"))
                    .andExpect(jsonPath("$._embedded.eventSummaryDtoList[1]._templates.registerForEvent.method").value("POST"));
        }
    }

    @Nested
    @DisplayName("GET /api/dashboard - upcomingRegistrations link")
    class DashboardUpcomingRegistrationsLinkTests {

        @Test
        @DisplayName("should expose upcomingRegistrations link for user with member profile")
        @WithKlabisMockUser(memberId = "11111111-1111-1111-1111-111111111111")
        void shouldExposeLinkForUserWithMemberProfile() throws Exception {
            mockMvc.perform(get("/api/dashboard").accept(MediaTypes.HAL_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._links.upcomingRegistrations.href", org.hamcrest.Matchers.allOf(
                            org.hamcrest.Matchers.startsWith("/api/events"),
                            org.hamcrest.Matchers.containsString("status=ACTIVE"),
                            org.hamcrest.Matchers.containsString("registeredBy=me"),
                            org.hamcrest.Matchers.containsString("dateFrom=" + java.time.LocalDate.now()),
                            org.hamcrest.Matchers.containsString("sort=eventDate,ASC"),
                            org.hamcrest.Matchers.containsString("size=3"))));
        }

        @Test
        @DisplayName("should NOT expose upcomingRegistrations link for user without member profile")
        @WithKlabisMockUser(username = "adminuser")
        void shouldNotExposeLinkForUserWithoutMemberProfile() throws Exception {
            mockMvc.perform(get("/api/dashboard").accept(MediaTypes.HAL_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._links.upcomingRegistrations").doesNotExist());
        }
    }

    @Nested
    @DisplayName("ORIS integration disabled (no oris profile)")
    class OrisImportDisabledTests {

        @Test
        @DisplayName("should NOT expose importEvent and importEventsBatch affordances")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_READ, Authority.EVENTS_MANAGE})
        void shouldNotExposeImportAffordances() throws Exception {
            when(eventManagementService.listEvents(any(EventFilter.class), anyBoolean(), anyBoolean(), any(), any()))
                    .thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 10), 0));

            mockMvc.perform(get("/api/events").accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._templates.importEvent").doesNotExist())
                    .andExpect(jsonPath("$._templates.importEventsBatch").doesNotExist());
        }

        @Test
        @DisplayName("should reject ORIS import endpoints (not mapped) with a client error")
        @WithKlabisMockUser(username = ADMIN_USERNAME, authorities = {Authority.EVENTS_MANAGE})
        void shouldRejectOrisEndpoints() throws Exception {
            mockMvc.perform(post("/api/events/import").contentType("application/json").content("{\"orisId\": 1}"))
                    .andExpect(status().is4xxClientError());
            mockMvc.perform(post("/api/events/import-batch").contentType("application/json").content("{\"orisIds\": [1]}"))
                    .andExpect(status().is4xxClientError());
            mockMvc.perform(post("/api/events/sync-from-oris/all-upcoming"))
                    .andExpect(status().is4xxClientError());
        }
    }

    @Nested
    @DisplayName("Listed as coordinator in the domain, but without the grant — nothing is allowed")
    class DomainCoordinatorWithoutGrantTests {

        private static final String DOMAIN_COORDINATOR_ID = "00000000-0000-0000-0000-000000000042";
        private static final String OTHER_EVENT_ID = "00000000-0000-0000-0000-0000000000e2";

        private Event eventCoordinatedInDomain() {
            return aCoordinatedEvent()
                    .withCoordinator(new MemberId(UUID.fromString(DOMAIN_COORDINATOR_ID)))
                    .withDate(LocalDate.now().plusDays(30))
                    .withSharedAccommodationEnabled(true)
                    .buildPublished();
        }

        private void stubEventAndRegistration(Event event) {
            MemberId registeredMember = new MemberId(UUID.randomUUID());
            EventRegistration registration = EventRegistration.create(
                    EventRegistrationCreateEventRegistrationBuilder.builder()
                            .memberId(registeredMember)
                            .siCardNumber(new SiCardNumber("99001"))
                            .build());
            when(eventManagementService.getEvent(any(), anyBoolean())).thenReturn(event);
            when(eventRegistrationService.listRegistrations(any())).thenReturn(List.of(registration));
            when(members.findByIds(any())).thenReturn(
                    Map.of(registeredMember, new MemberDto(registeredMember.value(), "Jan", "Novak", null, null, LocalDateTime.now(), null)));
        }

        private void assertNothingOfferedOnDetail() throws Exception {
            mockMvc.perform(get("/api/events/{id}", COORDINATED_EVENT_ID).accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._templates.updateEvent").doesNotExist())
                    .andExpect(jsonPath("$._links['accommodation-list']").doesNotExist())
                    .andExpect(jsonPath("$.sharedServicesSummary").doesNotExist())
                    .andExpect(jsonPath("$._embedded.registrationDtoList[0].firstName").value("Jan"))
                    .andExpect(jsonPath("$._embedded.registrationDtoList[0].registrationTime").doesNotExist());
        }

        @Test
        @DisplayName("update is refused — returns 403")
        @WithKlabisMockUser(username = ADMIN_USERNAME, memberId = DOMAIN_COORDINATOR_ID, authorities = {Authority.EVENTS_READ})
        void updateRefused() throws Exception {
            when(eventManagementService.getEvent(any(), eq(true))).thenReturn(eventCoordinatedInDomain());

            mockMvc.perform(
                            patch("/api/events/{id}", COORDINATED_EVENT_ID)
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("{\"name\":\"Nope\"}")
                    )
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("detail offers no update, no accommodation list, no summary and no registrationTime")
        @WithKlabisMockUser(username = ADMIN_USERNAME, memberId = DOMAIN_COORDINATOR_ID, authorities = {Authority.EVENTS_READ})
        void detailOffersNothing() throws Exception {
            stubEventAndRegistration(eventCoordinatedInDomain());

            assertNothingOfferedOnDetail();
        }

        @Test
        @DisplayName("accommodation list is refused — returns 403")
        @WithKlabisMockUser(username = ADMIN_USERNAME, memberId = DOMAIN_COORDINATOR_ID, authorities = {Authority.EVENTS_READ})
        void accommodationListRefused() throws Exception {
            when(eventManagementService.getEvent(any(), anyBoolean())).thenReturn(eventCoordinatedInDomain());

            mockMvc.perform(get("/api/events/{eventId}/accommodation-list", COORDINATED_EVENT_ID)
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("a grant over another event does not help — update refused with 403")
        @WithKlabisMockUser(username = ADMIN_USERNAME, memberId = DOMAIN_COORDINATOR_ID, authorities = {Authority.EVENTS_READ}, targetGrants = {@TargetGrant(authority = Authority.EVENTS_EDIT, type = TargetType.EVENT, ids = OTHER_EVENT_ID), @TargetGrant(authority = Authority.EVENTS_MANAGE_REGISTRATIONS, type = TargetType.EVENT, ids = OTHER_EVENT_ID)})
        void grantOverOtherEventDoesNotAllowUpdate() throws Exception {
            when(eventManagementService.getEvent(any(), eq(true))).thenReturn(eventCoordinatedInDomain());

            mockMvc.perform(
                            patch("/api/events/{id}", COORDINATED_EVENT_ID)
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("{\"name\":\"Nope\"}")
                    )
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("a grant over another event does not help — detail offers nothing")
        @WithKlabisMockUser(username = ADMIN_USERNAME, memberId = DOMAIN_COORDINATOR_ID, authorities = {Authority.EVENTS_READ}, targetGrants = {@TargetGrant(authority = Authority.EVENTS_EDIT, type = TargetType.EVENT, ids = OTHER_EVENT_ID), @TargetGrant(authority = Authority.EVENTS_MANAGE_REGISTRATIONS, type = TargetType.EVENT, ids = OTHER_EVENT_ID)})
        void grantOverOtherEventDoesNotOfferAnything() throws Exception {
            stubEventAndRegistration(eventCoordinatedInDomain());

            assertNothingOfferedOnDetail();
        }

        @Test
        @DisplayName("a grant over another event does not help — accommodation list refused with 403")
        @WithKlabisMockUser(username = ADMIN_USERNAME, memberId = DOMAIN_COORDINATOR_ID, authorities = {Authority.EVENTS_READ}, targetGrants = {@TargetGrant(authority = Authority.EVENTS_EDIT, type = TargetType.EVENT, ids = OTHER_EVENT_ID), @TargetGrant(authority = Authority.EVENTS_MANAGE_REGISTRATIONS, type = TargetType.EVENT, ids = OTHER_EVENT_ID)})
        void grantOverOtherEventDoesNotOpenAccommodationList() throws Exception {
            when(eventManagementService.getEvent(any(), anyBoolean())).thenReturn(eventCoordinatedInDomain());

            mockMvc.perform(get("/api/events/{eventId}/accommodation-list", COORDINATED_EVENT_ID)
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isForbidden());
        }
    }
}
