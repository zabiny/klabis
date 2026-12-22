package com.klabis.members.application;

import com.klabis.common.authorization.AuthorizationEvaluator;
import com.klabis.common.users.Authority;
import com.klabis.common.users.UserId;
import com.klabis.members.MemberId;
import com.klabis.members.MemberTestDataBuilder;
import com.klabis.members.domain.Member;
import com.klabis.members.domain.MemberFilter;
import com.klabis.members.domain.MemberRepository;
import com.klabis.members.domain.MissingDataItem;
import com.klabis.members.legalguardiangroup.application.LegalGuardianGroupPort;
import com.klabis.members.legalguardiangroup.domain.LegalGuardianGroup;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("MemberViewService")
class MemberViewServiceTest {

    private static final Pageable PAGE = PageRequest.of(0, 10);

    @Mock
    private ManagementPort managementPort;
    @Mock
    private MemberRepository memberRepository;
    @Mock
    private LegalGuardianGroupPort legalGuardianGroupPort;
    @Mock
    private MemberCompletenessPort memberCompletenessPort;
    @Mock
    private MemberContactPort memberContactPort;
    @Mock
    private AuthorizationEvaluator authorizationEvaluator;

    private MemberViewService service;

    @BeforeEach
    void setUp() {
        service = new MemberViewService(managementPort, memberRepository, legalGuardianGroupPort,
                memberCompletenessPort, memberContactPort, authorizationEvaluator);
    }

    @Nested
    @DisplayName("listMembers")
    class ListMembers {

        private MemberFilter listedWith(MemberListQuery query) {
            when(memberRepository.findAll(any(MemberFilter.class), any(Pageable.class)))
                    .thenReturn(new PageImpl<>(List.of()));
            service.listMembers(query, PAGE);
            ArgumentCaptor<MemberFilter> filter = ArgumentCaptor.forClass(MemberFilter.class);
            verify(memberRepository).findAll(filter.capture(), any(Pageable.class));
            return filter.getValue();
        }

        @Test
        @DisplayName("a members manager gets the requested status and incomplete filter")
        void managerGetsRequestedFilter() {
            when(authorizationEvaluator.has(Authority.MEMBERS_MANAGE)).thenReturn(true);

            MemberFilter filter = listedWith(
                    new MemberListQuery(MemberFilter.StatusFilter.ALL, "novak", true, false));

            assertThat(filter).isEqualTo(new MemberFilter(MemberFilter.StatusFilter.ALL, "novak", true));
        }

        @Test
        @DisplayName("a missing status means active members")
        void missingStatusMeansActive() {
            when(authorizationEvaluator.has(Authority.MEMBERS_MANAGE)).thenReturn(true);

            assertThat(listedWith(new MemberListQuery(null, null, false, false)).status())
                    .isEqualTo(MemberFilter.StatusFilter.ACTIVE);
        }

        @Test
        @DisplayName("a caller without MEMBERS:MANAGE is shown active members and cannot filter incomplete ones")
        void regularCallerIsRestricted() {
            when(authorizationEvaluator.has(Authority.MEMBERS_MANAGE)).thenReturn(false);

            MemberFilter filter = listedWith(
                    new MemberListQuery(MemberFilter.StatusFilter.INACTIVE, "novak", true, false));

            assertThat(filter).isEqualTo(new MemberFilter(MemberFilter.StatusFilter.ACTIVE, "novak", false));
        }

        @Test
        @DisplayName("resolves the effective contact of every row when the query asks for it")
        void resolvesContactWhenAsked() {
            Member member = MemberTestDataBuilder.aMemberWithId(UUID.randomUUID()).build();
            EffectiveContact contact = new EffectiveContact(
                    new EffectiveContact.Value("jan@example.com", "Jan Novák"), EffectiveContact.Value.EMPTY);
            when(authorizationEvaluator.has(Authority.MEMBERS_MANAGE)).thenReturn(true);
            when(memberRepository.findAll(any(MemberFilter.class), any(Pageable.class)))
                    .thenReturn(new PageImpl<>(List.of(member)));
            when(memberContactPort.effectiveContactOf(member)).thenReturn(contact);

            Page<MemberListItem> result = service.listMembers(new MemberListQuery(null, null, false, true), PAGE);

            assertThat(result.getContent()).containsExactly(new MemberListItem(member, contact));
        }

        @Test
        @DisplayName("leaves the effective contact unresolved when the query does not ask for it")
        void skipsContactWhenNotAsked() {
            Member member = MemberTestDataBuilder.aMemberWithId(UUID.randomUUID()).build();
            when(authorizationEvaluator.has(Authority.MEMBERS_MANAGE)).thenReturn(false);
            when(memberRepository.findAll(any(MemberFilter.class), any(Pageable.class)))
                    .thenReturn(new PageImpl<>(List.of(member)));

            Page<MemberListItem> result = service.listMembers(new MemberListQuery(null, null, false, false), PAGE);

            assertThat(result.getContent()).containsExactly(new MemberListItem(member, null));
            verifyNoInteractions(memberContactPort);
        }
    }

    @Nested
    @DisplayName("getMemberDetail")
    class GetMemberDetail {

        private final MemberId memberId = new MemberId(UUID.randomUUID());
        private final UserId viewer = new UserId(UUID.randomUUID());
        private final MemberViewAccess access = new MemberViewAccess(true, true);
        private final Member member = MemberTestDataBuilder.aMemberWithId(memberId.uuid())
                .withDateOfBirth(LocalDate.now().minusYears(10)).build();

        @Test
        @DisplayName("assembles member, guardian group, live missing data and contact using the group's guardians")
        void assemblesDetailFromGuardians() {
            UserId guardian = new UserId(UUID.randomUUID());
            LegalGuardianGroup group = LegalGuardianGroup.create(
                    Set.of(new LegalGuardianGroup.Guardian(guardian, "Novák")),
                    new LegalGuardianGroup.Minor(memberId, LocalDate.now().minusYears(10)));
            EffectiveContact contact = new EffectiveContact(
                    new EffectiveContact.Value("jan@example.com", "Jan Novák"), EffectiveContact.Value.EMPTY);
            when(managementPort.getMemberAndRecordView(memberId, viewer, access)).thenReturn(member);
            when(legalGuardianGroupPort.findGroupOf(memberId)).thenReturn(Optional.of(group));
            when(memberCompletenessPort.missingData(member, Set.of(guardian)))
                    .thenReturn(Set.of(MissingDataItem.PHONE));
            when(memberContactPort.effectiveContactOf(member, Set.of(guardian))).thenReturn(contact);

            MemberDetail detail = service.getMemberDetail(memberId, viewer, access);

            assertThat(detail).isEqualTo(new MemberDetail(member, group, Set.of(MissingDataItem.PHONE), contact));
        }

        @Test
        @DisplayName("treats a member without a guardian group as having no guardians")
        void noGuardianGroup() {
            when(managementPort.getMemberAndRecordView(memberId, viewer, access)).thenReturn(member);
            when(legalGuardianGroupPort.findGroupOf(memberId)).thenReturn(Optional.empty());
            when(memberCompletenessPort.missingData(member, Set.of())).thenReturn(Set.of());
            when(memberContactPort.effectiveContactOf(member, Set.of())).thenReturn(EffectiveContact.EMPTY);

            MemberDetail detail = service.getMemberDetail(memberId, viewer, access);

            assertThat(detail).isEqualTo(new MemberDetail(member, null, Set.of(), EffectiveContact.EMPTY));
        }

        @Test
        @DisplayName("looks up nothing more when the member cannot be viewed")
        void notFoundStopsAssembly() {
            when(managementPort.getMemberAndRecordView(memberId, viewer, access))
                    .thenThrow(new MemberNotFoundException(memberId));

            org.assertj.core.api.Assertions.assertThatThrownBy(() -> service.getMemberDetail(memberId, viewer, access))
                    .isInstanceOf(MemberNotFoundException.class);

            verify(legalGuardianGroupPort, never()).findGroupOf(any());
        }
    }
}
