package com.klabis;

import com.klabis.events.application.EventManagementPort;
import com.klabis.events.application.EventRegistrationPort;
import com.klabis.events.application.EventTransportPort;
import com.klabis.events.domain.CarSeats;
import com.klabis.events.domain.Event;
import com.klabis.events.domain.EventCreateEventBuilder;
import com.klabis.events.domain.EventRepository;
import com.klabis.events.domain.EventUpdateEventBuilder;
import com.klabis.events.domain.RegistrationDeadlines;
import com.klabis.events.domain.TransportMode;
import com.klabis.events.domain.TransportOffer;
import com.klabis.members.AccessTestFixture;
import com.klabis.members.domain.PhoneNumber;
import com.klabis.members.application.ManagementPort;
import com.klabis.members.domain.GuardianContacts;
import com.klabis.members.domain.Member;
import com.klabis.members.domain.MemberRepository;
import com.klabis.members.domain.MemberUpdateMemberBuilder;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDate;
import java.util.LinkedHashSet;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The spies save another change after the request entered the application service and before the service loads the
 * data, so that only a comparison with the state being saved can refuse the request.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({TestApplicationConfiguration.class, AccessTestFixture.class})
@CleanupTestData
@DisplayName("A change saved while an edit request is already being processed")
class ChangeSavedBeforeTheEditLoadsIntegrationTest {

    private static final String REGISTRATION_URL = "/api/events/{eventId}/registrations/{memberId}";

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private AccessTestFixture fixture;
    @Autowired
    private EventRepository eventRepository;
    @Autowired
    private MemberRepository memberRepository;
    @Autowired
    private EventTransportPort eventTransport;
    @Autowired
    private PlatformTransactionManager transactionManager;
    @MockitoSpyBean
    private EventManagementPort eventManagement;
    @MockitoSpyBean
    private EventRegistrationPort eventRegistration;
    @MockitoSpyBean
    private ManagementPort memberManagement;

    private Member member;
    private Event event;

    @BeforeEach
    void setUp() {
        member = fixture.adult("Upravovany");
        event = eventManagement.createEvent(EventCreateEventBuilder.builder()
                .name("Race")
                .eventDate(LocalDate.now().plusDays(30))
                .organizer("ZBM")
                .coordinators(new LinkedHashSet<>(List.of(member.getId())))
                .registrationDeadlines(RegistrationDeadlines.none())
                .categories(List.of())
                .transportOffer(TransportOffer.of(TransportMode.CARPOOL))
                .build());
    }

    // A spy is called inside the transaction of the service, which rolls back with the refusal
    private void saveInItsOwnTransaction(Runnable change) {
        var transaction = new TransactionTemplate(transactionManager);
        transaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        transaction.executeWithoutResult(status -> change.run());
    }

    private String etagOf(String url, Object... variables) throws Exception {
        return mockMvc.perform(get(url, variables).with(fixture.tokenFor(member)).accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                .andExpect(status().isOk())
                .andReturn().getResponse().getHeader(HttpHeaders.ETAG);
    }

    @Test
    @DisplayName("refuses the edit of the event")
    void eventEditIsRefused() throws Exception {
        String opened = etagOf("/api/events/{id}", event.getId().value());
        doAnswer(invocation -> {
            saveInItsOwnTransaction(() -> {
                Event stored = eventRepository.findById(event.getId()).orElseThrow();
                stored.update(EventUpdateEventBuilder.builder(Event.UpdateEvent.from(stored)).location("Hill").build());
                eventRepository.save(stored);
            });
            return invocation.callRealMethod();
        }).when(eventManagement).updateEvent(any(), any());

        mockMvc.perform(patch("/api/events/{id}", event.getId().value()).with(fixture.tokenFor(member))
                        .header(HttpHeaders.IF_MATCH, opened)
                        .contentType("application/json").content("{\"name\": \"Renamed\"}"))
                .andExpect(status().isPreconditionFailed());

        Event stored = eventRepository.findById(event.getId()).orElseThrow();
        assertThat(stored.getName()).isEqualTo("Race");
        assertThat(stored.getLocation()).isEqualTo("Hill");
    }

    @Test
    @DisplayName("refuses the edit of the registration")
    void registrationEditIsRefused() throws Exception {
        eventManagement.publishEvent(event.getId());
        mockMvc.perform(post(REGISTRATION_URL, event.getId().value(), member.getId().uuid()).with(fixture.tokenFor(member))
                        .contentType("application/json").content("{\"siCardNumber\": \"111111\"}"))
                .andExpect(status().isCreated());
        String opened = etagOf(REGISTRATION_URL, event.getId().value(), member.getId().uuid());
        doAnswer(invocation -> {
            saveInItsOwnTransaction(() ->
                    eventTransport.offerCar(event.getId(), member.getId().toUserId(), new CarSeats(3), null));
            return invocation.callRealMethod();
        }).when(eventRegistration).editRegistration(any(), any(), any(), any());

        mockMvc.perform(put(REGISTRATION_URL, event.getId().value(), member.getId().uuid()).with(fixture.tokenFor(member))
                        .header(HttpHeaders.IF_MATCH, opened)
                        .contentType("application/json").content("{\"siCardNumber\": \"222222\"}"))
                .andExpect(status().isPreconditionFailed());

        Event stored = eventRepository.findById(event.getId()).orElseThrow();
        assertThat(stored.findRegistration(member.getId()).orElseThrow().siCardNumber().value()).isEqualTo("111111");
        assertThat(stored.getCars()).hasSize(1);
    }

    @Test
    @DisplayName("refuses the edit of the member")
    void memberEditIsRefused() throws Exception {
        String opened = etagOf("/api/members/{id}", member.getId().uuid());
        doAnswer(invocation -> {
            saveInItsOwnTransaction(() -> {
                Member stored = memberRepository.findById(member.getId()).orElseThrow();
                stored.update(MemberUpdateMemberBuilder.builder(Member.UpdateMember.from(stored))
                        .phone(PhoneNumber.of("+420777000001")).build(), new GuardianContacts(true, true, true));
                memberRepository.save(stored);
            });
            return invocation.callRealMethod();
        }).when(memberManagement).updateMember(any(), any());

        mockMvc.perform(patch("/api/members/{id}", member.getId().uuid()).with(fixture.tokenFor(member))
                        .header(HttpHeaders.IF_MATCH, opened)
                        .contentType("application/json").content("{\"phone\": \"+420777000002\"}"))
                .andExpect(status().isPreconditionFailed());

        assertThat(memberRepository.findById(member.getId()).orElseThrow().getPhone().value())
                .isEqualTo("+420777000001");
    }
}
