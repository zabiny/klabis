package com.klabis.events;

import com.klabis.CleanupTestData;
import com.klabis.TestApplicationConfiguration;
import com.klabis.events.application.EventManagementPort;
import com.klabis.events.application.EventRegistrationPort;
import com.klabis.events.domain.Event;
import com.klabis.events.domain.EventCreateEventBuilder;
import com.klabis.events.domain.EventRegisterCommandBuilder;
import com.klabis.events.domain.EventRegistration;
import com.klabis.events.domain.EventRepository;
import com.klabis.events.domain.RegistrationDeadlines;
import com.klabis.members.AccessTestFixture;
import com.klabis.members.MemberId;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;

@SpringBootTest
@ActiveProfiles("test")
@Import({TestApplicationConfiguration.class, AccessTestFixture.class})
@CleanupTestData
@DisplayName("Registrations for one event processed at the same moment")
class EventRegistrationConcurrencyIntegrationTest {

    @Autowired
    private AccessTestFixture fixture;

    @Autowired
    private EventManagementPort eventManagement;

    @Autowired
    private EventRegistrationPort eventRegistration;

    @MockitoSpyBean
    private EventRepository eventRepository;

    @Test
    @DisplayName("one is stored, the other one is refused and succeeds when repeated")
    void oneIsStoredAndTheOtherRefused() throws Exception {
        EventId eventId = publishedEvent().getId();
        List<MemberId> members = List.of(fixture.adult("Prvni").getId(), fixture.adult("Druhy").getId());
        collideFirstLoads(members.size());

        List<MemberId> refused = new ArrayList<>();
        ExecutorService executor = Executors.newFixedThreadPool(members.size());
        try {
            List<? extends Future<?>> registrations = members.stream()
                    .map(member -> executor.submit(() -> register(eventId, member)))
                    .toList();
            for (int i = 0; i < members.size(); i++) {
                try {
                    registrations.get(i).get(30, TimeUnit.SECONDS);
                } catch (ExecutionException e) {
                    assertThat(e.getCause()).isInstanceOf(OptimisticLockingFailureException.class);
                    refused.add(members.get(i));
                }
            }
        } finally {
            executor.shutdownNow();
        }

        assertThat(refused).hasSize(1);
        assertThat(registeredMembers(eventId))
                .containsExactlyElementsOf(members.stream().filter(member -> !refused.contains(member)).toList());

        register(eventId, refused.getFirst());

        assertThat(registeredMembers(eventId)).containsExactlyInAnyOrderElementsOf(members);
    }

    private Event publishedEvent() {
        Event event = eventManagement.createEvent(EventCreateEventBuilder.builder()
                .name("Concurrent registrations")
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

    // only the first round waits, the later loads would block on the barrier
    private void collideFirstLoads(int competitors) {
        CyclicBarrier barrier = new CyclicBarrier(competitors);
        AtomicInteger loads = new AtomicInteger();
        doAnswer(invocation -> {
            Object loaded = invocation.callRealMethod();
            if (loads.incrementAndGet() <= competitors) {
                barrier.await(10, TimeUnit.SECONDS);
            }
            return loaded;
        }).when(eventRepository).findById(any());
    }

    private List<MemberId> registeredMembers(EventId eventId) {
        return eventRepository.findById(eventId).orElseThrow().getRegistrations().stream()
                .map(EventRegistration::memberId)
                .toList();
    }
}
