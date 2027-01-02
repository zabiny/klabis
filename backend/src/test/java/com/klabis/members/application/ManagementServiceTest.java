package com.klabis.members.application;

import com.klabis.common.domain.AuditMetadata;
import com.klabis.common.users.UserId;
import com.klabis.common.users.UserService;
import com.klabis.members.*;
import com.klabis.members.domain.*;
import com.klabis.members.legalguardiangroup.LegalGuardianGroupId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("ManagementService")
class ManagementServiceTest {

    @Mock
    private MemberRepository memberRepository;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    @Mock
    private MemberCompletenessPort memberCompletenessPort;

    private ManagementPort testedSubject;
    private UUID testMemberId;
    private Member testMember;

    @BeforeEach
    void setUp() {
        testedSubject = new ManagementService(memberRepository, null, eventPublisher, Optional.empty(), List.of(), memberCompletenessPort, null, null);

        testMemberId = UUID.randomUUID();
        testMember = MemberTestDataBuilder.aMember()
                .withId(testMemberId)
                .withFirstName("John")
                .withLastName("Doe")
                .withRegistrationNumber("ZBM1234")
                .withDateOfBirth(LocalDate.of(1990, 5, 15))
                .withNationality("SK")
                .withEmail("john.doe@example.com")
                .withPhone("+420123456789")
                .withAddress(Address.of("Hlavní 123", "Praha", "11000", Country.of("CZ")))
                .build();
    }

    @Nested
    @DisplayName("Member Update Tests")
    class MemberUpdateTests {

        @Test
        @DisplayName("should apply the command to the loaded member, pass the guardian contacts to the domain and save it")
        void shouldUpdateMemberAndPassGuardianContactsToDomain() {
            Member minor = MemberTestDataBuilder.aMember()
                    .withId(testMemberId)
                    .withDateOfBirth(LocalDate.now().minusYears(10))
                    .withNationality("SK")
                    .withEmail("anna@example.com")
                    .withPhone("+420123456789")
                    .withAuditMetadata(new AuditMetadata(Instant.EPOCH, "test", Instant.EPOCH, "test", 2L))
                    .build();
            var command = MemberUpdateMemberBuilder.builder(Member.UpdateMember.from(minor))
                    .email(null)
                    .bankAccountNumber(BankAccountNumber.of("12345/5678"))
                    .build();
            when(memberRepository.findById(new MemberId(testMemberId))).thenReturn(Optional.of(minor));
            when(memberCompletenessPort.guardianContactsOf(minor)).thenReturn(new GuardianContacts(true, true, true));
            when(memberRepository.save(any(Member.class))).thenAnswer(inv -> inv.getArgument(0));

            var passed = new AtomicReference<Member>();

            testedSubject.updateMember(new MemberId(testMemberId), current -> {
                passed.set(current);
                return command;
            });

            assertThat(passed.get()).isSameAs(minor);
            verify(memberRepository).save(minor);
        }

        @Test
        @DisplayName("should save nothing when the change function throws and let the exception through")
        void shouldSaveNothingWhenTheChangeThrows() {
            var refusal = new IllegalStateException("refused");
            when(memberRepository.findById(new MemberId(testMemberId))).thenReturn(Optional.of(testMember));

            assertThatThrownBy(() -> testedSubject.updateMember(new MemberId(testMemberId), current -> {
                throw refusal;
            })).isSameAs(refusal);

            verify(memberRepository, never()).save(any(Member.class));
        }
    }

    @Nested
    @DisplayName("Sync Member From Oris Tests")
    class SyncMemberFromOrisTests {

        @Test
        @DisplayName("should load, apply and save member on successful sync")
        void shouldLoadApplyAndSaveOnSuccessfulSync() {
            when(memberRepository.findById(new MemberId(testMemberId))).thenReturn(Optional.of(testMember));
            when(memberCompletenessPort.missingData(testMember)).thenReturn(Set.of(MissingDataItem.BIRTH_NUMBER));
            when(memberRepository.save(any(Member.class))).thenAnswer(inv -> inv.getArgument(0));

            var command = MemberSyncFromOrisBuilder.builder()
                    .registrationNumber(testMember.getRegistrationNumber())
                    .firstName("Petr")
                    .lastName("Svoboda")
                    .dateOfBirth(LocalDate.of(1985, 3, 20))
                    .gender(Gender.MALE)
                    .nationality(Nationality.of("SK"))
                    .birthNumber(null)
                    .email(EmailAddress.of("petr.svoboda@example.com"))
                    .phone(PhoneNumber.of("+420999888777"))
                    .address(Address.of("Nová 1", "Brno", "60200", Country.of("CZ")))
                    .chipNumber("111")
                    .build();

            testedSubject.syncMemberFromOris(new MemberId(testMemberId), command);

            verify(memberCompletenessPort).missingData(testMember);
            verify(memberRepository).save(testMember);
        }
    }

    @Nested
    @DisplayName("Get Member And Record View Tests")
    class GetMemberAndRecordViewTests {

        private UUID viewerUserId;

        @BeforeEach
        void setUp() {
            viewerUserId = UUID.randomUUID();
        }

        @Test
        @DisplayName("should return active member for user without MANAGE authority")
        void shouldReturnActiveMemberForNonAdmin() {
            Member activeMember = MemberTestDataBuilder.aMember().withId(testMemberId).withActive(true).build();
            when(memberRepository.findById(new MemberId(testMemberId))).thenReturn(Optional.of(activeMember));

            Member result = testedSubject.getMemberAndRecordView(new MemberId(testMemberId), new UserId(viewerUserId), new MemberViewAccess(false, false));

            assertThat(result.isActive()).isTrue();
        }

        @Test
        @DisplayName("should throw MemberNotFoundException for inactive member when caller lacks MANAGE authority")
        void shouldThrow404ForInactiveMemberWithoutManage() {
            Member inactiveMember = MemberTestDataBuilder.aMember().withId(testMemberId).withActive(false).build();
            when(memberRepository.findById(new MemberId(testMemberId))).thenReturn(Optional.of(inactiveMember));

            assertThatThrownBy(() -> testedSubject.getMemberAndRecordView(new MemberId(testMemberId), new UserId(viewerUserId), new MemberViewAccess(false, false)))
                    .isInstanceOf(MemberNotFoundException.class);

            verify(memberRepository, never()).save(any(Member.class));
        }

        @Test
        @DisplayName("should throw MemberNotFoundException when member does not exist")
        void shouldThrowWhenMemberNotFound() {
            when(memberRepository.findById(new MemberId(testMemberId))).thenReturn(Optional.empty());

            assertThatThrownBy(() -> testedSubject.getMemberAndRecordView(new MemberId(testMemberId), new UserId(viewerUserId), new MemberViewAccess(false, false)))
                    .isInstanceOf(MemberNotFoundException.class);
        }

        @Test
        @DisplayName("should return inactive member when suspended members are visible to the viewer")
        void shouldReturnInactiveMemberWhenSuspendedMembersAreVisible() {
            Member inactiveMember = MemberTestDataBuilder.aMember().withId(testMemberId).withActive(false).build();
            when(memberRepository.findById(new MemberId(testMemberId))).thenReturn(Optional.of(inactiveMember));

            Member result = testedSubject.getMemberAndRecordView(new MemberId(testMemberId), new UserId(viewerUserId),
                    new MemberViewAccess(true, true));

            assertThat(result.isActive()).isFalse();
        }

        @Test
        @DisplayName("should publish BirthNumberAccessedEvent for a viewer who sees the birth number")
        void shouldPublishBirthNumberAccessedEventWhenBirthNumberIsVisible() {
            Member memberWithBirthNumber = MemberTestDataBuilder.aMember()
                    .withId(testMemberId)
                    .withNationality("CZ")
                    .withBirthNumber("900101/1234")
                    .build();
            when(memberRepository.findById(new MemberId(testMemberId))).thenReturn(Optional.of(memberWithBirthNumber));

            testedSubject.getMemberAndRecordView(new MemberId(testMemberId), new UserId(viewerUserId),
                    new MemberViewAccess(true, true));

            ArgumentCaptor<BirthNumberAccessedEvent> event = ArgumentCaptor.forClass(BirthNumberAccessedEvent.class);
            verify(eventPublisher).publishEvent(event.capture());
            assertThat(event.getValue().memberId()).isEqualTo(new MemberId(testMemberId));
        }

        @Test
        @DisplayName("should not publish BirthNumberAccessedEvent when the viewer does not see the birth number")
        void shouldNotPublishEventWhenBirthNumberIsNotVisible() {
            Member memberWithBirthNumber = MemberTestDataBuilder.aMember()
                    .withId(testMemberId)
                    .withNationality("CZ")
                    .withBirthNumber("900101/1234")
                    .build();
            when(memberRepository.findById(new MemberId(testMemberId))).thenReturn(Optional.of(memberWithBirthNumber));

            testedSubject.getMemberAndRecordView(new MemberId(testMemberId), new UserId(viewerUserId),
                    new MemberViewAccess(false, false));

            verify(eventPublisher, never()).publishEvent(any(BirthNumberAccessedEvent.class));
        }

        @Test
        @DisplayName("should not publish BirthNumberAccessedEvent when member has no birth number")
        void shouldNotPublishEventWhenNoBirthNumber() {
            Member memberWithoutBirthNumber = MemberTestDataBuilder.aMember()
                    .withId(testMemberId)
                    .withNationality("SK")
                    .build();
            when(memberRepository.findById(new MemberId(testMemberId))).thenReturn(Optional.of(memberWithoutBirthNumber));

            testedSubject.getMemberAndRecordView(new MemberId(testMemberId), new UserId(viewerUserId), new MemberViewAccess(true, true));

            verify(eventPublisher, never()).publishEvent(any(BirthNumberAccessedEvent.class));
        }
    }

    @Nested
    @DisplayName("Get Member Tests")
    class GetMemberTests {

        @Test
        @DisplayName("should return member without publishing BirthNumberAccessedEvent even when member has a birth number")
        void shouldReturnMemberWithoutPublishingAuditEvent() {
            Member memberWithBirthNumber = MemberTestDataBuilder.aMember()
                    .withId(testMemberId)
                    .withNationality("CZ")
                    .withBirthNumber("900101/1234")
                    .build();
            when(memberRepository.findById(new MemberId(testMemberId))).thenReturn(Optional.of(memberWithBirthNumber));

            Member result = testedSubject.getMember(new MemberId(testMemberId));

            assertThat(result.getId().uuid()).isEqualTo(testMemberId);
            verify(eventPublisher, never()).publishEvent(any(BirthNumberAccessedEvent.class));
        }

        @Test
        @DisplayName("should throw MemberNotFoundException when member does not exist")
        void shouldThrowWhenMemberNotFound() {
            when(memberRepository.findById(new MemberId(testMemberId))).thenReturn(Optional.empty());

            assertThatThrownBy(() -> testedSubject.getMember(new MemberId(testMemberId)))
                    .isInstanceOf(MemberNotFoundException.class);
        }
    }
}
