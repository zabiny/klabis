package com.klabis.groups.traininggroup;

import com.klabis.CleanupTestData;
import com.klabis.KlabisModuleTest;
import com.klabis.TestApplicationConfiguration;
import com.klabis.common.groups.domain.GroupMembership;
import com.klabis.groups.traininggroup.application.TrainingGroupManagementPort;
import com.klabis.groups.traininggroup.domain.AgeRange;
import com.klabis.groups.traininggroup.domain.TrainingGroup;
import com.klabis.groups.traininggroup.domain.TrainingGroupFilter;
import com.klabis.groups.traininggroup.domain.TrainingGroupRepository;
import com.klabis.members.ActiveMembersByAgeProvider;
import com.klabis.members.LegalGuardians;
import com.klabis.members.MemberCreatedEvent;
import com.klabis.members.MemberId;
import com.klabis.members.MemberLinks;
import com.klabis.members.Members;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.invocation.InvocationOnMock;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

import javax.sql.DataSource;
import java.time.LocalDate;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.when;

@KlabisModuleTest
@Import({TestApplicationConfiguration.class, TrainingGroupPlacementConcurrencyIntegrationTest.PlacementRecorderConfiguration.class})
@CleanupTestData
@ExtendWith(OutputCaptureExtension.class)
@DisplayName("Placement into a training group changed concurrently")
class TrainingGroupPlacementConcurrencyIntegrationTest {

    private static final MemberId TRAINER = newMemberId();
    private static final int ATTEMPTS = 11;
    private static final String FAILURE_LOG = "Unexpected exception occurred invoking async method";

    @MockitoBean
    @SuppressWarnings("unused")
    private MemberLinks memberLinks;

    @MockitoBean
    @SuppressWarnings("unused")
    private Members members;

    @MockitoBean
    private ActiveMembersByAgeProvider activeMembersByAgeProvider;

    @MockitoBean
    @SuppressWarnings("unused")
    private LegalGuardians legalGuardians;

    @MockitoSpyBean
    private TrainingGroupRepository trainingGroupRepository;

    @Autowired
    private TrainingGroupManagementPort trainingGroupManagement;

    @Autowired
    private ApplicationEventPublisher eventPublisher;

    @Autowired
    private TransactionTemplate transactionTemplate;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private DataSource dataSource;

    @Autowired
    private PlacementRecorder placementRecorder;

    @BeforeEach
    void removeDataOfPreviousTests() {
        trainingGroupRepository.findAll(TrainingGroupFilter.all())
                .forEach(group -> trainingGroupRepository.delete(group.getId()));
        jdbcTemplate.update("DELETE FROM event_publication");
        placementRecorder.clear();
    }

    private static MemberId newMemberId() {
        return new MemberId(UUID.randomUUID());
    }

    @Test
    @DisplayName("members registered at once are all placed and their trainers are notified once per member")
    void membersRegisteredAtOnceAreAllPlaced() throws Exception {
        TrainingGroup group = saveGroup();
        List<MemberId> newMembers = Stream.generate(TrainingGroupPlacementConcurrencyIntegrationTest::newMemberId)
                .limit(4).toList();
        collideFirstLoads(newMembers.size());

        ExecutorService executor = Executors.newFixedThreadPool(newMembers.size());
        try {
            List<? extends Future<?>> registrations = newMembers.stream()
                    .map(member -> executor.submit(() -> publishMemberCreated(member)))
                    .toList();
            for (Future<?> registration : registrations) {
                registration.get(30, TimeUnit.SECONDS);
            }
        } finally {
            executor.shutdownNow();
        }

        assertThat(traineesOf(group)).containsExactlyInAnyOrderElementsOf(newMembers);
        assertThat(incompletePublications()).isZero();
        assertThat(placementRecorder.placed())
                .extracting(MemberPlacedInTrainingGroupEvent::member)
                .containsExactlyInAnyOrderElementsOf(newMembers);
        assertThat(placementRecorder.placed())
                .allSatisfy(placed -> assertThat(placed.trainers()).containsExactly(TRAINER));
    }

    @Test
    @DisplayName("initial trainees are placed although the new group is changed at the same time")
    void initialTraineesArePlacedIntoConcurrentlyChangedGroup() {
        MemberId candidate = newMemberId();
        MemberId addedByHand = newMemberId();
        when(activeMembersByAgeProvider.findActiveMemberIdsBornBetween(anyInt(), anyInt()))
                .thenReturn(List.of(candidate));
        AtomicBoolean changed = new AtomicBoolean();
        doAnswer(invocation -> {
            List<?> loaded = (List<?>) invocation.callRealMethod();
            // the load of the creation itself sees no group yet, the placement's load is the first to see it
            if (!loaded.isEmpty() && changed.compareAndSet(false, true)) {
                addTraineeInAnotherThread(((TrainingGroup) loaded.getFirst()).getId(), addedByHand);
            }
            return loaded;
        }).when(trainingGroupRepository).findAll(any(TrainingGroupFilter.class));

        TrainingGroup group = trainingGroupManagement.createTrainingGroup(
                new TrainingGroup.CreateTrainingGroup("Žáci", TRAINER, new AgeRange(10, 12)));

        assertThat(traineesOf(group)).containsExactlyInAnyOrder(candidate, addedByHand);
        assertThat(incompletePublications()).isZero();
    }

    @Test
    @DisplayName("each attempt runs in a new transaction; after the last one the failure is logged and the event stays incomplete")
    void exhaustedAttemptsLeaveEventIncomplete(CapturedOutput output) {
        saveGroup();
        Set<Object> transactions = Collections.newSetFromMap(new IdentityHashMap<>());
        failSaves(invocation -> {
            transactions.add(TransactionSynchronizationManager.getResource(dataSource));
            return new OptimisticLockingFailureException("changed concurrently");
        });

        publishMemberCreated(newMemberId());

        assertThat(transactions).hasSize(ATTEMPTS).doesNotContainNull();
        assertThat(incompletePublications()).isOne();
        assertThat(output).containsOnlyOnce(FAILURE_LOG);
    }

    @Test
    @DisplayName("other failures are not retried")
    void otherFailuresAreNotRetried(CapturedOutput output) {
        saveGroup();
        AtomicInteger attempts = new AtomicInteger();
        failSaves(invocation -> {
            attempts.incrementAndGet();
            return new IllegalStateException("broken");
        });

        publishMemberCreated(newMemberId());

        assertThat(attempts).hasValue(1);
        assertThat(incompletePublications()).isOne();
        assertThat(output).containsOnlyOnce(FAILURE_LOG);
    }

    private void publishMemberCreated(MemberId member) {
        LocalDate bornAtMinAge = LocalDate.of(LocalDate.now().getYear() - 10, 5, 1);
        transactionTemplate.executeWithoutResult(
                status -> eventPublisher.publishEvent(new MemberCreatedEvent(member, bornAtMinAge)));
    }

    // only the first round waits, the repeated attempts would block on the barrier
    private void collideFirstLoads(int competitors) {
        CyclicBarrier barrier = new CyclicBarrier(competitors);
        AtomicInteger loads = new AtomicInteger();
        doAnswer(invocation -> {
            Object loaded = invocation.callRealMethod();
            if (loads.incrementAndGet() <= competitors) {
                barrier.await(10, TimeUnit.SECONDS);
            }
            return loaded;
        }).when(trainingGroupRepository).findAll(any(TrainingGroupFilter.class));
    }

    private void addTraineeInAnotherThread(TrainingGroupId groupId, MemberId member) throws Exception {
        ExecutorService executor = Executors.newSingleThreadExecutor();
        try {
            executor.submit(() -> transactionTemplate.executeWithoutResult(status -> {
                TrainingGroup group = trainingGroupRepository.findById(groupId).orElseThrow();
                group.addTrainee(member, PlacementKind.MANUAL_ADD, null);
                trainingGroupRepository.save(group);
            })).get(10, TimeUnit.SECONDS);
        } finally {
            executor.shutdownNow();
        }
    }

    private void failSaves(Function<InvocationOnMock, RuntimeException> failure) {
        doAnswer(invocation -> {
            throw failure.apply(invocation);
        }).when(trainingGroupRepository).save(any());
    }

    private TrainingGroup saveGroup() {
        TrainingGroup group = TrainingGroup.create(
                new TrainingGroup.CreateTrainingGroup("Žáci", TRAINER, new AgeRange(10, 12)));
        group.clearDomainEvents();
        return trainingGroupRepository.save(group);
    }

    private List<MemberId> traineesOf(TrainingGroup group) {
        return trainingGroupRepository.findById(group.getId()).orElseThrow().getMembers().stream()
                .map(GroupMembership::memberId)
                .toList();
    }

    private int incompletePublications() {
        return jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM event_publication WHERE completion_date IS NULL", Integer.class);
    }

    static class PlacementRecorder {

        private final List<MemberPlacedInTrainingGroupEvent> placed = new CopyOnWriteArrayList<>();

        @TransactionalEventListener
        void on(MemberPlacedInTrainingGroupEvent event) {
            placed.add(event);
        }

        List<MemberPlacedInTrainingGroupEvent> placed() {
            return List.copyOf(placed);
        }

        void clear() {
            placed.clear();
        }
    }

    @TestConfiguration
    static class PlacementRecorderConfiguration {

        @Bean
        PlacementRecorder placementRecorder() {
            return new PlacementRecorder();
        }
    }
}
