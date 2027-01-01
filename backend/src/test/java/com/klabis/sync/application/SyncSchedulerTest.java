package com.klabis.sync.application;

import com.klabis.CleanupTestData;
import com.klabis.KlabisModuleTest;
import com.klabis.TestApplicationConfiguration;
import com.klabis.sync.domain.*;
import com.klabis.sync.fixtures.FixedClockTestSupport;
import com.klabis.sync.fixtures.MutableClock;
import com.klabis.sync.fixtures.PairedSyncRecordFixture;
import com.klabis.sync.fixtures.TestAdapterConfiguration;
import com.klabis.sync.fixtures.TestSyncProjection;
import com.klabis.sync.fixtures.TestSynchronizationAdapter;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.convention.TestBean;

import java.time.Clock;
import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests the two scheduled scan cadences (tasks.md 5.5): the full pass re-compares
 * every active record (skipping only {@code RETIRED} and {@code FAILED}, since D10
 * has terminally failed records "skipped by the scheduler") — including one already
 * in {@code CONFLICT}, which D7 has recomputed on every pass. The due scan touches
 * only dirty/retry-due records, which naturally skips retired, conflicted, terminally
 * failed and claimed ones (see {@code SyncRecordRepository.findDueForScan}). Both
 * stop the scan on an open circuit breaker, leaving the rest untouched (design.md
 * D11).
 */
@KlabisModuleTest
@CleanupTestData
@Import({TestApplicationConfiguration.class, TestAdapterConfiguration.class, PairedSyncRecordFixture.class})
@DisplayName("SyncScheduler")
class SyncSchedulerTest {

    @Autowired
    private SyncScheduler scheduler;

    @Autowired
    private SynchronizationPort synchronizationPort;

    @Autowired
    private PairedSyncRecordFixture pairedRecords;

    @Autowired
    private SyncRecordRepository syncRecordRepository;

    @Autowired
    private SyncScheduleRepository syncScheduleRepository;

    @Autowired
    private SyncAttemptRepository syncAttemptRepository;

    @Autowired
    private SynchronizationAdapter synchronizationAdapter;

    @Autowired
    private CircuitBreakerRegistry circuitBreakerRegistry;

    /**
     * Replaces the production {@code java.time.Clock} bean (the one {@link SyncScheduler}
     * and {@link SyncRecordClaimer} inject) with a {@link MutableClock} the test body can
     * advance. The field is typed {@code Clock} to match the production bean it replaces;
     * {@link #mutableClock()} narrows it back for the {@code advanceBy} / {@code setInstant}
     * calls. {@code enforceOverride} makes a missing production bean a hard failure.
     */
    @TestBean(methodName = "com.klabis.sync.fixtures.FixedClockTestSupport#fixedClock", enforceOverride = true)
    private Clock clock;

    private MutableClock mutableClock() {
        return (MutableClock) clock;
    }

    private TestSynchronizationAdapter adapter;

    @BeforeEach
    void setUp() {
        adapter = (TestSynchronizationAdapter) synchronizationAdapter;
        adapter.reset();
        adapter.withCapabilities(SyncCapabilities.bidirectional());
        circuitBreakerRegistry.circuitBreaker(ResilientAdapterExecutor.INSTANCE_NAME).reset();
        mutableClock().setInstant(FixedClockTestSupport.FIXED_NOW);
    }

    private SyncRecord enrollAndSync(String entityId, String externalId) {
        adapter.withExternalState(externalId, new TestSyncProjection("Sprint", "Brno"));
        adapter.withLocalState(entityId, new TestSyncProjection("(unset)", "(unset)"));
        SyncTarget target = new SyncTarget(SyncEntityType.EVENT, entityId);
        ExternalReference externalRef = new ExternalReference(ExternalSystem.ORIS, externalId);
        SyncRecord enrolled = pairedRecords.pair(target, externalRef);
        return synchronizationPort.synchronizeNow(enrolled.getId(), "test-user");
    }

    private int attemptCount(SyncRecord record) {
        return syncAttemptRepository.findByRecordIdOrderByStartedAtDesc(record.getId()).size();
    }

    @Nested
    @DisplayName("full pass")
    class FullPass {

        @Test
        @DisplayName("re-compares every active record, including one already in conflict (design.md D7)")
        void reComparesEveryActiveRecordIncludingConflicted() {
            SyncRecord inSync = enrollAndSync("sched-full-1", "8300");

            adapter.withLocalState("sched-full-1", new TestSyncProjection("Local Edit", "Brno"));
            adapter.withExternalState("8300", new TestSyncProjection("External Edit", "Brno"));
            SyncRecord conflicted = synchronizationPort.synchronizeNow(inSync.getId(), "test-user");
            assertThat(conflicted.getStatus()).isEqualTo(SyncStatus.CONFLICT);

            // The external side now agrees with the local side again — a scheduled pass
            // must re-evaluate and clear the standing conflict (design.md D7).
            adapter.withExternalState("8300", new TestSyncProjection("Local Edit", "Brno"));

            scheduler.runFullPass();

            SyncRecord afterFullPass = synchronizationPort.state(inSync.getId());
            assertThat(afterFullPass.getStatus()).isEqualTo(SyncStatus.IN_SYNC);
        }

        @Test
        @DisplayName("stops the scan when the circuit breaker is open, leaving the remaining records untouched")
        void stopsOnOpenCircuitBreaker() {
            SyncRecord first = enrollAndSync("sched-full-2", "8301");
            SyncRecord second = enrollAndSync("sched-full-4", "8307");
            int firstAttempts = attemptCount(first);
            int secondAttempts = attemptCount(second);
            circuitBreakerRegistry.circuitBreaker(ResilientAdapterExecutor.INSTANCE_NAME)
                    .transitionToForcedOpenState();

            scheduler.runFullPass();

            assertThat(attemptCount(first)).isEqualTo(firstAttempts);
            assertThat(attemptCount(second)).isEqualTo(secondAttempts);
        }

    }

    @Nested
    @DisplayName("due scan")
    class DueScan {

        @Test
        @DisplayName("picks up a dirty record and clears it")
        void picksUpDirtyRecord() {
            SyncRecord record = enrollAndSync("sched-due-1", "8302");
            syncScheduleRepository.apply(record.getId(), ScheduleEffect.dirtySince(clock.instant()));
            adapter.withExternalState("8302", new TestSyncProjection("Sprint Updated", "Brno"));

            scheduler.runDueScan();

            SyncRecord afterScan = synchronizationPort.state(record.getId());
            assertThat(afterScan.getLocal().projection()).isEqualTo(new TestSyncProjection("Sprint Updated", "Brno"));
        }

        @Test
        @DisplayName("skips a record that is neither dirty nor due")
        void skipsRecordNotDueYet() {
            SyncRecord record = enrollAndSync("sched-due-2", "8303");
            adapter.withExternalState("8303", new TestSyncProjection("Sprint Updated", "Brno"));

            scheduler.runDueScan();

            SyncRecord unchanged = synchronizationPort.state(record.getId());
            assertThat(unchanged.getLocal().projection()).isEqualTo(new TestSyncProjection("Sprint", "Brno"));
        }

        @Test
        @DisplayName("skips a claimed record still within its lease")
        void skipsFreshlyClaimedRecord() {
            SyncRecord record = enrollAndSync("sched-due-3", "8304");
            syncScheduleRepository.apply(record.getId(), ScheduleEffect.dirtySince(clock.instant()));
            SyncRecord claimed = syncRecordRepository.findById(record.getId()).orElseThrow();
            claimed.claim(clock.instant());
            syncRecordRepository.save(claimed);
            adapter.withExternalState("8304", new TestSyncProjection("Sprint Updated", "Brno"));

            // Advance the clock, but stay inside the claim lease — the claim is still
            // fresh, so the due scan must skip this record.
            mutableClock().advanceBy(Duration.ofMinutes(1));

            scheduler.runDueScan();

            SyncRecord unchanged = synchronizationPort.state(record.getId());
            assertThat(unchanged.getLocal().projection()).isEqualTo(new TestSyncProjection("Sprint", "Brno"));
        }

        @Test
        @DisplayName("stops the scan when the circuit breaker is open, leaving the remaining records untouched")
        void stopsOnOpenCircuitBreaker() {
            SyncRecord first = enrollAndSync("sched-due-4", "8305");
            SyncRecord second = enrollAndSync("sched-due-5", "8308");
            syncScheduleRepository.apply(first.getId(), ScheduleEffect.dirtySince(clock.instant()));
            syncScheduleRepository.apply(second.getId(), ScheduleEffect.dirtySince(clock.instant()));
            int firstAttempts = attemptCount(first);
            int secondAttempts = attemptCount(second);
            circuitBreakerRegistry.circuitBreaker(ResilientAdapterExecutor.INSTANCE_NAME)
                    .transitionToForcedOpenState();

            scheduler.runDueScan();

            assertThat(attemptCount(first)).isEqualTo(firstAttempts);
            assertThat(attemptCount(second)).isEqualTo(secondAttempts);
        }
    }
}
