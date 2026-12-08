package com.klabis.events.application;

import com.klabis.common.tagging.TagId;
import com.klabis.events.EventId;
import com.klabis.events.domain.Event;
import com.klabis.events.domain.EventFilter;
import com.klabis.members.MemberId;
import org.jmolecules.architecture.hexagonal.PrimaryPort;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.time.LocalDate;
import java.util.Set;

@PrimaryPort
public interface EventManagementPort {

    Event createEvent(Event.CreateEvent command);

    void updateEvent(EventId eventId, Event.UpdateEvent command);

    void publishEvent(EventId eventId);

    void cancelEvent(EventId eventId, Event.CancelEvent command);

    void finishExpiredActiveEvents(LocalDate currentDate);

    void changeEventTags(EventId eventId, Set<TagId> selected);

    Set<TagId> assignedTagSelection(EventId eventId);

    Event getEvent(EventId eventId, boolean mayViewDraft);

    /**
     * @param draftVisibility which DRAFT events the caller may see
     * @param viewerMemberId  the calling member, {@code null} when the user has no member profile;
     *                        ignored when all DRAFT events are visible
     */
    Page<Event> listEvents(EventFilter filter, @Nullable TagId tag, Pageable pageable, DraftVisibility draftVisibility, MemberId viewerMemberId);
}
