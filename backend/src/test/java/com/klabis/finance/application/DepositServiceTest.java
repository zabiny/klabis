package com.klabis.finance.application;

import com.klabis.common.users.UserId;
import com.klabis.finance.domain.MemberAccount;
import com.klabis.finance.domain.MemberAccountRepository;
import com.klabis.common.domain.Money;
import com.klabis.members.MemberId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("DepositService")
class DepositServiceTest {

    private static final MemberId MEMBER_ID = new MemberId(UUID.randomUUID());
    private static final UserId MANAGER = new UserId(UUID.randomUUID());

    @Mock
    private MemberAccountRepository memberAccountRepository;

    private DepositService service;

    @BeforeEach
    void setUp() {
        service = new DepositService(memberAccountRepository, Clock.systemDefaultZone());
    }

    private DepositPort.DepositCommand deposit(String amount) {
        return new DepositPort.DepositCommand(MEMBER_ID, Money.ofCzk(new BigDecimal(amount)), LocalDate.now(), "note", MANAGER);
    }

    @Test
    @DisplayName("positive deposit increases the balance and is saved")
    void positiveDepositIncreasesBalance() {
        MemberAccount account = MemberAccount.openFor(MEMBER_ID);
        when(memberAccountRepository.findById(MEMBER_ID)).thenReturn(Optional.of(account));

        service.deposit(deposit("250.00"));

        assertThat(account.getBalance()).isEqualTo(Money.ofCzk(new BigDecimal("250.00")));
        verify(memberAccountRepository).save(account);
    }

    @Test
    @DisplayName("deposit without occurredAt defaults to today, with occurredAt keeps the given day")
    void defaultsOccurredAtToToday() {
        Clock pinned = Clock.fixed(java.time.Instant.parse("2031-03-01T10:00:00Z"), java.time.ZoneId.of("Europe/Prague"));
        DepositService pinnedService = new DepositService(memberAccountRepository, pinned);
        MemberAccount account = MemberAccount.openFor(MEMBER_ID);
        when(memberAccountRepository.findById(MEMBER_ID)).thenReturn(Optional.of(account));

        pinnedService.deposit(new DepositPort.DepositCommand(MEMBER_ID, Money.ofCzk(BigDecimal.TEN), null, "n", MANAGER));
        pinnedService.deposit(new DepositPort.DepositCommand(MEMBER_ID, Money.ofCzk(BigDecimal.TEN), LocalDate.of(2030, 1, 5), "n", MANAGER));

        assertThat(account.getTransactions().get(0).getOccurredAt()).isEqualTo(LocalDate.of(2031, 3, 1));
        assertThat(account.getTransactions().get(1).getOccurredAt()).isEqualTo(LocalDate.of(2030, 1, 5));
    }

    @Test
    @DisplayName("deposit to unknown account throws MemberAccountNotFoundException")
    void unknownAccountThrows() {
        when(memberAccountRepository.findById(MEMBER_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.deposit(deposit("10")))
                .isInstanceOf(MemberAccountNotFoundException.class);
    }
}
