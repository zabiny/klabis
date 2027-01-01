package com.klabis;

import com.klabis.calendar.domain.CalendarFeedToken;
import com.klabis.calendar.domain.CalendarFeedTokenRepository;
import com.klabis.common.concurrency.ConcurrencyConflicts;
import com.klabis.events.application.EventManagementPort;
import com.klabis.events.domain.Event;
import com.klabis.events.domain.EventCreateEventBuilder;
import com.klabis.events.domain.EventRepository;
import com.klabis.events.domain.RegistrationDeadlines;
import com.klabis.members.AccessTestFixture;
import com.klabis.members.domain.Member;
import com.klabis.members.domain.MemberRepository;
import io.micrometer.core.instrument.Meter;
import io.micrometer.core.instrument.MeterRegistry;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.annotation.Import;
import org.springframework.core.env.Environment;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;

import java.time.LocalDate;
import java.util.LinkedHashSet;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
@Import({TestApplicationConfiguration.class, AccessTestFixture.class})
@CleanupTestData
@ExtendWith(OutputCaptureExtension.class)
@DisplayName("Recording of changes refused at the same moment")
class ConcurrencyConflictRecordingIntegrationTest {

    @Autowired
    private MeterRegistry meterRegistry;

    @Autowired
    private Environment environment;

    @Autowired
    private AccessTestFixture fixture;

    @Autowired
    private EventManagementPort eventManagement;

    @Autowired
    private EventRepository eventRepository;

    @Autowired
    private MemberRepository memberRepository;

    @Autowired
    private CalendarFeedTokenRepository tokenRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Test
    @DisplayName("has a counter for every area and kind from the start, without the metrics profile")
    void shouldHaveAllCountersFromTheStart() {
        assertThat(environment.getActiveProfiles()).doesNotContain("metrics");

        List<String> counters = meterRegistry.find(ConcurrencyConflicts.METRIC_NAME).meters().stream()
                .map(Meter::getId)
                .map(id -> id.getTag("area") + " " + id.getTag("kind"))
                .toList();

        assertThat(counters).containsExactlyInAnyOrder(
                "calendar same-moment",
                "calendar-feed-token same-moment",
                "category-preset same-moment",
                "discipline same-moment",
                "event same-moment",
                "event-type same-moment",
                "fee-selection-campaign same-moment",
                "group same-moment",
                "legal-guardian same-moment",
                "member same-moment",
                "member-account same-moment",
                "membership-fee-group same-moment",
                "membership-fee-type same-moment",
                "notification same-moment",
                "notification-device same-moment",
                "notification-preferences same-moment",
                "password-setup-token same-moment",
                "sync-record same-moment",
                "tag same-moment",
                "user same-moment",
                "user-permissions same-moment",
                "event outdated-form",
                "registration outdated-form",
                "member outdated-form");
    }

    @Test
    @DisplayName("counts a refused save of an event and logs it")
    void shouldRecordRefusedEvent(CapturedOutput output) {
        Event created = eventManagement.createEvent(EventCreateEventBuilder.builder()
                .name("Secret meeting of Novak")
                .eventDate(LocalDate.now().plusDays(30))
                .organizer("ZBM")
                .coordinators(new LinkedHashSet<>())
                .registrationDeadlines(RegistrationDeadlines.none())
                .categories(List.of())
                .sharedAccommodationEnabled(false)
                .build());
        Event current = eventRepository.findById(created.getId()).orElseThrow();
        Event outdated = eventRepository.findById(created.getId()).orElseThrow();
        eventRepository.save(current);
        double before = count("event");

        assertThatThrownBy(() -> eventRepository.save(outdated))
                .isInstanceOf(OptimisticLockingFailureException.class);

        assertThat(count("event")).isEqualTo(before + 1);
        assertThat(conflictLines(output)).singleElement().asString()
                .contains("WARN", "area=event, kind=same-moment", "id=" + created.getId().value(), "version=")
                .doesNotContain("Secret meeting");
    }

    @Test
    @DisplayName("counts a refused save of a member and logs it without personal data")
    void shouldRecordRefusedMember(CapturedOutput output) {
        Member created = fixture.adult("Tajny");
        Member current = memberRepository.findById(created.getId()).orElseThrow();
        Member outdated = memberRepository.findById(created.getId()).orElseThrow();
        memberRepository.save(current);
        double before = count("member");

        assertThatThrownBy(() -> memberRepository.save(outdated))
                .isInstanceOf(OptimisticLockingFailureException.class);

        assertThat(count("member")).isEqualTo(before + 1);
        assertThat(conflictLines(output)).singleElement().asString()
                .contains("area=member, kind=same-moment", "id=" + created.getId().value())
                .doesNotContain("Tajny", created.getRegistrationNumber().getValue());
    }

    @Test
    @DisplayName("counts the second of two first calendar feed tokens generated at once")
    void shouldRecordRefusedFirstToken() {
        Member member = fixture.adult("Kalendar");
        CalendarFeedToken first = CalendarFeedToken.generate(member.getId().toUserId(), passwordEncoder).token();
        CalendarFeedToken second = CalendarFeedToken.generate(member.getId().toUserId(), passwordEncoder).token();
        tokenRepository.save(first);
        double before = count("calendar-feed-token");

        assertThatThrownBy(() -> tokenRepository.save(second))
                .isInstanceOf(OptimisticLockingFailureException.class);

        assertThat(count("calendar-feed-token")).isEqualTo(before + 1);
    }

    private double count(String area) {
        return meterRegistry.get(ConcurrencyConflicts.METRIC_NAME)
                .tags("area", area, "kind", "same-moment")
                .counter()
                .count();
    }

    private static List<String> conflictLines(CapturedOutput output) {
        return output.getOut().lines().filter(line -> line.contains("Update conflict")).toList();
    }
}
