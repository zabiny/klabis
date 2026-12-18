package com.klabis.common.timetravel.application;

import com.klabis.common.ApplicationClock;
import com.klabis.common.settings.SystemSettings;
import com.klabis.common.timetravel.ApplicationTimeAdvanced;
import com.klabis.common.timetravel.domain.TimeOffset;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.time.LocalDate;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TimeTravelServiceTest {

    @Mock
    SystemSettings settings;

    @Mock
    ApplicationEventPublisher publisher;

    @Mock
    DatabaseSnapshot databaseSnapshot;

    @AfterEach
    void resetClock() {
        ApplicationClock.reset();
    }

    private TimeTravelService service() {
        return new TimeTravelService(settings, ApplicationClock.asClock(), publisher, databaseSnapshot);
    }

    @Test
    void installsStoredOffsetAtStartup() {
        when(settings.find(TimeTravelService.TIME_OFFSET)).thenReturn(Optional.of(3));
        TimeTravelService service = service();

        service.afterSingletonsInstantiated();

        assertThat(ApplicationClock.today()).isEqualTo(LocalDate.now().plusDays(3));
        assertThat(service.currentState().offset()).isEqualTo(new TimeOffset(3));
    }

    @Test
    void startsWithoutOffsetWhenNothingStored() {
        when(settings.find(TimeTravelService.TIME_OFFSET)).thenReturn(Optional.empty());
        TimeTravelService service = service();

        service.afterSingletonsInstantiated();

        assertThat(ApplicationClock.today()).isEqualTo(LocalDate.now());
        assertThat(service.currentState().offset()).isEqualTo(TimeOffset.none());
    }

    @Test
    void advanceStoresInstallsAndThenPublishesWithNewDate() {
        when(settings.find(TimeTravelService.TIME_OFFSET)).thenReturn(Optional.of(1));
        TimeTravelService service = service();
        service.afterSingletonsInstantiated();
        AtomicInteger daysSeenByListener = new AtomicInteger(-1);
        doAnswer(inv -> {
            daysSeenByListener.set((int) LocalDate.now().until(ApplicationClock.today()).getDays());
            return null;
        }).when(publisher).publishEvent(any(ApplicationTimeAdvanced.class));

        TimeTravelState state = service.advanceOneDay();

        InOrder order = inOrder(settings, publisher);
        order.verify(settings).put(TimeTravelService.TIME_OFFSET, 2);
        order.verify(publisher).publishEvent(
                new ApplicationTimeAdvanced(LocalDate.now().plusDays(2), new TimeOffset(2)));
        assertThat(daysSeenByListener).hasValue(2);
        assertThat(state.offset()).isEqualTo(new TimeOffset(2));
    }

    @Test
    void newlyStartedServiceContinuesFromStoredOffset() {
        when(settings.find(TimeTravelService.TIME_OFFSET)).thenReturn(Optional.of(2));
        TimeTravelService restarted = service();
        restarted.afterSingletonsInstantiated();

        assertThat(restarted.advanceOneDay().offset()).isEqualTo(new TimeOffset(3));
    }

    @Test
    void advancesAreSerialized() throws Exception {
        when(settings.find(TimeTravelService.TIME_OFFSET)).thenReturn(Optional.empty());
        TimeTravelService service = service();
        service.afterSingletonsInstantiated();
        AtomicInteger concurrent = new AtomicInteger();
        AtomicInteger maxConcurrent = new AtomicInteger();
        doAnswer(inv -> {
            maxConcurrent.accumulateAndGet(concurrent.incrementAndGet(), Math::max);
            Thread.sleep(20);
            concurrent.decrementAndGet();
            return null;
        }).when(publisher).publishEvent(any(ApplicationTimeAdvanced.class));

        int threads = 5;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch start = new CountDownLatch(1);
        for (int i = 0; i < threads; i++) {
            pool.submit(() -> {
                start.await();
                return service.advanceOneDay();
            });
        }
        start.countDown();
        pool.shutdown();
        assertThat(pool.awaitTermination(10, TimeUnit.SECONDS)).isTrue();

        assertThat(maxConcurrent).hasValue(1);
        assertThat(service.currentState().offset()).isEqualTo(new TimeOffset(threads));
    }

    @Test
    void firstAdvanceTakesSnapshotBeforeStoringOffset() {
        when(settings.find(TimeTravelService.TIME_OFFSET)).thenReturn(Optional.empty());
        TimeTravelService service = service();
        service.afterSingletonsInstantiated();

        service.advanceOneDay();

        InOrder order = inOrder(databaseSnapshot, settings);
        order.verify(databaseSnapshot).createSnapshot();
        order.verify(settings).put(TimeTravelService.TIME_OFFSET, 1);
    }

    @Test
    void laterAdvanceDoesNotTakeSnapshot() {
        when(settings.find(TimeTravelService.TIME_OFFSET)).thenReturn(Optional.of(1));
        TimeTravelService service = service();
        service.afterSingletonsInstantiated();

        service.advanceOneDay();

        verifyNoInteractions(databaseSnapshot);
    }

    @Test
    void failedSnapshotLeavesOffsetAndClockUntouched() {
        when(settings.find(TimeTravelService.TIME_OFFSET)).thenReturn(Optional.empty());
        TimeTravelService service = service();
        service.afterSingletonsInstantiated();
        IllegalStateException failure = new IllegalStateException("disk full");
        doThrow(failure).when(databaseSnapshot).createSnapshot();

        assertThatThrownBy(service::advanceOneDay).isSameAs(failure);

        verify(settings, never()).put(any(), any());
        verify(publisher, never()).publishEvent(any(Object.class));
        assertThat(service.currentState().offset()).isEqualTo(TimeOffset.none());
        assertThat(ApplicationClock.today()).isEqualTo(LocalDate.now());
    }
}
