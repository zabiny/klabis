package com.klabis.calendar.application;

import com.klabis.events.EventId;
import com.klabis.events.application.EventDataProvider;
import com.klabis.events.application.EventScheduleQuery;
import com.klabis.members.MemberId;
import org.jmolecules.ddd.annotation.Service;
import org.springframework.util.Assert;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

@Service
class IcalFeedService implements IcalFeedPort {

    private final EventScheduleQuery eventScheduleQuery;
    private final EventDataProvider eventDataProvider;
    private final IcalWindowProperties windowProperties;
    private final Clock clock;

    IcalFeedService(EventScheduleQuery eventScheduleQuery, EventDataProvider eventDataProvider,
                    IcalWindowProperties windowProperties, Clock clock) {
        this.eventScheduleQuery = eventScheduleQuery;
        this.eventDataProvider = eventDataProvider;
        this.windowProperties = windowProperties;
        this.clock = clock;
    }

    @Override
    public IcalFeed getMySchedule(MemberId memberId) {
        Assert.notNull(memberId, "memberId must not be null");

        LocalDate today = LocalDate.now(clock);
        LocalDate from = today.minus(windowProperties.getPast());
        LocalDate to = today.plus(windowProperties.getFuture());
        // DTSTAMP states when the file was really generated, so it deliberately ignores the application clock.
        Instant generatedAt = Instant.now();

        Set<EventId> eventIds = eventScheduleQuery.findEventIdsForMemberSchedule(memberId, from, to);

        if (eventIds.isEmpty()) {
            return new IcalFeed(List.of(), generatedAt);
        }

        List<EventScheduleEntry> entries = eventDataProvider.getEventData(eventIds).stream()
                .map(event -> new EventScheduleEntry(event, event.isCoordinator(memberId)))
                .toList();
        return new IcalFeed(entries, generatedAt);
    }
}
