package com.klabis.common.timetravel;

import com.klabis.events.domain.TransportOffer;

import com.klabis.CleanupTestData;
import com.klabis.TestApplicationConfiguration;
import com.klabis.common.ApplicationClock;
import com.klabis.common.timetravel.application.TimeTravel;
import com.klabis.common.timetravel.application.TimeTravelState;
import com.klabis.events.application.EventManagementPort;
import com.klabis.events.application.MemberRegistrationSanctionPort;
import com.klabis.events.domain.Event;
import com.klabis.events.domain.EventCreateEventBuilder;
import com.klabis.events.domain.EventStatus;
import com.klabis.events.domain.RegistrationDeadlines;
import com.klabis.groups.traininggroup.application.TrainingGroupManagementPort;
import com.klabis.groups.traininggroup.domain.AgeRange;
import com.klabis.groups.traininggroup.domain.TrainingGroup;
import com.klabis.groups.traininggroup.domain.TrainingGroupFilter;
import com.klabis.groups.traininggroup.domain.TrainingGroupRepository;
import com.klabis.members.AccessTestFixture;
import com.klabis.members.Members;
import com.klabis.members.domain.Member;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.ClientAuthenticationMethod;
import org.springframework.security.oauth2.server.authorization.OAuth2Authorization;
import org.springframework.security.oauth2.server.authorization.OAuth2AuthorizationService;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClient;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClientRepository;
import org.springframework.test.context.ActiveProfiles;

import java.time.LocalDate;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles({"test", "time-travel"})
@Import({TestApplicationConfiguration.class, AccessTestFixture.class})
@CleanupTestData
@DisplayName("Time travel reset - full-stack integration")
class TimeTravelResetIntegrationTest {

    @Autowired
    private TimeTravel timeTravel;
    @Autowired
    private AccessTestFixture fixture;
    @Autowired
    private Members members;
    @Autowired
    private EventManagementPort events;
    @Autowired
    private TrainingGroupManagementPort trainingGroups;
    @Autowired
    private TrainingGroupRepository trainingGroupRepository;
    @Autowired
    private MemberRegistrationSanctionPort sanctions;
    @Autowired
    private OAuth2AuthorizationService authorizationService;
    @Autowired
    private RegisteredClientRepository clients;

    @AfterEach
    void resetClock() {
        ApplicationClock.reset();
    }

    @Test
    @DisplayName("reset returns data, caches and time to the state before the first advance and keeps sign-ins")
    void resetRestoresStateBeforeFirstAdvance() {
        Member original = fixture.adult("Puvodni");
        Member sanctioned = fixture.adult("Sankcionovany");
        TrainingGroup deletedLater = trainingGroups.createTrainingGroup(
                new TrainingGroup.CreateTrainingGroup("Smazana", original.getId(), new AgeRange(10, 12)));
        Event event = publishedEvent("Zitrejsi zavod", LocalDate.now().plusDays(1));
        RegisteredClient client = registeredClient();
        int membersBefore = members.findAllIds().size();

        timeTravel.advanceOneDay();
        timeTravel.advanceOneDay();
        TimeTravelState afterAdvances = timeTravel.advanceOneDay();

        assertThat(afterAdvances.offset().days()).isEqualTo(3);
        assertThat(events.getEvent(event.getId(), true).getStatus()).isEqualTo(EventStatus.FINISHED);
        Member createdWhileTravelling = fixture.adult("Cestovatel");
        TrainingGroup createdGroup = trainingGroups.createTrainingGroup(
                new TrainingGroup.CreateTrainingGroup("Nova", original.getId(), new AgeRange(13, 15)));
        trainingGroups.deleteTrainingGroup(deletedLater.getId());
        sanctions.applyMissedSelectionSanction(sanctioned.getId());
        assertThat(sanctions.isMemberBlocked(sanctioned.getId())).isTrue();
        String authorizationId = saveAuthorization(client);

        TimeTravelState afterReset = timeTravel.reset();

        assertThat(afterReset.offset().days()).isZero();
        assertThat(ApplicationClock.today()).isEqualTo(LocalDate.now());
        assertThat(members.findAllIds()).hasSize(membersBefore).doesNotContain(createdWhileTravelling.getId());
        assertThat(events.getEvent(event.getId(), true).getStatus()).isEqualTo(EventStatus.ACTIVE);
        assertThat(trainingGroups.getTrainingGroup(deletedLater.getId())).isNotNull();
        assertThat(trainingGroupRepository.findAll(TrainingGroupFilter.all())).extracting(TrainingGroup::getId)
                .doesNotContain(createdGroup.getId());
        assertThat(sanctions.isMemberBlocked(sanctioned.getId())).isFalse();
        assertThat(authorizationService.findById(authorizationId)).isNotNull();

        trainingGroups.deleteTrainingGroup(deletedLater.getId());
    }

    private RegisteredClient registeredClient() {
        RegisteredClient client = RegisteredClient.withId(UUID.randomUUID().toString())
                .clientId("time-travel-" + UUID.randomUUID())
                .clientAuthenticationMethod(ClientAuthenticationMethod.NONE)
                .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
                .redirectUri("http://localhost/callback")
                .build();
        clients.save(client);
        return client;
    }

    private String saveAuthorization(RegisteredClient client) {
        OAuth2Authorization authorization = OAuth2Authorization.withRegisteredClient(client)
                .principalName("ZBM9000")
                .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
                .build();
        authorizationService.save(authorization);
        return authorization.getId();
    }

    private Event publishedEvent(String name, LocalDate date) {
        Event event = events.createEvent(EventCreateEventBuilder.builder()
                .name(name)
                .eventDate(date)
                .organizer("ZBM")
                .coordinators(new LinkedHashSet<>())
                .registrationDeadlines(RegistrationDeadlines.of(date, null, null))
                .categories(List.of())
                .sharedAccommodationEnabled(false)
                .transportOffer(TransportOffer.none())
                .build());
        events.publishEvent(event.getId());
        return event;
    }
}
