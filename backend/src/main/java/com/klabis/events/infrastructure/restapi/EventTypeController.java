package com.klabis.events.infrastructure.restapi;

import com.klabis.common.authorization.AuthorizationEvaluator;
import com.klabis.common.mvc.MvcComponent;
import com.klabis.common.ui.HalFormsCustomization;
import com.klabis.common.ui.HalFormsOptionsDef;
import com.klabis.common.ui.HalResponseContext;
import com.klabis.common.ui.ModelWithDomainPostprocessor;
import com.klabis.common.ui.RootModel;
import com.klabis.common.users.Authority;
import com.klabis.events.EventTypeId;
import com.klabis.events.application.EventTypeManagementPort;
import com.klabis.events.domain.EventType;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import org.springframework.core.convert.ConversionService;
import org.springframework.hateoas.CollectionModel;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.IanaLinkRelations;
import org.springframework.hateoas.Link;
import org.springframework.hateoas.MediaTypes;
import org.springframework.hateoas.server.ExposesResourceFor;
import org.springframework.hateoas.server.RepresentationModelProcessor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.klabis.common.ui.HalFormsSupport.*;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

@RestController
@RequestMapping(produces = MediaTypes.HAL_FORMS_JSON_VALUE)
@PrimaryAdapter
@ExposesResourceFor(EventType.class)
public class EventTypeController implements EventTypesApi {

    private final EventTypeManagementPort eventTypeManagementService;
    private final ConversionService conversionService;

    EventTypeController(EventTypeManagementPort eventTypeManagementService, ConversionService conversionService) {
        this.eventTypeManagementService = eventTypeManagementService;
        this.conversionService = conversionService;
    }

    @Override
    public ResponseEntity<List<EventTypeDto>> listEventTypes() {
        List<EventType> eventTypes = eventTypeManagementService.listAllSorted();

        List<EventTypeDto> payload = eventTypes.stream()
                .map(eventType -> conversionService.convert(eventType, EventTypeDto.class))
                .toList();

        HalResponseContext.setDomainList(eventTypes);
        return ResponseEntity.ok(payload);
    }

    @Override
    public ResponseEntity<EventTypeDto> getEventType(
            @PathVariable UUID id) {

        EventType eventType = eventTypeManagementService.getEventType(new EventTypeId(id));

        HalResponseContext.setDomain(eventType);
        return ResponseEntity.ok(conversionService.convert(eventType, EventTypeDto.class));
    }

    @Override
    public ResponseEntity<Void> createEventType(
            CreateEventTypeRequest request) {

        EventType created = eventTypeManagementService.createEventType(
                conversionService.convert(request, EventType.CreateEventType.class));
        return ResponseEntity
                .created(linkTo(methodOn(EventTypesApi.class).getEventType(created.getId().value())).toUri())
                .build();
    }

    @Override
    public ResponseEntity<Void> updateEventType(
            @PathVariable UUID id,
            UpdateEventTypeRequest request) {

        eventTypeManagementService.updateEventType(new EventTypeId(id),
                conversionService.convert(request, EventType.UpdateEventType.class));
        return ResponseEntity.noContent().build();
    }

    @Override
    public ResponseEntity<Void> deleteEventType(
            @PathVariable UUID id) {

        eventTypeManagementService.deleteEventType(new EventTypeId(id));
        return ResponseEntity.noContent().build();
    }
}

@MvcComponent
class EventTypeDetailsPostprocessor extends ModelWithDomainPostprocessor<EventTypeDto, EventType> {

    @Override
    public void process(EntityModel<EventTypeDto> dtoModel, EventType eventType) {
        UUID id = eventType.getId().value();
        klabisLinkTo(methodOn(EventTypesApi.class).getEventType(id)).ifPresent(link ->
                dtoModel.add(link.withSelfRel()
                        .andAffordances(klabisAfford(
                                methodOn(EventTypesApi.class).updateEventType(id, null),
                                HalFormsCustomization.options(Map.of("disciplineIds", HalFormsOptionsDef.remote(
                                        methodOn(DisciplinesApi.class).listDisciplineOptions())))))
                        .andAffordances(klabisAfford(methodOn(EventTypesApi.class).deleteEventType(id)))));
        klabisLinkTo(methodOn(EventTypesApi.class).listEventTypes())
                .ifPresent(link -> dtoModel.add(link.withRel("collection")));
    }
}

/**
 * Adds the collection-level create affordance. The self link itself is built by
 * {@code HalResponseBodyAdvice} from the current request, so this processor only contributes the
 * affordance — which stays authorization-sensitive via {@code klabisAfford}.
 */
@MvcComponent
class EventTypeListPostprocessor
        implements RepresentationModelProcessor<CollectionModel<EntityModel<EventTypeDto>>> {

    @Override
    public CollectionModel<EntityModel<EventTypeDto>> process(
            CollectionModel<EntityModel<EventTypeDto>> model) {
        model.mapLink(IanaLinkRelations.SELF, selfLink -> (Link) selfLink
                .andAffordances(klabisAfford(
                        methodOn(EventTypesApi.class).createEventType(null),
                        HalFormsCustomization.options(Map.of("disciplineIds", HalFormsOptionsDef.remote(
                                methodOn(DisciplinesApi.class).listDisciplineOptions()))))));
        return model;
    }
}

@MvcComponent
class EventTypesRootPostprocessor implements RepresentationModelProcessor<EntityModel<RootModel>> {

    private final AuthorizationEvaluator authorizationEvaluator;

    EventTypesRootPostprocessor(AuthorizationEvaluator authorizationEvaluator) {
        this.authorizationEvaluator = authorizationEvaluator;
    }

    @Override
    public EntityModel<RootModel> process(EntityModel<RootModel> model) {
        // listEventTypes only needs EVENTS_READ, but the navigation entry is an administration
        // screen, so it is offered to managers only.
        if (!authorizationEvaluator.has(Authority.EVENTS_MANAGE)) {
            return model;
        }
        klabisLinkTo(methodOn(EventTypesApi.class).listEventTypes())
                .ifPresent(link -> model.add(link.withRel("event-types")));
        return model;
    }
}
