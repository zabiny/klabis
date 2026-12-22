package com.klabis.membershipfees.infrastructure.restapi;

import org.junit.jupiter.params.provider.ValueSource;
import com.klabis.common.WithKlabisMockUser;
import com.klabis.common.security.JwtParams;
import com.klabis.membershipfees.MembershipFeesWebMvcTest;
import com.klabis.common.ui.HalFormsInlineOption;
import com.klabis.common.users.Authority;
import com.klabis.common.domain.Money;
import com.klabis.membershipfees.FeeSelectionCampaignId;
import com.klabis.membershipfees.MembershipFeeGroupId;
import com.klabis.membershipfees.MembershipFeeTypeId;
import com.klabis.membershipfees.application.*;
import com.klabis.membershipfees.domain.FeeSelectionCampaign;
import com.klabis.membershipfees.domain.MembershipFeeType;
import com.klabis.membershipfees.application.PaymentRuleInput;
import com.klabis.membershipfees.domain.MembershipPaymentRule;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.hateoas.MediaTypes;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;

import static com.klabis.common.security.KlabisMvcRequestBuilders.klabisAuthentication;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;
import static org.mockito.ArgumentCaptor.forClass;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@DisplayName("MembershipFeeTypeController API tests")
@MembershipFeesWebMvcTest
class MembershipFeeTypeControllerTest {

    private static final String MEMBER_ID = "aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa";
    private static final UUID LEVEL_UUID = UUID.fromString("cccccccc-cccc-cccc-cccc-cccccccccccc");
    private static final MembershipFeeTypeId LEVEL_ID = new MembershipFeeTypeId(LEVEL_UUID);
    private static final UUID CAMPAIGN_UUID = UUID.fromString("bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb");
    private static final UUID EVENT_TYPE_UUID = UUID.fromString("eeeeeeee-eeee-eeee-eeee-eeeeeeeeeeee");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private MembershipFeeTypeManagementPort managementPort;

    @Autowired
    private FeeYearStates feeYearStates;

    @Autowired
    private MembershipFeeTypeOptionsPort optionsPort;

    @BeforeEach
    void setupMocks() {
        when(optionsPort.listRankingOptions()).thenReturn(List.of());
        when(optionsPort.listEventTypeOptions()).thenReturn(List.of());
        when(feeYearStates.activeCampaign()).thenReturn(Optional.empty());
    }

    private FeeSelectionCampaign buildActiveCampaign(UUID id) {
        return FeeSelectionCampaign.reconstruct(
                new FeeSelectionCampaignId(id),
                2099,
                LocalDate.of(2099, 12, 31),
                null,
                List.of(new MembershipFeeGroupId(UUID.randomUUID())));
    }

    private MembershipFeeType buildLevel(UUID id, String name) {
        return MembershipFeeType.reconstruct(
                new MembershipFeeTypeId(id), name,
                Money.ofCzk(new BigDecimal("1200.00")), List.of(), null);
    }

    private MembershipFeeType typeWithRule() {
        return MembershipFeeType.reconstruct(
                LEVEL_ID, "Závodní",
                Money.ofCzk(new BigDecimal("1200.00")),
                List.of(MembershipPaymentRule.percentage(
                        com.klabis.membershipfees.domain.EventTypeReference.of(EVENT_TYPE_UUID), "A", 50)),
                null);
    }

    @Nested
    @DisplayName("POST /api/membership-fee-types")
    class CreateLevelTests {

        @Test
        @DisplayName("should return 201 with Location header when user has FINANCE:MANAGE")
        @WithKlabisMockUser(memberId = MEMBER_ID, authorities = {Authority.FINANCE_MANAGE})
        void shouldCreateLevelAndReturn201() throws Exception {
            when(managementPort.createFeeType(any()))
                    .thenReturn(LEVEL_ID);

            mockMvc.perform(
                            post("/api/membership-fee-types")
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("""
                                            {"name": "Dospělý", "yearlyFee": "1200 CZK"}
                                            """))
                    .andExpect(status().isCreated())
                    .andExpect(header().string("Location",
                            org.hamcrest.Matchers.endsWith("/api/membership-fee-types/" + LEVEL_UUID)));
        }

        @Test
        @DisplayName("should explain a blank name in Czech with type validation-failed even when Accept-Language is English")
        @WithKlabisMockUser(memberId = MEMBER_ID, authorities = {Authority.FINANCE_MANAGE})
        void shouldReturnCzechFieldErrorRegardlessOfAcceptLanguage() throws Exception {
            mockMvc.perform(
                            post("/api/membership-fee-types")
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .header("Accept-Language", "en")
                                    .content("""
                                            {"name": "", "yearlyFee": "1200 CZK"}
                                            """))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.type").value("/errors/validation-failed"))
                    .andExpect(jsonPath("$.fieldErrors.name").value("nesmí být prázdná"));
        }

        @ParameterizedTest(name = "yearlyFee {0}")
        @ValueSource(strings = {"1200", "1200 CZK"})
        @DisplayName("should map name and yearlyFee text to CreateTypeCommand in CZK")
        @WithKlabisMockUser(memberId = MEMBER_ID, authorities = {Authority.FINANCE_MANAGE})
        void shouldMapRequestToCommandWithoutRules(String yearlyFee) throws Exception {
            when(managementPort.createFeeType(any())).thenReturn(LEVEL_ID);

            mockMvc.perform(
                            post("/api/membership-fee-types")
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("""
                                            {"name":"Závodní","yearlyFee":"%s"}
                                            """.formatted(yearlyFee)))
                    .andExpect(status().isCreated());

            var captor = forClass(MembershipFeeTypeManagementPort.CreateTypeCommand.class);
            verify(managementPort).createFeeType(captor.capture());
            assertThat(captor.getValue().name()).isEqualTo("Závodní");
            assertThat(captor.getValue().yearlyFee()).isEqualTo(Money.ofCzk(new BigDecimal("1200")));
        }

        @ParameterizedTest(name = "yearlyFee {0}")
        @ValueSource(strings = {"2 EUR", "0", "-5", "abc"})
        @DisplayName("should refuse a yearly fee the field does not admit")
        @WithKlabisMockUser(memberId = MEMBER_ID, authorities = {Authority.FINANCE_MANAGE})
        void shouldRefuseInadmissibleYearlyFee(String yearlyFee) throws Exception {
            mockMvc.perform(
                            post("/api/membership-fee-types")
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("""
                                            {"name":"Závodní","yearlyFee":"%s"}
                                            """.formatted(yearlyFee)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.fieldErrors.yearlyFee").exists());
            verifyNoInteractions(managementPort);
        }
    }

    @Nested
    @DisplayName("GET /api/membership-fee-types")
    class ListLevelsTests {

        @Test
        @DisplayName("should return 200 with list of levels")
        @WithKlabisMockUser(memberId = MEMBER_ID)
        void shouldReturnListOfLevels() throws Exception {
            when(managementPort.listFeeTypes()).thenReturn(List.of(
                    buildLevel(LEVEL_UUID, "Dospělý"),
                    buildLevel(UUID.randomUUID(), "Mládež")
            ));

            mockMvc.perform(
                            get("/api/membership-fee-types")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(content().contentTypeCompatibleWith(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(jsonPath("$._embedded.membershipFeeTypeSummaryResponseList").isArray())
                    .andExpect(jsonPath("$._embedded.membershipFeeTypeSummaryResponseList.length()").value(2))
                    .andExpect(jsonPath("$._embedded.membershipFeeTypeSummaryResponseList[0].yearlyFee").value("1200 CZK"));
        }

        @Test
        @DisplayName("each type item in the collection should have a self link")
        @WithKlabisMockUser(memberId = MEMBER_ID)
        void eachTypeItemShouldHaveSelfLink() throws Exception {
            when(managementPort.listFeeTypes()).thenReturn(List.of(
                    buildLevel(LEVEL_UUID, "Dospělý"),
                    buildLevel(UUID.randomUUID(), "Mládež")
            ));

            mockMvc.perform(
                            get("/api/membership-fee-types")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._embedded.membershipFeeTypeSummaryResponseList[0]._links.self.href")
                            .value(org.hamcrest.Matchers.endsWith("/api/membership-fee-types/" + LEVEL_UUID)))
                    .andExpect(jsonPath("$._embedded.membershipFeeTypeSummaryResponseList[1]._links.self.href").exists());
        }

        @Test
        @DisplayName("each type item should have a rules link pointing to its rules collection")
        @WithKlabisMockUser(memberId = MEMBER_ID)
        void eachTypeItemShouldHaveRulesLink() throws Exception {
            when(managementPort.listFeeTypes()).thenReturn(List.of(buildLevel(LEVEL_UUID, "Dospělý")));

            mockMvc.perform(
                            get("/api/membership-fee-types")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._embedded.membershipFeeTypeSummaryResponseList[0]._links.rules.href")
                            .value(org.hamcrest.Matchers.endsWith(
                                    "/api/membership-fee-types/" + LEVEL_UUID + "/rules")));
        }

        @Test
        @DisplayName("type item should include edit/delete affordances for FINANCE:MANAGE user")
        @WithKlabisMockUser(memberId = MEMBER_ID, authorities = {Authority.FINANCE_MANAGE})
        void typeItemShouldIncludeEditDeleteAffordancesForAdmin() throws Exception {
            when(managementPort.listFeeTypes()).thenReturn(List.of(buildLevel(LEVEL_UUID, "Dospělý")));

            mockMvc.perform(
                            get("/api/membership-fee-types")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._embedded.membershipFeeTypeSummaryResponseList[0]._templates.editFeeType").exists())
                    .andExpect(jsonPath("$._embedded.membershipFeeTypeSummaryResponseList[0]._templates.deleteFeeType").exists());
        }

        @Test
        @DisplayName("type item should not include edit/delete affordances for non-admin user")
        @WithKlabisMockUser(memberId = MEMBER_ID)
        void typeItemShouldNotIncludeEditDeleteAffordancesForNonAdmin() throws Exception {
            when(managementPort.listFeeTypes()).thenReturn(List.of(buildLevel(LEVEL_UUID, "Dospělý")));

            mockMvc.perform(
                            get("/api/membership-fee-types")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._embedded.membershipFeeTypeSummaryResponseList[0]._links.self.href").exists())
                    .andExpect(jsonPath("$._embedded.membershipFeeTypeSummaryResponseList[0]._templates.editFeeType").doesNotExist())
                    .andExpect(jsonPath("$._embedded.membershipFeeTypeSummaryResponseList[0]._templates.deleteFeeType").doesNotExist());
        }

        @Test
        @DisplayName("should include create affordance for FINANCE:MANAGE user")
        @WithKlabisMockUser(memberId = MEMBER_ID, authorities = {Authority.FINANCE_MANAGE})
        void shouldIncludeCreateAffordance() throws Exception {
            when(managementPort.listFeeTypes()).thenReturn(List.of());

            mockMvc.perform(
                            get("/api/membership-fee-types")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._templates.createFeeType").exists());
        }

        @Test
        @DisplayName("should offer publishYear template with type options when no campaign is active")
        @WithKlabisMockUser(memberId = MEMBER_ID, authorities = {Authority.FINANCE_MANAGE})
        void shouldOfferPublishYearWithTypeOptionsWhenNoCampaignActive() throws Exception {
            when(managementPort.listFeeTypes()).thenReturn(List.of(buildLevel(LEVEL_UUID, "Standard")));

            mockMvc.perform(
                            get("/api/membership-fee-types")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._templates.publishYear.properties[?(@.name=='typeIds')].options.inline[0].value")
                            .value(LEVEL_UUID.toString()))
                    .andExpect(jsonPath("$._templates.publishYear.properties[?(@.name=='typeIds')].options.inline[0].prompt")
                            .value("Standard"));
        }

        @Test
        @DisplayName("should not offer publishYear template while a campaign is active")
        @WithKlabisMockUser(memberId = MEMBER_ID, authorities = {Authority.FINANCE_MANAGE})
        void shouldNotOfferPublishYearWhenCampaignActive() throws Exception {
            when(managementPort.listFeeTypes()).thenReturn(List.of());
            when(feeYearStates.activeCampaign()).thenReturn(Optional.of(buildActiveCampaign(CAMPAIGN_UUID)));

            mockMvc.perform(
                            get("/api/membership-fee-types")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._templates.publishYear").doesNotExist())
                    .andExpect(jsonPath("$._templates.createFeeType").exists());
        }

        @Test
        @DisplayName("should include activeCampaign and pastCampaigns links for FINANCE:MANAGE user when active campaign exists")
        @WithKlabisMockUser(memberId = MEMBER_ID, authorities = {Authority.FINANCE_MANAGE})
        void shouldIncludeActiveCampaignAndPastCampaignLinksForAdminWhenCampaignActive() throws Exception {
            when(managementPort.listFeeTypes()).thenReturn(List.of());
            when(feeYearStates.activeCampaign()).thenReturn(Optional.of(buildActiveCampaign(CAMPAIGN_UUID)));

            mockMvc.perform(
                            get("/api/membership-fee-types")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._links.activeCampaign.href")
                            .value(org.hamcrest.Matchers.endsWith("/api/fee-selection-campaigns/" + CAMPAIGN_UUID)))
                    .andExpect(jsonPath("$._links.pastCampaigns.href")
                            .value(org.hamcrest.Matchers.endsWith("/api/fee-selection-campaigns?status=closed")));
        }

        @Test
        @DisplayName("should not include activeCampaign or pastCampaigns links for non-admin user")
        @WithKlabisMockUser(memberId = MEMBER_ID)
        void shouldNotIncludeCampaignLinksForNonAdmin() throws Exception {
            when(managementPort.listFeeTypes()).thenReturn(List.of());
            when(feeYearStates.activeCampaign()).thenReturn(Optional.of(buildActiveCampaign(CAMPAIGN_UUID)));

            mockMvc.perform(
                            get("/api/membership-fee-types")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._links.activeCampaign").doesNotExist())
                    .andExpect(jsonPath("$._links.pastCampaigns").doesNotExist());
        }

        @Test
        @DisplayName("should omit activeCampaign link but include pastCampaigns link when no active campaign exists")
        @WithKlabisMockUser(memberId = MEMBER_ID, authorities = {Authority.FINANCE_MANAGE})
        void shouldOmitActiveCampaignLinkWhenNoCampaignActive() throws Exception {
            when(managementPort.listFeeTypes()).thenReturn(List.of());
            when(feeYearStates.activeCampaign()).thenReturn(Optional.empty());

            mockMvc.perform(
                            get("/api/membership-fee-types")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._links.activeCampaign").doesNotExist())
                    .andExpect(jsonPath("$._links.pastCampaigns.href")
                            .value(org.hamcrest.Matchers.endsWith("/api/fee-selection-campaigns?status=closed")));
        }
    }

    @Nested
    @DisplayName("GET /api/membership-fee-types/{id}")
    class GetLevelTests {

        @Test
        @DisplayName("should return 200 with level details")
        @WithKlabisMockUser(memberId = MEMBER_ID)
        void shouldReturnLevelDetails() throws Exception {
            when(managementPort.getFeeType(LEVEL_ID))
                    .thenReturn(buildLevel(LEVEL_UUID, "Dospělý"));

            mockMvc.perform(
                            get("/api/membership-fee-types/{id}", LEVEL_UUID)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.name").value("Dospělý"))
                    .andExpect(jsonPath("$.yearlyFee").value("1200 CZK"));
        }

        @Test
        @DisplayName("should return 404 when level not found")
        @WithKlabisMockUser(memberId = MEMBER_ID)
        void shouldReturn404WhenNotFound() throws Exception {
            when(managementPort.getFeeType(LEVEL_ID))
                    .thenThrow(new MembershipFeeTypeNotFoundException(LEVEL_ID));

            String body = mockMvc.perform(
                            get("/api/membership-fee-types/{id}", LEVEL_UUID)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.type").value("/errors/membership-fee-type-not-found"))
                    .andReturn().getResponse().getContentAsString();

            Map<String, Object> problem = JsonPath.read(body, "$");
            assertThat(problem.keySet()).isSubsetOf("type", "title", "status", "detail", "instance");
        }

        @Test
        @DisplayName("should include self link and edit/delete affordances for FINANCE:MANAGE user")
        @WithKlabisMockUser(memberId = MEMBER_ID, authorities = {Authority.FINANCE_MANAGE})
        void shouldIncludeAffordancesForAdmin() throws Exception {
            when(managementPort.getFeeType(LEVEL_ID))
                    .thenReturn(buildLevel(LEVEL_UUID, "Dospělý"));

            mockMvc.perform(
                            get("/api/membership-fee-types/{id}", LEVEL_UUID)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._links.self.href").exists())
                    .andExpect(jsonPath("$._links.collection.href").exists());
        }

        @Test
        @DisplayName("rules link in type detail should point to the rules collection endpoint")
        @WithKlabisMockUser(memberId = MEMBER_ID)
        void rulesLinkShouldPointToRulesCollectionEndpoint() throws Exception {
            when(managementPort.getFeeType(LEVEL_ID))
                    .thenReturn(buildLevel(LEVEL_UUID, "Dospělý"));

            mockMvc.perform(
                            get("/api/membership-fee-types/{id}", LEVEL_UUID)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._links.rules.href")
                            .value(org.hamcrest.Matchers.endsWith(
                                    "/api/membership-fee-types/" + LEVEL_UUID + "/rules")));
        }

    }

    @Nested
    @DisplayName("PATCH /api/membership-fee-types/{id}")
    class EditLevelTests {

        @Test
        @DisplayName("should return 204 when edit is successful")
        @WithKlabisMockUser(memberId = MEMBER_ID, authorities = {Authority.FINANCE_MANAGE})
        void shouldReturn204OnSuccess() throws Exception {
            doNothing().when(managementPort).editFeeType(eq(LEVEL_ID), any());

            mockMvc.perform(
                            patch("/api/membership-fee-types/{id}", LEVEL_UUID)
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("""
                                            {"name": "Updated Name"}
                                            """))
                    .andExpect(status().isNoContent());

            var captor = forClass(MembershipFeeTypeManagementPort.EditTypeCommand.class);
            verify(managementPort).editFeeType(eq(LEVEL_ID), captor.capture());
            assertThat(captor.getValue().name()).isEqualTo("Updated Name");
            assertThat(captor.getValue().yearlyFee()).isNull();
        }

        @Test
        @DisplayName("should deserialize FIXED_AMOUNT rule from PATCH request and pass to command")
        @WithKlabisMockUser(memberId = MEMBER_ID, authorities = {Authority.FINANCE_MANAGE})
        void shouldDeserializeRulesInEditCommand() throws Exception {
            var eventTypeUuid = UUID.fromString("e2be588c-91ad-43e4-8d14-efa7de02782d");
            doNothing().when(managementPort).editFeeType(eq(LEVEL_ID), any());

            mockMvc.perform(
                            patch("/api/membership-fee-types/{id}", LEVEL_UUID)
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("""
                                            {"rules":[{"eventTypeId":"%s","rankingShortName":"B","ruleType":"FIXED_AMOUNT","fixedAmount":"200 CZK"}]}
                                            """.formatted(eventTypeUuid)))
                    .andExpect(status().isNoContent());

            var captor = forClass(MembershipFeeTypeManagementPort.EditTypeCommand.class);
            verify(managementPort).editFeeType(eq(LEVEL_ID), captor.capture());
            MembershipFeeTypeManagementPort.EditTypeCommand command = captor.getValue();

            assertThat(command.rules()).hasSize(1);
            PaymentRuleInput rule = command.rules().get(0);
            assertThat(rule.rankingShortName()).isEqualTo("B");
            assertThat(rule.value().ruleType()).isEqualTo("FIXED_AMOUNT");
            assertThat(rule.value().fixedAmount()).isEqualTo(Money.ofCzk(new BigDecimal("200")));
        }

        @ParameterizedTest(name = "yearlyFee {0}")
        @ValueSource(strings = {"2 EUR", "0", "-5", "abc"})
        @DisplayName("should refuse a yearly fee the field does not admit")
        @WithKlabisMockUser(memberId = MEMBER_ID, authorities = {Authority.FINANCE_MANAGE})
        void shouldRefuseInadmissibleYearlyFee(String yearlyFee) throws Exception {
            mockMvc.perform(
                            patch("/api/membership-fee-types/{id}", LEVEL_UUID)
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("""
                                            {"yearlyFee":"%s"}
                                            """.formatted(yearlyFee)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.fieldErrors.yearlyFee").exists());
            verifyNoInteractions(managementPort);
        }

        @ParameterizedTest(name = "fixedAmount {0}")
        @ValueSource(strings = {"2 EUR", "0", "-5", "abc"})
        @DisplayName("should refuse a fixed amount of a rule with the path of that rule")
        @WithKlabisMockUser(memberId = MEMBER_ID, authorities = {Authority.FINANCE_MANAGE})
        void shouldRefuseInadmissibleFixedAmountOfNestedRule(String fixedAmount) throws Exception {
            mockMvc.perform(
                            patch("/api/membership-fee-types/{id}", LEVEL_UUID)
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("""
                                            {"rules":[{"eventTypeId":"%s","rankingShortName":"B","ruleType":"FIXED_AMOUNT","fixedAmount":"%s"}]}
                                            """.formatted(EVENT_TYPE_UUID, fixedAmount)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.fieldErrors['rules[0].fixedAmount']").exists());
            verifyNoInteractions(managementPort);
        }
    }

    @Nested
    @DisplayName("GET /api/membership-fee-types/{id}/rules")
    class ListRulesTests {

        @Test
        @DisplayName("should return 200 with empty collection when type has no rules")
        @WithKlabisMockUser(memberId = MEMBER_ID)
        void shouldReturnEmptyCollectionWhenNoRules() throws Exception {
            when(managementPort.getFeeType(LEVEL_ID)).thenReturn(buildLevel(LEVEL_UUID, "Dospělý"));

            mockMvc.perform(
                            get("/api/membership-fee-types/{id}/rules", LEVEL_UUID)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._links.self.href")
                            .value(org.hamcrest.Matchers.endsWith(
                                    "/api/membership-fee-types/" + LEVEL_UUID + "/rules")));
        }

        @Test
        @DisplayName("should serialize rule eventTypeId as plain UUID string, not as object")
        @WithKlabisMockUser(memberId = MEMBER_ID)
        void shouldSerializeEventTypeIdAsPlainUuidString() throws Exception {
            var eventTypeUuid = UUID.fromString("eeeeeeee-eeee-eeee-eeee-eeeeeeeeeeee");
            var type = MembershipFeeType.reconstruct(
                    LEVEL_ID, "Závodní",
                    com.klabis.common.domain.Money.ofCzk(new BigDecimal("1200.00")),
                    List.of(MembershipPaymentRule.percentage(
                            com.klabis.membershipfees.domain.EventTypeReference.of(eventTypeUuid),
                            "A", 50)),
                    null);
            when(managementPort.getFeeType(LEVEL_ID)).thenReturn(type);

            mockMvc.perform(
                            get("/api/membership-fee-types/{id}/rules", LEVEL_UUID)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._embedded.paymentRuleResponseList[0].eventTypeId").value(eventTypeUuid.toString()))
                    .andExpect(jsonPath("$._embedded.paymentRuleResponseList[0].eventTypeId").isString());
        }

        @Test
        @DisplayName("editRule template should include ruleType inline options PERCENTAGE and FIXED_AMOUNT")
        @WithKlabisMockUser(memberId = MEMBER_ID, authorities = {Authority.FINANCE_MANAGE})
        void editRuleTemplateShouldIncludeRuleTypeOptions() throws Exception {
            var eventTypeUuid = UUID.fromString("eeeeeeee-eeee-eeee-eeee-eeeeeeeeeeee");
            var type = MembershipFeeType.reconstruct(
                    LEVEL_ID, "Závodní",
                    com.klabis.common.domain.Money.ofCzk(new BigDecimal("1200.00")),
                    List.of(MembershipPaymentRule.percentage(
                            com.klabis.membershipfees.domain.EventTypeReference.of(eventTypeUuid),
                            "A", 50)),
                    null);
            when(managementPort.getFeeType(LEVEL_ID)).thenReturn(type);

            mockMvc.perform(
                            get("/api/membership-fee-types/{id}/rules", LEVEL_UUID)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._embedded.paymentRuleResponseList[0]._templates.editRule").exists())
                    .andExpect(jsonPath("$._embedded.paymentRuleResponseList[0]._templates.editRule.properties[?(@.name=='ruleType')].options.inline").isArray())
                    .andExpect(jsonPath("$._embedded.paymentRuleResponseList[0]._templates.editRule.properties[?(@.name=='ruleType')].options.inline[0]").value("PERCENTAGE"))
                    .andExpect(jsonPath("$._embedded.paymentRuleResponseList[0]._templates.editRule.properties[?(@.name=='ruleType')].options.inline[1]").value("FIXED_AMOUNT"))
                    .andExpect(jsonPath("$._embedded.paymentRuleResponseList[0]._templates.editRule.properties[?(@.name=='ruleType')].type").value("CoParticipationRuleType"));
        }

        @Test
        @DisplayName("rule item should include eventType link pointing to event type resource")
        @WithKlabisMockUser(memberId = MEMBER_ID)
        void ruleItemShouldIncludeEventTypeLink() throws Exception {
            var eventTypeUuid = UUID.fromString("eeeeeeee-eeee-eeee-eeee-eeeeeeeeeeee");
            var type = MembershipFeeType.reconstruct(
                    LEVEL_ID, "Závodní",
                    com.klabis.common.domain.Money.ofCzk(new BigDecimal("1200.00")),
                    List.of(MembershipPaymentRule.percentage(
                            com.klabis.membershipfees.domain.EventTypeReference.of(eventTypeUuid),
                            "A", 50)),
                    null);
            when(managementPort.getFeeType(LEVEL_ID)).thenReturn(type);

            mockMvc.perform(
                            get("/api/membership-fee-types/{id}/rules", LEVEL_UUID)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._embedded.paymentRuleResponseList[0]._links.eventType.href")
                            .value(org.hamcrest.Matchers.endsWith("/api/event-types/" + eventTypeUuid)));
        }

        @Test
        @DisplayName("should include self link and editRule+removeRule affordances on each rule item for FINANCE:MANAGE user")
        @WithKlabisMockUser(memberId = MEMBER_ID, authorities = {Authority.FINANCE_MANAGE})
        void shouldIncludeAffordancesOnRuleItems() throws Exception {
            var eventTypeUuid = UUID.fromString("eeeeeeee-eeee-eeee-eeee-eeeeeeeeeeee");
            var type = MembershipFeeType.reconstruct(
                    LEVEL_ID, "Závodní",
                    com.klabis.common.domain.Money.ofCzk(new BigDecimal("1200.00")),
                    List.of(MembershipPaymentRule.percentage(
                            com.klabis.membershipfees.domain.EventTypeReference.of(eventTypeUuid),
                            "A", 50)),
                    null);
            when(managementPort.getFeeType(LEVEL_ID)).thenReturn(type);

            mockMvc.perform(
                            get("/api/membership-fee-types/{id}/rules", LEVEL_UUID)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._embedded.paymentRuleResponseList[0]._links.self.href").exists())
                    .andExpect(jsonPath("$._embedded.paymentRuleResponseList[0]._templates.editRule").exists())
                    .andExpect(jsonPath("$._embedded.paymentRuleResponseList[0]._templates.removeRule").exists());
        }

        @Test
        @DisplayName("addRule template should include ranking property with inline options from ORIS")
        @WithKlabisMockUser(memberId = MEMBER_ID, authorities = {Authority.FINANCE_MANAGE})
        void shouldIncludeRankingInlineOptionsInAddRuleTemplate() throws Exception {
            when(managementPort.getFeeType(LEVEL_ID)).thenReturn(buildLevel(LEVEL_UUID, "Závodní"));
            when(optionsPort.listRankingOptions()).thenReturn(List.of(
                    new HalFormsInlineOption("A", "Elita"),
                    new HalFormsInlineOption("B", "Výkonnostní"),
                    new HalFormsInlineOption("WRE", "World Ranking Event")
            ));

            mockMvc.perform(
                            get("/api/membership-fee-types/{id}/rules", LEVEL_UUID)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._templates.addRule").exists())
                    .andExpect(jsonPath("$._templates.addRule.properties[?(@.name=='rankingShortName')]").exists())
                    .andExpect(jsonPath("$._templates.addRule.properties[?(@.name=='rankingShortName')].options.inline").isArray())
                    .andExpect(jsonPath("$._templates.addRule.properties[?(@.name=='rankingShortName')].options.inline[0].value").value("A"))
                    .andExpect(jsonPath("$._templates.addRule.properties[?(@.name=='rankingShortName')].options.inline[0].prompt").value("Elita"))
                    .andExpect(jsonPath("$._templates.addRule.properties[?(@.name=='rankingShortName')].options.inline[1].value").value("B"))
                    .andExpect(jsonPath("$._templates.addRule.properties[?(@.name=='rankingShortName')].options.inline[1].prompt").value("Výkonnostní"))
                    .andExpect(jsonPath("$._templates.addRule.properties[?(@.name=='rankingShortName')].options.promptField").value("prompt"))
                    .andExpect(jsonPath("$._templates.addRule.properties[?(@.name=='rankingShortName')].options.valueField").value("value"));
        }

        @Test
        @DisplayName("addRule template should include eventTypeId property with inline options from event types")
        @WithKlabisMockUser(memberId = MEMBER_ID, authorities = {Authority.FINANCE_MANAGE})
        void shouldIncludeEventTypeOptionsInAddRuleTemplate() throws Exception {
            var eventTypeUuid = UUID.fromString("eeeeeeee-eeee-eeee-eeee-eeeeeeeeeeee");
            when(managementPort.getFeeType(LEVEL_ID)).thenReturn(buildLevel(LEVEL_UUID, "Závodní"));
            when(optionsPort.listEventTypeOptions()).thenReturn(List.of(
                    new HalFormsInlineOption(eventTypeUuid.toString(), "Závod"),
                    new HalFormsInlineOption(UUID.randomUUID().toString(), "Trénink")
            ));

            mockMvc.perform(
                            get("/api/membership-fee-types/{id}/rules", LEVEL_UUID)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._templates.addRule").exists())
                    .andExpect(jsonPath("$._templates.addRule.properties[?(@.name=='eventTypeId')]").exists())
                    .andExpect(jsonPath("$._templates.addRule.properties[?(@.name=='eventTypeId')].options.inline").isArray())
                    .andExpect(jsonPath("$._templates.addRule.properties[?(@.name=='eventTypeId')].options.inline[0].value").value(eventTypeUuid.toString()))
                    .andExpect(jsonPath("$._templates.addRule.properties[?(@.name=='eventTypeId')].options.inline[0].prompt").value("Závod"))
                    .andExpect(jsonPath("$._templates.addRule.properties[?(@.name=='eventTypeId')].options.promptField").value("prompt"))
                    .andExpect(jsonPath("$._templates.addRule.properties[?(@.name=='eventTypeId')].options.valueField").value("value"));
        }

        @Test
        @DisplayName("addRule template should include ruleType property with PERCENTAGE and FIXED_AMOUNT options")
        @WithKlabisMockUser(memberId = MEMBER_ID, authorities = {Authority.FINANCE_MANAGE})
        void shouldIncludeRuleTypeOptionsInAddRuleTemplate() throws Exception {
            when(managementPort.getFeeType(LEVEL_ID)).thenReturn(buildLevel(LEVEL_UUID, "Závodní"));

            mockMvc.perform(
                            get("/api/membership-fee-types/{id}/rules", LEVEL_UUID)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._templates.addRule").exists())
                    .andExpect(jsonPath("$._templates.addRule.properties[?(@.name=='ruleType')]").exists())
                    .andExpect(jsonPath("$._templates.addRule.properties[?(@.name=='ruleType')].options.inline").isArray())
                    .andExpect(jsonPath("$._templates.addRule.properties[?(@.name=='ruleType')].options.inline[0]").value("PERCENTAGE"))
                    .andExpect(jsonPath("$._templates.addRule.properties[?(@.name=='ruleType')].options.inline[1]").value("FIXED_AMOUNT"))
                    .andExpect(jsonPath("$._templates.addRule.properties[?(@.name=='ruleType')].type").value("CoParticipationRuleType"));
        }
    }

    @Nested
    @DisplayName("GET /api/membership-fee-types/{id}/rules/{eventTypeId}/{ranking}")
    class GetRuleTests {

        private static final String RANKING = "A";

        @Test
        @DisplayName("should return 200 with rule details")
        @WithKlabisMockUser(memberId = MEMBER_ID)
        void shouldReturnRuleDetails() throws Exception {
            var type = MembershipFeeType.reconstruct(
                    LEVEL_ID, "Závodní",
                    com.klabis.common.domain.Money.ofCzk(new BigDecimal("1200.00")),
                    List.of(MembershipPaymentRule.percentage(
                            com.klabis.membershipfees.domain.EventTypeReference.of(EVENT_TYPE_UUID),
                            RANKING, 50)),
                    null);
            when(managementPort.getFeeType(LEVEL_ID)).thenReturn(type);

            mockMvc.perform(
                            get("/api/membership-fee-types/{id}/rules/{eventTypeId}/{ranking}",
                                    LEVEL_UUID, EVENT_TYPE_UUID, RANKING)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.eventTypeId").value(EVENT_TYPE_UUID.toString()))
                    .andExpect(jsonPath("$.rankingShortName").value(RANKING))
                    .andExpect(jsonPath("$.ruleType").value("PERCENTAGE"))
                    .andExpect(jsonPath("$.percentage").value(50));
        }

        @Test
        @DisplayName("should include self link with editRule affordance for FINANCE:MANAGE user")
        @WithKlabisMockUser(memberId = MEMBER_ID, authorities = {Authority.FINANCE_MANAGE})
        void shouldIncludeEditRuleAffordance() throws Exception {
            var type = MembershipFeeType.reconstruct(
                    LEVEL_ID, "Závodní",
                    com.klabis.common.domain.Money.ofCzk(new BigDecimal("1200.00")),
                    List.of(MembershipPaymentRule.percentage(
                            com.klabis.membershipfees.domain.EventTypeReference.of(EVENT_TYPE_UUID),
                            RANKING, 50)),
                    null);
            when(managementPort.getFeeType(LEVEL_ID)).thenReturn(type);

            mockMvc.perform(
                            get("/api/membership-fee-types/{id}/rules/{eventTypeId}/{ranking}",
                                    LEVEL_UUID, EVENT_TYPE_UUID, RANKING)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._links.self.href").exists())
                    .andExpect(jsonPath("$._templates.editRule").exists());
        }

        @Test
        @DisplayName("should return 404 when rule not found")
        @WithKlabisMockUser(memberId = MEMBER_ID)
        void shouldReturn404WhenRuleNotFound() throws Exception {
            var type = MembershipFeeType.reconstruct(
                    LEVEL_ID, "Závodní",
                    com.klabis.common.domain.Money.ofCzk(new BigDecimal("1200.00")),
                    List.of(),
                    null);
            when(managementPort.getFeeType(LEVEL_ID)).thenReturn(type);

            mockMvc.perform(
                            get("/api/membership-fee-types/{id}/rules/{eventTypeId}/{ranking}",
                                    LEVEL_UUID, EVENT_TYPE_UUID, RANKING)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isNotFound());
        }
    }

    @Nested
    @DisplayName("POST /api/membership-fee-types/{id}/rules")
    class AddRuleTests {

        @Test
        @DisplayName("should return 201 with Location header when adding a percentage rule")
        @WithKlabisMockUser(memberId = MEMBER_ID, authorities = {Authority.FINANCE_MANAGE})
        void shouldReturn201ForPercentageRule() throws Exception {
            doNothing().when(managementPort).addRule(eq(LEVEL_ID), any());

            mockMvc.perform(
                            post("/api/membership-fee-types/{id}/rules", LEVEL_UUID)
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("""
                                            {"eventTypeId":"%s","rankingShortName":"A","ruleType":"PERCENTAGE","percentage":50}
                                            """.formatted(EVENT_TYPE_UUID)))
                    .andExpect(status().isCreated())
                    .andExpect(header().string("Location",
                            org.hamcrest.Matchers.endsWith(
                                    "/api/membership-fee-types/" + LEVEL_UUID + "/rules/" + EVENT_TYPE_UUID + "/A")));
        }

        @Test
        @DisplayName("should return 201 with Location header and pass AddRuleCommand when adding a fixed-amount rule")
        @WithKlabisMockUser(memberId = MEMBER_ID, authorities = {Authority.FINANCE_MANAGE})
        void shouldReturn201ForFixedAmountRule() throws Exception {
            doNothing().when(managementPort).addRule(eq(LEVEL_ID), any());

            mockMvc.perform(
                            post("/api/membership-fee-types/{id}/rules", LEVEL_UUID)
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("""
                                            {"eventTypeId":"%s","rankingShortName":"B","ruleType":"FIXED_AMOUNT","fixedAmount":"300"}
                                            """.formatted(EVENT_TYPE_UUID)))
                    .andExpect(status().isCreated())
                    .andExpect(header().string("Location",
                            org.hamcrest.Matchers.endsWith(
                                    "/api/membership-fee-types/" + LEVEL_UUID + "/rules/" + EVENT_TYPE_UUID + "/B")));

            var captor = forClass(MembershipFeeTypeManagementPort.AddRuleCommand.class);
            verify(managementPort).addRule(eq(LEVEL_ID), captor.capture());
            MembershipFeeTypeManagementPort.AddRuleCommand command = captor.getValue();

            assertThat(command.rule().rankingShortName()).isEqualTo("B");
            assertThat(command.rule().eventTypeId()).isEqualTo(EVENT_TYPE_UUID);
            assertThat(command.rule().value().ruleType()).isEqualTo("FIXED_AMOUNT");
            assertThat(command.rule().value().fixedAmount()).isEqualTo(Money.ofCzk(new BigDecimal("300")));
        }

        @ParameterizedTest(name = "fixedAmount {0}")
        @ValueSource(strings = {"2 EUR", "0", "-5", "abc"})
        @DisplayName("should refuse a fixed amount the field does not admit")
        @WithKlabisMockUser(memberId = MEMBER_ID, authorities = {Authority.FINANCE_MANAGE})
        void shouldRefuseInadmissibleFixedAmount(String fixedAmount) throws Exception {
            mockMvc.perform(
                            post("/api/membership-fee-types/{id}/rules", LEVEL_UUID)
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("""
                                            {"eventTypeId":"%s","rankingShortName":"B","ruleType":"FIXED_AMOUNT","fixedAmount":"%s"}
                                            """.formatted(EVENT_TYPE_UUID, fixedAmount)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.fieldErrors.fixedAmount").exists());
            verifyNoInteractions(managementPort);
        }

        @ParameterizedTest(name = "unused fixedAmount {0}")
        @ValueSource(strings = {"2 EUR", "0", "-5"})
        @DisplayName("should ignore the value of the unused fixed amount of a percentage rule")
        @WithKlabisMockUser(memberId = MEMBER_ID, authorities = {Authority.FINANCE_MANAGE})
        void shouldAcceptUnusedFixedAmountOfPercentageRule(String fixedAmount) throws Exception {
            mockMvc.perform(
                            post("/api/membership-fee-types/{id}/rules", LEVEL_UUID)
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("""
                                            {"eventTypeId":"%s","rankingShortName":"A","ruleType":"PERCENTAGE","percentage":50,"fixedAmount":"%s"}
                                            """.formatted(EVENT_TYPE_UUID, fixedAmount)))
                    .andExpect(status().isCreated());
        }

        @Test
        @DisplayName("should refuse a malformed unused fixed amount of a percentage rule")
        @WithKlabisMockUser(memberId = MEMBER_ID, authorities = {Authority.FINANCE_MANAGE})
        void shouldRefuseMalformedUnusedFixedAmount() throws Exception {
            mockMvc.perform(
                            post("/api/membership-fee-types/{id}/rules", LEVEL_UUID)
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("""
                                            {"eventTypeId":"%s","rankingShortName":"A","ruleType":"PERCENTAGE","percentage":50,"fixedAmount":"abc"}
                                            """.formatted(EVENT_TYPE_UUID)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.fieldErrors.fixedAmount").exists());
        }

        @Test
        @DisplayName("should return 409 when rule with same key already exists")
        @WithKlabisMockUser(memberId = MEMBER_ID, authorities = {Authority.FINANCE_MANAGE})
        void shouldReturn409OnDuplicateRule() throws Exception {
            doThrow(new com.klabis.membershipfees.domain.DuplicatePaymentRuleException(
                    com.klabis.membershipfees.domain.EventTypeReference.of(EVENT_TYPE_UUID), "A"))
                    .when(managementPort).addRule(eq(LEVEL_ID), any());

            mockMvc.perform(
                            post("/api/membership-fee-types/{id}/rules", LEVEL_UUID)
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("""
                                            {"eventTypeId":"%s","rankingShortName":"A","ruleType":"PERCENTAGE","percentage":50}
                                            """.formatted(EVENT_TYPE_UUID)))
                    .andExpect(status().isConflict());
        }
    }

    @Nested
    @DisplayName("PATCH /api/membership-fee-types/{id}/rules/{eventTypeId}/{ranking}")
    class EditRuleTests {

        private static final String RANKING = "A";

        @Test
        @DisplayName("should return 204 and pass EditRuleCommand from path variables and body when editing a percentage rule")
        @WithKlabisMockUser(memberId = MEMBER_ID, authorities = {Authority.FINANCE_MANAGE})
        void shouldReturn204ForPercentageEdit() throws Exception {
            doNothing().when(managementPort).editRule(eq(LEVEL_ID), any());

            mockMvc.perform(
                            patch("/api/membership-fee-types/{id}/rules/{eventTypeId}/{ranking}",
                                    LEVEL_UUID, EVENT_TYPE_UUID, "B")
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("""
                                            {"ruleType":"PERCENTAGE","percentage":40}
                                            """))
                    .andExpect(status().isNoContent());

            var captor = forClass(MembershipFeeTypeManagementPort.EditRuleCommand.class);
            verify(managementPort).editRule(eq(LEVEL_ID), captor.capture());
            MembershipFeeTypeManagementPort.EditRuleCommand command = captor.getValue();

            assertThat(command.eventTypeId().value()).isEqualTo(EVENT_TYPE_UUID);
            assertThat(command.rankingShortName()).isEqualTo("B");
            assertThat(command.newValue().ruleType()).isEqualTo("PERCENTAGE");
            assertThat(command.newValue().percentage()).isEqualTo(40);
        }

        @Test
        @DisplayName("should return 204 when editing a rule's fixed amount value")
        @WithKlabisMockUser(memberId = MEMBER_ID, authorities = {Authority.FINANCE_MANAGE})
        void shouldReturn204ForFixedAmountEdit() throws Exception {
            doNothing().when(managementPort).editRule(eq(LEVEL_ID), any());

            mockMvc.perform(
                            patch("/api/membership-fee-types/{id}/rules/{eventTypeId}/{ranking}",
                                    LEVEL_UUID, EVENT_TYPE_UUID, RANKING)
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("""
                                            {"ruleType":"FIXED_AMOUNT","fixedAmount":"300 CZK"}
                                            """))
                    .andExpect(status().isNoContent());

            var captor = forClass(MembershipFeeTypeManagementPort.EditRuleCommand.class);
            verify(managementPort).editRule(eq(LEVEL_ID), captor.capture());
            MembershipFeeTypeManagementPort.EditRuleCommand command = captor.getValue();

            assertThat(command.eventTypeId().value()).isEqualTo(EVENT_TYPE_UUID);
            assertThat(command.rankingShortName()).isEqualTo(RANKING);
            assertThat(command.newValue().ruleType()).isEqualTo("FIXED_AMOUNT");
            assertThat(command.newValue().fixedAmount()).isEqualTo(Money.ofCzk(new BigDecimal("300")));
        }

        @ParameterizedTest(name = "fixedAmount {0}")
        @ValueSource(strings = {"2 EUR", "0", "-5", "abc"})
        @DisplayName("should refuse a fixed amount the field does not admit")
        @WithKlabisMockUser(memberId = MEMBER_ID, authorities = {Authority.FINANCE_MANAGE})
        void shouldRefuseInadmissibleFixedAmount(String fixedAmount) throws Exception {
            mockMvc.perform(
                            patch("/api/membership-fee-types/{id}/rules/{eventTypeId}/{ranking}",
                                    LEVEL_UUID, EVENT_TYPE_UUID, RANKING)
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("""
                                            {"ruleType":"FIXED_AMOUNT","fixedAmount":"%s"}
                                            """.formatted(fixedAmount)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.fieldErrors.fixedAmount").exists());
            verifyNoInteractions(managementPort);
        }

        @Test
        @DisplayName("should return 404 when rule with given key does not exist")
        @WithKlabisMockUser(memberId = MEMBER_ID, authorities = {Authority.FINANCE_MANAGE})
        void shouldReturn404WhenRuleNotFound() throws Exception {
            doThrow(new com.klabis.membershipfees.domain.PaymentRuleNotFoundException(
                    com.klabis.membershipfees.domain.EventTypeReference.of(EVENT_TYPE_UUID), RANKING))
                    .when(managementPort).editRule(eq(LEVEL_ID), any());

            mockMvc.perform(
                            patch("/api/membership-fee-types/{id}/rules/{eventTypeId}/{ranking}",
                                    LEVEL_UUID, EVENT_TYPE_UUID, RANKING)
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("""
                                            {"ruleType":"PERCENTAGE","percentage":75}
                                            """))
                    .andExpect(status().isNotFound());
        }
    }

    @Nested
    @DisplayName("DELETE /api/membership-fee-types/{id}/rules/{eventTypeId}/{ranking}")
    class DeleteRuleTests {

        private static final String RANKING = "A";

        @Test
        @DisplayName("should return 204 when rule is successfully removed")
        @WithKlabisMockUser(memberId = MEMBER_ID, authorities = {Authority.FINANCE_MANAGE})
        void shouldReturn204OnSuccess() throws Exception {
            doNothing().when(managementPort).removeRule(eq(LEVEL_ID), any());

            mockMvc.perform(
                            delete("/api/membership-fee-types/{id}/rules/{eventTypeId}/{ranking}",
                                    LEVEL_UUID, EVENT_TYPE_UUID, RANKING)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isNoContent());
        }

        @Test
        @DisplayName("should return 404 when rule with given key does not exist")
        @WithKlabisMockUser(memberId = MEMBER_ID, authorities = {Authority.FINANCE_MANAGE})
        void shouldReturn404WhenRuleNotFound() throws Exception {
            doThrow(new com.klabis.membershipfees.domain.PaymentRuleNotFoundException(
                    com.klabis.membershipfees.domain.EventTypeReference.of(EVENT_TYPE_UUID), RANKING))
                    .when(managementPort).removeRule(eq(LEVEL_ID), any());

            mockMvc.perform(
                            delete("/api/membership-fee-types/{id}/rules/{eventTypeId}/{ranking}",
                                    LEVEL_UUID, EVENT_TYPE_UUID, RANKING)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isNotFound());
        }
    }

    @Nested
    @DisplayName("DELETE /api/membership-fee-types/{id}")
    class DeleteLevelTests {

        @Test
        @DisplayName("should return 204 when delete is successful")
        @WithKlabisMockUser(memberId = MEMBER_ID, authorities = {Authority.FINANCE_MANAGE})
        void shouldReturn204OnDelete() throws Exception {
            doNothing().when(managementPort).deleteFeeType(LEVEL_ID);

            mockMvc.perform(
                            delete("/api/membership-fee-types/{id}", LEVEL_UUID)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isNoContent());
        }
    }

    static Stream<Arguments> forbiddenManagementRequests() {
        var operations = List.of(
                Map.entry("create a type", post("/api/membership-fee-types")
                        .content("""
                                {"name": "Dospělý", "yearlyFee": "1200 CZK"}
                                """)),
                Map.entry("edit a type", patch("/api/membership-fee-types/{id}", LEVEL_UUID)
                        .content("""
                                {"name": "Dospělý", "yearlyFee": "1200 CZK"}
                                """)),
                Map.entry("delete a type", delete("/api/membership-fee-types/{id}", LEVEL_UUID)),
                Map.entry("add a rule", post("/api/membership-fee-types/{id}/rules", LEVEL_UUID)
                        .content("""
                                {"eventTypeId":"%s","rankingShortName":"A","ruleType":"PERCENTAGE","percentage":50}
                                """.formatted(EVENT_TYPE_UUID))),
                Map.entry("edit a rule", patch("/api/membership-fee-types/{id}/rules/{eventTypeId}/{ranking}",
                        LEVEL_UUID, EVENT_TYPE_UUID, "A")
                        .content("""
                                {"ruleType":"PERCENTAGE","percentage":75}
                                """)),
                Map.entry("remove a rule", delete("/api/membership-fee-types/{id}/rules/{eventTypeId}/{ranking}",
                        LEVEL_UUID, EVENT_TYPE_UUID, "A")));
        var callers = List.of(
                Map.entry("plain member", new Authority[0]),
                Map.entry("member administrator", new Authority[]{Authority.MEMBERS_MANAGE}));
        return operations.stream().flatMap(operation -> callers.stream().map(caller -> argumentSet(
                caller.getKey() + " cannot " + operation.getKey(), operation.getValue(), caller.getValue())));
    }

    @ParameterizedTest
    @MethodSource("forbiddenManagementRequests")
    @DisplayName("management without FINANCE:MANAGE is answered with 403")
    void shouldReturn403WhenMissingAuthority(MockHttpServletRequestBuilder request, Authority[] held) throws Exception {
        when(managementPort.createFeeType(any())).thenReturn(LEVEL_ID);
        UUID memberId = UUID.fromString(MEMBER_ID);

        mockMvc.perform(request
                        .contentType("application/json")
                        .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                        .with(klabisAuthentication(JwtParams.jwtTokenParams("ZBM8001", memberId)
                                .withMemberId(memberId)
                                .withAuthorities(held))))
                .andExpect(status().isForbidden());
    }

    @Nested
    @DisplayName("member administrator without FINANCE:MANAGE")
    @WithKlabisMockUser(memberId = MEMBER_ID, authorities = {Authority.MEMBERS_MANAGE})
    class MemberAdministratorTests {

        @Test
        @DisplayName("is offered no management on the catalog while a campaign is active")
        void isOfferedNoManagementOnCatalog() throws Exception {
            when(managementPort.listFeeTypes()).thenReturn(List.of(buildLevel(LEVEL_UUID, "Dospělý")));
            when(feeYearStates.activeCampaign()).thenReturn(Optional.of(buildActiveCampaign(CAMPAIGN_UUID)));

            mockMvc.perform(get("/api/membership-fee-types").accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._templates").doesNotExist())
                    .andExpect(jsonPath("$._embedded.membershipFeeTypeSummaryResponseList[0]._templates").doesNotExist())
                    .andExpect(jsonPath("$._links.activeCampaign").doesNotExist())
                    .andExpect(jsonPath("$._links.pastCampaigns").doesNotExist());
        }

        @Test
        @DisplayName("is offered no publishYear while no campaign is active")
        void isOfferedNoPublishYear() throws Exception {
            when(managementPort.listFeeTypes()).thenReturn(List.of(buildLevel(LEVEL_UUID, "Dospělý")));

            mockMvc.perform(get("/api/membership-fee-types").accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._templates").doesNotExist())
                    .andExpect(jsonPath("$._links.pastCampaigns").doesNotExist());
        }

        @Test
        @DisplayName("is offered no affordances on a type detail")
        void isOfferedNoTypeAffordances() throws Exception {
            when(managementPort.getFeeType(LEVEL_ID)).thenReturn(typeWithRule());

            mockMvc.perform(get("/api/membership-fee-types/{id}", LEVEL_UUID).accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._templates").doesNotExist());
        }

        @Test
        @DisplayName("is offered no affordances on the rules")
        void isOfferedNoRuleCollectionAffordances() throws Exception {
            when(managementPort.getFeeType(LEVEL_ID)).thenReturn(typeWithRule());

            mockMvc.perform(get("/api/membership-fee-types/{id}/rules", LEVEL_UUID).accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._templates").doesNotExist())
                    .andExpect(jsonPath("$._embedded.paymentRuleResponseList[0]._templates").doesNotExist());
        }

        @Test
        @DisplayName("is offered no affordances on a rule detail")
        void isOfferedNoRuleAffordances() throws Exception {
            when(managementPort.getFeeType(LEVEL_ID)).thenReturn(typeWithRule());

            mockMvc.perform(get("/api/membership-fee-types/{id}/rules/{eventTypeId}/{ranking}", LEVEL_UUID, EVENT_TYPE_UUID, "A").accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._templates").doesNotExist());
        }
    }
}
