package com.klabis.events.infrastructure.restapi;

import com.klabis.common.mvc.MvcComponent;
import com.klabis.events.EventLinks;
import org.springframework.hateoas.Link;
import org.springframework.hateoas.server.mvc.WebMvcLinkBuilder;

import java.util.Optional;
import java.util.UUID;

import static com.klabis.common.ui.HalFormsSupport.klabisLinkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

@MvcComponent
class EventLinksAdapter implements EventLinks {

    @Override
    public Optional<Link> eventItem(UUID eventId) {
        return klabisLinkTo(methodOn(EventsApi.class).getEvent(eventId, null))
                .map(WebMvcLinkBuilder::withSelfRel);
    }
}
