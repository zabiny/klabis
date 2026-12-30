package com.klabis.calendar.infrastructure.restapi;

import com.klabis.calendar.CalendarItemId;
import com.klabis.calendar.application.CalendarItemsQueryBuilder;
import com.klabis.calendar.application.CalendarManagementPort;
import com.klabis.calendar.domain.CalendarItem;
import com.klabis.calendar.domain.CalendarWindow;
import com.klabis.calendar.domain.EventCalendarItem;
import com.klabis.common.mvc.MvcComponent;
import com.klabis.common.tagging.TagView;
import com.klabis.common.tagging.TaggableRef;
import com.klabis.common.tagging.TaggableType;
import com.klabis.common.tagging.application.TaggingPort;
import com.klabis.common.tagging.infrastructure.restapi.*;
import com.klabis.common.ui.HalFormsCustomization;
import com.klabis.common.ui.HalFormsOptionsDef;
import com.klabis.common.ui.HalResponseContext;
import com.klabis.common.ui.ModelWithDomainPostprocessor;
import com.klabis.common.ui.RootModel;
import com.klabis.common.users.ActingUser;
import com.klabis.events.EventId;
import com.klabis.events.EventLinks;
import com.klabis.members.CurrentUserData;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import org.springframework.data.domain.Sort;
import org.springframework.hateoas.*;
import org.springframework.hateoas.server.ExposesResourceFor;
import org.springframework.hateoas.server.RepresentationModelProcessor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.klabis.common.ui.HalFormsSupport.*;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

@RestController
@RequestMapping(produces = MediaTypes.HAL_FORMS_JSON_VALUE)
@PrimaryAdapter
@ExposesResourceFor(CalendarItem.class)
class CalendarController implements CalendarApi {

    private final CalendarManagementPort calendarManagementService;

    public CalendarController(CalendarManagementPort calendarManagementService) {
        this.calendarManagementService = calendarManagementService;
    }

    @Override
    public ResponseEntity<List<CalendarItemDto>> listCalendarItems(
            LocalDate startDate,
            LocalDate endDate,
            String sort,
            Boolean mySchedule,
            Boolean myGroups,
            Boolean otherItems,
            @ActingUser CurrentUserData currentUser) {

        Sort sortObj = parseAndValidateSort(sort);

        List<CalendarItem> calendarItems = calendarManagementService.listCalendarItems(
                CalendarItemsQueryBuilder.builder()
                        .startDate(startDate)
                        .endDate(endDate)
                        .sort(sortObj)
                        .mySchedule(mySchedule)
                        .myGroups(myGroups)
                        .otherItems(otherItems)
                        .viewer(currentUser.userId())
                        .viewerMember(currentUser.memberId())
                        .build());

        Map<CalendarItemId, List<TagView>> tags = calendarManagementService.tagsOfItems(calendarItems);
        List<CalendarItemDto> payload = calendarItems.stream()
                .map(item -> toDto(item, tags.getOrDefault(item.getId(), List.of())))
                .toList();

        HalResponseContext.setDomainList(calendarItems);
        return ResponseEntity.ok(payload);
    }

    private Sort parseAndValidateSort(String sort) {
        final var allowedSortFields = java.util.Set.of("id", "name", "startDate", "endDate");

        String[] parts = sort.split(",");
        String field = parts[0].trim();
        Sort.Direction direction = Sort.Direction.ASC;

        if (parts.length > 1) {
            String dir = parts[1].trim();
            direction = switch (dir.toLowerCase()) {
                case "desc" -> Sort.Direction.DESC;
                case "asc" -> Sort.Direction.ASC;
                default -> throw new IllegalArgumentException(
                        "Invalid sort direction: " + dir + ". Must be 'asc' or 'desc'"
                );
            };
        }

        if (!allowedSortFields.contains(field)) {
            throw new IllegalArgumentException(
                    "Invalid sort field: " + field + ". Allowed fields: " + allowedSortFields
            );
        }

        return Sort.by(direction, field);
    }

    @Override
    public ResponseEntity<CalendarItemDto> getCalendarItem(
            UUID id) {

        CalendarItem calendarItem = calendarManagementService.getCalendarItem(new CalendarItemId(id));

        HalResponseContext.setDomain(calendarItem);
        return ResponseEntity.ok(toDto(calendarItem, null));
    }

    @Override
    public ResponseEntity<TagSelectionResponse> getCalendarItemTagSelection(UUID id) {
        return ResponseEntity.ok(TagDtos.selection(calendarManagementService.assignedTagSelection(new CalendarItemId(id))));
    }

    @Override
    public ResponseEntity<Void> changeCalendarItemTags(UUID id, ChangeTagsRequest request) {
        calendarManagementService.changeItemTags(new CalendarItemId(id), TagDtos.tagIds(request));
        return ResponseEntity.noContent().build();
    }

    @Override
    public ResponseEntity<Void> createCalendarItem(
            CreateCalendarItemRequest request) {

        CalendarItem created = calendarManagementService.createCalendarItem(toCommand(request));

        return ResponseEntity
                .created(klabisLinkTo(methodOn(CalendarApi.class).getCalendarItem(created.getId().value()))
                        .map(link -> link.toUri())
                        .orElseGet(() -> URI.create("/api/calendar-items/" + created.getId().value())))
                .build();
    }

    @Override
    public ResponseEntity<Void> updateCalendarItem(
            UUID id,
            UpdateCalendarItemRequest request) {

        calendarManagementService.updateCalendarItem(new CalendarItemId(id), toCommand(request));
        return ResponseEntity.noContent().build();
    }

    private static CalendarItem.CreateCalendarItem toCommand(CreateCalendarItemRequest request) {
        return new CalendarItem.CreateCalendarItem(request.name(), request.description(), request.startDate(), request.endDate());
    }

    private static CalendarItem.UpdateCalendarItem toCommand(UpdateCalendarItemRequest request) {
        return new CalendarItem.UpdateCalendarItem(request.name(), request.description(), request.startDate(), request.endDate());
    }

    @Override
    public ResponseEntity<Void> deleteCalendarItem(
            UUID id) {

        calendarManagementService.deleteCalendarItem(new CalendarItemId(id));
        return ResponseEntity.noContent().build();
    }

    private CalendarItemDto toDto(CalendarItem calendarItem, List<TagView> tags) {
        var eventId = calendarItem instanceof EventCalendarItem linked ? linked.getEventId() : null;
        return CalendarItemDtoBuilder.builder()
                .id(calendarItem.getId().value())
                .name(calendarItem.getName())
                .description(calendarItem.getDescription())
                .startDate(calendarItem.getStartDate())
                .endDate(calendarItem.getEndDate())
                .eventId(eventId != null ? eventId.value() : null)
                .tags(tags == null ? null : TagDtos.assignedTags(tags))
                .build();
    }

}

@MvcComponent
class CalendarItemPostprocessor extends ModelWithDomainPostprocessor<CalendarItemDto, CalendarItem> {

    private final TaggingPort taggingPort;
    private final EventLinks eventLinks;

    CalendarItemPostprocessor(TaggingPort taggingPort, EventLinks eventLinks) {
        this.taggingPort = taggingPort;
        this.eventLinks = eventLinks;
    }

    @Override
    public void process(EntityModel<CalendarItemDto> dtoModel, CalendarItem calendarItem) {
        UUID calendarItemId = calendarItem.getId().value();

        klabisLinkTo(methodOn(CalendarApi.class).getCalendarItem(calendarItemId)).ifPresent(selfLinkBuilder -> {
            if (calendarItem instanceof EventCalendarItem eventItem) {
                dtoModel.add(selfLinkBuilder.withSelfRel());
                EventId eventId = eventItem.getEventId();
                eventLinks.eventItem(eventId.value())
                        .ifPresent(link -> dtoModel.add(link.withRel("event")));
            } else {
                var selfLink = selfLinkBuilder.withSelfRel()
                        .andAffordances(klabisAfford(methodOn(CalendarApi.class).updateCalendarItem(calendarItemId, null)))
                        .andAffordances(klabisAfford(methodOn(CalendarApi.class).deleteCalendarItem(calendarItemId)));
                // The operation has no declarative authority (who may attach depends on the tag), so klabisAfford
                // would offer it to everyone; offered only when the caller could actually change some tag.
                if (!taggingPort.assignableTags(TaggableType.CALENDAR_ITEM).isEmpty()) {
                    selfLink = selfLink.andAffordances(klabisAfford(
                            methodOn(CalendarApi.class).changeCalendarItemTags(calendarItemId, null),
                            HalFormsCustomization.options(Map.of("tagIds", HalFormsOptionsDef.remote(
                                    methodOn(TagsApi.class).listTagOptions(TaggableObjectTypeParam.CALENDAR_ITEM, true))))));
                }
                dtoModel.add(selfLink);
            }
        });

        TaggableRef tagged = calendarItem instanceof EventCalendarItem eventItem
                ? new TaggableRef(TaggableType.EVENT, eventItem.getEventId().value())
                : new TaggableRef(TaggableType.CALENDAR_ITEM, calendarItemId);
        klabisLinkTo(methodOn(TagsApi.class).listAssignedTags(
                TaggableObjectTypeParam.valueOf(tagged.type().name()), tagged.id()))
                .ifPresent(link -> dtoModel.add(link.withRel("tags")));

        CalendarWindow window = CalendarWindow.currentMonth();
        klabisLinkTo(methodOn(CalendarApi.class).listCalendarItems(window.start(), window.end(), "startDate,asc", null, null, null, null))
                .ifPresent(link -> dtoModel.add(link.withRel("collection")));
    }
}

/**
 * Adds the collection-level create affordance plus month navigation links. The self link itself is
 * built by {@code HalResponseBodyAdvice} from the current request (preserving startDate, endDate,
 * sort and the section flags), so this processor only contributes to it and adds next/prev.
 */
@MvcComponent
class CalendarItemListPostprocessor
        implements RepresentationModelProcessor<CollectionModel<EntityModel<CalendarItemDto>>> {

    @Override
    public CollectionModel<EntityModel<CalendarItemDto>> process(
            CollectionModel<EntityModel<CalendarItemDto>> model) {
        model.mapLink(IanaLinkRelations.SELF, selfLink -> (Link) selfLink
                .andAffordances(klabisAfford(methodOn(CalendarApi.class).createCalendarItem(null))));

        klabisLinkTo(methodOn(IcalTokenApi.class).getTokenState(null))
                .ifPresent(link -> model.add(
                        link.withRel("ical-token")
                                .andAffordances(klabisAfford(methodOn(IcalTokenApi.class).generateToken(null)))));

        model.getLink(IanaLinkRelations.SELF)
                .map(Link::getHref)
                .ifPresent(selfHref -> addMonthNavigationLinks(model, selfHref));

        return model;
    }

    private void addMonthNavigationLinks(CollectionModel<EntityModel<CalendarItemDto>> model, String selfHref) {
        var uriComponents = org.springframework.web.util.UriComponentsBuilder.fromUriString(selfHref).build();
        var params = uriComponents.getQueryParams();

        LocalDate currentStartDate = params.getFirst("startDate") != null
                ? LocalDate.parse(params.getFirst("startDate")) : CalendarWindow.currentMonth().start();
        String sort = params.getFirst("sort") != null ? params.getFirst("sort") : "startDate,asc";
        Boolean mySchedule = booleanParam(params.getFirst("mySchedule"));
        Boolean myGroups = booleanParam(params.getFirst("myGroups"));
        Boolean otherItems = booleanParam(params.getFirst("otherItems"));

        CalendarWindow nextMonth = CalendarWindow.monthOf(currentStartDate.plusMonths(1));
        klabisLinkTo(methodOn(CalendarApi.class).listCalendarItems(nextMonth.start(), nextMonth.end(), sort, mySchedule, myGroups, otherItems, null))
                .ifPresent(link -> model.add(link.withRel("next")));

        CalendarWindow prevMonth = CalendarWindow.monthOf(currentStartDate.minusMonths(1));
        klabisLinkTo(methodOn(CalendarApi.class).listCalendarItems(prevMonth.start(), prevMonth.end(), sort, mySchedule, myGroups, otherItems, null))
                .ifPresent(link -> model.add(link.withRel("prev")));
    }

    private static Boolean booleanParam(String value) {
        return value != null ? Boolean.valueOf(value) : null;
    }
}

@MvcComponent
class CalendarRootPostprocessor implements RepresentationModelProcessor<EntityModel<RootModel>> {

    @Override
    public EntityModel<RootModel> process(EntityModel<RootModel> model) {
        CalendarWindow window = CalendarWindow.currentMonth();
        klabisLinkTo(methodOn(CalendarApi.class).listCalendarItems(
                window.start(),
                window.end(),
                "startDate,asc", null, null, null, null
        )).ifPresent(link -> model.add(link.withRel("calendar")));
        return model;
    }
}
