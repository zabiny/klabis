package com.klabis.calendar.application;

import com.klabis.common.users.UserId;
import com.klabis.members.MemberId;
import io.soabase.recordbuilder.core.RecordBuilder;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Sort;

import java.time.LocalDate;

/**
 * Missing bounds default to the current month; a section flag is on unless it is explicitly {@code false}.
 */
@RecordBuilder
public record CalendarItemsQuery(
        @Nullable LocalDate startDate,
        @Nullable LocalDate endDate,
        @NonNull Sort sort,
        @Nullable Boolean mySchedule,
        @Nullable Boolean myGroups,
        @Nullable Boolean otherItems,
        @NonNull UserId viewer,
        @Nullable MemberId viewerMember
) {
}
