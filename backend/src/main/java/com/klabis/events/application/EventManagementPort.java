package com.klabis.events.application;

import com.klabis.common.concurrency.EntityTag;
import com.klabis.common.tagging.TagId;
import com.klabis.events.EventId;
import com.klabis.events.domain.Event;
import com.klabis.events.domain.EventFilter;
import com.klabis.members.MemberId;
import org.jmolecules.architecture.hexagonal.PrimaryPort;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.Set;

@PrimaryPort
public interface EventManagementPort {

    Event createEvent(Event.CreateEvent command);

    /**
     * @param openedWith tag of the values the edit form was opened with, {@code null} when the change does not come
     *                   from an edit form
     * @throws com.klabis.common.concurrency.OutdatedFormException when the values of the event changed since then
     */
    void updateEvent(EventId eventId, Event.UpdateEvent command, @Nullable EntityTag openedWith);

    void publishEvent(EventId eventId);

    void cancelEvent(EventId eventId, Event.CancelEvent command);

    void finishExpiredActiveEvents();

    void changeEventTags(EventId eventId, Set<TagId> selected);

    Set<TagId> assignedTagSelection(EventId eventId);

    Event getEvent(EventId eventId, boolean mayViewDraft);

    /**
     * The event plus the shared-services summary when the calling user may see it.
     */
    EventDetail getEventDetail(EventId eventId, boolean mayViewDraft);

    /**
     * Lists the events the caller may see.
     *
     * @param registeredByMe    only events the caller is registered for
     * @param notRegisteredByMe only events the caller is not registered for
     * @param viewerMemberId    the calling member, {@code null} when the user has no member profile; a non-member
     *                          asking for either "me" flag gets an empty page
     */
    Page<Event> listEvents(EventFilter filter, boolean registeredByMe, boolean notRegisteredByMe, Pageable pageable,
                           MemberId viewerMemberId);

    /**
     * Every event matching the filter, regardless of the caller's draft and cancelled visibility.
     */
    List<Event> listAllEvents(EventFilter filter);
}
