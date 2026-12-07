package com.klabis.common.tagging.infrastructure.restapi;

import com.klabis.common.CommonWebMvcTest;
import com.klabis.common.TargetGrant;
import com.klabis.common.WithKlabisMockUser;
import com.klabis.common.authorization.TargetType;
import com.klabis.common.tagging.TagSource;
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
}
