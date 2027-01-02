package com.klabis.events.domain;

import com.klabis.events.EventCategory;
import com.klabis.events.EventCategoryId;
import com.klabis.events.EventCategoryUpdate;
import com.klabis.events.EventId;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Update command with the current values of an event")
class EventEditCommandsTest {

    private static EventCategory category(long id, String name) {
        return new EventCategory(new EventCategoryId(new UUID(0, id)), null, name, null);
    }

    private static List<EventCategoryId> categoryIdsOf(EventCategory... stored) {
        Event event = Event.reconstruct(EventId.generate(), "Race", LocalDate.of(2026, 7, 1), "Forest", "ZBM", null,
                new LinkedHashSet<>(), null, RegistrationDeadlines.none(), EventStatus.DRAFT, null, List.of(stored),
                null, null, TransportOffer.none(), new AccommodationOffer(false, Capacity.unlimited()),
                new SiPolicy(SiUsage.OPTIONAL, true), null, new ArrayList<>(), new ArrayList<>(), null);
        return Event.UpdateEvent.from(event).categoryChanges().stream().map(EventCategoryUpdate::id).toList();
    }

    @Test
    @DisplayName("orders categories by name regardless of their ids")
    void categoriesAreOrderedByName() {
        var men = category(1, "H21");
        var women = category(2, "D21");

        assertThat(categoryIdsOf(men, women)).containsExactly(women.id(), men.id());
    }

    @Test
    @DisplayName("orders categories of the same name by id")
    void categoriesOfTheSameNameHaveAStableOrder() {
        var first = category(1, "H21");
        var second = category(2, "H21");

        assertThat(categoryIdsOf(second, first)).containsExactly(first.id(), second.id());
    }
}
