package com.klabis.members.application;

import com.klabis.common.ApplicationClock;
import com.klabis.common.FixedApplicationClock;
import com.klabis.members.MemberId;
import com.klabis.members.MemberTestDataBuilder;
import com.klabis.members.MinorAgedOutEvent;
import com.klabis.members.domain.Member;
import com.klabis.members.domain.MemberFilter;
import com.klabis.members.domain.MemberRepository;
import com.klabis.members.domain.MissingDataItem;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("MemberAgeOutService")
class MemberAgeOutServiceTest {

    @Mock
    private MemberRepository memberRepository;

    @Mock
    private MemberCompletenessPort completenessPort;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    private MemberAgeOutService service() {
        return new MemberAgeOutService(memberRepository, completenessPort, eventPublisher, ApplicationClock.asClock());
    }

    @Test
    @FixedApplicationClock("2026-09-30T10:00:00Z")
    @DisplayName("should recompute and save completeness and publish event for each member turning 18")
    void shouldRecomputeSaveAndPublish() {
        LocalDate today = ApplicationClock.today();
        Member member = MemberTestDataBuilder.aMember()
                .withDateOfBirth(today.minusYears(18))
                .withDataIncomplete(false)
                .build();
        when(memberRepository.findAll(any(MemberFilter.class))).thenReturn(List.of(member));
        when(completenessPort.missingData(member)).thenReturn(Set.of(MissingDataItem.EMAIL));

        service().processMembersComingOfAge();

        ArgumentCaptor<MemberFilter> filter = ArgumentCaptor.forClass(MemberFilter.class);
        verify(memberRepository).findAll(filter.capture());
        assertThat(filter.getValue().status()).isEqualTo(MemberFilter.StatusFilter.ALL);
        assertThat(filter.getValue().bornOn()).containsExactly(today.minusYears(18));
        assertThat(member.isDataIncomplete()).isTrue();
        verify(memberRepository).save(member);
        verify(eventPublisher).publishEvent(new MinorAgedOutEvent(member.getId()));
    }

    @Test
    @FixedApplicationClock("2026-09-30T10:00:00Z")
    @DisplayName("should do nothing when nobody turns 18")
    void shouldDoNothingWhenNobodyTurns18() {
        when(memberRepository.findAll(any(MemberFilter.class))).thenReturn(List.of());

        service().processMembersComingOfAge();

        verify(memberRepository, never()).save(any());
        verify(eventPublisher, never()).publishEvent(any(Object.class));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("birthDatesPerDay")
    @DisplayName("looks up members born on the date they turn 18 today")
    void looksUpMembersTurning18Today(String description, LocalDate today, List<LocalDate> expectedBirthDates) {
        // Own Clock.fixed instead of @FixedApplicationClock: the date differs per parameter row
        Clock clock = Clock.fixed(today.atStartOfDay(ZoneOffset.UTC).toInstant(), ZoneOffset.UTC);

        new MemberAgeOutService(memberRepository, completenessPort, eventPublisher, clock).processMembersComingOfAge();

        ArgumentCaptor<MemberFilter> filter = ArgumentCaptor.forClass(MemberFilter.class);
        verify(memberRepository).findAll(filter.capture());
        assertThat(filter.getValue().bornOn()).containsExactlyInAnyOrderElementsOf(expectedBirthDates);
    }

    static Stream<Arguments> birthDatesPerDay() {
        return Stream.of(
                Arguments.of("leap-day born turn adult on 1 March in a non-leap year", LocalDate.of(2026, 3, 1),
                        List.of(LocalDate.of(2008, 3, 1), LocalDate.of(2008, 2, 29))),
                Arguments.of("leap-day born are not adult on 28 February in a non-leap year", LocalDate.of(2026, 2, 28),
                        List.of(LocalDate.of(2008, 2, 28))),
                Arguments.of("nobody turns 18 on 29 February itself", LocalDate.of(2028, 2, 29), List.of()),
                Arguments.of("ordinary day has only the matching birth date", LocalDate.of(2026, 9, 30),
                        List.of(LocalDate.of(2008, 9, 30))));
    }
}
