package com.klabis.events.application;

import com.klabis.common.text.CzechCollation;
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

import java.time.Clock;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;

@Component
@Transactional(readOnly = true)
public class AttendanceOverviewQuery {

    private static final Comparator<String> CZECH = CzechCollation.comparator();
    private static final Comparator<Row> BY_NAME = Comparator.comparing(Row::lastName, CZECH)
            .thenComparing(Row::firstName, CZECH);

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
        LAST_NAME("lastName"),
        FIRST_NAME("firstName"),
        REGISTRATION_NUMBER("registrationNumber"),
        ATTENDED("attended"),
        EXCUSED("excused"),
        ABSENT("absent");

        private final String wireName;

        Column(String wireName) {
            this.wireName = wireName;
        }

        public static Optional<Column> fromWire(String wireName) {
            return Arrays.stream(values()).filter(column -> column.wireName.equals(wireName)).findFirst();
        }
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
    }

    public record Result(int year, List<Row> rows) {
    }

    public record Row(MemberId memberId, String firstName, String lastName, String registrationNumber,
                      int attended, int excused, int absent) {
    }

    public Result forYear(Criteria criteria) {
        LocalDate today = LocalDate.now(clock);
        int year = criteria.year() != null ? criteria.year() : today.getYear();
        LocalDate from = LocalDate.of(year, 1, 1);
        LocalDate to = LocalDate.of(year, 12, 31);
        LocalDate countedUntil = to.isAfter(today) ? today : to;

        EventFilter eventFilter = EventFilter.byDateRange(from, countedUntil);
        if (criteria.eventTypeId() != null) {
            eventFilter = eventFilter.withEventTypeIds(List.of(criteria.eventTypeId()));
        }

        List<Event> counted = eventManagement
                .listEvents(eventFilter, Pageable.unpaged(), DraftVisibility.all(), null)
                .stream()
                .filter(event -> event.getStatus() != EventStatus.CANCELLED)
                .toList();

        Map<MemberId, Counts> counts = new HashMap<>();
        counted.forEach(event -> event.getRegistrations().stream()
                .map(EventRegistration::memberId)
                .forEach(memberId -> counts.computeIfAbsent(memberId, id -> new Counts())
                        .add(event.participationOf(memberId))));

        Predicate<MemberId> inScope = criteria.trainingGroupId() == null
                ? memberId -> true
                : trainingGroupOfMembers.traineesOf(criteria.trainingGroupId())::contains;

        Map<MemberId, MemberDto> overviewMembers = new HashMap<>(members.findActiveBetween(from, to));
        Set<MemberId> registeredOutsideActive = counts.keySet().stream()
                .filter(memberId -> !overviewMembers.containsKey(memberId))
                .filter(inScope)
                .collect(Collectors.toSet());
        if (!registeredOutsideActive.isEmpty()) {
            overviewMembers.putAll(members.findByIds(registeredOutsideActive));
        }

        List<Row> rows = overviewMembers.entrySet().stream()
                .filter(entry -> inScope.test(entry.getKey()))
                .map(entry -> row(entry.getKey(), entry.getValue(), counts.getOrDefault(entry.getKey(), new Counts())))
                .sorted(comparatorOf(criteria.order()))
                .toList();
        return new Result(year, rows);
    }

    private static Comparator<Row> comparatorOf(@Nullable Order order) {
        if (order == null) {
            return BY_NAME;
        }
        Comparator<Row> byColumn = switch (order.column()) {
            case LAST_NAME -> BY_NAME;
            case FIRST_NAME -> Comparator.comparing(Row::firstName, CZECH).thenComparing(Row::lastName, CZECH);
            case REGISTRATION_NUMBER -> Comparator.comparing(Row::registrationNumber, CZECH);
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
