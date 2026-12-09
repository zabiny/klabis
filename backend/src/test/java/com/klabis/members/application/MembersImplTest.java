package com.klabis.members.application;

import com.klabis.members.MemberId;
import com.klabis.members.domain.Member;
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
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static com.klabis.members.MemberTestDataBuilder.aMember;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("MembersImpl")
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
    @DisplayName("decides minority by the injected clock")
    void usesInjectedClock() {
        assertThat(isMinorBornOn(LocalDate.of(2008, 6, 16))).isTrue();
    }

    @Test
    @DisplayName("an unknown member is not a minor")
    void unknownMember() {
        when(memberRepository.findDateOfBirth(MEMBER)).thenReturn(Optional.empty());

        assertThat(new MembersImpl(memberRepository, CLOCK).isMinor(MEMBER)).isFalse();
    }

    @Test
    @DisplayName("birthDatesOf returns the birth date per known member")
    void birthDatesOf() {
        Member member = aMember().withDateOfBirth(LocalDate.of(2014, 12, 20)).build();
        when(memberRepository.findAllByIds(List.of(member.getId()))).thenReturn(List.of(member));

        assertThat(new MembersImpl(memberRepository, CLOCK).birthDatesOf(List.of(member.getId())))
                .containsExactly(Map.entry(member.getId(), LocalDate.of(2014, 12, 20)));
    }

    @Test
    @DisplayName("birthDatesOf without ids queries nothing")
    void birthDatesOfNoIds() {
        assertThat(new MembersImpl(memberRepository, CLOCK).birthDatesOf(List.of())).isEmpty();
        verifyNoInteractions(memberRepository);
    }
}
