package com.klabis.events.application;

import com.klabis.events.EventTypeId;
import com.klabis.events.domain.Event;
import com.klabis.events.domain.EventFilter;
import com.klabis.events.domain.EventRegistration;
import com.klabis.events.domain.EventStatus;
import com.klabis.events.domain.ParticipationState;
import com.klabis.groups.traininggroup.TrainingGroupId;
import com.klabis.groups.traininggroup.application.TrainingGroupOfMembers;
import com.klabis.members.MemberDto;
import com.klabis.members.MemberId;
import com.klabis.members.Members;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.text.Collator;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Component
@Transactional(readOnly = true)
public class AttendanceOverviewQuery {

    private static final Collator CZECH_COLLATOR = Collator.getInstance(Locale.of("cs", "CZ"));
    private static final Comparator<Row> BY_NAME = Comparator.comparing(Row::lastName, CZECH_COLLATOR)
            .thenComparing(Row::firstName, CZECH_COLLATOR);

    private final EventManagementPort eventManagement;
    private final Members members;
    private final TrainingGroupOfMembers trainingGroupOfMembers;
    private final Clock clock;

    AttendanceOverviewQuery(EventManagementPort eventManagement, Members members,
                            TrainingGroupOfMembers trainingGroupOfMembers, Clock clock) {
        this.eventManagement = eventManagement;
        this.members = members;
        this.trainingGroupOfMembers = trainingGroupOfMembers;
        this.clock = clock;
    }

    public enum Column {
        LAST_NAME, FIRST_NAME, REGISTRATION_NUMBER, ATTENDED, EXCUSED, ABSENT
    }

    public record Order(Column column, boolean descending) {
    }

    /**
     * @param year            calendar year to count, the current one when {@code null}
     * @param eventTypeId     count only events of this type when set
     * @param trainingGroupId list only current trainees of this group when set
     * @param order           ordering by name when {@code null}
     */
    public record Criteria(@Nullable Integer year, @Nullable EventTypeId eventTypeId,
                           @Nullable TrainingGroupId trainingGroupId, @Nullable Order order) {

        public static Criteria forYear(@Nullable Integer year) {
            return new Criteria(year, null, null, null);
        }
    }

    public record Row(MemberId memberId, String firstName, String lastName, String registrationNumber,
                      int attended, int excused, int absent) {
    }

    public List<Row> forYear(Criteria criteria) {
        LocalDate today = LocalDate.now(clock);
        int year = criteria.year() != null ? criteria.year() : today.getYear();
        LocalDate from = LocalDate.of(year, 1, 1);
        LocalDate to = LocalDate.of(year, 12, 31);

        EventFilter eventFilter = EventFilter.byDateRange(from, to);
        if (criteria.eventTypeId() != null) {
            eventFilter = eventFilter.withEventTypeIds(List.of(criteria.eventTypeId()));
        }

        List<Event> counted = eventManagement
                .listEvents(eventFilter, Pageable.unpaged(), DraftVisibility.all(), null)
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

        Set<MemberId> trainees = criteria.trainingGroupId() == null
                ? null
                : trainingGroupOfMembers.traineesOf(criteria.trainingGroupId());

        return overviewMembers.entrySet().stream()
                .filter(entry -> trainees == null || trainees.contains(entry.getKey()))
                .map(entry -> row(entry.getKey(), entry.getValue(), counts.getOrDefault(entry.getKey(), new Counts())))
                .sorted(comparatorOf(criteria.order()))
                .toList();
    }

    private static Comparator<Row> comparatorOf(@Nullable Order order) {
        if (order == null) {
            return BY_NAME;
        }
        Comparator<Row> byColumn = switch (order.column()) {
            case LAST_NAME -> BY_NAME;
            case FIRST_NAME -> Comparator.comparing(Row::firstName, CZECH_COLLATOR).thenComparing(Row::lastName, CZECH_COLLATOR);
            case REGISTRATION_NUMBER -> Comparator.comparing(Row::registrationNumber, CZECH_COLLATOR);
            case ATTENDED -> Comparator.comparingInt(Row::attended);
            case EXCUSED -> Comparator.comparingInt(Row::excused);
            case ABSENT -> Comparator.comparingInt(Row::absent);
        };
        return (order.descending() ? byColumn.reversed() : byColumn).thenComparing(BY_NAME);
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
