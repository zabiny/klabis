package com.klabis.finance.application;

import com.klabis.finance.application.ChargePort;
import com.klabis.finance.domain.MemberAccount;
import com.klabis.finance.domain.MemberAccountRepository;
import com.klabis.finance.domain.Money;
import com.klabis.finance.domain.Transaction;
import com.klabis.members.MemberId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import com.klabis.common.users.UserId;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("ChargeService")
class ChargeServiceTest {

    private static final MemberId MEMBER_ID = new MemberId(UUID.fromString("aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa"));
    private static final BigDecimal FEE_AMOUNT = new BigDecimal("1200.00");
    private static final int YEAR = 2026;

    @Mock
    private MemberAccountRepository memberAccountRepository;

    private ChargeService service;

    @BeforeEach
    void setUp() {
        service = new ChargeService(memberAccountRepository, Clock.systemDefaultZone());
    }

    @Test
    @DisplayName("chargeMembershipFee charges the correct account with the given amount")
    void chargeMembershipFeeChargesCorrectAccount() {
        MemberAccount account = MemberAccount.openFor(MEMBER_ID);
        when(memberAccountRepository.findById(MEMBER_ID)).thenReturn(Optional.of(account));
        when(memberAccountRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        service.chargeMembershipFee(MEMBER_ID, FEE_AMOUNT, YEAR);

        verify(memberAccountRepository).findById(MEMBER_ID);
    }

    @Test
    @DisplayName("chargeMembershipFee sets amount to Money.ofCzk of the given BigDecimal")
    void chargeMembershipFeeUsesCorrectAmount() {
        MemberAccount account = MemberAccount.openFor(MEMBER_ID);
        when(memberAccountRepository.findById(MEMBER_ID)).thenReturn(Optional.of(account));
        when(memberAccountRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        service.chargeMembershipFee(MEMBER_ID, FEE_AMOUNT, YEAR);

        assertThat(account.getBalance()).isEqualTo(Money.ofCzk(FEE_AMOUNT).negate());
    }

    @Test
    @DisplayName("chargeMembershipFee sets occurredAt to today")
    void chargeMembershipFeeUsesCurrentDate() {
        MemberAccount account = MemberAccount.openFor(MEMBER_ID);
        when(memberAccountRepository.findById(MEMBER_ID)).thenReturn(Optional.of(account));
        when(memberAccountRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        service.chargeMembershipFee(MEMBER_ID, FEE_AMOUNT, YEAR);

        assertThat(account.getTransactions()).hasSize(1);
        assertThat(account.getTransactions().get(0).getOccurredAt()).isEqualTo(LocalDate.now());
    }

    @Test
    @DisplayName("chargeMembershipFee takes occurredAt from the clock, not from the charged year")
    void chargeMembershipFeeUsesClockDate() {
        Clock pinned = Clock.fixed(Instant.parse("2031-03-01T10:00:00Z"), ZoneId.of("Europe/Prague"));
        ChargeService pinnedService = new ChargeService(memberAccountRepository, pinned);
        MemberAccount account = MemberAccount.openFor(MEMBER_ID);
        when(memberAccountRepository.findById(MEMBER_ID)).thenReturn(Optional.of(account));
        when(memberAccountRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        pinnedService.chargeMembershipFee(MEMBER_ID, FEE_AMOUNT, YEAR);

        assertThat(account.getTransactions().get(0).getOccurredAt()).isEqualTo(LocalDate.of(2031, 3, 1));
        assertThat(account.getTransactions().get(0).getNote()).isEqualTo("Roční členský příspěvek 2026");
    }

    @Test
    @DisplayName("charge without occurredAt defaults to today, with occurredAt keeps the given day")
    void chargeDefaultsOccurredAtToToday() {
        Clock pinned = Clock.fixed(Instant.parse("2031-03-01T10:00:00Z"), ZoneId.of("Europe/Prague"));
        ChargeService pinnedService = new ChargeService(memberAccountRepository, pinned);
        MemberAccount account = MemberAccount.openFor(MEMBER_ID);
        when(memberAccountRepository.findById(MEMBER_ID)).thenReturn(Optional.of(account));
        when(memberAccountRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        UserId manager = new UserId(UUID.randomUUID());

        pinnedService.charge(new ChargePort.ChargeCommand(MEMBER_ID, new BigDecimal("10"), null, "n", manager));
        pinnedService.charge(new ChargePort.ChargeCommand(MEMBER_ID, new BigDecimal("10"), LocalDate.of(2030, 1, 5), "n", manager));

        assertThat(account.getTransactions().get(0).getOccurredAt()).isEqualTo(LocalDate.of(2031, 3, 1));
        assertThat(account.getTransactions().get(1).getOccurredAt()).isEqualTo(LocalDate.of(2030, 1, 5));
    }

    @Test
    @DisplayName("chargeMembershipFee sets note to 'Roční členský příspěvek <year>'")
    void chargeMembershipFeeUsesCorrectNote() {
        MemberAccount account = MemberAccount.openFor(MEMBER_ID);
        when(memberAccountRepository.findById(MEMBER_ID)).thenReturn(Optional.of(account));
        when(memberAccountRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        service.chargeMembershipFee(MEMBER_ID, FEE_AMOUNT, YEAR);

        assertThat(account.getTransactions().get(0).getNote()).isEqualTo("Roční členský příspěvek 2026");
    }

    @Test
    @DisplayName("chargeMembershipFee sets recordedBy to SYSTEM_USER_ID")
    void chargeMembershipFeeUsesSystemUserId() {
        MemberAccount account = MemberAccount.openFor(MEMBER_ID);
        when(memberAccountRepository.findById(MEMBER_ID)).thenReturn(Optional.of(account));
        when(memberAccountRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        service.chargeMembershipFee(MEMBER_ID, FEE_AMOUNT, YEAR);

        assertThat(account.getTransactions().get(0).getRecordedBy()).isEqualTo(ChargePort.SYSTEM_USER_ID);
    }

    @Test
    @DisplayName("chargeMembershipFee saves the account after charging")
    void chargeMembershipFeeSavesAccount() {
        MemberAccount account = MemberAccount.openFor(MEMBER_ID);
        when(memberAccountRepository.findById(MEMBER_ID)).thenReturn(Optional.of(account));
        when(memberAccountRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        service.chargeMembershipFee(MEMBER_ID, FEE_AMOUNT, YEAR);

        verify(memberAccountRepository).save(account);
    }

    @Test
    @DisplayName("chargeMembershipFee returns the resulting Transaction")
    void chargeMembershipFeeReturnsTransaction() {
        MemberAccount account = MemberAccount.openFor(MEMBER_ID);
        when(memberAccountRepository.findById(MEMBER_ID)).thenReturn(Optional.of(account));
        when(memberAccountRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        Transaction result = service.chargeMembershipFee(MEMBER_ID, FEE_AMOUNT, YEAR);

        assertThat(result).isNotNull();
        assertThat(result.getAmount()).isEqualTo(Money.ofCzk(FEE_AMOUNT).negate());
    }

    @Test
    @DisplayName("chargeMembershipFee is recorded on an account already deep in overdraft")
    void chargeMembershipFeeIsNotLimitedByOverdraft() {
        MemberAccount account = MemberAccount.openFor(MEMBER_ID);
        account.charge(Money.ofCzk(new BigDecimal("100000")), "debt", LocalDate.now(), Instant.now(), ChargePort.SYSTEM_USER_ID);
        when(memberAccountRepository.findById(MEMBER_ID)).thenReturn(Optional.of(account));
        when(memberAccountRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        service.chargeMembershipFee(MEMBER_ID, new BigDecimal("300"), YEAR);

        assertThat(account.getBalance()).isEqualTo(Money.ofCzk(new BigDecimal("-100300")));
    }
}
