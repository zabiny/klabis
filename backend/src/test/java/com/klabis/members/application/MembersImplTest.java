package com.klabis.members.application;

import com.klabis.common.domain.AuditMetadata;
import com.klabis.members.MemberId;
import com.klabis.members.MemberTestDataBuilder;
import com.klabis.members.domain.DeactivationReason;
import com.klabis.members.domain.Member;
import com.klabis.members.domain.MemberFilter;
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

    @Mock
    private MemberContactPort memberContactPort;

    private static MemberTestDataBuilder persisted(MemberTestDataBuilder builder) {
        Instant now = Instant.now();
        return builder.withAuditMetadata(new AuditMetadata(now, "test", now, "test", 1L));
    }

    private boolean isMinorBornOn(LocalDate dateOfBirth) {
        when(memberRepository.findDateOfBirth(MEMBER)).thenReturn(Optional.of(dateOfBirth));
        return new MembersImpl(memberRepository, CLOCK, memberContactPort).isMinor(MEMBER);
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

        assertThat(new MembersImpl(memberRepository, CLOCK, memberContactPort).isMinor(MEMBER)).isFalse();
    }

    @Test
    @DisplayName("birthDatesOf returns the birth date per known member")
    void birthDatesOf() {
        Member member = aMember().withDateOfBirth(LocalDate.of(2014, 12, 20)).build();
        when(memberRepository.findAllByIds(List.of(member.getId()))).thenReturn(List.of(member));

        assertThat(new MembersImpl(memberRepository, CLOCK, memberContactPort).birthDatesOf(List.of(member.getId())))
                .containsExactly(Map.entry(member.getId(), LocalDate.of(2014, 12, 20)));
    }

    @Test
    @DisplayName("birthDatesOf without ids queries nothing")
    void birthDatesOfNoIds() {
        assertThat(new MembersImpl(memberRepository, CLOCK, memberContactPort).birthDatesOf(List.of())).isEmpty();
        verifyNoInteractions(memberRepository);
    }

    @Test
    @DisplayName("findActiveByIds leaves out suspended members")
    void findActiveByIdsSkipsSuspended() {
        Member active = persisted(aMember()).build();
        Member suspended = persisted(aMember()).suspended(DeactivationReason.ODHLASKA, "Odhláška").build();
        List<MemberId> ids = List.of(active.getId(), suspended.getId());
        when(memberRepository.findAllByIds(ids)).thenReturn(List.of(active, suspended));

        assertThat(new MembersImpl(memberRepository, CLOCK, memberContactPort).findActiveByIds(ids)).containsOnlyKeys(active.getId());
    }

    @Test
    @DisplayName("findActiveByIds without ids queries nothing")
    void findActiveByIdsNoIds() {
        assertThat(new MembersImpl(memberRepository, CLOCK, memberContactPort).findActiveByIds(List.of())).isEmpty();
        verifyNoInteractions(memberRepository);
    }

    @Test
    @DisplayName("findAllActive indexes the active members by id")
    void findAllActive() {
        Member member = persisted(aMember()).build();
        when(memberRepository.findAll(MemberFilter.activeOnly())).thenReturn(List.of(member));

        assertThat(new MembersImpl(memberRepository, CLOCK, memberContactPort).findAllActive()).containsOnlyKeys(member.getId());
    }

    @Test
    @DisplayName("findEffectiveTelephonesByIds returns the effective telephone, the guardian's for a minor, and skips members without one")
    void effectiveTelephones() {
        Member withOwn = aMember().build();
        Member minor = aMember().build();
        Member withNone = aMember().build();
        List<MemberId> ids = List.of(withOwn.getId(), minor.getId(), withNone.getId());
        when(memberRepository.findAllByIds(ids)).thenReturn(List.of(withOwn, minor, withNone));
        when(memberContactPort.effectiveContactOf(withOwn)).thenReturn(contactWithPhone("+420111222333", null));
        when(memberContactPort.effectiveContactOf(minor)).thenReturn(contactWithPhone("+420777888999", "Jana Nováková"));
        when(memberContactPort.effectiveContactOf(withNone)).thenReturn(EffectiveContact.EMPTY);

        assertThat(new MembersImpl(memberRepository, CLOCK, memberContactPort).findEffectiveTelephonesByIds(ids))
                .containsExactlyInAnyOrderEntriesOf(Map.of(
                        withOwn.getId(), "+420111222333",
                        minor.getId(), "+420777888999"));
    }

    @Test
    @DisplayName("findEffectiveTelephonesByIds without ids queries nothing")
    void effectiveTelephonesNoIds() {
        assertThat(new MembersImpl(memberRepository, CLOCK, memberContactPort).findEffectiveTelephonesByIds(List.of()))
                .isEmpty();
        verifyNoInteractions(memberRepository, memberContactPort);
    }

    private static EffectiveContact contactWithPhone(String phone, String guardianName) {
        return new EffectiveContact(EffectiveContact.Value.EMPTY, new EffectiveContact.Value(phone, guardianName));
    }
}
