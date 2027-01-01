package com.klabis.events.infrastructure.listeners;

import com.klabis.CleanupTestData;
import com.klabis.TestApplicationConfiguration;
import com.klabis.events.EventId;
import com.klabis.events.application.EventManagementPort;
import com.klabis.events.application.EventRegistrationPort;
import com.klabis.events.application.MemberRegistrationSanctionPort;
import com.klabis.events.domain.Event;
import com.klabis.events.domain.EventCreateEventBuilder;
import com.klabis.events.domain.EventFilter;
import com.klabis.events.domain.EventRegisterCommandBuilder;
import com.klabis.events.domain.EventRegistration;
import com.klabis.events.domain.EventRepository;
import com.klabis.events.domain.RegistrationDeadlines;
import com.klabis.members.AccessTestFixture;
import com.klabis.members.MemberId;
import com.klabis.membershipfees.MemberMissedFeeSelectionEvent;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Pageable;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDate;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;

@SpringBootTest
@ActiveProfiles("test")
@Import({TestApplicationConfiguration.class, AccessTestFixture.class})
@CleanupTestData
@DisplayName("Missed fee selection sanction of an event changed at the same moment")
class MissedFeeSelectionSanctionConcurrencyIntegrationTest {

    @Autowired
    private AccessTestFixture fixture;

    @Autowired
    private EventManagementPort eventManagement;

    @Autowired
    private EventRegistrationPort eventRegistration;

    @Autowired
    private MemberRegistrationSanctionPort sanctionPort;

    @Autowired
    private ApplicationEventPublisher eventPublisher;

    @Autowired
    private TransactionTemplate transactionTemplate;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @MockitoSpyBean
    private EventRepository eventRepository;

    @Test
    @DisplayName("the sanction is applied and the concurrent registration is kept")
    void sanctionIsAppliedToConcurrentlyChangedEvent() {
        MemberId sanctioned = fixture.adult("Sankce").getId();
        MemberId other = fixture.adult("Soubezny").getId();
        EventId eventId = publishedEvent().getId();
        register(eventId, sanctioned);
        registerOtherAfterFirstLoadOfSanction(eventId, other);

        transactionTemplate.executeWithoutResult(
                status -> eventPublisher.publishEvent(new MemberMissedFeeSelectionEvent(sanctioned, 2026)));

        assertThat(eventRepository.findById(eventId).orElseThrow().getRegistrations())
                .extracting(EventRegistration::memberId)
                .containsExactly(other);
        assertThat(sanctionPort.isMemberBlocked(sanctioned)).isTrue();
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM event_publication WHERE completion_date IS NULL", Integer.class)).isZero();
    }

    private Event publishedEvent() {
        Event event = eventManagement.createEvent(EventCreateEventBuilder.builder()
                .name("Event of a sanctioned member")
                .eventDate(LocalDate.now().plusDays(30))
                .organizer("ZBM")
                .coordinators(new LinkedHashSet<>())
                .registrationDeadlines(RegistrationDeadlines.none())
                .categories(List.of())
                .sharedAccommodationEnabled(false)
                .build());
        eventManagement.publishEvent(event.getId());
        return event;
    }

    private void register(EventId eventId, MemberId member) {
        eventRegistration.registerMember(eventId, member,
                EventRegisterCommandBuilder.builder().siCardNumber("111111").build(), member.toUserId());
    }

    private void registerOtherAfterFirstLoadOfSanction(EventId eventId, MemberId other) {
        AtomicBoolean changed = new AtomicBoolean();
        doAnswer(invocation -> {
            Object loaded = invocation.callRealMethod();
            if (changed.compareAndSet(false, true)) {
                ExecutorService executor = Executors.newSingleThreadExecutor();
                try {
                    executor.submit(() -> register(eventId, other)).get(10, TimeUnit.SECONDS);
                } finally {
                    executor.shutdownNow();
                }
            }
            return loaded;
        }).when(eventRepository).findAll(any(EventFilter.class), any(Pageable.class));
    }
}
