package com.klabis.events.infrastructure.restapi;

import com.klabis.common.WithKlabisMockUser;
import com.klabis.common.exceptions.InsufficientAuthorityException;
import com.klabis.common.tagging.TagId;
import com.klabis.common.tagging.TaggableType;
import com.klabis.common.tagging.application.InvalidTagException;
import com.klabis.common.tagging.application.TaggingPort;
import com.klabis.common.users.Authority;
import com.klabis.events.EventId;
import com.klabis.events.EventTestDataBuilder;
import com.klabis.events.EventsWebMvcTest;
import com.klabis.events.application.EventManagementPort;
import com.klabis.events.application.EventNotFoundException;
import com.klabis.events.application.EventTagsNotChangeableException;
import com.klabis.events.domain.Event;
import com.klabis.sync.application.SyncPairingLookup;
import com.klabis.sync.domain.SyncPairing;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.hateoas.MediaTypes;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Set;
import java.util.UUID;

import static org.hamcrest.Matchers.endsWith;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@DisplayName("Event tags API tests")
@EventsWebMvcTest
class EventTagsControllerTest {

    private static final TagId OWN_TAG = TagId.generate();

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private EventManagementPort eventManagementService;

    @Autowired
    private TaggingPort taggingPort;

    @Autowired
    private SyncPairingLookup pairingLookup;

    @BeforeEach
    void stubPairing() {
        com.klabis.events.EventDetailStubs.delegateToGetEvent(eventManagementService);
        when(pairingLookup.pairingOf(any())).thenReturn(SyncPairing.NONE);
    }

    private static String body(TagId... tagIds) {
        StringBuilder ids = new StringBuilder();
        for (TagId tagId : tagIds) {
            ids.append(ids.isEmpty() ? "" : ",").append('"').append(tagId).append('"');
        }
        return "{\"tagIds\":[" + ids + "]}";
    }

    @Nested
    @DisplayName("GET /api/events/{id} tag affordances")
    class EventDetail {

        @Test
        @WithKlabisMockUser(authorities = Authority.EVENTS_READ)
        @DisplayName("links the tags of the event for every reader")
        void shouldLinkAssignedTags() throws Exception {
            UUID eventId = UUID.randomUUID();
            when(eventManagementService.getEvent(any(), anyBoolean()))
                    .thenReturn(EventTestDataBuilder.anEventWithId(new EventId(eventId)).buildPublished());

            mockMvc.perform(get("/api/events/{id}", eventId).accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._links.tags.href")
                            .value(endsWith("/api/tags/assigned/EVENT/" + eventId)));
        }

        @Test
        @WithKlabisMockUser(authorities = Authority.EVENTS_READ)
        @DisplayName("offers changeEventTags on an ACTIVE event to a caller who may assign a tag")
        void shouldOfferTemplateToTrainer() throws Exception {
            UUID eventId = UUID.randomUUID();
            when(eventManagementService.getEvent(any(), anyBoolean()))
                    .thenReturn(EventTestDataBuilder.anEventWithId(new EventId(eventId)).buildPublished());
            when(taggingPort.assignableTags(TaggableType.EVENT)).thenReturn(Set.of(OWN_TAG));

            mockMvc.perform(get("/api/events/{id}", eventId).accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._templates.changeEventTags.method").value("PUT"))
                    .andExpect(jsonPath("$._templates.changeEventTags.properties[?(@.name=='tagIds')].options.link.href")
                            .value(org.hamcrest.Matchers.hasItem(
                                    endsWith("/api/tags/options?objectType=EVENT&assignable=true"))))
                    .andExpect(jsonPath("$._templates.changeEventTags.properties[?(@.name=='tagIds')].type")
                            .value(org.hamcrest.Matchers.hasItem("checkboxGroup")));
        }

        @Test
        @WithKlabisMockUser(authorities = {Authority.EVENTS_READ, Authority.EVENTS_MANAGE, Authority.GROUPS_TRAINING})
        @DisplayName("offers no template to a coordinator who may assign no tag")
        void shouldNotOfferTemplateWithoutAssignableTags() throws Exception {
            UUID eventId = UUID.randomUUID();
            when(eventManagementService.getEvent(any(), anyBoolean()))
                    .thenReturn(EventTestDataBuilder.anEventWithId(new EventId(eventId)).buildPublished());
            when(taggingPort.assignableTags(TaggableType.EVENT)).thenReturn(Set.of());

            mockMvc.perform(get("/api/events/{id}", eventId).accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._templates.changeEventTags").doesNotExist());
        }

        @Test
        @WithKlabisMockUser(authorities = {Authority.EVENTS_READ, Authority.EVENTS_MANAGE, Authority.TAGS_ASSIGN})
        @DisplayName("offers no template on a DRAFT event even to a holder of TAGS:ASSIGN over all")
        void shouldNotOfferTemplateOnDraftEvent() throws Exception {
            UUID eventId = UUID.randomUUID();
            Event draft = EventTestDataBuilder.anEventWithId(new EventId(eventId)).build();
            when(eventManagementService.getEvent(any(), anyBoolean())).thenReturn(draft);
            when(taggingPort.assignableTags(TaggableType.EVENT)).thenReturn(Set.of(OWN_TAG));

            mockMvc.perform(get("/api/events/{id}", eventId).accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._templates.changeEventTags").doesNotExist());
        }
    }

    @Nested
    @DisplayName("GET /api/events/{id}/tags")
    class TagSelection {

        @Test
        @WithKlabisMockUser(authorities = Authority.EVENTS_READ)
        @DisplayName("returns the attached tags the caller may assign")
        void shouldReturnAssignableAttachedTags() throws Exception {
            UUID eventId = UUID.randomUUID();
            when(eventManagementService.assignedTagSelection(new EventId(eventId))).thenReturn(Set.of(OWN_TAG));

            mockMvc.perform(get("/api/events/{id}/tags", eventId).accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.tagIds.length()").value(1))
                    .andExpect(jsonPath("$.tagIds[0]").value(OWN_TAG.toString()));
        }

        @Test
        @WithKlabisMockUser(authorities = Authority.EVENTS_READ)
        @DisplayName("returns 404 for an unknown event")
        void shouldReturn404ForUnknownEvent() throws Exception {
            UUID eventId = UUID.randomUUID();
            when(eventManagementService.assignedTagSelection(new EventId(eventId)))
                    .thenThrow(new EventNotFoundException(new EventId(eventId)));

            mockMvc.perform(get("/api/events/{id}/tags", eventId).accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isNotFound());
        }

        @Test
        @DisplayName("is unauthorized without authentication")
        void shouldRejectUnauthenticated() throws Exception {
            mockMvc.perform(get("/api/events/{id}/tags", UUID.randomUUID())
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isUnauthorized());
        }
    }

    @Nested
    @DisplayName("PUT /api/events/{id}/tags")
    class ChangeTags {

        @Test
        @WithKlabisMockUser(authorities = Authority.EVENTS_READ)
        @DisplayName("delegates the selection and answers 204")
        void shouldChangeTags() throws Exception {
            UUID eventId = UUID.randomUUID();

            mockMvc.perform(put("/api/events/{id}/tags", eventId)
                            .contentType("application/json")
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                            .content(body(OWN_TAG)))
                    .andExpect(status().isNoContent());

            verify(eventManagementService).changeEventTags(new EventId(eventId), Set.of(OWN_TAG));
        }

        @Test
        @WithKlabisMockUser(authorities = Authority.EVENTS_READ)
        @DisplayName("accepts an empty selection")
        void shouldAcceptEmptySelection() throws Exception {
            UUID eventId = UUID.randomUUID();

            mockMvc.perform(put("/api/events/{id}/tags", eventId)
                            .contentType("application/json")
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                            .content(body()))
                    .andExpect(status().isNoContent());

            verify(eventManagementService).changeEventTags(new EventId(eventId), Set.of());
        }

        @Test
        @WithKlabisMockUser(authorities = {Authority.EVENTS_MANAGE, Authority.GROUPS_TRAINING})
        @DisplayName("is forbidden when the caller may not assign the tags")
        void shouldAnswer403WhenNotAllowed() throws Exception {
            UUID eventId = UUID.randomUUID();
            doThrow(new InsufficientAuthorityException(Authority.TAGS_ASSIGN.getValue()))
                    .when(eventManagementService).changeEventTags(new EventId(eventId), Set.of(OWN_TAG));

            mockMvc.perform(put("/api/events/{id}/tags", eventId)
                            .contentType("application/json")
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                            .content(body(OWN_TAG)))
                    .andExpect(status().isForbidden());
        }

        @Test
        @WithKlabisMockUser(authorities = Authority.TAGS_ASSIGN)
        @DisplayName("answers 400 /errors/invalid-tag for an unknown tag")
        void shouldAnswer400ForInvalidTag() throws Exception {
            UUID eventId = UUID.randomUUID();
            doThrow(new InvalidTagException("Unknown tag selected"))
                    .when(eventManagementService).changeEventTags(new EventId(eventId), Set.of(OWN_TAG));

            mockMvc.perform(put("/api/events/{id}/tags", eventId)
                            .contentType("application/json")
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                            .content(body(OWN_TAG)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.type").value("/errors/invalid-tag"));
        }

        @Test
        @WithKlabisMockUser(authorities = Authority.TAGS_ASSIGN)
        @DisplayName("answers 409 /errors/event-tags-not-changeable for an event that is not ACTIVE")
        void shouldAnswer409ForNonActiveEvent() throws Exception {
            UUID eventId = UUID.randomUUID();
            doThrow(new EventTagsNotChangeableException(new EventId(eventId)))
                    .when(eventManagementService).changeEventTags(new EventId(eventId), Set.of(OWN_TAG));

            mockMvc.perform(put("/api/events/{id}/tags", eventId)
                            .contentType("application/json")
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                            .content(body(OWN_TAG)))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.type").value("/errors/event-tags-not-changeable"));
        }

        @Test
        @WithKlabisMockUser(authorities = Authority.TAGS_ASSIGN)
        @DisplayName("answers 404 for an unknown event")
        void shouldAnswer404ForUnknownEvent() throws Exception {
            UUID eventId = UUID.randomUUID();
            doThrow(new EventNotFoundException(new EventId(eventId)))
                    .when(eventManagementService).changeEventTags(new EventId(eventId), Set.of());

            mockMvc.perform(put("/api/events/{id}/tags", eventId)
                            .contentType("application/json")
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                            .content(body()))
                    .andExpect(status().isNotFound());
        }
    }
}
