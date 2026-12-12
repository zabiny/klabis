package com.klabis.finance.application;

import com.klabis.finance.domain.MemberAccount;
import com.klabis.finance.domain.MemberAccountRepository;
import com.klabis.members.MemberId;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
@DisplayName("AccountOpeningService")
class AccountOpeningServiceTest {

    @Mock
    private MemberAccountRepository memberAccountRepository;

    @Test
    @DisplayName("opens a MemberAccount with zero balance for the member")
    void opensAccountWithZeroBalance() {
        MemberId memberId = new MemberId(UUID.randomUUID());

        new AccountOpeningService(memberAccountRepository).openAccountFor(memberId);

        ArgumentCaptor<MemberAccount> captor = ArgumentCaptor.forClass(MemberAccount.class);
        verify(memberAccountRepository).save(captor.capture());
        assertThat(captor.getValue().getId()).isEqualTo(memberId);
        assertThat(captor.getValue().getBalance().isZero()).isTrue();
    }
}
