package com.klabis.common.tagging.infrastructure.restapi;

import com.klabis.common.CommonWebMvcTest;
import com.klabis.common.TargetGrant;
import com.klabis.common.WithKlabisMockUser;
import com.klabis.common.authorization.TargetType;
import com.klabis.common.tagging.TagId;
import com.klabis.common.tagging.TagSource;
import com.klabis.common.tagging.TagView;
import com.klabis.common.tagging.TaggableRef;
import com.klabis.common.tagging.TaggableType;
import com.klabis.common.tagging.application.TaggingPort;
import com.klabis.common.tagging.domain.Tag;
import com.klabis.common.users.Authority;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.hateoas.MediaTypes;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@CommonWebMvcTest
@DisplayName("TagController")
class TagControllerTest {

    private static final String TRAINER_TAG = "11111111-1111-1111-1111-111111111111";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TaggingPort taggingPort;

    @Nested
    @DisplayName("GET /api/tags")
    class ListTags {

        @Test
        @WithKlabisMockUser(authorities = Authority.TAGS_ASSIGN)
        @DisplayName("returns every tag for a holder of TAGS:ASSIGN over all tags")
        void shouldListTagsForAdministrator() throws Exception {
            when(taggingPort.listTags()).thenReturn(List.of(
                    Tag.define(new TagSource("TRAINING_GROUP", UUID.randomUUID()), "Dorost",
                            Set.of(TaggableType.EVENT, TaggableType.CALENDAR_ITEM))));

            mockMvc.perform(get("/api/tags").accept(MediaTypes.HAL_FORMS_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._embedded.tagResponseList[0].name").value("Dorost"))
                    .andExpect(jsonPath("$._embedded.tagResponseList[0].sourceKind").value("TRAINING_GROUP"))
                    .andExpect(jsonPath("$._embedded.tagResponseList[0].objectTypes[0]").value("EVENT"))
                    .andExpect(jsonPath("$._embedded.tagResponseList[0].objectTypes[1]").value("CALENDAR_ITEM"))
                    .andExpect(jsonPath("$._links.self.href").exists());
        }

        @Test
        @WithKlabisMockUser(targetGrants = @TargetGrant(authority = Authority.TAGS_ASSIGN, type = TargetType.TAG,
                ids = TRAINER_TAG))
        @DisplayName("is forbidden for a trainer holding TAGS:ASSIGN over a single tag")
        void shouldRejectTrainerWithTargetedGrant() throws Exception {
            mockMvc.perform(get("/api/tags").accept(MediaTypes.HAL_FORMS_JSON))
                    .andExpect(status().isForbidden());
        }

        @Test
        @WithKlabisMockUser(authorities = {Authority.EVENTS_MANAGE, Authority.GROUPS_TRAINING})
        @DisplayName("is forbidden for other permissions")
        void shouldRejectOtherPermissions() throws Exception {
            mockMvc.perform(get("/api/tags").accept(MediaTypes.HAL_FORMS_JSON))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("is unauthorized without authentication")
        void shouldRejectUnauthenticated() throws Exception {
            mockMvc.perform(get("/api/tags").accept(MediaTypes.HAL_FORMS_JSON))
                    .andExpect(status().isUnauthorized());
        }
    }

    @Nested
    @DisplayName("GET /api (root)")
    class RootLink {

        @Test
        @WithKlabisMockUser(authorities = Authority.TAGS_ASSIGN)
        @DisplayName("links the tag list for a holder of TAGS:ASSIGN over all tags")
        void shouldLinkTagsForAdministrator() throws Exception {
            mockMvc.perform(get("/api").accept(MediaTypes.HAL_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._links.tags.href").value(org.hamcrest.Matchers.endsWith("/api/tags")));
        }

        @Test
        @WithKlabisMockUser(targetGrants = @TargetGrant(authority = Authority.TAGS_ASSIGN, type = TargetType.TAG,
                ids = TRAINER_TAG))
        @DisplayName("omits the tag list link for a trainer holding TAGS:ASSIGN over a single tag")
        void shouldNotLinkTagsForTrainer() throws Exception {
            mockMvc.perform(get("/api").accept(MediaTypes.HAL_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._links.tags").doesNotExist());
        }
    }

    @Nested
    @DisplayName("GET /api/tags/options")
    class TagOptions {

        private final TagId dorost = TagId.generate();
        private final TagId zaci = TagId.generate();

        @Test
        @WithKlabisMockUser
        @DisplayName("lists every tag of the object type for any authenticated user")
        void shouldListAllOptions() throws Exception {
            when(taggingPort.options(TaggableType.EVENT))
                    .thenReturn(List.of(new TagView(dorost, "Dorost"), new TagView(zaci, "Žáci")));

            mockMvc.perform(get("/api/tags/options").param("objectType", "EVENT")
                            .accept(MediaTypes.HAL_FORMS_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.length()").value(2))
                    .andExpect(jsonPath("$[0].value").value(dorost.toString()))
                    .andExpect(jsonPath("$[0].prompt").value("Dorost"))
                    .andExpect(jsonPath("$[1].prompt").value("Žáci"));
        }

        @Test
        @WithKlabisMockUser
        @DisplayName("with assignable=true lists only the tags the caller may attach")
        void shouldListOnlyAssignableOptions() throws Exception {
            when(taggingPort.options(TaggableType.CALENDAR_ITEM))
                    .thenReturn(List.of(new TagView(dorost, "Dorost"), new TagView(zaci, "Žáci")));
            when(taggingPort.assignableTags(TaggableType.CALENDAR_ITEM)).thenReturn(Set.of(zaci));

            mockMvc.perform(get("/api/tags/options").param("objectType", "CALENDAR_ITEM")
                            .param("assignable", "true").accept(MediaTypes.HAL_FORMS_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.length()").value(1))
                    .andExpect(jsonPath("$[0].value").value(zaci.toString()));
        }

        @Test
        @WithKlabisMockUser
        @DisplayName("rejects an unknown object type")
        void shouldRejectUnknownObjectType() throws Exception {
            mockMvc.perform(get("/api/tags/options").param("objectType", "MEMBER")
                            .accept(MediaTypes.HAL_FORMS_JSON))
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("is unauthorized without authentication")
        void shouldRejectUnauthenticated() throws Exception {
            mockMvc.perform(get("/api/tags/options").param("objectType", "EVENT")
                            .accept(MediaTypes.HAL_FORMS_JSON))
                    .andExpect(status().isUnauthorized());
        }
    }

    @Nested
    @DisplayName("GET /api/tags/assigned/{objectType}/{objectId}")
    class AssignedTags {

        @Test
        @WithKlabisMockUser
        @DisplayName("returns the attached tags in the order given by the port (by name)")
        void shouldListAssignedTags() throws Exception {
            UUID eventId = UUID.randomUUID();
            TagId dorost = TagId.generate();
            TagId zaci = TagId.generate();
            when(taggingPort.tagsOf(new TaggableRef(TaggableType.EVENT, eventId)))
                    .thenReturn(List.of(new TagView(dorost, "Dorost"), new TagView(zaci, "Žáci")));

            mockMvc.perform(get("/api/tags/assigned/EVENT/{id}", eventId).accept(MediaTypes.HAL_FORMS_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.length()").value(2))
                    .andExpect(jsonPath("$[0].id").value(dorost.toString()))
                    .andExpect(jsonPath("$[0].name").value("Dorost"))
                    .andExpect(jsonPath("$[1].name").value("Žáci"));
        }

        @Test
        @WithKlabisMockUser
        @DisplayName("returns an empty array for an untagged object")
        void shouldReturnEmptyArray() throws Exception {
            UUID itemId = UUID.randomUUID();
            when(taggingPort.tagsOf(new TaggableRef(TaggableType.CALENDAR_ITEM, itemId))).thenReturn(List.of());

            mockMvc.perform(get("/api/tags/assigned/CALENDAR_ITEM/{id}", itemId).accept(MediaTypes.HAL_FORMS_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.length()").value(0));
        }

        @Test
        @DisplayName("is unauthorized without authentication")
        void shouldRejectUnauthenticated() throws Exception {
            mockMvc.perform(get("/api/tags/assigned/EVENT/{id}", UUID.randomUUID())
                            .accept(MediaTypes.HAL_FORMS_JSON))
                    .andExpect(status().isUnauthorized());
        }
    }
}
