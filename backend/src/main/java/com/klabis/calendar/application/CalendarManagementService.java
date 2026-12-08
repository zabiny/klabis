package com.klabis.calendar.application;

import com.klabis.calendar.CalendarItemId;
import com.klabis.calendar.domain.CalendarFilterBuilder;
import com.klabis.calendar.domain.CalendarSection;
import com.klabis.calendar.domain.CalendarItem;
import com.klabis.calendar.domain.CalendarRepository;
import com.klabis.calendar.domain.CalendarItemReadOnlyException;
import com.klabis.calendar.domain.EventCalendarItem;
import com.klabis.calendar.domain.ManualCalendarItem;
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
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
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
        validateDateRange(query.startDate(), query.endDate());

        CalendarFilterBuilder filter = CalendarFilterBuilder.builder()
                .startDate(query.startDate())
                .endDate(query.endDate())
                .sections(query.sections());

        if (query.sections().size() < CalendarSection.values().length) {
            resolveViewerInputs(query, filter);
        }

        return calendarRepository.findByFilter(filter.build(), query.sort());
    }

    private void resolveViewerInputs(CalendarItemsQuery query, CalendarFilterBuilder filter) {
        if (query.viewerMember() != null) {
            filter.myScheduleEventIds(eventScheduleQuery.findEventIdsForMemberSchedule(
                    query.viewerMember(), query.startDate(), query.endDate()));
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
        Set<TagId> assignable = taggingPort.assignableTags(TaggableType.CALENDAR_ITEM);
        return taggingPort.tagsOf(ownRef(calendarItemId)).stream()
                .map(TagView::id)
                .filter(assignable::contains)
                .collect(Collectors.toUnmodifiableSet());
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
