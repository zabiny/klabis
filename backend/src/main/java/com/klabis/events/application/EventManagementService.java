package com.klabis.events.application;

import com.klabis.common.tagging.TagId;
import com.klabis.common.tagging.TaggableRef;
import com.klabis.common.tagging.TaggableType;
import com.klabis.common.tagging.TagView;
import com.klabis.common.tagging.application.TaggingPort;
import com.klabis.events.EventId;
import com.klabis.events.domain.*;
import com.klabis.members.MemberId;
import com.klabis.members.Members;
import org.jmolecules.ddd.annotation.Service;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.Collection;
import java.util.Set;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class EventManagementService implements EventManagementPort {

    private final EventRepository eventRepository;
    private final Members members;
    private final TaggingPort taggingPort;

    EventManagementService(EventRepository eventRepository, Members members, TaggingPort taggingPort) {
        this.eventRepository = eventRepository;
        this.members = members;
        this.taggingPort = taggingPort;
    }

    @Transactional
    @Override
    public Event createEvent(Event.CreateEvent command) {
        validateCoordinatorsExist(command.coordinators());
        Event event = Event.create(command);
        return eventRepository.save(event);
    }

    @Transactional
    @Override
    public void updateEvent(EventId eventId, Event.UpdateEvent command) {
        Event event = eventRepository.findById(eventId)
                .orElseThrow(() -> new EventNotFoundException(eventId));

        validateCoordinatorsExist(command.coordinators());
        event.update(command);

        eventRepository.save(event);
    }

    private void validateCoordinatorsExist(Collection<MemberId> coordinatorIds) {
        if (coordinatorIds == null || coordinatorIds.isEmpty()) {
            return;
        }
        Map<MemberId, ?> found = members.findByIds(coordinatorIds);
        List<MemberId> missing = coordinatorIds.stream()
                .filter(id -> !found.containsKey(id))
                .toList();
        if (!missing.isEmpty()) {
            throw new CoordinatorNotFoundException(missing);
        }
    }

    @Transactional
    @Override
    public void publishEvent(EventId eventId) {
        Event event = eventRepository.findById(eventId)
                .orElseThrow(() -> new EventNotFoundException(eventId));

        event.publish();
        eventRepository.save(event);
    }

    @Transactional
    @Override
    public void changeEventTags(EventId eventId, Set<TagId> selected) {
        Event event = eventRepository.findById(eventId)
                .orElseThrow(() -> new EventNotFoundException(eventId));
        if (event.getStatus() != EventStatus.ACTIVE) {
            throw new EventTagsNotAllowedException(eventId);
        }
        taggingPort.changeTags(taggableRef(eventId), selected);
    }

    @Transactional(readOnly = true)
    @Override
    public Set<TagId> assignedTagSelection(EventId eventId) {
        if (eventRepository.findById(eventId).isEmpty()) {
            throw new EventNotFoundException(eventId);
        }
        Set<TagId> assignable = taggingPort.assignableTags(TaggableType.EVENT);
        return taggingPort.tagsOf(taggableRef(eventId)).stream()
                .map(TagView::id)
                .filter(assignable::contains)
                .collect(Collectors.toUnmodifiableSet());
    }

    private static TaggableRef taggableRef(EventId eventId) {
        return new TaggableRef(TaggableType.EVENT, eventId.value());
    }

    @Transactional
    @Override
    public void cancelEvent(EventId eventId, Event.CancelEvent command) {
        Event event = eventRepository.findById(eventId)
                .orElseThrow(() -> new EventNotFoundException(eventId));

        event.cancel(command);
        eventRepository.save(event);
    }

    @Transactional
    @Override
    public void finishExpiredActiveEvents(LocalDate currentDate) {
        eventRepository.findAll(EventFilter.activeEventsWithDateBefore(currentDate), Pageable.unpaged()).getContent().forEach(event -> {
            event.finish();
            eventRepository.save(event);
        });
    }

    @Override
    @Transactional(readOnly = true)
    public Event getEvent(EventId eventId, boolean mayViewDraft) {
        Event event = eventRepository.findById(eventId)
                .orElseThrow(() -> new EventNotFoundException(eventId));
        if (!mayViewDraft && event.getStatus() == EventStatus.DRAFT) {
            throw new EventNotFoundException(eventId);
        }
        return event;
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Event> listEvents(EventFilter filter, Pageable pageable, DraftVisibility draftVisibility, MemberId viewerMemberId) {
        EventFilter resolved = resolveTag(filter);
        if (!(draftVisibility instanceof DraftVisibility.Only(Set<EventId> draftIds))) {
            return eventRepository.findAll(resolved, pageable);
        }
        EventFilter visible = resolved.withDraftsLimitedTo(draftIds);
        visible = viewerMemberId == null
                ? visible.withExcludedStatus(EventStatus.CANCELLED)
                : visible.withCancelledVisibleTo(viewerMemberId);
        return eventRepository.findAll(visible, pageable);
    }

    private EventFilter resolveTag(EventFilter filter) {
        if (filter.tag() == null) {
            return filter;
        }
        return filter.withEventIds(taggingPort.objectsTaggedWithAny(Set.of(filter.tag()), TaggableType.EVENT));
    }
}
