package com.klabis.finance;

import com.klabis.CleanupTestData;
import com.klabis.common.security.JwtParams;
import com.klabis.common.users.UserId;
import com.klabis.finance.domain.Transaction;
import com.klabis.members.domain.Member;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.request.RequestPostProcessor;


import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@CleanupTestData
@DisplayName("Account owner access - full-stack integration")
class AccountOwnerAccessIntegrationTest extends FinanceAccessIntegrationTestBase {

    private Member owner;
    private Transaction ownerTransaction;

    @BeforeEach
    void membersWithAccounts() {
        owner = registerAdult("Jan", "Novák");
        awaitAccountsOf(owner);
        ownerTransaction = depositTo(owner);
    }

    private RequestPostProcessor loggedInAs(Member member) {
        UserId userId = member.getId().toUserId();
        return tokenOf(JwtParams.jwtTokenParams("user", userId).withMemberId(member.getId()), userId);
    }

    @Test
    @DisplayName("member without FINANCE:MANAGE reads own account, transactions and a single transaction")
    void memberReadsOwnAccount() throws Exception {
        RequestPostProcessor user = loggedInAs(owner);

        account(owner, user).andExpect(status().isOk()).andExpect(jsonPath("$.balance").exists());
        transactions(owner, user).andExpect(status().isOk())
                .andExpect(jsonPath("$._embedded.transactions.length()").value(1));
        transaction(owner, ownerTransaction, user).andExpect(status().isOk());
    }
}
