package com.klabis.members.application;

import com.klabis.common.domain.AuditMetadata;
import com.klabis.members.MemberId;
import com.klabis.members.Members;
import com.klabis.members.MemberTestDataBuilder;
import com.klabis.members.domain.DeactivationReason;
import com.klabis.members.domain.Member;
import com.klabis.members.domain.MemberFilter;
import com.klabis.members.domain.MemberRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import com.klabis.members.MemberDto;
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
    @DisplayName("findAllIds returns ids of active and suspended members")
    void findAllIdsIncludesSuspended() {
        Member active = persisted(aMember()).build();
        Member suspended = persisted(aMember()).suspended(DeactivationReason.ODHLASKA, "Odhláška").build();
        when(memberRepository.findAll()).thenReturn(List.of(active, suspended));

        assertThat(new MembersImpl(memberRepository, CLOCK, memberContactPort).findAllIds())
                .containsExactlyInAnyOrder(active.getId(), suspended.getId());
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

    @Test
    @DisplayName("findAccommodationDataByIds without ids queries nothing")
    void accommodationDataNoIds() {
        assertThat(new MembersImpl(memberRepository, CLOCK, memberContactPort).findAccommodationDataByIds(List.of()))
                .isEmpty();
        verifyNoInteractions(memberRepository);
    }

    @Nested
    @DisplayName("findActiveBetween")
    class FindActiveBetween {

        private static final LocalDate FROM = LocalDate.of(2026, 1, 1);
        private static final LocalDate TO = LocalDate.of(2026, 12, 31);

        private Member registeredOn(String date, boolean active, String suspendedOn) {
            Instant created = LocalDate.parse(date).atStartOfDay().toInstant(ZoneOffset.UTC);
            MemberTestDataBuilder builder = aMember()
                    .withAuditMetadata(new AuditMetadata(created, "test", created, "test", 1L))
                    .withActive(active);
            if (suspendedOn != null) {
                builder = builder.suspended(DeactivationReason.ODHLASKA, "x")
                        .suspendedAt(LocalDate.parse(suspendedOn).atStartOfDay().toInstant(ZoneOffset.UTC));
            }
            return builder.build();
        }

        private Map<MemberId, MemberDto> find(Member... members) {
            when(memberRepository.findAll(MemberFilter.all())).thenReturn(List.of(members));
            return new MembersImpl(memberRepository, CLOCK, memberContactPort).findActiveBetween(FROM, TO);
        }

        @Test
        @DisplayName("includes an active member registered before the range")
        void activeMember() {
            Member active = registeredOn("2020-03-01", true, null);

            assertThat(find(active)).containsOnlyKeys(active.getId());
        }

        @Test
        @DisplayName("includes a member suspended during the range")
        void suspendedDuringRange() {
            Member suspended = registeredOn("2020-03-01", false, "2026-05-10");

            assertThat(find(suspended)).containsOnlyKeys(suspended.getId());
        }

        @Test
        @DisplayName("leaves out a member suspended before the range")
        void suspendedBeforeRange() {
            Member suspended = registeredOn("2020-03-01", false, "2025-11-30");

            assertThat(find(suspended)).isEmpty();
        }

        @Test
        @DisplayName("leaves out a member registered after the range")
        void registeredAfterRange() {
            Member late = registeredOn("2027-01-02", true, null);

            assertThat(find(late)).isEmpty();
        }

        @Test
        @DisplayName("includes a member registered on the last day of the range")
        void registeredOnLastDay() {
            Member lastDay = registeredOn("2026-12-31", true, null);

            assertThat(find(lastDay)).containsOnlyKeys(lastDay.getId());
        }
    }

    private static EffectiveContact contactWithPhone(String phone, String guardianName) {
        return new EffectiveContact(EffectiveContact.Value.EMPTY, new EffectiveContact.Value(phone, guardianName));
    }

    @Nested
    @DisplayName("activeMemberOptionsExcluding")
    class ActiveMemberOptionsExcluding {

        private final Member adam = persisted(aMember().withName("Adam", "Novák").withRegistrationNumber("ZBM0001")).build();
        private final Member cyril = persisted(aMember().withName("Cyril", "Malý").withRegistrationNumber("ZBM0002")).build();
        private final Member cenek = persisted(aMember().withName("Čeněk", "Velký").withRegistrationNumber("ZBM0003")).build();
        private final Member david = persisted(aMember().withName("David", "Dlouhý").withRegistrationNumber("ZBM0004")).build();

        private List<Members.MemberOption> optionsWithout(MemberId... excluded) {
            when(memberRepository.findAll(MemberFilter.activeOnly())).thenReturn(List.of(david, cenek, adam, cyril));
            return new MembersImpl(memberRepository, CLOCK, memberContactPort)
                    .activeMemberOptionsExcluding(List.of(excluded));
        }

        @Test
        @DisplayName("lists all active members in Czech order when nobody is excluded")
        void allActiveInCzechOrder() {
            assertThat(optionsWithout()).containsExactly(
                    new Members.MemberOption(adam.getId(), "Adam Novák (ZBM0001)"),
                    new Members.MemberOption(cyril.getId(), "Cyril Malý (ZBM0002)"),
                    new Members.MemberOption(cenek.getId(), "Čeněk Velký (ZBM0003)"),
                    new Members.MemberOption(david.getId(), "David Dlouhý (ZBM0004)"));
        }

        @Test
        @DisplayName("drops the excluded members")
        void dropsExcluded() {
            assertThat(optionsWithout(cenek.getId(), adam.getId()))
                    .extracting(Members.MemberOption::memberId)
                    .containsExactly(cyril.getId(), david.getId());
        }
    }
}
