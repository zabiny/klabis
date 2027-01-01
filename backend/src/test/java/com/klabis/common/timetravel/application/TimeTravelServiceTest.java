package com.klabis.common.timetravel.application;

import org.springframework.boot.test.context.runner.ApplicationContextRunner;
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
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.cache.concurrent.ConcurrentMapCacheManager;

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

    CacheManager cacheManager = new ConcurrentMapCacheManager("orisEventEntries", "memberRegistrationBlocks");

    @AfterEach
    void resetClock() {
        ApplicationClock.reset();
    }

    private TimeTravelService service() {
        return new TimeTravelService(settings, ApplicationClock.asClock(), publisher, databaseSnapshot, cacheManager);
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

    private TimeTravelService travellingService(int days) {
        when(settings.find(TimeTravelService.TIME_OFFSET)).thenReturn(Optional.of(days));
        TimeTravelService service = service();
        service.afterSingletonsInstantiated();
        return service;
    }

    @Test
    void resetRestoresSnapshotInstallsZeroOffsetAndClearsCaches() {
        TimeTravelService service = travellingService(3);
        Cache blocks = cacheManager.getCache("memberRegistrationBlocks");
        blocks.put("member", "blocked");
        cacheManager.getCache("orisEventEntries").put("entry", "cached");
        when(databaseSnapshot.restoreSnapshot()).thenReturn(true);

        TimeTravelState state = service.reset();

        verify(databaseSnapshot).restoreSnapshot();
        assertThat(state.offset()).isEqualTo(TimeOffset.none());
        assertThat(service.currentState().offset()).isEqualTo(TimeOffset.none());
        assertThat(ApplicationClock.today()).isEqualTo(LocalDate.now());
        assertThat(blocks.get("member")).isNull();
        assertThat(cacheManager.getCache("orisEventEntries").get("entry")).isNull();
        verify(publisher, never()).publishEvent(any(Object.class));
    }

    @Test
    void resetSkipsCacheNamesWhichResolveToNoCache() {
        CacheManager vanishing = org.mockito.Mockito.mock(CacheManager.class);
        when(vanishing.getCacheNames()).thenReturn(java.util.List.of("gone"));
        when(vanishing.getCache("gone")).thenReturn(null);
        when(databaseSnapshot.restoreSnapshot()).thenReturn(true);
        TimeTravelService service = new TimeTravelService(settings, ApplicationClock.asClock(), publisher, databaseSnapshot, vanishing);
        service.afterSingletonsInstantiated();
        service.advanceOneDay();

        assertThat(service.reset().offset()).isEqualTo(TimeOffset.none());
    }

    @Test
    void resetWithoutSnapshotStoresZeroOffsetInCurrentData() {
        TimeTravelService service = travellingService(2);
        when(databaseSnapshot.restoreSnapshot()).thenReturn(false);

        TimeTravelState state = service.reset();

        verify(settings).put(TimeTravelService.TIME_OFFSET, 0);
        assertThat(state.offset()).isEqualTo(TimeOffset.none());
        assertThat(ApplicationClock.today()).isEqualTo(LocalDate.now());
    }

    @Test
    void resetWithRestoredSnapshotDoesNotWriteOffset() {
        TimeTravelService service = travellingService(2);
        when(databaseSnapshot.restoreSnapshot()).thenReturn(true);

        service.reset();

        verify(settings, never()).put(any(), any());
    }

    @Test
    void failedRestoreLeavesOffsetClockAndCachesUntouched() {
        TimeTravelService service = travellingService(2);
        cacheManager.getCache("memberRegistrationBlocks").put("member", "blocked");
        IllegalStateException failure = new IllegalStateException("broken script");
        when(databaseSnapshot.restoreSnapshot()).thenThrow(failure);

        assertThatThrownBy(service::reset).isSameAs(failure);

        assertThat(service.currentState().offset()).isEqualTo(new TimeOffset(2));
        assertThat(ApplicationClock.today()).isEqualTo(LocalDate.now().plusDays(2));
        assertThat(cacheManager.getCache("memberRegistrationBlocks").get("member")).isNotNull();
    }

    @Test
    void resetWithoutActiveTimeTravelIsRefused() {
        when(settings.find(TimeTravelService.TIME_OFFSET)).thenReturn(Optional.empty());
        TimeTravelService service = service();
        service.afterSingletonsInstantiated();

        assertThatThrownBy(service::reset).isInstanceOf(TimeTravelNotActiveException.class)
                .isInstanceOf(com.klabis.common.exceptions.ConflictException.class);

        verifyNoInteractions(databaseSnapshot);
    }

    @Test
    void withoutProfileNoTimeTravelBeanExists() {
        new ApplicationContextRunner()
                .withUserConfiguration(TimeTravelService.class)
                .run(context -> assertThat(context).doesNotHaveBean(TimeTravel.class));
    }
}
