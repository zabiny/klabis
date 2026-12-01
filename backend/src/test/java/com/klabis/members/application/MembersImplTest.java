package com.klabis.members.application;

import com.klabis.members.MemberId;
import com.klabis.members.domain.MemberRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("MembersImpl.isMinor")
class MembersImplTest {

    private static final MemberId MEMBER = new MemberId(UUID.randomUUID());
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-06-15T10:00:00Z"), ZoneOffset.UTC);

    @Mock
    private MemberRepository memberRepository;

    private boolean isMinorBornOn(LocalDate dateOfBirth) {
        when(memberRepository.findDateOfBirth(MEMBER)).thenReturn(Optional.of(dateOfBirth));
        return new MembersImpl(memberRepository, CLOCK).isMinor(MEMBER);
    }

    @Test
    @DisplayName("is a minor the day before the 18th birthday")
    void minorDayBeforeBirthday() {
        assertThat(isMinorBornOn(LocalDate.of(2008, 6, 16))).isTrue();
    }

    @Test
    @DisplayName("is an adult on the 18th birthday, by the injected clock")
    void adultOnBirthday() {
        assertThat(isMinorBornOn(LocalDate.of(2008, 6, 15))).isFalse();
    }

    @Test
    @DisplayName("an unknown member is not a minor")
    void unknownMember() {
        when(memberRepository.findDateOfBirth(MEMBER)).thenReturn(Optional.empty());

        assertThat(new MembersImpl(memberRepository, CLOCK).isMinor(MEMBER)).isFalse();
    }
}
