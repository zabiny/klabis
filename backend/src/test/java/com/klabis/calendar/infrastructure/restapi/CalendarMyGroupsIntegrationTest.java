package com.klabis.calendar.infrastructure.restapi;

import com.klabis.events.domain.TransportOffer;

import com.klabis.CleanupTestData;
import com.klabis.TestApplicationConfiguration;
import com.klabis.common.users.Authority;
import com.klabis.events.application.EventManagementPort;
import com.klabis.events.application.EventRegistrationPort;
import com.klabis.events.domain.Event;
import com.klabis.events.domain.EventCreateEventBuilder;
import com.klabis.events.domain.EventRegisterCommandBuilder;
import com.klabis.events.domain.RegistrationDeadlines;
import com.klabis.common.tagging.TagId;
import com.klabis.common.tagging.application.TaggingPort;
import com.klabis.common.tagging.domain.Tag;
import com.klabis.groups.traininggroup.application.TrainingGroupManagementPort;
import com.klabis.groups.traininggroup.domain.AgeRange;
import com.klabis.groups.traininggroup.domain.TrainingGroup;
import com.klabis.members.AccessTestFixture;
import com.klabis.members.domain.Member;
import com.klabis.common.security.JwtParams;
import com.klabis.common.security.KlabisAuthenticationFactory;
import com.klabis.common.users.UserId;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.hateoas.MediaTypes;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.time.LocalDate;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({TestApplicationConfiguration.class, AccessTestFixture.class})
@CleanupTestData
@DisplayName("Calendar sections of a training group member - full-stack integration")
class CalendarMyGroupsIntegrationTest {

    private static final String ITEMS = "$._embedded.calendarItemDtoList";

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private AccessTestFixture fixture;
    @Autowired
    private TrainingGroupManagementPort trainingGroups;
    @Autowired
    private TaggingPort tagging;
    @Autowired
    private EventManagementPort eventManagement;
    @Autowired
    private EventRegistrationPort eventRegistration;

    private final LocalDate taggedDate = LocalDate.now().plusDays(10);
    private final LocalDate taggedDeadline = LocalDate.now().plusDays(5);
    private final LocalDate untaggedDate = LocalDate.now().plusDays(12);

    private TrainingGroup group;
    private Member trainee;
    private Event taggedEvent;
    private Event untaggedEvent;

    @BeforeEach
    void setUp() {
        trainee = fixture.adult("Cvicenec");
        Member trainer = fixture.adult("Trener");

        group = trainingGroups.createTrainingGroup(
                new TrainingGroup.CreateTrainingGroup("Dorost", trainer.getId(), new AgeRange(15, 17)));
        trainingGroups.addMemberToTrainingGroup(group.getId(), trainee.getId(), UserId.newId());

        taggedEvent = publishedEvent("Tagged event", taggedDate, taggedDeadline);
        untaggedEvent = publishedEvent("Untagged event", untaggedDate, LocalDate.now().plusDays(6));

        TagId groupTag = tagging.listTags().stream()
                .filter(tag -> tag.getName().equals("Dorost"))
                .map(Tag::getId)
                .findFirst().orElseThrow();
        SecurityContextHolder.getContext().setAuthentication(KlabisAuthenticationFactory.createAuthenticationToken(
                JwtParams.jwtTokenParams("TAGGER", new UserId(UUID.randomUUID()))
                        .withAuthorities(Authority.TAGS_ASSIGN, Authority.EVENTS_READ)));
        try {
            eventManagement.changeEventTags(taggedEvent.getId(), Set.of(groupTag));
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    @AfterEach
    void removeGroup() {
        trainingGroups.deleteTrainingGroup(group.getId());
    }

    @Test
    @DisplayName("my-groups section lists only the event items of events tagged with the member's group")
    void myGroupsSectionShowsTaggedEventItemsOnly() throws Exception {
        listItems("mySchedule=false&otherItems=false")
                .andExpect(status().isOk())
                .andExpect(jsonPath(ITEMS, hasSize(2)))
                .andExpect(jsonPath(ITEMS + "[*]._links.event.href", everyItem(endsWith(eventId(taggedEvent)))))
                .andExpect(jsonPath(ITEMS + "[*].startDate",
                        containsInAnyOrder(taggedDate.toString(), taggedDeadline.toString())));
    }

    @Test
    @DisplayName("my-schedule section lists the items of an event the member is registered for")
    void myScheduleSectionShowsRegisteredEvent() throws Exception {
        eventRegistration.registerMember(untaggedEvent.getId(), trainee.getId(),
                EventRegisterCommandBuilder.builder().siCardNumber("111111").build(), trainee.getId().toUserId());

        listItems("mySchedule=true&myGroups=false&otherItems=false")
                .andExpect(status().isOk())
                .andExpect(jsonPath(ITEMS, hasSize(1)))
                .andExpect(jsonPath(ITEMS + "[0]._links.event.href", endsWith(eventId(untaggedEvent))))
                .andExpect(jsonPath(ITEMS + "[0].startDate").value(untaggedDate.toString()));
    }

    private ResultActions listItems(String sections) throws Exception {
        return mockMvc.perform(get("/api/calendar-items?startDate={from}&endDate={to}&" + sections,
                LocalDate.now(), LocalDate.now().plusDays(30))
                .with(fixture.tokenFor(trainee, Authority.EVENTS_READ))
                .accept(MediaTypes.HAL_FORMS_JSON_VALUE));
    }

    private static String eventId(Event event) {
        return event.getId().value().toString();
    }

    private Event publishedEvent(String name, LocalDate date, LocalDate deadline) {
        Event event = eventManagement.createEvent(EventCreateEventBuilder.builder()
                .name(name)
                .eventDate(date)
                .organizer("ZBM")
                .coordinators(new LinkedHashSet<>())
                .registrationDeadlines(RegistrationDeadlines.of(deadline, null, null))
                .categories(List.of())
                .sharedAccommodationEnabled(false)
                .transportOffer(TransportOffer.none())
                .build());
        eventManagement.publishEvent(event.getId());
        return event;
    }
}
