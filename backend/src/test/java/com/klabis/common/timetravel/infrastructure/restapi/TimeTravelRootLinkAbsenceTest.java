package com.klabis.common.timetravel.infrastructure.restapi;

import com.klabis.common.CommonWebMvcTest;
import com.klabis.common.WithKlabisMockUser;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import com.klabis.common.timetravel.application.TimeTravel;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.hateoas.MediaTypes;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@CommonWebMvcTest
@DisplayName("Time travel without the profile")
class TimeTravelRootLinkAbsenceTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ApplicationContext context;

    @Test
    @DisplayName("no TimeTravel bean exists")
    void shouldNotCreateTimeTravelBean() {
        assertThat(context.getBeanProvider(TimeTravel.class).getIfAvailable()).isNull();
    }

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
