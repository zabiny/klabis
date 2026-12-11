package com.klabis.events.application;

import com.klabis.events.domain.Event;
import com.klabis.events.domain.EventFilter;
import com.klabis.events.domain.EventRegistration;
import com.klabis.events.domain.EventStatus;
import com.klabis.events.domain.ParticipationState;
import com.klabis.members.MemberDto;
import com.klabis.members.MemberId;
import com.klabis.members.Members;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Component
@Transactional(readOnly = true)
public class AttendanceOverviewQuery {

    private static final Comparator<Row> BY_NAME = NameOrdering.byName(Row::lastName, Row::firstName);

    private final EventManagementPort eventManagement;
    private final Members members;
    private final Clock clock;

    AttendanceOverviewQuery(EventManagementPort eventManagement, Members members, Clock clock) {
        this.eventManagement = eventManagement;
        this.members = members;
        this.clock = clock;
    }

    /**
     * @param year calendar year to count, the current one when {@code null}
     */
    public record Criteria(@Nullable Integer year) {
    }

    public record Row(MemberId memberId, String firstName, String lastName, String registrationNumber,
                      int attended, int excused, int absent) {
    }

    public List<Row> forYear(Criteria criteria) {
        LocalDate today = LocalDate.now(clock);
        int year = criteria.year() != null ? criteria.year() : today.getYear();
        LocalDate from = LocalDate.of(year, 1, 1);
        LocalDate to = LocalDate.of(year, 12, 31);

        List<Event> counted = eventManagement
                .listEvents(EventFilter.byDateRange(from, to), Pageable.unpaged(), DraftVisibility.all(), null)
                .stream()
                .filter(event -> event.getStatus() != EventStatus.CANCELLED && !event.getEventDate().isAfter(today))
                .toList();

        Map<MemberId, Counts> counts = new HashMap<>();
        counted.forEach(event -> event.getRegistrations().stream()
                .map(EventRegistration::memberId)
                .forEach(memberId -> counts.computeIfAbsent(memberId, id -> new Counts())
                        .add(event.participationOf(memberId))));

        Map<MemberId, MemberDto> overviewMembers = new HashMap<>(members.findActiveBetween(from, to));
        Set<MemberId> missing = new HashSet<>(counts.keySet());
        missing.removeAll(overviewMembers.keySet());
        if (!missing.isEmpty()) {
            overviewMembers.putAll(members.findByIds(missing));
        }

        return overviewMembers.entrySet().stream()
                .map(entry -> row(entry.getKey(), entry.getValue(), counts.getOrDefault(entry.getKey(), new Counts())))
                .sorted(BY_NAME)
                .toList();
    }

    private static Row row(MemberId memberId, MemberDto member, Counts counts) {
        return new Row(memberId, member.firstName(), member.lastName(), member.registrationNumber(),
                counts.attended, counts.excused, counts.absent);
    }

    private static final class Counts {
        private int attended;
        private int excused;
        private int absent;

        void add(ParticipationState state) {
            switch (state) {
                case PRESENT, ATTENDED_UNRECORDED -> attended++;
                case EXCUSED -> excused++;
                case ABSENT -> absent++;
            }
        }
    }
}
