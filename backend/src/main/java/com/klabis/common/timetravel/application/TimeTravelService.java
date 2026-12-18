package com.klabis.common.timetravel.application;

import com.klabis.common.ApplicationClock;
import com.klabis.common.settings.SettingKey;
import com.klabis.common.settings.SystemSettings;
import com.klabis.common.timetravel.ApplicationTimeAdvanced;
import com.klabis.common.timetravel.domain.TimeOffset;
import org.jmolecules.ddd.annotation.Service;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Profile;

import java.time.Clock;
import java.time.LocalDate;

@Service
@Profile("time-travel")
class TimeTravelService implements TimeTravel, SmartInitializingSingleton {

    static final SettingKey<Integer> TIME_OFFSET = SettingKey.integer("clock.offset-days", false);

    private final SystemSettings settings;
    private final Clock clock;
    private final ApplicationEventPublisher eventPublisher;
    private final DatabaseSnapshot databaseSnapshot;

    private volatile TimeOffset offset = TimeOffset.none();

    TimeTravelService(SystemSettings settings, Clock clock, ApplicationEventPublisher eventPublisher,
                      DatabaseSnapshot databaseSnapshot) {
        this.settings = settings;
        this.clock = clock;
        this.eventPublisher = eventPublisher;
        this.databaseSnapshot = databaseSnapshot;
    }

    // Runs once all singletons exist and before the web server starts accepting requests.
    @Override
    public synchronized void afterSingletonsInstantiated() {
        offset = settings.find(TIME_OFFSET).map(TimeOffset::new).orElseGet(TimeOffset::none);
        ApplicationClock.useDayOffset(offset.days());
    }

    @Override
    public TimeTravelState currentState() {
        return new TimeTravelState(clock.instant(), offset);
    }

    // Deliberately not transactional: listeners run synchronously and each port call has its own transaction.
    @Override
    public synchronized TimeTravelState advanceOneDay() {
        if (!offset.isActive()) {
            databaseSnapshot.createSnapshot();
        }
        TimeOffset next = offset.advancedByOneDay();
        settings.put(TIME_OFFSET, next.days());
        ApplicationClock.useDayOffset(next.days());
        offset = next;
        eventPublisher.publishEvent(new ApplicationTimeAdvanced(LocalDate.now(clock), next));
        return new TimeTravelState(clock.instant(), next);
    }
}
