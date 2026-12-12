package com.klabis.members.infrastructure.listeners;

import com.klabis.CleanupTestData;
import com.klabis.KlabisModuleTest;
import com.klabis.TestApplicationConfiguration;
import com.klabis.common.ApplicationClock;
import com.klabis.common.FixedApplicationClock;
import com.klabis.common.timetravel.ApplicationTimeAdvanced;
import com.klabis.common.timetravel.domain.TimeOffset;
import com.klabis.members.MinorAgedOutEvent;
import com.klabis.members.application.RegistrationPort;
import com.klabis.members.domain.Address;
import com.klabis.members.domain.BirthNumber;
import com.klabis.members.domain.Country;
import com.klabis.members.domain.EmailAddress;
import com.klabis.members.domain.Gender;
import com.klabis.members.domain.Member;
import com.klabis.members.domain.Nationality;
import com.klabis.members.domain.PersonalInformation;
import com.klabis.members.domain.PhoneNumber;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.modulith.test.ApplicationModuleTest;
import org.springframework.context.event.EventListener;
import org.springframework.boot.test.context.TestComponent;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@KlabisModuleTest(extraIncludes = "sync")
@ActiveProfiles({"test", "time-travel"})
@CleanupTestData
@Import({TestApplicationConfiguration.class, TimeTravelMembersListenerTest.AgedOutRecorder.class})
@DisplayName("Members reaction to time travel")
class TimeTravelMembersListenerTest {

    @TestComponent
    static class AgedOutRecorder {
        final List<MinorAgedOutEvent> events = new ArrayList<>();

        @EventListener
        void on(MinorAgedOutEvent event) {
            events.add(event);
        }
    }

    @Autowired
    private ApplicationEventPublisher publisher;
    @Autowired
    private RegistrationPort registrationPort;
    @Autowired
    private AgedOutRecorder recorder;

    @Test
    @FixedApplicationClock("2026-06-15T10:00:00Z")
    @DisplayName("treats a member turning 18 on the new day as an adult before publishEvent returns")
    void treatsMemberTurning18AsAdult() {
        LocalDate newToday = ApplicationClock.today();
        Member member = registrationPort.registerMember(new RegistrationPort.RegisterNewMember(
                PersonalInformation.of("Eva", "Osmnáctá", newToday.minusYears(18), Nationality.of("CZ"),
                        Gender.FEMALE),
                Address.of("Hlavní 1", "Praha", "11000", Country.of("CZ")),
                EmailAddress.of("eva.osmnacta@example.com"),
                PhoneNumber.of("+420777111222"),
                BirthNumber.of("900101/1234"),
                null, null, List.of(), null));
        recorder.events.clear();

        publisher.publishEvent(new ApplicationTimeAdvanced(newToday, TimeOffset.none()));

        assertThat(recorder.events).containsExactly(new MinorAgedOutEvent(member.getId()));
    }
}
