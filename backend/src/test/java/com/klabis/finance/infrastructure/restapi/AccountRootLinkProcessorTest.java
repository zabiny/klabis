package com.klabis.finance.infrastructure.restapi;

import com.klabis.common.authorization.TargetRef;
import com.klabis.common.authorization.TestSnapshots;
import com.klabis.common.security.JwtParams;
import com.klabis.common.security.KlabisAuthenticationFactory;
import com.klabis.common.ui.RootModel;
import com.klabis.common.users.Authority;
import com.klabis.common.users.UserId;
import com.klabis.finance.application.ViewableAccountsPort;
import com.klabis.finance.application.ViewableAccountsPort.ViewableAccount;
import com.klabis.members.MemberId;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.hateoas.EntityModel;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("AccountRootLinkProcessor")
class AccountRootLinkProcessorTest {

    private static final UUID FIRST = UUID.fromString("aaaaaaaa-0000-0000-0000-000000000003");
    private static final UUID SECOND = UUID.fromString("aaaaaaaa-0000-0000-0000-000000000002");

    private final ViewableAccountsPort viewableAccounts = mock(ViewableAccountsPort.class);

    @BeforeEach
    void authenticate() {
        SecurityContextHolder.getContext().setAuthentication(KlabisAuthenticationFactory.createAuthenticationToken(
                JwtParams.jwtTokenParams("EXT0001", new UserId(UUID.randomUUID())),
                TestSnapshots.of(Set.of(), Map.of(Authority.FINANCE_VIEW,
                        Set.of(TargetRef.member(FIRST), TargetRef.member(SECOND))))));
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    private EntityModel<RootModel> process() {
        return new AccountRootLinkProcessor(viewableAccounts).process(EntityModel.of(new RootModel()));
    }

    @Test
    @DisplayName("links to the first viewable account")
    void linksToFirstViewableAccount() {
        when(viewableAccounts.viewableAccounts()).thenReturn(List.of(
                new ViewableAccount(new MemberId(FIRST), "Bob Adamec"),
                new ViewableAccount(new MemberId(SECOND), "Anna Novak")));

        assertThat(process().getLink("account").orElseThrow().getHref())
                .contains("/api/members/" + FIRST + "/account");
    }

    @Test
    @DisplayName("no viewable account gets no link")
    void noViewableAccountMeansNoLink() {
        when(viewableAccounts.viewableAccounts()).thenReturn(List.of());

        assertThat(process().getLink("account")).isEmpty();
    }
}
