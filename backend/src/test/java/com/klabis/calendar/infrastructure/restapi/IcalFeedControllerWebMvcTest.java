package com.klabis.calendar.infrastructure.restapi;

import com.klabis.calendar.CalendarWebMvcTest;
import com.klabis.calendar.application.IcalFeedPort;
import com.klabis.common.users.UserId;
import com.klabis.members.MemberId;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@DisplayName("IcalFeedController API tests")
@CalendarWebMvcTest
class IcalFeedControllerWebMvcTest {

    private static final UserId USER_ID = new UserId(UUID.fromString("cccccccc-cccc-cccc-cccc-cccccccccccc"));

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private IcalFeedPort icalFeedPort;

    @Test
    @DisplayName("Cache-Control header → max-age=600, public, no-transform")
    void response_includesCacheControlHeader() throws Exception {
        when(icalFeedPort.getMySchedule(MemberId.fromUserId(USER_ID)))
                .thenReturn(new IcalFeedPort.IcalFeed(List.of(), Instant.parse("2026-05-21T10:00:00Z")));

        // the iCal token filter is not part of the slice: authenticate with the principal it would set
        mockMvc.perform(get("/ical/my-schedule.ics").param("token", "raw")
                        .with(authentication(new TestingAuthenticationToken(USER_ID, null, List.of()))))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", containsString("max-age=600")))
                .andExpect(header().string("Cache-Control", containsString("public")))
                .andExpect(header().string("Cache-Control", containsString("no-transform")));
    }
}
