package com.klabis.finance.infrastructure.listeners;

import com.klabis.finance.application.AccountOpeningPort;
import com.klabis.members.MemberCreatedEvent;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

@PrimaryAdapter
@Component
class CreateAccountOnMemberRegistered {

    private final AccountOpeningPort accountOpeningPort;

    CreateAccountOnMemberRegistered(AccountOpeningPort accountOpeningPort) {
        this.accountOpeningPort = accountOpeningPort;
    }

    @ApplicationModuleListener
    void on(MemberCreatedEvent event) {
        accountOpeningPort.openAccountFor(event.memberId());
    }
}
