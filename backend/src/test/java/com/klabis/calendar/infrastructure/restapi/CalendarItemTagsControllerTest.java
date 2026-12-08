package com.klabis.calendar.infrastructure.restapi;

import com.klabis.calendar.CalendarItemId;
import com.klabis.calendar.CalendarItemTestDataBuilder;
import com.klabis.calendar.CalendarWebMvcTest;
import com.klabis.calendar.application.CalendarManagementPort;
import com.klabis.calendar.domain.CalendarItem;
import com.klabis.calendar.domain.CalendarItemReadOnlyException;
import com.klabis.common.WithKlabisMockUser;
import com.klabis.common.exceptions.InsufficientAuthorityException;
import com.klabis.common.tagging.TagId;
import com.klabis.common.tagging.TagView;
import com.klabis.common.tagging.TaggableType;
import com.klabis.common.tagging.application.InvalidTagException;
import com.klabis.common.tagging.application.TaggingPort;
import com.klabis.common.users.Authority;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.hateoas.MediaTypes;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.hasItem;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@DisplayName("Calendar item tags API tests")
@CalendarWebMvcTest
class CalendarItemTagsControllerTest {

    private static final TagId OWN_TAG = TagId.generate();

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private CalendarManagementPort calendarManagementService;

    @Autowired
    private TaggingPort taggingPort;

    private static String body(TagId... tagIds) {
        StringBuilder ids = new StringBuilder();
        for (TagId tagId : tagIds) {
            ids.append(ids.isEmpty() ? "" : ",").append('"').append(tagId).append('"');
        }
        return "{\"tagIds\":[" + ids + "]}";
    }

    @Nested
    @DisplayName("GET /api/calendar-items/{id}")
    class Detail {

        @Test
        @WithKlabisMockUser(authorities = Authority.CALENDAR_MANAGE)
        @DisplayName("links the tags of a manual item as CALENDAR_ITEM")
        void shouldLinkTagsOfManualItem() throws Exception {
            CalendarItem manual = CalendarItemTestDataBuilder.aCalendarItem().buildManual();
            when(calendarManagementService.getCalendarItem(any())).thenReturn(manual);

            mockMvc.perform(get("/api/calendar-items/{id}", manual.getId().value())
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._links.tags.href")
                            .value(endsWith("/api/tags/assigned/CALENDAR_ITEM/" + manual.getId().value())));
        }

        @Test
        @WithKlabisMockUser
        @DisplayName("links the tags of an event-date item as EVENT")
        void shouldLinkTagsOfEventDateItem() throws Exception {
            UUID eventId = UUID.randomUUID();
            CalendarItem item = CalendarItemTestDataBuilder.aCalendarItem().buildEventLinked(eventId);
            when(calendarManagementService.getCalendarItem(any())).thenReturn(item);

            mockMvc.perform(get("/api/calendar-items/{id}", item.getId().value())
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._links.tags.href").value(endsWith("/api/tags/assigned/EVENT/" + eventId)));
        }

        @Test
        @WithKlabisMockUser
        @DisplayName("links the tags of a deadline item as EVENT")
        void shouldLinkTagsOfDeadlineItem() throws Exception {
            UUID eventId = UUID.randomUUID();
            CalendarItem item = CalendarItemTestDataBuilder.aCalendarItem().buildRegistrationDeadlineLinked(eventId);
            when(calendarManagementService.getCalendarItem(any())).thenReturn(item);

            mockMvc.perform(get("/api/calendar-items/{id}", item.getId().value())
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._links.tags.href").value(endsWith("/api/tags/assigned/EVENT/" + eventId)));
        }

        @Test
        @WithKlabisMockUser(authorities = Authority.CALENDAR_MANAGE)
        @DisplayName("offers changeCalendarItemTags on a manual item to a caller who may assign a tag")
        void shouldOfferTemplate() throws Exception {
            CalendarItem manual = CalendarItemTestDataBuilder.aCalendarItem().buildManual();
            when(calendarManagementService.getCalendarItem(any())).thenReturn(manual);
            when(taggingPort.assignableTags(TaggableType.CALENDAR_ITEM)).thenReturn(Set.of(OWN_TAG));

            mockMvc.perform(get("/api/calendar-items/{id}", manual.getId().value())
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._templates.changeCalendarItemTags.method").value("PUT"))
                    .andExpect(jsonPath("$._templates.changeCalendarItemTags.properties[?(@.name=='tagIds')].options.link.href")
                            .value(hasItem(endsWith("/api/tags/options?objectType=CALENDAR_ITEM&assignable=true"))))
                    .andExpect(jsonPath("$._templates.changeCalendarItemTags.properties[?(@.name=='tagIds')].type")
                            .value(hasItem("checkboxGroup")));
        }

        @Test
        @WithKlabisMockUser(authorities = Authority.CALENDAR_MANAGE)
        @DisplayName("offers no template to CALENDAR:MANAGE without any assignable tag")
        void shouldNotOfferTemplateWithoutAssignableTags() throws Exception {
            CalendarItem manual = CalendarItemTestDataBuilder.aCalendarItem().buildManual();
            when(calendarManagementService.getCalendarItem(any())).thenReturn(manual);
            when(taggingPort.assignableTags(TaggableType.CALENDAR_ITEM)).thenReturn(Set.of());

            mockMvc.perform(get("/api/calendar-items/{id}", manual.getId().value())
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._templates.changeCalendarItemTags").doesNotExist());
        }

        @Test
        @WithKlabisMockUser(authorities = Authority.TAGS_ASSIGN)
        @DisplayName("offers no template on an event-linked item")
        void shouldNotOfferTemplateOnEventLinkedItem() throws Exception {
            CalendarItem item = CalendarItemTestDataBuilder.aCalendarItem().buildEventLinked(UUID.randomUUID());
            when(calendarManagementService.getCalendarItem(any())).thenReturn(item);
            when(taggingPort.assignableTags(TaggableType.CALENDAR_ITEM)).thenReturn(Set.of(OWN_TAG));

            mockMvc.perform(get("/api/calendar-items/{id}", item.getId().value())
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._templates.changeCalendarItemTags").doesNotExist());
        }
    }

    @Nested
    @DisplayName("GET /api/calendar-items")
    class ListEmbeddedTags {

        @Test
        @WithKlabisMockUser
        @DisplayName("embeds the tags of manual, event-date and deadline items")
        void shouldEmbedTags() throws Exception {
            UUID eventId = UUID.randomUUID();
            CalendarItem manual = CalendarItemTestDataBuilder.aCalendarItem().withName("Manual").buildManual();
            CalendarItem eventDate = CalendarItemTestDataBuilder.aCalendarItem().withName("Event").buildEventLinked(eventId);
            CalendarItem deadline = CalendarItemTestDataBuilder.aCalendarItem().withName("Deadline")
                    .buildRegistrationDeadlineLinked(eventId);
            TagView zaci = new TagView(OWN_TAG, "Žáci");
            TagView dorost = new TagView(TagId.generate(), "Dorost");
            List<CalendarItem> items = List.of(manual, eventDate, deadline);
            when(calendarManagementService.listCalendarItems(any()))
                    .thenReturn(items);
            when(calendarManagementService.tagsOfItems(items)).thenReturn(Map.of(
                    manual.getId(), List.of(zaci),
                    eventDate.getId(), List.of(dorost, zaci),
                    deadline.getId(), List.of(dorost, zaci)));

            mockMvc.perform(get("/api/calendar-items")
                            .param("startDate", "2026-03-01")
                            .param("endDate", "2026-03-31")
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._embedded.calendarItemDtoList[0].tags[0].id").value(OWN_TAG.toString()))
                    .andExpect(jsonPath("$._embedded.calendarItemDtoList[0].tags[0].name").value("Žáci"))
                    .andExpect(jsonPath("$._embedded.calendarItemDtoList[1].tags.length()").value(2))
                    .andExpect(jsonPath("$._embedded.calendarItemDtoList[1].tags[0].name").value("Dorost"))
                    .andExpect(jsonPath("$._embedded.calendarItemDtoList[2].tags[1].name").value("Žáci"));
        }

        @Test
        @WithKlabisMockUser
        @DisplayName("embeds an empty tag list for an untagged item")
        void shouldEmbedEmptyTags() throws Exception {
            CalendarItem manual = CalendarItemTestDataBuilder.aCalendarItem().buildManual();
            List<CalendarItem> items = List.of(manual);
            when(calendarManagementService.listCalendarItems(any()))
                    .thenReturn(items);
            when(calendarManagementService.tagsOfItems(items)).thenReturn(Map.of(manual.getId(), List.of()));

            mockMvc.perform(get("/api/calendar-items")
                            .param("startDate", "2026-03-01")
                            .param("endDate", "2026-03-31")
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._embedded.calendarItemDtoList[0].tags.length()").value(0));
        }
    }

    @Nested
    @DisplayName("GET /api/calendar-items/{id}/tags")
    class TagSelection {

        @Test
        @WithKlabisMockUser
        @DisplayName("returns the attached tags the caller may assign")
        void shouldReturnSelection() throws Exception {
            UUID id = UUID.randomUUID();
            when(calendarManagementService.assignedTagSelection(new CalendarItemId(id))).thenReturn(Set.of(OWN_TAG));

            mockMvc.perform(get("/api/calendar-items/{id}/tags", id).accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.tagIds.length()").value(1))
                    .andExpect(jsonPath("$.tagIds[0]").value(OWN_TAG.toString()));
        }

        @Test
        @DisplayName("is unauthorized without authentication")
        void shouldRejectUnauthenticated() throws Exception {
            mockMvc.perform(get("/api/calendar-items/{id}/tags", UUID.randomUUID())
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isUnauthorized());
        }
    }

    @Nested
    @DisplayName("PUT /api/calendar-items/{id}/tags")
    class ChangeTags {

        @Test
        @WithKlabisMockUser(authorities = Authority.GROUPS_TRAINING)
        @DisplayName("lets a trainer tag a manual item: delegates the selection and answers 204")
        void shouldChangeTags() throws Exception {
            UUID id = UUID.randomUUID();

            mockMvc.perform(put("/api/calendar-items/{id}/tags", id)
                            .contentType("application/json")
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                            .content(body(OWN_TAG)))
                    .andExpect(status().isNoContent());

            verify(calendarManagementService).changeItemTags(new CalendarItemId(id), Set.of(OWN_TAG));
        }

        @Test
        @WithKlabisMockUser(authorities = Authority.CALENDAR_MANAGE)
        @DisplayName("is forbidden when the caller may not assign the tags")
        void shouldAnswer403() throws Exception {
            UUID id = UUID.randomUUID();
            doThrow(new InsufficientAuthorityException(Authority.TAGS_ASSIGN.getValue()))
                    .when(calendarManagementService).changeItemTags(new CalendarItemId(id), Set.of(OWN_TAG));

            mockMvc.perform(put("/api/calendar-items/{id}/tags", id)
                            .contentType("application/json")
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                            .content(body(OWN_TAG)))
                    .andExpect(status().isForbidden());
        }

        @Test
        @WithKlabisMockUser(authorities = Authority.TAGS_ASSIGN)
        @DisplayName("refuses an event-linked item")
        void shouldRefuseEventLinkedItem() throws Exception {
            UUID id = UUID.randomUUID();
            doThrow(new CalendarItemReadOnlyException())
                    .when(calendarManagementService).changeItemTags(new CalendarItemId(id), Set.of(OWN_TAG));

            mockMvc.perform(put("/api/calendar-items/{id}/tags", id)
                            .contentType("application/json")
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                            .content(body(OWN_TAG)))
                    .andExpect(status().isBadRequest());
        }

        @Test
        @WithKlabisMockUser(authorities = Authority.TAGS_ASSIGN)
        @DisplayName("answers 400 /errors/invalid-tag for an unknown tag")
        void shouldAnswer400ForInvalidTag() throws Exception {
            UUID id = UUID.randomUUID();
            doThrow(new InvalidTagException("Unknown tag selected"))
                    .when(calendarManagementService).changeItemTags(new CalendarItemId(id), Set.of(OWN_TAG));

            mockMvc.perform(put("/api/calendar-items/{id}/tags", id)
                            .contentType("application/json")
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                            .content(body(OWN_TAG)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.type").value("/errors/invalid-tag"));
        }
    }
}
