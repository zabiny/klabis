package com.klabis.common.timetravel.infrastructure.restapi;

import com.klabis.common.CommonWebMvcTest;
import com.klabis.common.WithKlabisMockUser;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.hateoas.MediaTypes;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@CommonWebMvcTest
@DisplayName("Time travel without the profile")
class TimeTravelRootLinkAbsenceTest {

    @Autowired
    private MockMvc mockMvc;


    @Test
    @WithKlabisMockUser
    @DisplayName("root carries no timeTravel link")
    void shouldNotLinkTimeTravel() throws Exception {
        mockMvc.perform(get("/api").accept(MediaTypes.HAL_JSON_VALUE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$._links.timeTravel").doesNotExist());
    }

    @Test
    @WithKlabisMockUser
    @DisplayName("the time-travel resource does not exist")
    void shouldNotExposeResource() throws Exception {
        mockMvc.perform(get("/api/time-travel").accept(MediaTypes.HAL_FORMS_JSON))
                .andExpect(status().isNotFound());
    }
}
