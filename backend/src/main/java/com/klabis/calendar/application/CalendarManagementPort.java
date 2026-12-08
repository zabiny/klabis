package com.klabis.calendar.application;

import com.klabis.calendar.CalendarItemId;
import com.klabis.calendar.domain.CalendarItem;
import com.klabis.common.tagging.TagId;
import com.klabis.common.tagging.TagView;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

import java.util.List;
import java.util.Map;
import java.util.Set;

@PrimaryPort
public interface CalendarManagementPort {

    List<CalendarItem> listCalendarItems(CalendarItemsQuery query);

    CalendarItem getCalendarItem(CalendarItemId calendarItemId);

    CalendarItem createCalendarItem(CalendarItem.CreateCalendarItem command);

    void updateCalendarItem(CalendarItemId calendarItemId, CalendarItem.UpdateCalendarItem command);

    void deleteCalendarItem(CalendarItemId calendarItemId);

    void changeItemTags(CalendarItemId calendarItemId, Set<TagId> selected);

    Set<TagId> assignedTagSelection(CalendarItemId calendarItemId);

    Map<CalendarItemId, List<TagView>> tagsOfItems(List<CalendarItem> items);
}
