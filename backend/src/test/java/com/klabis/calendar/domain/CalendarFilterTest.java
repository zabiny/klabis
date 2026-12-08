package com.klabis.calendar.domain;

import com.klabis.calendar.CalendarItemId;
import com.klabis.calendar.CalendarItemTestDataBuilder;
import com.klabis.events.EventId;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.EnumSet;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

import static com.klabis.calendar.domain.CalendarSection.MY_GROUPS;
import static com.klabis.calendar.domain.CalendarSection.MY_SCHEDULE;
import static com.klabis.calendar.domain.CalendarSection.OTHER;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("CalendarFilter")
class CalendarFilterTest {

    private static final LocalDate FROM = LocalDate.of(2026, 6, 1);
    private static final LocalDate TO = LocalDate.of(2026, 6, 30);
    private static final LocalDate DAY = LocalDate.of(2026, 6, 15);

    private final EventId registered = new EventId(UUID.randomUUID());
    private final EventId tagged = new EventId(UUID.randomUUID());
    private final EventId registeredAndTagged = new EventId(UUID.randomUUID());
    private final EventId unrelated = new EventId(UUID.randomUUID());
    private final CalendarItemId taggedManualId = CalendarItemId.generate();

    private CalendarFilter filter(Set<CalendarSection> sections) {
        return CalendarFilterBuilder.builder()
                .startDate(FROM)
                .endDate(TO)
                .sections(sections)
                .myScheduleEventIds(Set.of(registered, registeredAndTagged))
                .myGroupEventIds(Set.of(tagged, registeredAndTagged))
                .myGroupItemIds(Set.of(taggedManualId))
                .build();
    }

    private EventCalendarItem eventDate(EventId event) {
        return CalendarItemTestDataBuilder.aCalendarItem().withStartDate(DAY).withEndDate(DAY)
                .buildEventLinked(event.value());
    }

    private EventCalendarItem deadline(EventId event) {
        return CalendarItemTestDataBuilder.aCalendarItem().withStartDate(DAY).withEndDate(DAY)
                .buildRegistrationDeadlineLinked(event.value());
    }

    private ManualCalendarItem taggedManual() {
        return CalendarItemTestDataBuilder.aCalendarItemWithId(taggedManualId)
                .withStartDate(DAY).withEndDate(DAY).buildManual();
    }

    private ManualCalendarItem untaggedManual() {
        return CalendarItemTestDataBuilder.aCalendarItem().withStartDate(DAY).withEndDate(DAY).buildManual();
    }

    @Nested
    @DisplayName("date range")
    class DateRange {

        @Test
        @DisplayName("matches items intersecting the range, including those spanning its boundary")
        void matchesIntersectingItems() {
            CalendarFilter all = CalendarFilter.dateRange(FROM, TO);

            assertThat(all.test(item(LocalDate.of(2026, 5, 30), LocalDate.of(2026, 6, 1)))).isTrue();
            assertThat(all.test(item(LocalDate.of(2026, 6, 30), LocalDate.of(2026, 7, 2)))).isTrue();
            assertThat(all.test(item(LocalDate.of(2026, 5, 1), LocalDate.of(2026, 5, 31)))).isFalse();
            assertThat(all.test(item(LocalDate.of(2026, 7, 1), LocalDate.of(2026, 7, 1)))).isFalse();
        }

        @Test
        @DisplayName("rejects an end before the start")
        void rejectsInvertedRange() {
            assertThatThrownBy(() -> CalendarFilter.dateRange(TO, FROM)).isInstanceOf(IllegalArgumentException.class);
        }

        private CalendarItem item(LocalDate start, LocalDate end) {
            return CalendarItemTestDataBuilder.aCalendarItem().withStartDate(start).withEndDate(end).buildManual();
        }
    }

    @Nested
    @DisplayName("all sections checked")
    class AllSections {

        @Test
        @DisplayName("matches every item of the range whatever its relation to the viewer")
        void matchesEverything() {
            CalendarFilter filter = CalendarFilter.dateRange(FROM, TO);

            assertThat(filter.test(eventDate(unrelated))).isTrue();
            assertThat(filter.test(deadline(unrelated))).isTrue();
            assertThat(filter.test(untaggedManual())).isTrue();
        }
    }

    @Nested
    @DisplayName("only Můj rozvrh")
    class OnlyMySchedule {

        private final CalendarFilter filter = filter(EnumSet.of(MY_SCHEDULE));

        @Test
        @DisplayName("matches the event-date item of a registered or coordinated event")
        void matchesEventDateOfScheduledEvent() {
            assertThat(filter.test(eventDate(registered))).isTrue();
        }

        @Test
        @DisplayName("hides events without involvement, deadline items and manual items")
        void hidesTheRest() {
            assertThat(filter.test(eventDate(unrelated))).isFalse();
            assertThat(filter.test(eventDate(tagged))).isFalse();
            assertThat(filter.test(deadline(registered))).isFalse();
            assertThat(filter.test(deadline(unrelated))).isFalse();
            assertThat(filter.test(untaggedManual())).isFalse();
            assertThat(filter.test(taggedManual())).isFalse();
        }
    }

    @Nested
    @DisplayName("only Moje skupiny")
    class OnlyMyGroups {

        private final CalendarFilter filter = filter(EnumSet.of(MY_GROUPS));

        @Test
        @DisplayName("matches the event-date and the deadline item of a tagged event")
        void matchesTaggedEventItems() {
            assertThat(filter.test(eventDate(tagged))).isTrue();
            assertThat(filter.test(deadline(tagged))).isTrue();
        }

        @Test
        @DisplayName("matches a tagged manual item")
        void matchesTaggedManualItem() {
            assertThat(filter.test(taggedManual())).isTrue();
        }

        @Test
        @DisplayName("hides untagged events, events of other groups and untagged manual items")
        void hidesTheRest() {
            assertThat(filter.test(eventDate(unrelated))).isFalse();
            assertThat(filter.test(deadline(unrelated))).isFalse();
            assertThat(filter.test(eventDate(registered))).isFalse();
            assertThat(filter.test(untaggedManual())).isFalse();
        }
    }

    @Nested
    @DisplayName("only Ostatní")
    class OnlyOther {

        private final CalendarFilter filter = filter(EnumSet.of(OTHER));

        @Test
        @DisplayName("matches an unrelated event with its deadline and an untagged manual item")
        void matchesUnrelatedItems() {
            assertThat(filter.test(eventDate(unrelated))).isTrue();
            assertThat(filter.test(deadline(unrelated))).isTrue();
            assertThat(filter.test(untaggedManual())).isTrue();
        }

        @Test
        @DisplayName("matches the deadline of a registered event unless the event is tagged for the viewer's group")
        void matchesDeadlineOfRegisteredEventUnlessTagged() {
            assertThat(filter.test(deadline(registered))).isTrue();
            assertThat(filter.test(deadline(registeredAndTagged))).isFalse();
        }

        @Test
        @DisplayName("hides event-date items of registered and tagged events and tagged manual items")
        void hidesCoveredItems() {
            assertThat(filter.test(eventDate(registered))).isFalse();
            assertThat(filter.test(eventDate(tagged))).isFalse();
            assertThat(filter.test(deadline(tagged))).isFalse();
            assertThat(filter.test(taggedManual())).isFalse();
        }
    }

    @Nested
    @DisplayName("combined sections")
    class Combined {

        @Test
        @DisplayName("Můj rozvrh and Moje skupiny add up and leave Ostatní out")
        void addsUpCheckedSections() {
            CalendarFilter filter = filter(EnumSet.of(MY_SCHEDULE, MY_GROUPS));

            assertThat(filter.test(eventDate(registered))).isTrue();
            assertThat(filter.test(eventDate(tagged))).isTrue();
            assertThat(filter.test(eventDate(registeredAndTagged))).isTrue();
            assertThat(filter.test(eventDate(unrelated))).isFalse();
        }

        @Test
        @DisplayName("an item covered by two checked sections matches once")
        void itemInTwoSectionsIsOneMatch() {
            CalendarFilter filter = filter(EnumSet.of(MY_SCHEDULE, MY_GROUPS));
            EventCalendarItem both = eventDate(registeredAndTagged);

            assertThat(Stream.of(both).filter(filter).toList()).containsExactly(both);
        }

        @Test
        @DisplayName("Ostatní with Můj rozvrh shows everything except tagged items that are not scheduled")
        void otherWithMySchedule() {
            CalendarFilter filter = filter(EnumSet.of(MY_SCHEDULE, OTHER));

            assertThat(filter.test(eventDate(registered))).isTrue();
            assertThat(filter.test(deadline(registered))).isTrue();
            assertThat(filter.test(eventDate(unrelated))).isTrue();
            assertThat(filter.test(eventDate(tagged))).isFalse();
            assertThat(filter.test(taggedManual())).isFalse();
        }
    }

    @Test
    @DisplayName("no section checked matches nothing")
    void noSectionMatchesNothing() {
        CalendarFilter filter = filter(Set.of());

        assertThat(filter.test(eventDate(registered))).isFalse();
        assertThat(filter.test(eventDate(unrelated))).isFalse();
        assertThat(filter.test(untaggedManual())).isFalse();
    }
}
