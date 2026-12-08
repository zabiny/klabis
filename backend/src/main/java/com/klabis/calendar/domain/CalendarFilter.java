package com.klabis.calendar.domain;

import com.klabis.calendar.CalendarItemId;
import com.klabis.calendar.CalendarItemKind;
import com.klabis.events.EventId;
import io.soabase.recordbuilder.core.RecordBuilder;
import org.jmolecules.ddd.annotation.ValueObject;
import org.springframework.util.Assert;

import java.time.LocalDate;
import java.util.EnumSet;
import java.util.Set;
import java.util.function.Predicate;

/**
 * Selects the calendar items of a date range that fall into at least one of the checked sections.
 * <p>
 * "Můj rozvrh" covers the event-date items of scheduled events only; the registration deadline of a scheduled
 * event is not a part of the schedule. An item covered by neither "Můj rozvrh" nor "Moje skupiny" belongs to
 * "Ostatní". Null {@code sections} mean all sections, null id sets mean empty.
 */
@ValueObject
@RecordBuilder
public record CalendarFilter(
        LocalDate startDate,
        LocalDate endDate,
        Set<CalendarSection> sections,
        Set<EventId> myScheduleEventIds,
        Set<EventId> myGroupEventIds,
        Set<CalendarItemId> myGroupItemIds
) implements Predicate<CalendarItem> {

    public CalendarFilter {
        Assert.notNull(startDate, "startDate must not be null");
        Assert.notNull(endDate, "endDate must not be null");
        Assert.isTrue(!endDate.isBefore(startDate), "endDate must not be before startDate");
        sections = sections == null ? EnumSet.allOf(CalendarSection.class) : copyOf(sections);
        myScheduleEventIds = myScheduleEventIds == null ? Set.of() : Set.copyOf(myScheduleEventIds);
        myGroupEventIds = myGroupEventIds == null ? Set.of() : Set.copyOf(myGroupEventIds);
        myGroupItemIds = myGroupItemIds == null ? Set.of() : Set.copyOf(myGroupItemIds);
    }

    public static CalendarFilter dateRange(LocalDate startDate, LocalDate endDate) {
        return new CalendarFilter(startDate, endDate, null, null, null, null);
    }

    public boolean coversAllSections() {
        return sections.size() == CalendarSection.values().length;
    }

    @Override
    public boolean test(CalendarItem item) {
        if (item.getStartDate().isAfter(endDate) || item.getEndDate().isBefore(startDate)) {
            return false;
        }
        if (coversAllSections()) {
            return true;
        }
        boolean mySchedule = isMySchedule(item);
        boolean myGroups = isMyGroups(item);
        return (mySchedule && sections.contains(CalendarSection.MY_SCHEDULE))
                || (myGroups && sections.contains(CalendarSection.MY_GROUPS))
                || (!mySchedule && !myGroups && sections.contains(CalendarSection.OTHER));
    }

    private boolean isMySchedule(CalendarItem item) {
        return item instanceof EventCalendarItem linked
                && linked.getKind() == CalendarItemKind.EVENT_DATE
                && myScheduleEventIds.contains(linked.getEventId());
    }

    private boolean isMyGroups(CalendarItem item) {
        return item instanceof EventCalendarItem linked
                ? myGroupEventIds.contains(linked.getEventId())
                : myGroupItemIds.contains(item.getId());
    }

    private static Set<CalendarSection> copyOf(Set<CalendarSection> sections) {
        return sections.isEmpty() ? EnumSet.noneOf(CalendarSection.class) : EnumSet.copyOf(sections);
    }
}
