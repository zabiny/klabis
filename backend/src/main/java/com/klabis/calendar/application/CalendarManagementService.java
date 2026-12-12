package com.klabis.calendar.application;

import com.klabis.calendar.CalendarItemId;
import com.klabis.calendar.domain.*;
import com.klabis.common.tagging.TagId;
import com.klabis.common.tagging.TagView;
import com.klabis.common.tagging.TaggableRef;
import com.klabis.common.tagging.TaggableType;
import com.klabis.common.tagging.application.TaggingPort;
import com.klabis.events.EventId;
import com.klabis.events.application.EventScheduleQuery;
import org.jmolecules.ddd.annotation.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

@Service
class CalendarManagementService implements CalendarManagementPort {

    private final CalendarRepository calendarRepository;
    private final EventScheduleQuery eventScheduleQuery;

    private static final int MAX_DATE_RANGE_DAYS = 366;

    private final TaggingPort taggingPort;

    public CalendarManagementService(CalendarRepository calendarRepository, EventScheduleQuery eventScheduleQuery,
                                     TaggingPort taggingPort) {
        this.calendarRepository = calendarRepository;
        this.eventScheduleQuery = eventScheduleQuery;
        this.taggingPort = taggingPort;
    }

    @Transactional(readOnly = true)
    @Override
    public List<CalendarItem> listCalendarItems(CalendarItemsQuery query) {
        CalendarWindow defaultWindow = CalendarWindow.currentMonth();
        LocalDate startDate = query.startDate() != null ? query.startDate() : defaultWindow.start();
        LocalDate endDate = query.endDate() != null ? query.endDate() : defaultWindow.end();
        Set<CalendarSection> sections = sectionsOf(query);
        validateDateRange(startDate, endDate);

        CalendarFilterBuilder filter = CalendarFilterBuilder.builder()
                .startDate(startDate)
                .endDate(endDate)
                .sections(sections);

        if (sections.size() < CalendarSection.values().length) {
            resolveViewerInputs(query, startDate, endDate, filter);
        }

        return calendarRepository.findByFilter(filter.build(), query.sort());
    }

    private static Set<CalendarSection> sectionsOf(CalendarItemsQuery query) {
        Set<CalendarSection> sections = EnumSet.noneOf(CalendarSection.class);
        if (!Boolean.FALSE.equals(query.mySchedule())) {
            sections.add(CalendarSection.MY_SCHEDULE);
        }
        if (!Boolean.FALSE.equals(query.myGroups())) {
            sections.add(CalendarSection.MY_GROUPS);
        }
        if (!Boolean.FALSE.equals(query.otherItems())) {
            sections.add(CalendarSection.OTHER);
        }
        return sections;
    }

    private void resolveViewerInputs(CalendarItemsQuery query, LocalDate startDate, LocalDate endDate,
                                     CalendarFilterBuilder filter) {
        if (query.viewerMember() != null) {
            filter.myScheduleEventIds(eventScheduleQuery.findEventIdsForMemberSchedule(
                    query.viewerMember(), startDate, endDate));
        }

        Set<TagId> followed = taggingPort.tagsFollowedBy(query.viewer());
        if (!followed.isEmpty()) {
            filter.myGroupEventIds(taggingPort.objectsTaggedWithAny(followed, TaggableType.EVENT).stream()
                    .map(EventId::new)
                    .collect(Collectors.toSet()));
            filter.myGroupItemIds(taggingPort.objectsTaggedWithAny(followed, TaggableType.CALENDAR_ITEM).stream()
                    .map(CalendarItemId::new)
                    .collect(Collectors.toSet()));
        }
    }

    private void validateDateRange(LocalDate startDate, LocalDate endDate) {
        long daysBetween = ChronoUnit.DAYS.between(startDate, endDate) + 1;

        if (daysBetween > MAX_DATE_RANGE_DAYS) {
            throw new DateRangeTooLongException(MAX_DATE_RANGE_DAYS, daysBetween);
        }
    }

    @Transactional(readOnly = true)
    @Override
    public CalendarItem getCalendarItem(CalendarItemId calendarItemId) {
        return calendarRepository.findById(calendarItemId)
                .orElseThrow(() -> new CalendarNotFoundException(calendarItemId.value()));
    }

    @Transactional
    @Override
    public CalendarItem createCalendarItem(CalendarItem.CreateCalendarItem command) {
        ManualCalendarItem calendarItem = ManualCalendarItem.create(command);
        return calendarRepository.save(calendarItem);
    }

    @Transactional
    @Override
    public void updateCalendarItem(CalendarItemId calendarItemId, CalendarItem.UpdateCalendarItem command) {
        CalendarItem calendarItem = calendarRepository.findById(calendarItemId)
                .orElseThrow(() -> new CalendarNotFoundException(calendarItemId.value()));

        if (!(calendarItem instanceof ManualCalendarItem manual)) {
            throw new CalendarItemReadOnlyException();
        }

        manual.update(command);

        calendarRepository.save(manual);
    }

    @Transactional
    @Override
    public void deleteCalendarItem(CalendarItemId calendarItemId) {
        CalendarItem calendarItem = calendarRepository.findById(calendarItemId)
                .orElseThrow(() -> new CalendarNotFoundException(calendarItemId.value()));

        calendarItem.assertCanBeDeleted();

        calendarRepository.delete(calendarItem);
        taggingPort.detachAll(ownRef(calendarItemId));
    }

    @Transactional
    @Override
    public void changeItemTags(CalendarItemId calendarItemId, Set<TagId> selected) {
        CalendarItem calendarItem = getCalendarItem(calendarItemId);
        if (!(calendarItem instanceof ManualCalendarItem)) {
            throw new CalendarItemReadOnlyException();
        }
        taggingPort.changeTags(ownRef(calendarItemId), selected);
    }

    @Transactional(readOnly = true)
    @Override
    public Set<TagId> assignedTagSelection(CalendarItemId calendarItemId) {
        getCalendarItem(calendarItemId);
        return taggingPort.assignedSelection(ownRef(calendarItemId));
    }

    @Transactional(readOnly = true)
    @Override
    public Map<CalendarItemId, List<TagView>> tagsOfItems(List<CalendarItem> items) {
        Set<TaggableRef> refs = items.stream().map(CalendarManagementService::taggableRef).collect(Collectors.toSet());
        Map<TaggableRef, List<TagView>> tags = taggingPort.tagsOf(refs);
        Map<CalendarItemId, List<TagView>> result = new HashMap<>();
        items.forEach(item -> result.put(item.getId(), tags.getOrDefault(taggableRef(item), List.of())));
        return result;
    }

    private static TaggableRef ownRef(CalendarItemId calendarItemId) {
        return new TaggableRef(TaggableType.CALENDAR_ITEM, calendarItemId.value());
    }

    // Event-linked items show the tags of their event, so the calendar never copies them.
    private static TaggableRef taggableRef(CalendarItem item) {
        return item instanceof EventCalendarItem linked
                ? new TaggableRef(TaggableType.EVENT, linked.getEventId().value())
                : ownRef(item.getId());
    }
}
