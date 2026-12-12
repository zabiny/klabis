package com.klabis.events.application;

import com.klabis.events.domain.Event;
import com.klabis.events.domain.EventRegistration;
import com.klabis.members.MemberDto;
import com.klabis.members.MemberId;
import org.jspecify.annotations.Nullable;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Server-side in-memory sorting of the registration list.
 * <p>
 * Supported sort fields: firstName, lastName, category, registrationTime. Default sort is registrationTime ASC
 * (FCFS order). sort=registrationTime is silently ignored when the caller is not authorized (not the event
 * coordinator and does not hold EVENTS:REGISTER_MEMBER). Any unknown sort field also silently falls back to the
 * default.
 */
final class RegistrationSorting {

    private static final Set<String> ALLOWED_FIELDS = Set.of("firstName", "lastName", "category", "registrationTime");

    private RegistrationSorting() {
    }

    static List<EventRegistration> sort(
            List<EventRegistration> registrations,
            Map<MemberId, MemberDto> memberIndex,
            Event event,
            @Nullable String sort,
            boolean callerCanSortByRegistrationTime) {

        if (sort == null || sort.isBlank()) {
            return sortByRegistrationTimeAsc(registrations);
        }
        String[] parts = sort.split(",", 2);
        String field = parts[0].trim();
        boolean descending = parts.length > 1 && "desc".equalsIgnoreCase(parts[1].trim());

        if (!ALLOWED_FIELDS.contains(field)) {
            return sortByRegistrationTimeAsc(registrations);
        }

        if ("registrationTime".equals(field) && !callerCanSortByRegistrationTime) {
            return sortByRegistrationTimeAsc(registrations);
        }

        Comparator<EventRegistration> comparator = buildComparator(field, memberIndex, event);
        if (descending) {
            comparator = comparator.reversed();
        }
        return registrations.stream().sorted(comparator).toList();
    }

    private static List<EventRegistration> sortByRegistrationTimeAsc(List<EventRegistration> registrations) {
        return registrations.stream()
                .sorted(Comparator.comparing(EventRegistration::registeredAt))
                .toList();
    }

    private static Comparator<EventRegistration> buildComparator(String field, Map<MemberId, MemberDto> memberIndex, Event event) {
        return switch (field) {
            case "firstName" -> Comparator.comparing(
                    r -> memberName(r, memberIndex, true),
                    Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER)
            );
            case "lastName" -> Comparator.comparing(
                    r -> memberName(r, memberIndex, false),
                    Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER)
            );
            case "category" -> Comparator.comparing(
                    r -> categoryName(r, event),
                    Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER)
            );
            default -> Comparator.comparing(EventRegistration::registeredAt);
        };
    }

    @Nullable
    private static String categoryName(EventRegistration registration, Event event) {
        return event.findCategory(registration.categoryId())
                .map(category -> category.name())
                .orElse(null);
    }

    @Nullable
    private static String memberName(EventRegistration registration, Map<MemberId, MemberDto> memberIndex, boolean firstName) {
        MemberDto member = memberIndex.get(registration.memberId());
        if (member == null) {
            return null;
        }
        return firstName ? member.firstName() : member.lastName();
    }
}
