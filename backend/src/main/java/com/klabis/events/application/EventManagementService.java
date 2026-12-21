package com.klabis.events.application;

import com.klabis.common.authorization.AuthorizationEvaluator;
import com.klabis.common.authorization.TargetRef;
import com.klabis.common.authorization.TargetType;
import com.klabis.common.tagging.TagId;
import com.klabis.common.tagging.TaggableRef;
import com.klabis.common.tagging.TaggableType;
import com.klabis.common.tagging.application.TaggingPort;
import com.klabis.common.users.Authority;
import com.klabis.events.EventId;
import com.klabis.events.domain.CapacityAllocation;
import com.klabis.events.domain.Event;
import com.klabis.events.domain.EventFilter;
import com.klabis.events.domain.EventRepository;
import com.klabis.events.domain.EventStatus;
import com.klabis.events.domain.SeatTotals;
import com.klabis.members.MemberId;
import com.klabis.members.Members;
import org.jmolecules.ddd.annotation.Service;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class EventManagementService implements EventManagementPort {

    private static final Logger log = LoggerFactory.getLogger(EventManagementService.class);

    private final EventRepository eventRepository;
    private final Members members;
    private final TaggingPort taggingPort;
    private final AuthorizationEvaluator authorizationEvaluator;
    private final Clock clock;

    EventManagementService(EventRepository eventRepository, Members members, TaggingPort taggingPort,
                           AuthorizationEvaluator authorizationEvaluator, Clock clock) {
        this.eventRepository = eventRepository;
        this.members = members;
        this.taggingPort = taggingPort;
        this.authorizationEvaluator = authorizationEvaluator;
        this.clock = clock;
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
            throw new EventTagsNotChangeableException(eventId);
        }
        taggingPort.changeTags(taggableRef(eventId), selected);
    }

    @Transactional(readOnly = true)
    @Override
    public Set<TagId> assignedTagSelection(EventId eventId) {
        if (eventRepository.findById(eventId).isEmpty()) {
            throw new EventNotFoundException(eventId);
        }
        return taggingPort.assignedSelection(taggableRef(eventId));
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
    public void finishExpiredActiveEvents() {
        LocalDate currentDate = LocalDate.now(clock);
        var expired = eventRepository.findAll(EventFilter.activeEventsWithDateBefore(currentDate), Pageable.unpaged()).getContent();
        expired.forEach(event -> {
            event.finish();
            eventRepository.save(event);
        });
        log.info("Finished expired active events on {}: {}", currentDate, expired.size());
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
    public EventDetail getEventDetail(EventId eventId, boolean mayViewDraft) {
        Event event = getEvent(eventId, mayViewDraft);
        return new EventDetail(event, sharedServicesSummary(event));
    }

    private EventDetail.SharedServicesSummary sharedServicesSummary(Event event) {
        boolean anyOfferEnabled = event.getTransportOffer().offersTransport() || event.isSharedAccommodationEnabled();
        if (event.getStatus() != EventStatus.ACTIVE
                || !anyOfferEnabled
                || !authorizationEvaluator.isAllowed(
                        RegistrationEligibility.REGISTRATION_ACCESS_AUTHORITIES,
                        TargetRef.event(event.getId().value()))) {
            return null;
        }
        return new EventDetail.SharedServicesSummary(
                event.getTransportOffer().offersTransport() ? transportSummary(event) : null,
                event.isSharedAccommodationEnabled() ? accommodationSummary(event) : null);
    }

    private static EventDetail.ServiceSummary accommodationSummary(Event event) {
        CapacityAllocation allocation = event.accommodationAllocation();
        Integer beds = allocation.capacity().placesOrNull();
        int taken = allocation.placesTaken();
        return new EventDetail.ServiceSummary(taken, beds, allocation.substitutesWaiting(),
                allocation.interested(), beds == null ? null : allocation.free(), allocation.missing());
    }

    private static EventDetail.ServiceSummary transportSummary(Event event) {
        SeatTotals totals = event.transportSeating().totals();
        return new EventDetail.ServiceSummary(totals.taken(), totals.unlimited() ? null : totals.seats(),
                totals.substitutesWaiting(), event.transportSeating().registrationIds().size(),
                totals.unlimited() ? null : totals.free(), totals.missing());
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Event> listEvents(EventFilter filter, boolean registeredByMe, boolean notRegisteredByMe,
                                  Pageable pageable, MemberId viewerMemberId) {
        if ((registeredByMe || notRegisteredByMe) && viewerMemberId == null) {
            return Page.empty(pageable);
        }
        EventFilter requested = filter;
        if (registeredByMe) {
            requested = requested.withRegisteredBy(viewerMemberId);
        }
        if (notRegisteredByMe) {
            requested = requested.withNotRegisteredBy(viewerMemberId);
        }
        EventFilter resolved = resolveTag(requested).resolveDeadlineWithin(LocalDate.now(clock));
        if (!(draftVisibilityOfCaller() instanceof DraftVisibility.Only(Set<EventId> draftIds))) {
            return eventRepository.findAll(resolved, pageable);
        }
        EventFilter visible = resolved.withDraftsLimitedTo(draftIds);
        visible = viewerMemberId == null
                ? visible.withExcludedStatus(EventStatus.CANCELLED)
                : visible.withCancelledVisibleTo(viewerMemberId);
        return eventRepository.findAll(visible, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Event> listAllEvents(EventFilter filter) {
        return eventRepository.findAll(resolveTag(filter).resolveDeadlineWithin(LocalDate.now(clock)), Pageable.unpaged())
                .getContent();
    }

    private DraftVisibility draftVisibilityOfCaller() {
        if (authorizationEvaluator.has(Authority.EVENTS_MANAGE)) {
            return DraftVisibility.all();
        }
        return DraftVisibility.only(authorizationEvaluator.targetIdsOf(Authority.EVENTS_EDIT, TargetType.EVENT).stream()
                .map(EventId::new)
                .collect(Collectors.toUnmodifiableSet()));
    }

    private EventFilter resolveTag(EventFilter filter) {
        if (filter.tag() == null) {
            return filter;
        }
        Set<EventId> tagged = taggingPort.objectsTaggedWithAny(Set.of(filter.tag()), TaggableType.EVENT).stream()
                .map(EventId::new)
                .collect(Collectors.toUnmodifiableSet());
        return filter.withEventIds(tagged);
    }
}
