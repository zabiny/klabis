package com.klabis.events.domain;

import com.klabis.events.EventId;
import com.klabis.members.MemberId;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.Period;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("EventFilter")
class EventFilterTest {

    @Nested
    @DisplayName("statuses normalization")
    class StatusesNormalizationTests {

        @Test
        @DisplayName("all() allows all statuses")
        void noneAllowsAllStatuses() {
            assertThat(EventFilter.all().statuses()).containsExactlyInAnyOrder(EventStatus.values());
        }

        @Test
        @DisplayName("null statuses in canonical constructor mean all statuses")
        void nullMeansAllStatuses() {
            EventFilter filter = EventFilter.all();
            assertThat(filter.statuses()).containsExactlyInAnyOrder(EventStatus.values());
        }

        @Test
        @DisplayName("explicitly empty statuses stay empty")
        void emptyStaysEmpty() {
            EventFilter filter = new EventFilter(java.util.Set.of(), null, null, null, null, null, null, null, null, null, null, null, null, null, null, null);
            assertThat(filter.statuses()).isEmpty();
        }

        @Test
        @DisplayName("statuses are immutable")
        void statusesAreImmutable() {
            EventFilter filter = EventFilter.all();
            assertThatThrownBy(() -> filter.statuses().remove(EventStatus.DRAFT))
                    .isInstanceOf(UnsupportedOperationException.class);
        }
    }

    @Nested
    @DisplayName("excludesStatus()")
    class ExcludesStatusTests {

        @Test
        @DisplayName("returns true when filter has explicit statuses not including DRAFT")
        void returnsTrueWhenStatusNotInExplicitSet() {
            assertThat(EventFilter.byStatus(EventStatus.ACTIVE, EventStatus.FINISHED).excludesStatus(EventStatus.DRAFT)).isTrue();
        }

        @Test
        @DisplayName("returns true for byNotHavingStatus filter")
        void returnsTrueForByNotHavingStatusFilter() {
            assertThat(EventFilter.byNotHavingStatus(EventStatus.DRAFT).excludesStatus(EventStatus.DRAFT)).isTrue();
        }

        @Test
        @DisplayName("returns false for none-filter (all statuses allowed)")
        void returnsFalseForNoneFilter() {
            assertThat(EventFilter.all().excludesStatus(EventStatus.DRAFT)).isFalse();
        }

        @Test
        @DisplayName("returns true for a filter with empty statuses")
        void returnsTrueForEmptyStatuses() {
            assertThat(EventFilter.byStatus().excludesStatus(EventStatus.DRAFT)).isTrue();
        }

        @Test
        @DisplayName("returns false when filter explicitly includes that status")
        void returnsFalseWhenStatusInSet() {
            assertThat(EventFilter.byStatus(EventStatus.DRAFT).excludesStatus(EventStatus.DRAFT)).isFalse();
        }
    }

    @Nested
    @DisplayName("activeEventsWithDateBefore()")
    class ActiveEventsWithDateBeforeTests {

        @Test
        @DisplayName("statuses contains only ACTIVE")
        void statusesContainsOnlyActive() {
            EventFilter filter = EventFilter.activeEventsWithDateBefore(java.time.LocalDate.of(2026, 5, 10));
            assertThat(filter.statuses()).containsExactly(EventStatus.ACTIVE);
        }

        @Test
        @DisplayName("dateTo is date minus one day — preserving exclusive-upper-bound semantics")
        void dateToIsOneDayBeforeDate() {
            EventFilter filter = EventFilter.activeEventsWithDateBefore(java.time.LocalDate.of(2026, 5, 10));
            assertThat(filter.dateTo()).isEqualTo(java.time.LocalDate.of(2026, 5, 9));
        }

        @Test
        @DisplayName("dateFrom and organizer are null — no restriction on those dimensions")
        void dateFromAndOrganizerAreNull() {
            EventFilter filter = EventFilter.activeEventsWithDateBefore(java.time.LocalDate.of(2026, 5, 10));
            assertThat(filter.dateFrom()).isNull();
            assertThat(filter.organizer()).isNull();
        }
    }

    @Nested
    @DisplayName("withFulltext()")
    class WithFulltextTests {

        @Test
        @DisplayName("stores the trimmed query")
        void storesTrimmedQuery() {
            EventFilter filter = EventFilter.all().withFulltext("  jihlava  ");
            assertThat(filter.fulltextQuery()).isEqualTo("jihlava");
        }

        @Test
        @DisplayName("stores null when query is blank after trim")
        void storesNullForBlankQuery() {
            EventFilter filter = EventFilter.all().withFulltext("   ");
            assertThat(filter.fulltextQuery()).isNull();
        }

        @Test
        @DisplayName("stores null when called with null")
        void storesNullForNullInput() {
            EventFilter filter = EventFilter.all().withFulltext(null);
            assertThat(filter.fulltextQuery()).isNull();
        }

        @Test
        @DisplayName("preserves all other filter dimensions")
        void preservesOtherDimensions() {
            EventFilter base = EventFilter.byOrganizer("OOB");
            EventFilter result = base.withFulltext("jihlava");
            assertThat(result.organizer()).isEqualTo("OOB");
            assertThat(result.statuses()).containsExactlyInAnyOrder(EventStatus.values());
            assertThat(result.dateFrom()).isNull();
            assertThat(result.dateTo()).isNull();
        }

        @Test
        @DisplayName("none-filter has null fulltextQuery by default")
        void noneFilterHasNullFulltextQuery() {
            assertThat(EventFilter.all().fulltextQuery()).isNull();
        }
    }

    @Nested
    @DisplayName("withDeadlineWithin()")
    class WithDeadlineWithinTests {

        @Test
        @DisplayName("stores the period when set")
        void storesPeriod() {
            Period sevenDays = Period.ofDays(7);
            EventFilter filter = EventFilter.all().withDeadlineWithin(sevenDays);
            assertThat(filter.deadlineWithin()).isEqualTo(sevenDays);
        }

        @Test
        @DisplayName("stores null when cleared")
        void storesNullWhenCleared() {
            EventFilter filter = EventFilter.all().withDeadlineWithin(Period.ofDays(7)).withDeadlineWithin(null);
            assertThat(filter.deadlineWithin()).isNull();
        }

        @Test
        @DisplayName("preserves all other filter dimensions")
        void preservesOtherDimensions() {
            EventFilter base = EventFilter.byStatus(EventStatus.ACTIVE).withOrganizer("OOB");
            EventFilter result = base.withDeadlineWithin(Period.ofDays(7));
            assertThat(result.statuses()).containsExactly(EventStatus.ACTIVE);
            assertThat(result.organizer()).isEqualTo("OOB");
            assertThat(result.notRegisteredBy()).isNull();
        }

        @Test
        @DisplayName("withDeadlineRange rejects a single bound")
        void rangeRejectsSingleBound() {
            LocalDate day = LocalDate.of(2026, 12, 12);
            assertThatThrownBy(() -> EventFilter.all().withDeadlineRange(day, null))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> EventFilter.all().withDeadlineRange(null, day))
                    .isInstanceOf(IllegalArgumentException.class);
        }

        @Test
        @DisplayName("none-filter has null deadlineWithin by default")
        void noneFilterHasNullDeadlineWithin() {
            assertThat(EventFilter.all().deadlineWithin()).isNull();
        }

        @Test
        @DisplayName("resolves the period against the given day into an absolute range")
        void resolvesPeriodIntoRange() {
            LocalDate today = LocalDate.of(2026, 12, 12);
            EventFilter result = EventFilter.all().withDeadlineWithin(Period.ofDays(7)).resolveDeadlineWithin(today);
            assertThat(result.deadlineWithin()).isNull();
            assertThat(result.deadlineFrom()).isEqualTo(today);
            assertThat(result.deadlineTo()).isEqualTo(today.plusDays(7));
        }

        @Test
        @DisplayName("leaves a filter without a period unchanged")
        void resolveWithoutPeriodIsNoOp() {
            EventFilter filter = EventFilter.all();
            assertThat(filter.resolveDeadlineWithin(LocalDate.of(2026, 12, 12))).isEqualTo(filter);
        }
    }

    @Nested
    @DisplayName("withNotRegisteredBy()")
    class WithNotRegisteredByTests {

        @Test
        @DisplayName("stores the member ID when set")
        void storesMemberId() {
            MemberId member = new MemberId(UUID.randomUUID());
            EventFilter filter = EventFilter.all().withNotRegisteredBy(member);
            assertThat(filter.notRegisteredBy()).isEqualTo(member);
        }

        @Test
        @DisplayName("stores null when cleared")
        void storesNullWhenCleared() {
            MemberId member = new MemberId(UUID.randomUUID());
            EventFilter filter = EventFilter.all().withNotRegisteredBy(member).withNotRegisteredBy(null);
            assertThat(filter.notRegisteredBy()).isNull();
        }

        @Test
        @DisplayName("preserves all other filter dimensions")
        void preservesOtherDimensions() {
            MemberId member = new MemberId(UUID.randomUUID());
            EventFilter base = EventFilter.byStatus(EventStatus.ACTIVE).withDeadlineWithin(Period.ofDays(7));
            EventFilter result = base.withNotRegisteredBy(member);
            assertThat(result.statuses()).containsExactly(EventStatus.ACTIVE);
            assertThat(result.deadlineWithin()).isEqualTo(Period.ofDays(7));
            assertThat(result.registeredBy()).isNull();
        }

        @Test
        @DisplayName("none-filter has null notRegisteredBy by default")
        void noneFilterHasNullNotRegisteredBy() {
            assertThat(EventFilter.all().notRegisteredBy()).isNull();
        }
    }

    @Nested
    @DisplayName("withExcludedStatus()")
    class WithExcludedStatusTests {

        @Test
        @DisplayName("none-filter becomes byNotHavingStatus when DRAFT is excluded")
        void noneFilterBecomesComplement() {
            EventFilter result = EventFilter.all().withExcludedStatus(EventStatus.DRAFT);
            assertThat(result).isEqualTo(EventFilter.byNotHavingStatus(EventStatus.DRAFT));
        }

        @Test
        @DisplayName("excluding the last remaining status yields empty statuses (matches nothing)")
        void excludingLastStatusYieldsEmpty() {
            EventFilter result = EventFilter.byStatus(EventStatus.DRAFT).withExcludedStatus(EventStatus.DRAFT);
            assertThat(result.statuses()).isEmpty();
        }

        @Test
        @DisplayName("removes DRAFT from a multi-status filter leaving remaining statuses")
        void removesStatusFromMultiStatusFilter() {
            EventFilter result = EventFilter.byStatus(EventStatus.DRAFT, EventStatus.ACTIVE, EventStatus.FINISHED)
                    .withExcludedStatus(EventStatus.DRAFT);
            assertThat(result.statuses()).containsExactlyInAnyOrder(EventStatus.ACTIVE, EventStatus.FINISHED);
        }

        @Test
        @DisplayName("preserves other filter dimensions (organizer, dates) when removing status")
        void preservesOtherDimensions() {
            EventFilter base = EventFilter.byStatus(EventStatus.DRAFT, EventStatus.ACTIVE)
                    .withOrganizer("OOB")
                    .withDateRange(java.time.LocalDate.of(2026, 1, 1), java.time.LocalDate.of(2026, 12, 31));
            EventFilter result = base.withExcludedStatus(EventStatus.DRAFT);
            assertThat(result.organizer()).isEqualTo("OOB");
            assertThat(result.dateFrom()).isEqualTo(java.time.LocalDate.of(2026, 1, 1));
            assertThat(result.dateTo()).isEqualTo(java.time.LocalDate.of(2026, 12, 31));
            assertThat(result.statuses()).containsExactly(EventStatus.ACTIVE);
        }
    }

    @Nested
    @DisplayName("withEventIds()")
    class WithEventIdsTests {

        @Test
        @DisplayName("no restriction is set by default")
        void defaultsToNoRestriction() {
            assertThat(EventFilter.all().eventIds()).isNull();
        }

        @Test
        @DisplayName("an empty id set is kept, not treated as no restriction")
        void keepsEmptyEventIds() {
            assertThat(EventFilter.all().withEventIds(Set.of()).eventIds()).isEmpty();
        }

        @Test
        @DisplayName("null clears the id restriction and other dimensions are preserved")
        void clearsAndPreserves() {
            EventId id = new EventId(UUID.randomUUID());
            EventFilter filter = EventFilter.byOrganizer("OOB").withEventIds(Set.of(id));

            assertThat(filter.eventIds()).containsExactly(id);
            assertThat(filter.organizer()).isEqualTo("OOB");
            assertThat(filter.withEventIds(null).eventIds()).isNull();
        }
    }

    @Nested
    @DisplayName("withTag()")
    class WithTagTests {

        @Test
        @DisplayName("the tag survives other withers and null clears it")
        void keepsTagThroughOtherWithers() {
            com.klabis.common.tagging.TagId tag = new com.klabis.common.tagging.TagId(UUID.randomUUID());
            EventFilter filter = EventFilter.all().withTag(tag).withOrganizer("OOB").withExcludedStatus(EventStatus.DRAFT);

            assertThat(filter.tag()).isEqualTo(tag);
            assertThat(filter.withTag(null).tag()).isNull();
        }
    }

    @Nested
    @DisplayName("withDraftsLimitedTo()")
    class WithDraftsLimitedToTests {

        @Test
        @DisplayName("none-filter leaves DRAFT unrestricted")
        void noneFilterIsUnrestricted() {
            assertThat(EventFilter.all().draftsLimitedTo()).isNull();
        }

        @Test
        @DisplayName("sets the ids and leaves the status set untouched")
        void setsIdsAndLeavesStatusesUntouched() {
            EventId id = new EventId(UUID.randomUUID());
            EventFilter result = EventFilter.byStatus(EventStatus.DRAFT).withDraftsLimitedTo(Set.of(id));
            assertThat(result.draftsLimitedTo()).containsExactly(id);
            assertThat(result.statuses()).containsExactly(EventStatus.DRAFT);
        }

        @Test
        @DisplayName("empty set is kept as empty, not treated as unrestricted")
        void emptySetIsKept() {
            assertThat(EventFilter.all().withDraftsLimitedTo(Set.of()).draftsLimitedTo()).isEmpty();
        }

        @Test
        @DisplayName("null clears the restriction")
        void nullClearsTheRestriction() {
            EventFilter filter = EventFilter.all().withDraftsLimitedTo(Set.of()).withDraftsLimitedTo(null);
            assertThat(filter.draftsLimitedTo()).isNull();
        }

        @Test
        @DisplayName("every other copy-factory preserves an already-set restriction")
        void otherCopyFactoriesPreserveTheRestriction() {
            MemberId member = new MemberId(UUID.randomUUID());
            Set<EventId> ids = Set.of(new EventId(UUID.randomUUID()));
            EventFilter base = EventFilter.all().withDraftsLimitedTo(ids);

            assertThat(base.withExcludedStatus(EventStatus.CANCELLED).draftsLimitedTo()).isEqualTo(ids);
            assertThat(base.withFulltext("jihlava").draftsLimitedTo()).isEqualTo(ids);
            assertThat(base.withOrganizer("OOB").draftsLimitedTo()).isEqualTo(ids);
            assertThat(base.withRegisteredBy(member).draftsLimitedTo()).isEqualTo(ids);
            assertThat(base.withCoordinator(member).draftsLimitedTo()).isEqualTo(ids);
            assertThat(base.withDeadlineWithin(Period.ofDays(7)).draftsLimitedTo()).isEqualTo(ids);
            assertThat(base.withNotRegisteredBy(member).draftsLimitedTo()).isEqualTo(ids);
            assertThat(base.withEventTypeIds(List.of()).draftsLimitedTo()).isEqualTo(ids);
            assertThat(base.withCancelledVisibleTo(member).draftsLimitedTo()).isEqualTo(ids);
            assertThat(base.withDateRange(java.time.LocalDate.of(2026, 1, 1), null).draftsLimitedTo()).isEqualTo(ids);
        }
    }

    @Nested
    @DisplayName("withCancelledVisibleTo()")
    class WithCancelledVisibleToTests {

        @Test
        @DisplayName("sets the member and leaves the status set untouched")
        void setsMemberAndLeavesStatusesUntouched() {
            MemberId member = new MemberId(UUID.randomUUID());
            EventFilter result = EventFilter.byStatus(EventStatus.CANCELLED).withCancelledVisibleTo(member);
            assertThat(result.cancelledVisibleTo()).isEqualTo(member);
            assertThat(result.statuses()).containsExactly(EventStatus.CANCELLED);
        }

        @Test
        @DisplayName("null clears the restriction")
        void nullClearsTheRestriction() {
            MemberId member = new MemberId(UUID.randomUUID());
            EventFilter filter = EventFilter.all().withCancelledVisibleTo(member).withCancelledVisibleTo(null);
            assertThat(filter.cancelledVisibleTo()).isNull();
        }

        @Test
        @DisplayName("preserves every other filter dimension")
        void preservesOtherDimensions() {
            MemberId member = new MemberId(UUID.randomUUID());
            EventFilter base = EventFilter.byStatus(EventStatus.ACTIVE, EventStatus.CANCELLED)
                    .withOrganizer("OOB")
                    .withDateRange(java.time.LocalDate.of(2026, 1, 1), java.time.LocalDate.of(2026, 12, 31))
                    .withFulltext("jihlava")
                    .withRegisteredBy(member)
                    .withDeadlineWithin(Period.ofDays(7))
                    .withEventTypeIds(List.of());

            EventFilter result = base.withCancelledVisibleTo(member);

            assertThat(result.organizer()).isEqualTo("OOB");
            assertThat(result.dateFrom()).isEqualTo(java.time.LocalDate.of(2026, 1, 1));
            assertThat(result.dateTo()).isEqualTo(java.time.LocalDate.of(2026, 12, 31));
            assertThat(result.fulltextQuery()).isEqualTo("jihlava");
            assertThat(result.registeredBy()).isEqualTo(member);
            assertThat(result.deadlineWithin()).isEqualTo(Period.ofDays(7));
            assertThat(result.statuses()).containsExactlyInAnyOrder(EventStatus.ACTIVE, EventStatus.CANCELLED);
        }

        @Test
        @DisplayName("every other copy-factory preserves an already-set member")
        void otherCopyFactoriesPreserveTheMember() {
            MemberId member = new MemberId(UUID.randomUUID());
            EventFilter base = EventFilter.all().withCancelledVisibleTo(member);

            assertThat(base.withExcludedStatus(EventStatus.DRAFT).cancelledVisibleTo()).isEqualTo(member);
            assertThat(base.withFulltext("jihlava").cancelledVisibleTo()).isEqualTo(member);
            assertThat(base.withOrganizer("OOB").cancelledVisibleTo()).isEqualTo(member);
            assertThat(base.withRegisteredBy(member).cancelledVisibleTo()).isEqualTo(member);
            assertThat(base.withCoordinator(member).cancelledVisibleTo()).isEqualTo(member);
            assertThat(base.withDeadlineWithin(Period.ofDays(7)).cancelledVisibleTo()).isEqualTo(member);
            assertThat(base.withNotRegisteredBy(member).cancelledVisibleTo()).isEqualTo(member);
            assertThat(base.withEventTypeIds(List.of()).cancelledVisibleTo()).isEqualTo(member);
            assertThat(base.withDateRange(java.time.LocalDate.of(2026, 1, 1), null).cancelledVisibleTo()).isEqualTo(member);
        }

        @Test
        @DisplayName("none-filter has null cancelledVisibleTo by default")
        void noneFilterHasNullCancelledVisibleTo() {
            assertThat(EventFilter.all().cancelledVisibleTo()).isNull();
        }
    }
}
