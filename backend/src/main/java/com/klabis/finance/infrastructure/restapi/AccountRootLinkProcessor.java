package com.klabis.finance.infrastructure.restapi;

import com.klabis.common.mvc.MvcComponent;
import com.klabis.common.ui.RootModel;
import com.klabis.finance.application.ViewableAccountsPort;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.server.RepresentationModelProcessor;

@MvcComponent
class AccountRootLinkProcessor implements RepresentationModelProcessor<EntityModel<RootModel>> {

    private final ViewableAccountsPort viewableAccounts;

    AccountRootLinkProcessor(ViewableAccountsPort viewableAccounts) {
        this.viewableAccounts = viewableAccounts;
    }

    @Override
    public EntityModel<RootModel> process(EntityModel<RootModel> model) {
        viewableAccounts.viewableAccounts().stream()
                .findFirst()
                .flatMap(account -> FinanceLinks.accountLink(account.memberId().uuid()))
                .ifPresent(model::add);
        return model;
    }
}
