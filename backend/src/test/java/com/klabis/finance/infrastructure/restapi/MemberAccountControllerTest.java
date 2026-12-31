package com.klabis.finance.infrastructure.restapi;

import static org.assertj.core.api.Assertions.assertThat;
import org.mockito.ArgumentCaptor;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.params.ParameterizedTest;
import com.klabis.common.TargetGrant;
import com.klabis.common.WithKlabisMockUser;
import com.klabis.common.authorization.TargetType;
import com.klabis.common.users.Authority;
import com.klabis.finance.FinanceWebMvcTest;
import com.klabis.finance.application.ChargePort;
import com.klabis.finance.application.DepositPort;
import com.klabis.finance.application.ReversePort;
import com.klabis.finance.application.TransactionQueryPort;
import com.klabis.finance.application.TransactionWithReversal;
import com.klabis.finance.application.ViewableAccountsPort;
import com.klabis.finance.domain.MemberAccount;
import com.klabis.common.domain.Money;
import com.klabis.finance.domain.Transaction;
import com.klabis.finance.domain.TransactionAlreadyReversedException;
import com.klabis.finance.domain.TransactionId;
import com.klabis.finance.domain.TransactionType;
import com.klabis.members.MemberDto;
import com.klabis.members.MemberDtoBuilder;
import com.klabis.members.MemberId;
import com.klabis.members.Members;
import com.klabis.finance.application.MemberAccountNotFoundException;
import com.klabis.finance.application.TransactionNotFoundException;
import com.klabis.finance.domain.OverdraftLimitExceededException;
import com.klabis.members.MemberTestDataBuilder;
import com.klabis.members.MemberViewStubs;
import com.klabis.members.application.MemberViewAccess;
import com.klabis.members.application.MemberViewPort;
import com.klabis.members.domain.Member;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static com.klabis.common.ProblemDetailAssertions.noIdentifiersInParameters;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;

@DisplayName("MemberAccountController REST API Tests")
@FinanceWebMvcTest
class MemberAccountControllerTest {

    private static final UUID MEMBER_UUID = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final UUID TX_UUID = UUID.fromString("22222222-2222-2222-2222-222222222222");
    private static final UUID RECORDER_UUID = UUID.fromString("44444444-4444-4444-4444-444444444444");
    private static final MemberId MEMBER_ID = new MemberId(MEMBER_UUID);

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private DepositPort depositPort;

    @Autowired
    private ChargePort chargePort;

    @Autowired
    private ReversePort reversePort;

    @Autowired
    private TransactionQueryPort transactionQueryPort;

    @Autowired
    private MemberViewPort memberViewPort;

    @Autowired
    private Members membersPort;

    @Autowired
    private ViewableAccountsPort viewableAccountsPort;

    @Nested
    @DisplayName("POST /api/members/{id}/account/transactions (deposit)")
    class DepositEndpoint {

        @Test
        @DisplayName("returns 401 when not authenticated")
        void shouldReturn401WhenUnauthenticated() throws Exception {
            mockMvc.perform(post("/api/members/{id}/account/transactions", MEMBER_UUID)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(validDepositBody()))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("returns 403 when authenticated without FINANCE:MANAGE")
        @WithKlabisMockUser(authorities = {Authority.MEMBERS_READ})
        void shouldReturn403WithoutFinanceManage() throws Exception {
            when(depositPort.deposit(any())).thenReturn(buildDepositTransaction());

            mockMvc.perform(post("/api/members/{id}/account/transactions", MEMBER_UUID)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(validDepositBody()))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("returns 201 Created with Location header on valid deposit")
        @WithKlabisMockUser(authorities = {Authority.FINANCE_MANAGE})
        void shouldReturn201WithLocationOnValidDeposit() throws Exception {
            Transaction tx = buildDepositTransaction();
            when(depositPort.deposit(any())).thenReturn(tx);

            mockMvc.perform(post("/api/members/{id}/account/transactions", MEMBER_UUID)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(validDepositBody()))
                    .andExpect(status().isCreated())
                    .andExpect(header().string("Location",
                            containsString("/api/members/" + MEMBER_UUID + "/account/transactions/" + TX_UUID)));
        }

        @Test
        @DisplayName("passes the given occurredAt to the deposit port and null when omitted")
        @WithKlabisMockUser(authorities = {Authority.FINANCE_MANAGE})
        void shouldPassOccurredAtToPort() throws Exception {
            when(depositPort.deposit(any())).thenReturn(buildDepositTransaction());
            var captor = org.mockito.ArgumentCaptor.forClass(DepositPort.DepositCommand.class);

            mockMvc.perform(post("/api/members/{id}/account/transactions", MEMBER_UUID)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(validDepositBody()))
                    .andExpect(status().isCreated());
            mockMvc.perform(post("/api/members/{id}/account/transactions", MEMBER_UUID)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"amount\": \"200 CZK\", \"note\": \"n\"}"))
                    .andExpect(status().isCreated());

            verify(depositPort, org.mockito.Mockito.times(2)).deposit(captor.capture());
            org.assertj.core.api.Assertions.assertThat(captor.getAllValues().get(0).occurredAt())
                    .isEqualTo(LocalDate.of(2026, 5, 1));
            org.assertj.core.api.Assertions.assertThat(captor.getAllValues().get(1).occurredAt()).isNull();
        }

        @ParameterizedTest(name = "amount {0}")
        @ValueSource(strings = {"500", "500 CZK"})
        @DisplayName("accepts the amount as text, in CZK")
        @WithKlabisMockUser(authorities = {Authority.FINANCE_MANAGE})
        void shouldAcceptAmountText(String amount) throws Exception {
            when(depositPort.deposit(any())).thenReturn(buildDepositTransaction());
            var captor = org.mockito.ArgumentCaptor.forClass(DepositPort.DepositCommand.class);

            mockMvc.perform(post("/api/members/{id}/account/transactions", MEMBER_UUID)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"amount\": \"" + amount + "\"}"))
                    .andExpect(status().isCreated());

            verify(depositPort).deposit(captor.capture());
            org.assertj.core.api.Assertions.assertThat(captor.getValue().amount())
                    .isEqualTo(Money.ofCzk(new BigDecimal("500")));
        }

        @ParameterizedTest(name = "amount {0}")
        @ValueSource(strings = {"20 EUR", "0", "-5", "abc"})
        @DisplayName("refuses an amount the field does not admit and records nothing")
        @WithKlabisMockUser(authorities = {Authority.FINANCE_MANAGE})
        void shouldRefuseInadmissibleAmount(String amount) throws Exception {
            mockMvc.perform(post("/api/members/{id}/account/transactions", MEMBER_UUID)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"amount\": \"" + amount + "\"}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.fieldErrors.amount").exists());

            verify(depositPort, never()).deposit(any());
        }

        @Test
        @DisplayName("maps IllegalArgumentException from the deposit port to 400")
        @WithKlabisMockUser(authorities = {Authority.FINANCE_MANAGE})
        void shouldMapIllegalArgumentFromDepositPortTo400() throws Exception {
            when(depositPort.deposit(any())).thenThrow(new IllegalArgumentException("rejected by domain"));

            mockMvc.perform(post("/api/members/{id}/account/transactions", MEMBER_UUID)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(validDepositBody()))
                    .andExpect(status().isBadRequest());
        }
    }

    @Nested
    @DisplayName("POST /api/members/{id}/account/transactions/charge")
    class ChargeEndpoint {

        @Test
        @DisplayName("returns 201 Created with Location header on valid charge within overdraft limit")
        @WithKlabisMockUser(authorities = {Authority.FINANCE_MANAGE})
        void shouldReturn201WithLocationOnValidCharge() throws Exception {
            Transaction tx = buildChargeTransaction();
            when(chargePort.charge(any())).thenReturn(tx);

            mockMvc.perform(post("/api/members/{id}/account/transactions/charge", MEMBER_UUID)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(validChargeBody()))
                    .andExpect(status().isCreated())
                    .andExpect(header().string("Location",
                            containsString("/api/members/" + MEMBER_UUID + "/account/transactions/" + TX_UUID)));
        }

        @Test
        @DisplayName("passes the given occurredAt to the charge port and null when omitted")
        @WithKlabisMockUser(authorities = {Authority.FINANCE_MANAGE})
        void shouldPassOccurredAtToPort() throws Exception {
            when(chargePort.charge(any())).thenReturn(buildChargeTransaction());
            var captor = org.mockito.ArgumentCaptor.forClass(ChargePort.ChargeCommand.class);

            mockMvc.perform(post("/api/members/{id}/account/transactions/charge", MEMBER_UUID)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(validChargeBody()))
                    .andExpect(status().isCreated());
            mockMvc.perform(post("/api/members/{id}/account/transactions/charge", MEMBER_UUID)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"amount\": \"100 CZK\", \"note\": \"n\"}"))
                    .andExpect(status().isCreated());

            verify(chargePort, org.mockito.Mockito.times(2)).charge(captor.capture());
            org.assertj.core.api.Assertions.assertThat(captor.getAllValues().get(0).occurredAt())
                    .isEqualTo(LocalDate.of(2026, 5, 1));
            org.assertj.core.api.Assertions.assertThat(captor.getAllValues().get(1).occurredAt()).isNull();
        }

        @ParameterizedTest(name = "amount {0}")
        @ValueSource(strings = {"500", "500 CZK"})
        @DisplayName("accepts the amount as text, in CZK")
        @WithKlabisMockUser(authorities = {Authority.FINANCE_MANAGE})
        void shouldAcceptAmountText(String amount) throws Exception {
            when(chargePort.charge(any())).thenReturn(buildDepositTransaction());
            var captor = org.mockito.ArgumentCaptor.forClass(ChargePort.ChargeCommand.class);

            mockMvc.perform(post("/api/members/{id}/account/transactions/charge", MEMBER_UUID)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"amount\": \"" + amount + "\"}"))
                    .andExpect(status().isCreated());

            verify(chargePort).charge(captor.capture());
            org.assertj.core.api.Assertions.assertThat(captor.getValue().amount())
                    .isEqualTo(Money.ofCzk(new BigDecimal("500")));
        }

        @ParameterizedTest(name = "amount {0}")
        @ValueSource(strings = {"20 EUR", "0", "-5", "abc"})
        @DisplayName("refuses an amount the field does not admit and records nothing")
        @WithKlabisMockUser(authorities = {Authority.FINANCE_MANAGE})
        void shouldRefuseInadmissibleAmount(String amount) throws Exception {
            mockMvc.perform(post("/api/members/{id}/account/transactions/charge", MEMBER_UUID)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"amount\": \"" + amount + "\"}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.fieldErrors.amount").exists());

            verify(chargePort, never()).charge(any());
        }

        @Test
        @DisplayName("maps IllegalArgumentException from the charge port to 400")
        @WithKlabisMockUser(authorities = {Authority.FINANCE_MANAGE})
        void shouldMapIllegalArgumentFromChargePortTo400() throws Exception {
            when(chargePort.charge(any())).thenThrow(new IllegalArgumentException("rejected by domain"));

            mockMvc.perform(post("/api/members/{id}/account/transactions/charge", MEMBER_UUID)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(validChargeBody()))
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("returns 403 when authenticated without FINANCE:MANAGE")
        @WithKlabisMockUser(authorities = {Authority.MEMBERS_READ})
        void shouldReturn403WithoutFinanceManage() throws Exception {
            when(chargePort.charge(any())).thenReturn(buildChargeTransaction());

            mockMvc.perform(post("/api/members/{id}/account/transactions/charge", MEMBER_UUID)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(validChargeBody()))
                    .andExpect(status().isForbidden());
        }
    }

    @Nested
    @DisplayName("GET /api/members/{id}/account - viewableAccount links")
    class ViewableAccountLinks {

        private static final String PARENT = "aaaaaaaa-0000-0000-0000-000000000001";
        private static final String CHILD_NOVAK = "aaaaaaaa-0000-0000-0000-000000000002";
        private static final String CHILD_ADAMEC = "aaaaaaaa-0000-0000-0000-000000000003";
        private static final String STRANGER = "bbbbbbbb-0000-0000-0000-000000000001";

        record Named(String id, String firstName, String lastName) {
        }

        private void stubSwitcher(String displayed, Named... accounts) {
            List<ViewableAccountsPort.ViewableAccount> switcher = java.util.Arrays.stream(accounts)
                    .map(a -> new ViewableAccountsPort.ViewableAccount(
                            new MemberId(UUID.fromString(a.id())), a.firstName() + " " + a.lastName()))
                    .toList();
            when(viewableAccountsPort.switcherFor(new MemberId(UUID.fromString(displayed)))).thenReturn(switcher);
            when(transactionQueryPort.findBalance(any())).thenReturn(Money.zero());
        }

        private ResultActions getAccount(String id) throws Exception {
            return mockMvc.perform(get("/api/members/{id}/account", id).accept(MediaTypes.HAL_FORMS_JSON_VALUE));
        }

        @Test
        @DisplayName("adds one viewableAccount link per switcher entry, in the order the port returns them")
        @WithKlabisMockUser(memberId = PARENT, targetGrants = @TargetGrant(authority = Authority.FINANCE_VIEW, type = TargetType.MEMBER, ids = {PARENT, CHILD_NOVAK, CHILD_ADAMEC}))
        void shouldListSwitcherInPortOrder() throws Exception {
            stubSwitcher(PARENT, new Named(PARENT, "Petr", "Zeman"), new Named(CHILD_ADAMEC, "Bob", "Adamec"), new Named(CHILD_NOVAK, "Anna", "Novak"));

            getAccount(PARENT)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._links.viewableAccount", hasSize(3)))
                    .andExpect(jsonPath("$._links.viewableAccount[0].title").value("Petr Zeman"))
                    .andExpect(jsonPath("$._links.viewableAccount[0].href").value(containsString("/api/members/" + PARENT + "/account")))
                    .andExpect(jsonPath("$._links.viewableAccount[1].title").value("Bob Adamec"))
                    .andExpect(jsonPath("$._links.viewableAccount[1].href").value(containsString("/api/members/" + CHILD_ADAMEC + "/account")))
                    .andExpect(jsonPath("$._links.viewableAccount[2].title").value("Anna Novak"));
        }

        @Test
        @DisplayName("asks the port for the switcher of the displayed account and adds no links when it is empty")
        @WithKlabisMockUser(memberId = PARENT, authorities = {Authority.FINANCE_MANAGE})
        void shouldHaveNoLinksWhenSwitcherIsEmpty() throws Exception {
            stubSwitcher(STRANGER);

            getAccount(STRANGER)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._links.viewableAccount").doesNotExist());

            verify(viewableAccountsPort).switcherFor(new MemberId(UUID.fromString(STRANGER)));
        }
    }

    @Nested
    @DisplayName("GET /api/members/{id}/account")
    class GetAccountEndpoint {

        @Test
        @DisplayName("returns 401 when not authenticated")
        void shouldReturn401WhenUnauthenticated() throws Exception {
            mockMvc.perform(get("/api/members/{id}/account", MEMBER_UUID)
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("5.1 owner gets 200 with history link")
        @AsAccountOwner
        void shouldReturn200ForOwner() throws Exception {
            when(transactionQueryPort.findBalance(MEMBER_ID)).thenReturn(Money.zero());

            mockMvc.perform(get("/api/members/{id}/account", MEMBER_UUID)
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.balance").exists())
                    .andExpect(jsonPath("$._links.transactions").exists());
        }

        @Test
        @DisplayName("5.2 non-owner without FINANCE:MANAGE gets 403")
        @WithKlabisMockUser(memberId = "99999999-9999-9999-9999-999999999999")
        void shouldReturn403ForNonOwnerWithoutFinanceManage() throws Exception {
            when(transactionQueryPort.findBalance(MEMBER_ID)).thenReturn(Money.zero());

            mockMvc.perform(get("/api/members/{id}/account", MEMBER_UUID)
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("5.3 FINANCE:MANAGE can read any account")
        @WithKlabisMockUser(memberId = "99999999-9999-9999-9999-999999999999", authorities = {Authority.FINANCE_MANAGE})
        void shouldReturn200ForFinanceManager() throws Exception {
            when(transactionQueryPort.findBalance(MEMBER_ID)).thenReturn(Money.zero());

            mockMvc.perform(get("/api/members/{id}/account", MEMBER_UUID)
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.balance").exists());
        }

        @Test
        @DisplayName("carries the balance as text with its currency")
        @AsAccountOwner
        void shouldCarryBalanceAsText() throws Exception {
            when(transactionQueryPort.findBalance(MEMBER_ID)).thenReturn(Money.ofCzk(new BigDecimal("-200.50")));

            mockMvc.perform(get("/api/members/{id}/account", MEMBER_UUID)
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.balance").value("-200.5 CZK"))
                    .andExpect(jsonPath("$.currency").doesNotExist());
        }

        @Test
        @DisplayName("response includes accountOwner link pointing to the member resource")
        @WithKlabisMockUser(memberId = "11111111-1111-1111-1111-111111111111", authorities = {Authority.MEMBERS_READ}, targetGrants = @TargetGrant(authority = Authority.FINANCE_VIEW, type = TargetType.MEMBER, ids = "11111111-1111-1111-1111-111111111111"))
        void shouldIncludeAccountOwnerLink() throws Exception {
            when(transactionQueryPort.findBalance(MEMBER_ID)).thenReturn(Money.zero());

            mockMvc.perform(get("/api/members/{id}/account", MEMBER_UUID)
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._links.accountOwner.href")
                            .value(containsString("/api/members/" + MEMBER_UUID)));
        }

        @Test
        @DisplayName("returns 200 with deposit affordance for FINANCE:MANAGE")
        @WithKlabisMockUser(memberId = "11111111-1111-1111-1111-111111111111", authorities = {Authority.FINANCE_MANAGE})
        void shouldReturnAccountWithDepositAffordanceForFinanceManager() throws Exception {
            when(transactionQueryPort.findBalance(MEMBER_ID)).thenReturn(Money.zero());

            mockMvc.perform(get("/api/members/{id}/account", MEMBER_UUID)
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._templates.deposit").exists());
        }

        @Test
        @DisplayName("offers the deposit template's fields as writable, not read-only")
        @WithKlabisMockUser(memberId = "11111111-1111-1111-1111-111111111111", authorities = {Authority.FINANCE_MANAGE})
        void shouldExposeWritableDepositFields() throws Exception {
            when(transactionQueryPort.findBalance(MEMBER_ID)).thenReturn(Money.zero());

            // required/type are asserted alongside readOnly so the test cannot pass through the
            // properties array being empty or the field missing altogether.
            mockMvc.perform(get("/api/members/{id}/account", MEMBER_UUID)
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._templates.deposit.properties[?(@.name=='amount')].readOnly")
                            .doesNotExist())
                    .andExpect(jsonPath("$._templates.deposit.properties[?(@.name=='amount')].required")
                            .value(true))
                    .andExpect(jsonPath("$._templates.deposit.properties[?(@.name=='amount')].type")
                            .value("Money"));
        }

        @Test
        @DisplayName("returns 200 without deposit affordance for plain member viewing own account")
        @AsAccountOwner
        void shouldReturnAccountWithoutDepositAffordanceForRegularMember() throws Exception {
            when(transactionQueryPort.findBalance(MEMBER_ID)).thenReturn(Money.zero());

            mockMvc.perform(get("/api/members/{id}/account", MEMBER_UUID)
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._templates.deposit").doesNotExist());
        }

        @Test
        @DisplayName("returns 200 with charge affordance for FINANCE:MANAGE")
        @WithKlabisMockUser(memberId = "11111111-1111-1111-1111-111111111111", authorities = {Authority.FINANCE_MANAGE})
        void shouldReturnAccountWithChargeAffordanceForFinanceManager() throws Exception {
            when(transactionQueryPort.findBalance(MEMBER_ID)).thenReturn(Money.zero());

            mockMvc.perform(get("/api/members/{id}/account", MEMBER_UUID)
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._templates.charge").exists());
        }

        @Test
        @DisplayName("offers the charge template's fields as writable, not read-only")
        @WithKlabisMockUser(memberId = "11111111-1111-1111-1111-111111111111", authorities = {Authority.FINANCE_MANAGE})
        void shouldExposeWritableChargeFields() throws Exception {
            when(transactionQueryPort.findBalance(MEMBER_ID)).thenReturn(Money.zero());

            mockMvc.perform(get("/api/members/{id}/account", MEMBER_UUID)
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._templates.charge.properties[?(@.name=='amount')].readOnly")
                            .doesNotExist())
                    .andExpect(jsonPath("$._templates.charge.properties[?(@.name=='amount')].required")
                            .value(true))
                    .andExpect(jsonPath("$._templates.charge.properties[?(@.name=='amount')].type")
                            .value("Money"));
        }

        @Test
        @DisplayName("returns 200 without charge affordance for plain member viewing own account")
        @AsAccountOwner
        void shouldReturnAccountWithoutChargeAffordanceForRegularMember() throws Exception {
            when(transactionQueryPort.findBalance(MEMBER_ID)).thenReturn(Money.zero());

            mockMvc.perform(get("/api/members/{id}/account", MEMBER_UUID)
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._templates.charge").doesNotExist());
        }
    }

    @Nested
    @DisplayName("GET /api/members/{id}/account/transactions")
    class TransactionsListEndpoint {

        @Test
        @DisplayName("5.5 returns paginated transactions for owner")
        @AsAccountOwner
        void shouldReturnPaginatedTransactionsForOwner() throws Exception {
            Transaction tx = buildDepositTransaction();
            var page = buildPageWithoutReversal(tx);
            when(transactionQueryPort.findTransactionsWithReversals(any())).thenReturn(page);

            mockMvc.perform(get("/api/members/{id}/account/transactions", MEMBER_UUID)
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._embedded.transactions").isArray())
                    .andExpect(jsonPath("$._embedded.transactions[0].amount").value("200 CZK"))
                    .andExpect(jsonPath("$._embedded.transactions[0].currency").doesNotExist())
                    .andExpect(jsonPath("$.page.size").value(20));
        }

        @Test
        @DisplayName("5.5 returns 403 for non-owner without FINANCE:MANAGE")
        @WithKlabisMockUser(memberId = "99999999-9999-9999-9999-999999999999")
        void shouldReturn403ForNonOwnerWithoutFinanceManage() throws Exception {
            when(transactionQueryPort.findTransactionsWithReversals(any()))
                    .thenReturn(buildPageWithoutReversal(buildDepositTransaction()));

            mockMvc.perform(get("/api/members/{id}/account/transactions", MEMBER_UUID)
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isForbidden());
        }

        @ParameterizedTest(name = "sort={0}")
        @CsvSource({"'occurredAt,asc', occurredAt, ASC", "'amount,desc', amount, DESC"})
        @DisplayName("5.6 passes the requested sort to the query")
        @AsAccountOwner
        void shouldPassRequestedSortToQuery(String sortParam, String property, Sort.Direction direction) throws Exception {
            when(transactionQueryPort.findTransactionsWithReversals(any())).thenReturn(Page.empty(PageRequest.of(0, 20)));

            mockMvc.perform(get("/api/members/{id}/account/transactions", MEMBER_UUID)
                            .param("sort", sortParam)
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk());

            assertThat(capturedQuery().pageable().getSort()).isEqualTo(Sort.by(direction, property));
        }

        @Test
        @DisplayName("5.7 supports filtering by date range")
        @AsAccountOwner
        void shouldSupportFilteringByDateRange() throws Exception {
            when(transactionQueryPort.findTransactionsWithReversals(any())).thenReturn(Page.empty(PageRequest.of(0, 20)));

            mockMvc.perform(get("/api/members/{id}/account/transactions", MEMBER_UUID)
                            .param("occurredAtFrom", "2026-01-01")
                            .param("occurredAtTo", "2026-12-31")
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk());

            TransactionQueryPort.TransactionQuery query = capturedQuery();
            assertThat(query.memberId()).isEqualTo(MEMBER_ID);
            assertThat(query.occurredAtFrom()).isEqualTo(LocalDate.of(2026, 1, 1));
            assertThat(query.occurredAtTo()).isEqualTo(LocalDate.of(2026, 12, 31));
            assertThat(query.type()).isNull();
        }

        @Test
        @DisplayName("5.7 supports filtering by type")
        @AsAccountOwner
        void shouldSupportFilteringByType() throws Exception {
            Transaction tx = buildDepositTransaction();
            var page = buildPageWithoutReversal(tx);
            when(transactionQueryPort.findTransactionsWithReversals(any())).thenReturn(page);

            mockMvc.perform(get("/api/members/{id}/account/transactions", MEMBER_UUID)
                            .param("type", "DEPOSIT")
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._embedded.transactions", hasSize(1)));

            assertThat(capturedQuery().type()).isEqualTo(TransactionType.DEPOSIT);
        }

        private TransactionQueryPort.TransactionQuery capturedQuery() {
            ArgumentCaptor<TransactionQueryPort.TransactionQuery> query =
                    ArgumentCaptor.forClass(TransactionQueryPort.TransactionQuery.class);
            verify(transactionQueryPort).findTransactionsWithReversals(query.capture());
            return query.getValue();
        }

        @Test
        @DisplayName("each transaction item in listing has a self link")
        @AsAccountOwner
        void shouldIncludeSelfLinkOnEachTransactionItem() throws Exception {
            Transaction tx = buildDepositTransaction();
            var page = buildPageWithoutReversal(tx);
            when(transactionQueryPort.findTransactionsWithReversals(any())).thenReturn(page);

            mockMvc.perform(get("/api/members/{id}/account/transactions", MEMBER_UUID)
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._embedded.transactions[0]._links.self.href")
                            .value(containsString("/api/members/" + MEMBER_UUID + "/account/transactions/" + TX_UUID)));
        }

        @Test
        @DisplayName("FINANCE:MANAGE sees reverse affordance on unreversed non-reversal transaction")
        @WithKlabisMockUser(memberId = "99999999-9999-9999-9999-999999999999", authorities = {Authority.FINANCE_MANAGE})
        void shouldIncludeReverseAffordanceForFinanceManagerOnUnreversedTransaction() throws Exception {
            Transaction tx = buildDepositTransaction();
            var page = buildPageWithoutReversal(tx);
            when(transactionQueryPort.findTransactionsWithReversals(any())).thenReturn(page);

            mockMvc.perform(get("/api/members/{id}/account/transactions", MEMBER_UUID)
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._embedded.transactions[0]._templates.reverse").exists());
        }

        @Test
        @DisplayName("FINANCE:MANAGE does not see reverse affordance on already-reversed transaction")
        @WithKlabisMockUser(memberId = "99999999-9999-9999-9999-999999999999", authorities = {Authority.FINANCE_MANAGE})
        void shouldNotIncludeReverseAffordanceOnAlreadyReversedTransaction() throws Exception {
            UUID reversalTxUuid = UUID.fromString("33333333-3333-3333-3333-333333333333");
            Transaction tx = buildDepositTransaction();
            var page = buildPageWithReversal(tx, new TransactionId(reversalTxUuid));
            when(transactionQueryPort.findTransactionsWithReversals(any())).thenReturn(page);

            mockMvc.perform(get("/api/members/{id}/account/transactions", MEMBER_UUID)
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._embedded.transactions[0]._templates.reverse").doesNotExist());
        }

        @Test
        @DisplayName("plain member (no FINANCE:MANAGE) does not see reverse affordance")
        @AsAccountOwner
        void shouldNotIncludeReverseAffordanceForRegularMember() throws Exception {
            Transaction tx = buildDepositTransaction();
            var page = buildPageWithoutReversal(tx);
            when(transactionQueryPort.findTransactionsWithReversals(any())).thenReturn(page);

            mockMvc.perform(get("/api/members/{id}/account/transactions", MEMBER_UUID)
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._embedded.transactions[0]._templates.reverse").doesNotExist());
        }

        @Test
        @DisplayName("reversed transaction in listing has reversedBy link")
        @AsAccountOwner
        void shouldIncludeReversedByLinkOnReversedTransactionInListing() throws Exception {
            UUID reversalTxUuid = UUID.fromString("33333333-3333-3333-3333-333333333333");
            Transaction tx = buildDepositTransaction();
            var page = buildPageWithReversal(tx, new TransactionId(reversalTxUuid));
            when(transactionQueryPort.findTransactionsWithReversals(any())).thenReturn(page);

            mockMvc.perform(get("/api/members/{id}/account/transactions", MEMBER_UUID)
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._embedded.transactions[0]._links.reversedBy.href")
                            .value(containsString("/account/transactions/" + reversalTxUuid)));
        }

        @Test
        @DisplayName("each transaction in listing has recordedBy link pointing to the recorder's member resource")
        @WithKlabisMockUser(memberId = "11111111-1111-1111-1111-111111111111", authorities = {Authority.MEMBERS_READ}, targetGrants = @TargetGrant(authority = Authority.FINANCE_VIEW, type = TargetType.MEMBER, ids = "11111111-1111-1111-1111-111111111111"))
        void shouldIncludeRecordedByLinkOnTransactionInListing() throws Exception {
            Transaction tx = buildDepositTransaction();
            var page = buildPageWithoutReversal(tx);
            when(transactionQueryPort.findTransactionsWithReversals(any())).thenReturn(page);

            mockMvc.perform(get("/api/members/{id}/account/transactions", MEMBER_UUID)
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._embedded.transactions[0]._links.recordedBy.href")
                            .value(containsString("/api/members/" + RECORDER_UUID)));
        }

        @Test
        @DisplayName("reversal transaction in listing has reverses link")
        @AsAccountOwner
        void shouldIncludeReversesLinkOnReversalTransactionInListing() throws Exception {
            UUID reversalTxUuid = UUID.fromString("33333333-3333-3333-3333-333333333333");
            Transaction reversal = buildReversalTransaction(reversalTxUuid);
            var page = buildPageWithoutReversal(reversal);
            when(transactionQueryPort.findTransactionsWithReversals(any())).thenReturn(page);

            mockMvc.perform(get("/api/members/{id}/account/transactions", MEMBER_UUID)
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._embedded.transactions[0]._links.reverses.href")
                            .value(containsString("/account/transactions/" + TX_UUID)));
        }
    }

    @Nested
    @DisplayName("GET /api/members/{id}/account/transactions/{txId}")
    class GetTransactionEndpoint {

        @Test
        @DisplayName("transaction detail has recordedBy link pointing to the recorder's member resource")
        @WithKlabisMockUser(memberId = "11111111-1111-1111-1111-111111111111", authorities = {Authority.MEMBERS_READ}, targetGrants = @TargetGrant(authority = Authority.FINANCE_VIEW, type = TargetType.MEMBER, ids = "11111111-1111-1111-1111-111111111111"))
        void shouldExposeRecordedByLinkOnTransaction() throws Exception {
            Transaction tx = buildDepositTransaction();
            when(transactionQueryPort.findTransactionWithReversal(MEMBER_ID, new TransactionId(TX_UUID)))
                    .thenReturn(TransactionWithReversal.withoutReversal(tx));

            mockMvc.perform(get("/api/members/{id}/account/transactions/{txId}", MEMBER_UUID, TX_UUID)
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._links.recordedBy.href")
                            .value(containsString("/api/members/" + RECORDER_UUID)));
        }

        @Test
        @DisplayName("returns 403 for non-owner without FINANCE:MANAGE")
        @WithKlabisMockUser(memberId = "99999999-9999-9999-9999-999999999999")
        void shouldReturn403ForNonOwnerOfTransaction() throws Exception {
            when(transactionQueryPort.findTransactionWithReversal(MEMBER_ID, new TransactionId(TX_UUID)))
                    .thenReturn(TransactionWithReversal.withoutReversal(buildDepositTransaction()));

            mockMvc.perform(get("/api/members/{id}/account/transactions/{txId}", MEMBER_UUID, TX_UUID)
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("5.9 reversed transaction has reversedBy link")
        @AsAccountOwner
        void shouldExposeReversedByLinkOnReversedTransaction() throws Exception {
            UUID reversalTxUuid = UUID.fromString("33333333-3333-3333-3333-333333333333");
            Transaction original = buildDepositTransaction();
            Transaction reversal = buildReversalTransaction(reversalTxUuid);
            when(transactionQueryPort.findTransactionWithReversal(MEMBER_ID, new TransactionId(TX_UUID)))
                    .thenReturn(TransactionWithReversal.withReversal(original, reversal.getId()));

            mockMvc.perform(get("/api/members/{id}/account/transactions/{txId}", MEMBER_UUID, TX_UUID)
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._links.reversedBy").exists());
        }

        @Test
        @DisplayName("5.10 reversal transaction has reverses link")
        @AsAccountOwner
        void shouldExposeReversesLinkOnReversalTransaction() throws Exception {
            UUID reversalTxUuid = UUID.fromString("33333333-3333-3333-3333-333333333333");
            Transaction reversal = buildReversalTransaction(reversalTxUuid);
            when(transactionQueryPort.findTransactionWithReversal(MEMBER_ID, new TransactionId(reversalTxUuid)))
                    .thenReturn(TransactionWithReversal.withoutReversal(reversal));

            mockMvc.perform(get("/api/members/{id}/account/transactions/{txId}", MEMBER_UUID, reversalTxUuid)
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._links.reverses").exists());
        }

        @Test
        @DisplayName("5.10 not-yet-reversed transaction has reverse affordance for FINANCE:MANAGE")
        @WithKlabisMockUser(memberId = "11111111-1111-1111-1111-111111111111", authorities = {Authority.FINANCE_MANAGE})
        void shouldExposeReverseAffordanceForFinanceManagerOnUnreversedTransaction() throws Exception {
            Transaction original = buildDepositTransaction();
            when(transactionQueryPort.findTransactionWithReversal(MEMBER_ID, new TransactionId(TX_UUID)))
                    .thenReturn(TransactionWithReversal.withoutReversal(original));

            mockMvc.perform(get("/api/members/{id}/account/transactions/{txId}", MEMBER_UUID, TX_UUID)
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._templates.reverse").exists())
                    .andExpect(jsonPath("$._templates.reverse.properties[?(@.name=='note')].readOnly")
                            .doesNotExist());
        }

        @Test
        @DisplayName("5.10 reversed transaction has no reverse affordance")
        @WithKlabisMockUser(memberId = "11111111-1111-1111-1111-111111111111", authorities = {Authority.FINANCE_MANAGE})
        void shouldNotExposeReverseAffordanceOnAlreadyReversedTransaction() throws Exception {
            UUID reversalTxUuid = UUID.fromString("33333333-3333-3333-3333-333333333333");
            Transaction original = buildDepositTransaction();
            Transaction reversal = buildReversalTransaction(reversalTxUuid);
            when(transactionQueryPort.findTransactionWithReversal(MEMBER_ID, new TransactionId(TX_UUID)))
                    .thenReturn(TransactionWithReversal.withReversal(original, reversal.getId()));

            mockMvc.perform(get("/api/members/{id}/account/transactions/{txId}", MEMBER_UUID, TX_UUID)
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._templates.reverse").doesNotExist());
        }
    }

    @Nested
    @DisplayName("POST /api/members/{id}/account/transactions/{txId}/reverse")
    class ReverseEndpoint {

        @Test
        @DisplayName("returns 401 when not authenticated")
        void shouldReturn401WhenUnauthenticated() throws Exception {
            mockMvc.perform(post("/api/members/{id}/account/transactions/{txId}/reverse",
                            MEMBER_UUID, TX_UUID)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(validReverseBody()))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("returns 403 when authenticated without FINANCE:MANAGE")
        @WithKlabisMockUser(authorities = {Authority.MEMBERS_READ})
        void shouldReturn403WithoutFinanceManage() throws Exception {
            when(reversePort.reverse(any())).thenReturn(buildReversalTransaction(UUID.randomUUID()));

            mockMvc.perform(post("/api/members/{id}/account/transactions/{txId}/reverse",
                            MEMBER_UUID, TX_UUID)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(validReverseBody()))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("passes the given occurredAt to the reverse port and null when omitted")
        @WithKlabisMockUser(authorities = {Authority.FINANCE_MANAGE})
        void shouldPassOccurredAtToPort() throws Exception {
            when(reversePort.reverse(any())).thenReturn(buildReversalTransaction(UUID.randomUUID()));
            var captor = org.mockito.ArgumentCaptor.forClass(ReversePort.ReverseCommand.class);

            mockMvc.perform(post("/api/members/{id}/account/transactions/{txId}/reverse", MEMBER_UUID, TX_UUID)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(validReverseBody()))
                    .andExpect(status().isCreated());
            mockMvc.perform(post("/api/members/{id}/account/transactions/{txId}/reverse", MEMBER_UUID, TX_UUID)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"note\": \"Storno\"}"))
                    .andExpect(status().isCreated());

            verify(reversePort, org.mockito.Mockito.times(2)).reverse(captor.capture());
            org.assertj.core.api.Assertions.assertThat(captor.getAllValues().get(0).occurredAt())
                    .isEqualTo(LocalDate.of(2026, 5, 1));
            org.assertj.core.api.Assertions.assertThat(captor.getAllValues().get(1).occurredAt()).isNull();
        }

        @Test
        @DisplayName("returns 201 Created with Location header on valid reversal")
        @WithKlabisMockUser(authorities = {Authority.FINANCE_MANAGE})
        void shouldReturn201WithLocationOnValidReversal() throws Exception {
            UUID reversalTxUuid = UUID.fromString("33333333-3333-3333-3333-333333333333");
            Transaction reversal = buildReversalTransaction(reversalTxUuid);
            when(reversePort.reverse(any())).thenReturn(reversal);

            mockMvc.perform(post("/api/members/{id}/account/transactions/{txId}/reverse",
                            MEMBER_UUID, TX_UUID)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(validReverseBody()))
                    .andExpect(status().isCreated())
                    .andExpect(header().string("Location",
                            containsString("/api/members/" + MEMBER_UUID + "/account/transactions/" + reversalTxUuid)));
        }
    }

    @Nested
    @DisplayName("typed errors")
    class TypedErrors {

        private static final Money ZERO_LIMIT = Money.ofCzk(BigDecimal.ZERO);

        @Test
        @DisplayName("a reversed transaction is reported with its amount and the member name, without ids")
        @WithKlabisMockUser(authorities = {Authority.FINANCE_MANAGE})
        void alreadyReversedNamesMemberAndAmount() throws Exception {
            when(membersPort.findById(MEMBER_ID)).thenReturn(Optional.of(memberDto("Jan", "Novák")));
            when(reversePort.reverse(any())).thenThrow(new TransactionAlreadyReversedException(
                    MEMBER_ID, new TransactionId(TX_UUID), Money.ofCzk(new BigDecimal("250"))));

            mockMvc.perform(post("/api/members/{id}/account/transactions/{txId}/reverse", MEMBER_UUID, TX_UUID)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(validReverseBody()))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.type").value("/errors/transaction-already-reversed"))
                    .andExpect(jsonPath("$.memberName").value("Jan Novák"))
                    .andExpect(jsonPath("$.amount").value("250 CZK"))
                    .andExpect(jsonPath("$.detail").value(containsString("has already been reversed")))
                    .andExpect(jsonPath("$.field").doesNotExist())
                    .andExpect(noIdentifiersInParameters());
        }

        @Test
        @DisplayName("an overdraft is reported with the amounts and the member name, as 422")
        @WithKlabisMockUser(authorities = {Authority.FINANCE_MANAGE})
        void overdraftNamesMemberAndAmounts() throws Exception {
            when(membersPort.findById(MEMBER_ID)).thenReturn(Optional.of(memberDto("Jan", "Novák")));
            when(chargePort.charge(any())).thenThrow(new OverdraftLimitExceededException(MEMBER_ID,
                    Money.ofCzk(new BigDecimal("100")), Money.ofCzk(new BigDecimal("500")), ZERO_LIMIT));

            mockMvc.perform(post("/api/members/{id}/account/transactions/charge", MEMBER_UUID)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(validChargeBody()))
                    .andExpect(status().is(422))
                    .andExpect(jsonPath("$.type").value("/errors/overdraft-limit-exceeded"))
                    .andExpect(jsonPath("$.memberName").value("Jan Novák"))
                    .andExpect(jsonPath("$.chargeAmount").value("500 CZK"))
                    .andExpect(jsonPath("$.currentBalance").value("100 CZK"))
                    .andExpect(jsonPath("$.overdraftLimit").value("0 CZK"))
                    .andExpect(noIdentifiersInParameters());
        }

        @Test
        @DisplayName("a member account that does not exist is a 404 naming the member")
        @WithKlabisMockUser(authorities = {Authority.FINANCE_MANAGE})
        void accountNotFoundNamesMember() throws Exception {
            when(membersPort.findById(MEMBER_ID)).thenReturn(Optional.of(memberDto("Jan", "Novák")));
            when(transactionQueryPort.findBalance(MEMBER_ID)).thenThrow(new MemberAccountNotFoundException(MEMBER_ID));

            mockMvc.perform(get("/api/members/{id}/account", MEMBER_UUID))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.type").value("/errors/member-account-not-found"))
                    .andExpect(jsonPath("$.memberName").value("Jan Novák"))
                    .andExpect(noIdentifiersInParameters());
        }

        @Test
        @DisplayName("a transaction that does not exist is a 404 naming the member")
        @WithKlabisMockUser(authorities = {Authority.FINANCE_MANAGE})
        void transactionNotFoundNamesMember() throws Exception {
            when(membersPort.findById(MEMBER_ID)).thenReturn(Optional.of(memberDto("Jan", "Novák")));
            when(transactionQueryPort.findTransactionWithReversal(any(), any()))
                    .thenThrow(new TransactionNotFoundException(MEMBER_ID, new TransactionId(TX_UUID)));

            mockMvc.perform(get("/api/members/{id}/account/transactions/{txId}", MEMBER_UUID, TX_UUID))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.type").value("/errors/transaction-not-found"))
                    .andExpect(jsonPath("$.memberName").value("Jan Novák"))
                    .andExpect(noIdentifiersInParameters());
        }

        @Test
        @DisplayName("an unauthorised caller gets 403 before any service or name lookup, so no member name leaks")
        @WithKlabisMockUser(authorities = {Authority.MEMBERS_READ})
        void unauthorisedCallerNeverReachesNameLookup() throws Exception {
            when(transactionQueryPort.findBalance(MEMBER_ID)).thenThrow(new MemberAccountNotFoundException(MEMBER_ID));
            when(membersPort.findById(MEMBER_ID)).thenReturn(Optional.of(memberDto("Jan", "Novák")));

            mockMvc.perform(get("/api/members/{id}/account", MEMBER_UUID))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.memberName").doesNotExist());

            verify(transactionQueryPort, never()).findBalance(any());
            verify(membersPort, never()).findById(any());
        }

        @Test
        @DisplayName("a member name that cannot be resolved is left out, never replaced by the id")
        @WithKlabisMockUser(authorities = {Authority.FINANCE_MANAGE})
        void unresolvedNameIsLeftOut() throws Exception {
            when(membersPort.findById(MEMBER_ID)).thenReturn(Optional.empty());
            when(transactionQueryPort.findBalance(MEMBER_ID)).thenThrow(new MemberAccountNotFoundException(MEMBER_ID));

            mockMvc.perform(get("/api/members/{id}/account", MEMBER_UUID))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.type").value("/errors/member-account-not-found"))
                    .andExpect(jsonPath("$.memberName").doesNotExist());
        }

        @Test
        @DisplayName("a failing name lookup does not hide the original error")
        @WithKlabisMockUser(authorities = {Authority.FINANCE_MANAGE})
        void failingLookupIsLeftOut() throws Exception {
            when(membersPort.findById(MEMBER_ID)).thenThrow(new IllegalStateException("lookup down"));
            when(transactionQueryPort.findBalance(MEMBER_ID)).thenThrow(new MemberAccountNotFoundException(MEMBER_ID));

            mockMvc.perform(get("/api/members/{id}/account", MEMBER_UUID))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.type").value("/errors/member-account-not-found"))
                    .andExpect(jsonPath("$.memberName").doesNotExist());
        }

        private MemberDto memberDto(String firstName, String lastName) {
            return MemberDtoBuilder.builder().memberId(MEMBER_UUID).firstName(firstName).lastName(lastName).build();
        }
    }

    @Nested
    @DisplayName("account link on other modules' responses")
    class AccountLinkOnForeignResponses {

        private static final UUID OTHER_MEMBER_UUID = UUID.fromString("55555555-5555-5555-5555-555555555555");

        @Test
        @DisplayName("root contains account link for a user with a member profile")
        @AsAccountOwner
        void rootContainsAccountLinkForMember() throws Exception {
            when(viewableAccountsPort.viewableAccounts()).thenReturn(
                    List.of(new ViewableAccountsPort.ViewableAccount(MEMBER_ID, "Jan Novák")));

            mockMvc.perform(get("/api").accept(MediaTypes.HAL_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._links.account.href")
                            .value(containsString("/api/members/" + MEMBER_UUID + "/account")));
        }

        @Test
        @DisplayName("root account link points to the first of several viewable accounts")
        @WithKlabisMockUser(memberId = "11111111-1111-1111-1111-111111111111", targetGrants = @TargetGrant(authority = Authority.FINANCE_VIEW, type = TargetType.MEMBER, ids = {"11111111-1111-1111-1111-111111111111", "55555555-5555-5555-5555-555555555555"}))
        void rootLinksToFirstViewableAccount() throws Exception {
            when(viewableAccountsPort.viewableAccounts()).thenReturn(List.of(
                    new ViewableAccountsPort.ViewableAccount(new MemberId(OTHER_MEMBER_UUID), "Bob Adamec"),
                    new ViewableAccountsPort.ViewableAccount(MEMBER_ID, "Anna Novak")));

            mockMvc.perform(get("/api").accept(MediaTypes.HAL_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._links.account.href")
                            .value(containsString("/api/members/" + OTHER_MEMBER_UUID + "/account")));
        }

        @Test
        @DisplayName("root has no account link for a user without a member profile")
        @WithKlabisMockUser(username = "noMemberUser")
        void rootHasNoAccountLinkWithoutMemberProfile() throws Exception {
            mockMvc.perform(get("/api").accept(MediaTypes.HAL_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._links.account").doesNotExist());
        }

        @Test
        @DisplayName("member detail contains account link for FINANCE:MANAGE")
        @WithKlabisMockUser(authorities = {Authority.MEMBERS_READ, Authority.FINANCE_MANAGE})
        void memberDetailContainsAccountLinkForFinanceManager() throws Exception {
            stubMember(true);

            mockMvc.perform(get("/api/members/{id}", OTHER_MEMBER_UUID).accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._links.account.href")
                            .value(containsString("/api/members/" + OTHER_MEMBER_UUID + "/account")));
        }

        @Test
        @DisplayName("member detail contains account link also for an inactive member")
        @WithKlabisMockUser(authorities = {Authority.MEMBERS_READ, Authority.FINANCE_MANAGE})
        void memberDetailContainsAccountLinkForInactiveMember() throws Exception {
            stubMember(false);

            mockMvc.perform(get("/api/members/{id}", OTHER_MEMBER_UUID).accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._links.account").exists());
        }

        @Test
        @DisplayName("member detail has no account link without FINANCE:MANAGE")
        @WithKlabisMockUser(authorities = {Authority.MEMBERS_READ}, targetGrants = @TargetGrant(authority = Authority.FINANCE_VIEW, type = TargetType.MEMBER, ids = "66666666-6666-6666-6666-666666666666"))
        void memberDetailHasNoAccountLinkWithoutFinanceManage() throws Exception {
            stubMember(true);

            mockMvc.perform(get("/api/members/{id}", OTHER_MEMBER_UUID).accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._links.account").doesNotExist());
        }

        @Test
        @DisplayName("member detail contains account link for FINANCE:VIEW over the displayed member")
        @WithKlabisMockUser(authorities = {Authority.MEMBERS_READ}, targetGrants = @TargetGrant(authority = Authority.FINANCE_VIEW, type = TargetType.MEMBER, ids = "55555555-5555-5555-5555-555555555555"))
        void memberDetailContainsAccountLinkForFinanceViewHolder() throws Exception {
            stubMember(true);

            mockMvc.perform(get("/api/members/{id}", OTHER_MEMBER_UUID).accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._links.account.href")
                            .value(containsString("/api/members/" + OTHER_MEMBER_UUID + "/account")));
        }

        @Test
        @DisplayName("member detail has no account link on the user's own profile")
        @WithKlabisMockUser(memberId = "55555555-5555-5555-5555-555555555555", authorities = {Authority.MEMBERS_READ}, targetGrants = @TargetGrant(authority = Authority.FINANCE_VIEW, type = TargetType.MEMBER, ids = "55555555-5555-5555-5555-555555555555"))
        void memberDetailHasNoAccountLinkOnOwnProfile() throws Exception {
            stubMember(true);

            mockMvc.perform(get("/api/members/{id}", OTHER_MEMBER_UUID).accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._links.account").doesNotExist());
        }

        @Test
        @DisplayName("member list rows contain account link for FINANCE:MANAGE")
        @WithKlabisMockUser(authorities = {Authority.MEMBERS_READ, Authority.FINANCE_MANAGE})
        void memberListRowsContainAccountLinkForFinanceManager() throws Exception {
            stubMemberList(true);

            mockMvc.perform(get("/api/members").accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._embedded.memberSummaryResponseList[0]._links.account.href")
                            .value(containsString("/api/members/" + OTHER_MEMBER_UUID + "/account")));
        }

        @Test
        @DisplayName("member list rows contain account link also for an inactive member")
        @WithKlabisMockUser(authorities = {Authority.MEMBERS_READ, Authority.FINANCE_MANAGE})
        void memberListRowsContainAccountLinkForInactiveMember() throws Exception {
            stubMemberList(false);

            mockMvc.perform(get("/api/members").accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._embedded.memberSummaryResponseList[0]._links.account").exists());
        }

        @Test
        @DisplayName("member list rows have no account link without FINANCE:MANAGE")
        @WithKlabisMockUser(authorities = {Authority.MEMBERS_READ})
        void memberListRowsHaveNoAccountLinkWithoutFinanceManage() throws Exception {
            stubMemberList(true);

            mockMvc.perform(get("/api/members").accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._embedded.memberSummaryResponseList[0]").exists())
                    .andExpect(jsonPath("$._embedded.memberSummaryResponseList[0]._links.account").doesNotExist());
        }

        private void stubMember(boolean active) {
            when(memberViewPort.getMemberDetail(any(), any(), any(MemberViewAccess.class)))
                    .thenReturn(MemberViewStubs.detailOf(
                            MemberTestDataBuilder.aMemberWithId(OTHER_MEMBER_UUID).withActive(active).build()));
        }

        private void stubMemberList(boolean active) {
            Member member = MemberTestDataBuilder.aMemberWithId(OTHER_MEMBER_UUID).withActive(active).build();
            when(memberViewPort.listMembers(any(), any())).thenReturn(MemberViewStubs.pageOf(member));
        }
    }

    private String validReverseBody() {
        return """
                {
                    "note": "Storno",
                    "occurredAt": "2026-05-01"
                }
                """;
    }

    private Transaction buildReversalTransaction(UUID reversalTxUuid) {
        return Transaction.reconstruct(
                new TransactionId(reversalTxUuid),
                TransactionType.OTHER,
                Money.ofCzk(BigDecimal.valueOf(-200)),
                "Storno",
                Instant.now(),
                LocalDate.of(2026, 5, 1),
                new com.klabis.common.users.UserId(UUID.randomUUID()),
                new TransactionId(TX_UUID)
        );
    }

    private String validDepositBody() {
        return """
                {
                    "amount": "200",
                    "occurredAt": "2026-05-01",
                    "note": "Test deposit"
                }
                """;
    }

    private String validChargeBody() {
        return """
                {
                    "amount": "100",
                    "occurredAt": "2026-05-01",
                    "note": "Test charge"
                }
                """;
    }

    private Transaction buildChargeTransaction() {
        return Transaction.reconstruct(
                new TransactionId(TX_UUID),
                TransactionType.OTHER,
                Money.ofCzk(BigDecimal.valueOf(-100)),
                "Test charge",
                Instant.now(),
                LocalDate.of(2026, 5, 1),
                new com.klabis.common.users.UserId(UUID.randomUUID()),
                null
        );
    }

    private Transaction buildDepositTransaction() {
        return Transaction.reconstruct(
                new TransactionId(TX_UUID),
                TransactionType.DEPOSIT,
                Money.ofCzk(BigDecimal.valueOf(200)),
                "Test deposit",
                Instant.now(),
                LocalDate.of(2026, 5, 1),
                new com.klabis.common.users.UserId(RECORDER_UUID),
                null
        );
    }

    private MemberAccount buildAccount() {
        return MemberAccount.openFor(MEMBER_ID);
    }

    private Page<TransactionWithReversal> buildPageWithoutReversal(Transaction tx) {
        return new PageImpl<>(
                List.of(TransactionWithReversal.withoutReversal(tx)),
                PageRequest.of(0, 20),
                1
        );
    }

    private Page<TransactionWithReversal> buildPageWithReversal(Transaction tx, TransactionId reversalId) {
        return new PageImpl<>(
                List.of(TransactionWithReversal.withReversal(tx, reversalId)),
                PageRequest.of(0, 20),
                1
        );
    }
}
