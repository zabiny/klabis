package com.klabis.events.application;

import com.klabis.events.EventTestDataBuilder;
import com.klabis.events.domain.Event;
import com.klabis.events.domain.EventFilter;
import com.klabis.events.domain.ExcuseReason;
import com.klabis.events.domain.SiCardNumber;
import com.klabis.members.MemberDto;
import com.klabis.members.MemberId;
import com.klabis.members.Members;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.klabis.events.EventTestDataBuilder.aRegistration;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("AttendanceOverviewQuery")
class AttendanceOverviewQueryTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-06-15T10:00:00Z"), ZoneOffset.UTC);
    private static final SiCardNumber SI = SiCardNumber.of("1111");

    @Mock
    private EventManagementPort eventManagement;

    @Mock
    private Members members;

    private AttendanceOverviewQuery query;

    private final MemberId m = new MemberId(UUID.randomUUID());
    private final MemberId n = new MemberId(UUID.randomUUID());

    @BeforeEach
    void setUp() {
        query = new AttendanceOverviewQuery(eventManagement, members, CLOCK);
    }

    private static MemberDto dto(MemberId id, String firstName, String lastName, String registrationNumber) {
        return new MemberDto(id.value(), firstName, lastName, null, registrationNumber, LocalDateTime.now(), null);
    }

    private static EventTestDataBuilder eventOn(String date, MemberId... registered) {
        LocalDate eventDate = LocalDate.parse(date);
        EventTestDataBuilder builder = EventTestDataBuilder.anEvent()
                .withDate(eventDate)
                .withRegistrationDeadline(eventDate.minusDays(10));
        for (MemberId member : registered) {
            builder.addRegistration(aRegistration(member, SI));
        }
        return builder;
    }

    private void eventsOfYear(Event... events) {
        when(eventManagement.listEvents(any(EventFilter.class), eq(Pageable.unpaged()), any(), any()))
                .thenReturn(new PageImpl<>(List.of(events)));
    }

    private void activeMembers(MemberDto... active) {
        when(members.findActiveBetween(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 31)))
                .thenReturn(java.util.Arrays.stream(active)
                        .collect(java.util.stream.Collectors.toMap(a -> new MemberId(a.memberId()), a -> a)));
    }

    private AttendanceOverviewQuery.Row rowOf(List<AttendanceOverviewQuery.Row> rows, MemberId id) {
        return rows.stream().filter(row -> row.memberId().equals(id)).findFirst().orElseThrow();
    }

    @Test
    @DisplayName("counts attended, excused and absent events of a member in the year")
    void countsFourEventExample() {
        Event checkedIn = eventOn("2026-02-01", m).buildPublished();
        checkedIn.markPresence(m, true, LocalDate.of(2026, 2, 1));
        Event uncheckedOnUsedRollCall = eventOn("2026-03-01", m, n).buildPublished();
        uncheckedOnUsedRollCall.markPresence(n, true, LocalDate.of(2026, 3, 1));
        Event excused = eventOn("2026-04-01", m).buildPublished();
        excused.excuseRegistration(m, ExcuseReason.of("Nemoc"), LocalDate.of(2026, 4, 1));
        Event rollCallNotUsed = eventOn("2026-05-01", m).buildPublished();
        eventsOfYear(checkedIn, uncheckedOnUsedRollCall, excused, rollCallNotUsed);
        activeMembers(dto(m, "Jan", "Novák", "ZBM0001"), dto(n, "Eva", "Adamová", "ZBM0002"));

        AttendanceOverviewQuery.Row row = rowOf(query.forYear(new AttendanceOverviewQuery.Criteria(2026)), m);

        assertThat(row).isEqualTo(new AttendanceOverviewQuery.Row(m, "Jan", "Novák", "ZBM0001", 2, 1, 1));
    }

    @Test
    @DisplayName("lists an active member without participation with zero counts")
    void zeroRow() {
        eventsOfYear(eventOn("2026-02-01", m).buildPublished());
        activeMembers(dto(m, "Jan", "Novák", "ZBM0001"), dto(n, "Eva", "Adamová", "ZBM0002"));

        List<AttendanceOverviewQuery.Row> rows = query.forYear(new AttendanceOverviewQuery.Criteria(2026));

        assertThat(rowOf(rows, n)).isEqualTo(new AttendanceOverviewQuery.Row(n, "Eva", "Adamová", "ZBM0002", 0, 0, 0));
    }

    @Test
    @DisplayName("does not count events after today or cancelled events")
    void ignoresFutureAndCancelledEvents() {
        Event future = eventOn("2026-09-01", m).buildPublished();
        Event cancelled = eventOn("2026-03-01", m).buildCancelled();
        eventsOfYear(future, cancelled);
        activeMembers(dto(m, "Jan", "Novák", "ZBM0001"));

        List<AttendanceOverviewQuery.Row> rows = query.forYear(new AttendanceOverviewQuery.Criteria(2026));

        assertThat(rowOf(rows, m)).isEqualTo(new AttendanceOverviewQuery.Row(m, "Jan", "Novák", "ZBM0001", 0, 0, 0));
    }

    @Test
    @DisplayName("counts an event held today")
    void countsEventHeldToday() {
        eventsOfYear(eventOn("2026-06-15", m).buildPublished());
        activeMembers(dto(m, "Jan", "Novák", "ZBM0001"));

        assertThat(rowOf(query.forYear(new AttendanceOverviewQuery.Criteria(2026)), m).attended()).isEqualTo(1);
    }

    @Test
    @DisplayName("adds a member with a counted registration who is not among the active members")
    void addsRegisteredMemberOutsideActive() {
        eventsOfYear(eventOn("2026-02-01", m).buildPublished());
        activeMembers();
        when(members.findByIds(any())).thenAnswer(invocation -> {
            Collection<MemberId> ids = invocation.getArgument(0);
            assertThat(ids).containsExactly(m);
            return Map.of(m, dto(m, "Jan", "Novák", "ZBM0001"));
        });

        List<AttendanceOverviewQuery.Row> rows = query.forYear(new AttendanceOverviewQuery.Criteria(2026));

        assertThat(rows).containsExactly(new AttendanceOverviewQuery.Row(m, "Jan", "Novák", "ZBM0001", 1, 0, 0));
    }

    @Test
    @DisplayName("defaults to the current year")
    void defaultsToCurrentYear() {
        eventsOfYear(eventOn("2026-02-01", m).buildPublished());
        activeMembers(dto(m, "Jan", "Novák", "ZBM0001"));

        List<AttendanceOverviewQuery.Row> rows = query.forYear(new AttendanceOverviewQuery.Criteria(null));

        assertThat(rowOf(rows, m).attended()).isEqualTo(1);
    }

    @Test
    @DisplayName("orders rows by name")
    void ordersByName() {
        eventsOfYear();
        activeMembers(dto(m, "Jan", "Novák", "ZBM0001"), dto(n, "Eva", "Adamová", "ZBM0002"));

        assertThat(query.forYear(new AttendanceOverviewQuery.Criteria(2026)))
                .extracting(AttendanceOverviewQuery.Row::lastName)
                .containsExactly("Adamová", "Novák");
    }
}
