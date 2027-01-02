package com.klabis.events.infrastructure.restapi;

import com.klabis.common.mvc.etag.EntityTag;
import com.klabis.common.mvc.etag.Fingerprint;
import com.klabis.events.EventCategoryUpdate;
import com.klabis.events.domain.Event;
import com.klabis.events.domain.EventUpdateEventBuilder;

import java.util.Comparator;
import java.util.List;

/**
 * Identifies the values offered in the edit form of an event: those of {@link Event.UpdateEvent#from}.
 */
public final class EventFormTag {

    // Categories have no stored order; ORIS synchronisation can leave two with the same name
    private static final Comparator<EventCategoryUpdate> BY_NAME = Comparator
            .comparing(EventCategoryUpdate::name)
            .thenComparing(category -> category.id().value());

    private EventFormTag() {
    }

    public static EntityTag of(Event event) {
        return of(Event.UpdateEvent.from(event));
    }

    static EntityTag of(Event.UpdateEvent values) {
        List<EventCategoryUpdate> categories = values.categoryChanges().stream().sorted(BY_NAME).toList();
        return EntityTag.of(Fingerprint.of(
                EventUpdateEventBuilder.builder(values).categoryChanges(categories).build()));
    }
}
