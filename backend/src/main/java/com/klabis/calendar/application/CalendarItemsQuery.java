package com.klabis.calendar.application;

import com.klabis.calendar.domain.CalendarSection;
import com.klabis.common.users.UserId;
import com.klabis.members.MemberId;
import io.soabase.recordbuilder.core.RecordBuilder;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Sort;

import java.time.LocalDate;
import java.util.Set;

@RecordBuilder
public record CalendarItemsQuery(
        @NonNull LocalDate startDate,
        @NonNull LocalDate endDate,
        @NonNull Sort sort,
        @NonNull Set<CalendarSection> sections,
        @NonNull UserId viewer,
        @Nullable MemberId viewerMember
) {
}
