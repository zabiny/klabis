package com.klabis.calendar.application;

import com.klabis.events.EventData;
import com.klabis.members.MemberId;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

import java.time.Instant;
import java.util.List;

@PrimaryPort
public interface IcalFeedPort {

    /**
     * Builds the member's personal schedule feed for the default feed window.
     * <p>
     * The window is computed from the application today: [{@code today - past}, {@code today + future}]
     * where past and future are configured via {@code klabis.ical.window.*} properties.
     *
     * @return events paired with whether the member is the coordinator for each, and the real time the feed was
     * generated at
     */
    IcalFeed getMySchedule(MemberId memberId);

    record IcalFeed(List<EventScheduleEntry> entries, Instant generatedAt) {}

    record EventScheduleEntry(EventData event, boolean isCoordinator) {}
}
