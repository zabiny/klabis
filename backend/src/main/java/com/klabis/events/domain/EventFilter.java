package com.klabis.events.domain;

import com.klabis.common.tagging.TagId;
import com.klabis.events.EventId;
import com.klabis.events.EventTypeId;
import com.klabis.members.MemberId;
import org.jmolecules.ddd.annotation.ValueObject;

import org.springframework.util.Assert;

import java.time.LocalDate;
import java.time.Period;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * Encapsulates query criteria for filtering events.
 * <p>
 * All fields are optional — null means "no filter on this dimension". For {@code statuses},
 * null means all statuses, while an explicitly empty set matches no event.
 * Factory methods cover the most common filtering scenarios.
 * <p>
 * The registration deadline criterion exists in two forms: {@code deadlineWithin} is the relative
 * request ("within the next period"), which the application resolves against today into the absolute
 * {@code deadlineFrom}/{@code deadlineTo} range that repositories evaluate. Repositories read only the range.
 */
@ValueObject
public record EventFilter(
        Set<EventStatus> statuses,
        String organizer,
        LocalDate dateFrom,
        LocalDate dateTo,
        String fulltextQuery,
        MemberId registeredBy,
        MemberId coordinator,
        Period deadlineWithin,
        LocalDate deadlineFrom,
        LocalDate deadlineTo,
        MemberId notRegisteredBy,
        List<EventTypeId> eventTypeIds,
        MemberId cancelledVisibleTo,
        Set<EventId> draftsLimitedTo,
        Set<EventId> eventIds,
        TagId tag
) {

    public EventFilter {
        statuses = Collections.unmodifiableSet(statuses == null ? EnumSet.allOf(EventStatus.class) : copyOf(statuses));
        if (fulltextQuery != null) {
            fulltextQuery = fulltextQuery.trim().isEmpty() ? null : fulltextQuery.trim();
        }
        eventTypeIds = eventTypeIds == null ? List.of() : List.copyOf(eventTypeIds);
        draftsLimitedTo = draftsLimitedTo == null ? null : Set.copyOf(draftsLimitedTo);
        eventIds = eventIds == null ? null : Set.copyOf(eventIds);
    }

    /**
     * No filtering — returns all events.
     */
    public static EventFilter all() {
        return new EventFilter(null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null);
    }

    /**
     * Filter to events whose status is one of the given statuses.
     */
    public static EventFilter byStatus(EventStatus... statuses) {
        return all().withStatuses(Set.copyOf(Arrays.asList(statuses)));
    }

    /**
     * Filter to events whose status is NOT any of the given statuses.
     */
    public static EventFilter byNotHavingStatus(EventStatus... excluded) {
        EnumSet<EventStatus> allowed = EnumSet.allOf(EventStatus.class);
        allowed.removeAll(Arrays.asList(excluded));
        return all().withStatuses(allowed);
    }

    /**
     * Returns true when the filter guarantees this status cannot appear in results.
     */
    public boolean excludesStatus(EventStatus status) {
        return !statuses.contains(status);
    }

    /**
     * Returns a new filter identical to this one but with the given status removed
     * from the allowed set. The result may allow no status at all, i.e. match no event.
     */
    public EventFilter withExcludedStatus(EventStatus excluded) {
        EnumSet<EventStatus> remaining = copyOf(statuses);
        remaining.remove(excluded);
        return withStatuses(remaining);
    }

    /**
     * Returns a new filter identical to this one but with the given fulltext query applied.
     * Leading/trailing whitespace is trimmed; blank input clears the query (no filtering).
     */
    public EventFilter withFulltext(String query) {
        return new EventFilter(statuses, organizer, dateFrom, dateTo, query, registeredBy, coordinator, deadlineWithin, deadlineFrom, deadlineTo, notRegisteredBy, eventTypeIds, cancelledVisibleTo, draftsLimitedTo, eventIds, tag);
    }

    /**
     * Returns a new filter identical to this one but restricted to events from the given organizer.
     * Null clears the restriction.
     */
    public EventFilter withOrganizer(String organizerCode) {
        return new EventFilter(statuses, organizerCode, dateFrom, dateTo, fulltextQuery, registeredBy, coordinator, deadlineWithin, deadlineFrom, deadlineTo, notRegisteredBy, eventTypeIds, cancelledVisibleTo, draftsLimitedTo, eventIds, tag);
    }

    /**
     * Returns a new filter identical to this one but restricted to events where the given
     * member has a registration. Null clears the restriction.
     */
    public EventFilter withRegisteredBy(MemberId memberId) {
        return new EventFilter(statuses, organizer, dateFrom, dateTo, fulltextQuery, memberId, coordinator, deadlineWithin, deadlineFrom, deadlineTo, notRegisteredBy, eventTypeIds, cancelledVisibleTo, draftsLimitedTo, eventIds, tag);
    }

    /**
     * Returns a new filter identical to this one but restricted to events where the given
     * member is the coordinator. Null clears the restriction.
     */
    public EventFilter withCoordinator(MemberId memberId) {
        return new EventFilter(statuses, organizer, dateFrom, dateTo, fulltextQuery, registeredBy, memberId, deadlineWithin, deadlineFrom, deadlineTo, notRegisteredBy, eventTypeIds, cancelledVisibleTo, draftsLimitedTo, eventIds, tag);
    }

    /**
     * Returns a new filter requesting events whose nearest future registration deadline falls within
     * the given period from today. The period is relative; {@link #withDeadlineRange(LocalDate, LocalDate)}
     * is the absolute form that repositories evaluate. Null clears the request.
     */
    public EventFilter withDeadlineWithin(Period period) {
        return new EventFilter(statuses, organizer, dateFrom, dateTo, fulltextQuery, registeredBy, coordinator, period, deadlineFrom, deadlineTo, notRegisteredBy, eventTypeIds, cancelledVisibleTo, draftsLimitedTo, eventIds, tag);
    }

    /**
     * Returns a new filter restricted to events whose nearest future registration deadline
     * falls within [from, to], both inclusive. Uses {@link RegistrationDeadlines#nextRelevant(LocalDate)}
     * semantics with {@code from} as today: picks the first deadline strictly after {@code from},
     * or the last deadline when all are past. Null bounds clear the restriction.
     */
    public EventFilter withDeadlineRange(LocalDate from, LocalDate to) {
        Assert.isTrue((from == null) == (to == null), "Deadline range needs both bounds or neither");
        return new EventFilter(statuses, organizer, dateFrom, dateTo, fulltextQuery, registeredBy, coordinator, deadlineWithin, from, to, notRegisteredBy, eventTypeIds, cancelledVisibleTo, draftsLimitedTo, eventIds, tag);
    }

    /**
     * Resolves the relative {@code deadlineWithin} request against the given day into the absolute
     * deadline range, leaving the filter unchanged when no such request is present.
     */
    public EventFilter resolveDeadlineWithin(LocalDate today) {
        if (deadlineWithin == null) {
            return this;
        }
        return withDeadlineWithin(null).withDeadlineRange(today, today.plus(deadlineWithin));
    }

    /**
     * Returns a new filter restricted to events where the given member does NOT have a registration.
     * Complements {@link #withRegisteredBy(MemberId)}.
     * Null clears the restriction.
     */
    public EventFilter withNotRegisteredBy(MemberId memberId) {
        return new EventFilter(statuses, organizer, dateFrom, dateTo, fulltextQuery, registeredBy, coordinator, deadlineWithin, deadlineFrom, deadlineTo, memberId, eventTypeIds, cancelledVisibleTo, draftsLimitedTo, eventIds, tag);
    }

    /**
     * Returns a new filter restricted to events whose event_type_id is in the given list.
     * An empty list clears the restriction (no filter applied).
     */
    public EventFilter withEventTypeIds(List<EventTypeId> ids) {
        return new EventFilter(statuses, organizer, dateFrom, dateTo, fulltextQuery, registeredBy, coordinator, deadlineWithin, deadlineFrom, deadlineTo, notRegisteredBy, ids, cancelledVisibleTo, draftsLimitedTo, eventIds, tag);
    }

    /**
     * Returns a new filter restricted to CANCELLED events visible to the given member — i.e.
     * a CANCELLED event matches only when the member is registered for it, while every other
     * status is unaffected. Null clears the restriction (cancelled events unrestricted).
     */
    public EventFilter withCancelledVisibleTo(MemberId memberId) {
        return new EventFilter(statuses, organizer, dateFrom, dateTo, fulltextQuery, registeredBy, coordinator, deadlineWithin, deadlineFrom, deadlineTo, notRegisteredBy, eventTypeIds, memberId, draftsLimitedTo, eventIds, tag);
    }

    /**
     * Returns a new filter restricted so that a DRAFT event matches only when its id is in the given set,
     * while every other status is unaffected. Null clears the restriction (DRAFT unrestricted); an empty
     * set hides every DRAFT event.
     */
    public EventFilter withDraftsLimitedTo(Set<EventId> eventIds) {
        return new EventFilter(statuses, organizer, dateFrom, dateTo, fulltextQuery, registeredBy, coordinator, deadlineWithin, deadlineFrom, deadlineTo, notRegisteredBy, eventTypeIds, cancelledVisibleTo, eventIds, this.eventIds, tag);
    }

    /**
     * Filter for ACTIVE events whose event date is strictly before {@code date}.
     * Equivalent to: {@code status = 'ACTIVE' AND event_date < date}.
     * The inclusive {@code dateTo} is set to {@code date.minusDays(1)} to preserve
     * exclusive-upper-bound semantics that the original SQL query used.
     */
    public static EventFilter activeEventsWithDateBefore(LocalDate date) {
        return byStatus(EventStatus.ACTIVE).withDateRange(null, date.minusDays(1));
    }

    public static EventFilter byOrganizer(String organizer) {
        return all().withOrganizer(organizer);
    }

    public static EventFilter byDateRange(LocalDate from, LocalDate to) {
        return all().withDateRange(from, to);
    }

    /**
     * Returns a new filter identical to this one but with the given date range applied.
     * Either bound may be null (meaning no restriction on that side).
     */
    public EventFilter withDateRange(LocalDate from, LocalDate to) {
        return new EventFilter(statuses, organizer, from, to, fulltextQuery, registeredBy, coordinator, deadlineWithin, deadlineFrom, deadlineTo, notRegisteredBy, eventTypeIds, cancelledVisibleTo, draftsLimitedTo, eventIds, tag);
    }

    /**
     * Returns a new filter restricted to events whose id is in the given set. Null clears the restriction;
     * an empty set matches no event.
     */
    public EventFilter withEventIds(Set<EventId> ids) {
        return new EventFilter(statuses, organizer, dateFrom, dateTo, fulltextQuery, registeredBy, coordinator, deadlineWithin, deadlineFrom, deadlineTo, notRegisteredBy, eventTypeIds, cancelledVisibleTo, draftsLimitedTo, ids, tag);
    }

    /**
     * Returns a new filter restricted to events carrying the given tag. Null clears the restriction.
     * The application service resolves the tag into {@link #eventIds()}; repositories do not read it.
     */
    public EventFilter withTag(TagId tagId) {
        return new EventFilter(statuses, organizer, dateFrom, dateTo, fulltextQuery, registeredBy, coordinator, deadlineWithin, deadlineFrom, deadlineTo, notRegisteredBy, eventTypeIds, cancelledVisibleTo, draftsLimitedTo, eventIds, tagId);
    }

    /**
     * Returns a new filter identical to this one but allowing only the given statuses. Null allows all
     * statuses; an empty set matches no event.
     */
    public EventFilter withStatuses(Set<EventStatus> allowed) {
        return new EventFilter(allowed, organizer, dateFrom, dateTo, fulltextQuery, registeredBy, coordinator, deadlineWithin, deadlineFrom, deadlineTo, notRegisteredBy, eventTypeIds, cancelledVisibleTo, draftsLimitedTo, eventIds, tag);
    }

    private static EnumSet<EventStatus> copyOf(Set<EventStatus> statuses) {
        EnumSet<EventStatus> copy = EnumSet.noneOf(EventStatus.class);
        copy.addAll(statuses);
        return copy;
    }
}
