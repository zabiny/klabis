package com.klabis.membershipfees.infrastructure.restapi;

import com.klabis.common.SelfGrants;
import com.klabis.common.WithKlabisMockUser;
import com.klabis.common.ui.HalFormsInlineOption;
import com.klabis.common.users.Authority;
import com.klabis.membershipfees.FeeSelectionCampaignId;
import com.klabis.membershipfees.MembershipFeeGroupId;
import com.klabis.membershipfees.MembershipFeeTypeId;
import com.klabis.membershipfees.MembershipFeesWebMvcTest;
import com.klabis.membershipfees.application.CampaignAlreadyProcessedException;
import com.klabis.membershipfees.application.FeeSelectionCampaignManagementPort;
import com.klabis.membershipfees.application.FeeSelectionCampaignNotFoundException;
import com.klabis.membershipfees.application.FeeYearLifecyclePort;
import com.klabis.membershipfees.application.MembershipFeeGroupNotFoundException;
import com.klabis.membershipfees.application.MembershipFeeTypeManagementPort;
import com.klabis.membershipfees.application.MembershipFeeTypeNotFoundException;
import com.klabis.membershipfees.application.MembershipFeeTypeOptionsPort;
import com.klabis.membershipfees.domain.ActiveCampaignExistsException;
import com.klabis.membershipfees.domain.CampaignClosedException;
import com.klabis.membershipfees.domain.DuplicatePaymentRuleException;
import com.klabis.membershipfees.domain.EventTypeReference;
import com.klabis.membershipfees.domain.NegativePaymentRulePercentageException;
import com.klabis.membershipfees.domain.PaymentRuleNotFoundException;
import com.klabis.membershipfees.domain.PaymentRuleValueMissingException;
import com.klabis.membershipfees.domain.SnapshotFrozenException;
import com.klabis.membershipfees.domain.VotingClosedException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.hateoas.MediaTypes;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import tools.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@DisplayName("Membership fees error types")
@MembershipFeesWebMvcTest
class MembershipFeesErrorTypesTest {

    private static final String ADMIN_ID = "aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa";
    private static final UUID TYPE_UUID = UUID.fromString("cccccccc-cccc-cccc-cccc-cccccccccccc");
    private static final MembershipFeeTypeId TYPE_ID = new MembershipFeeTypeId(TYPE_UUID);
    private static final UUID CAMPAIGN_UUID = UUID.fromString("bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb");
    private static final UUID GROUP_UUID = UUID.fromString("dddddddd-dddd-dddd-dddd-dddddddddddd");
    private static final UUID EVENT_TYPE_UUID = UUID.fromString("eeeeeeee-eeee-eeee-eeee-eeeeeeeeeeee");
    private static final Set<String> STANDARD_PROPERTIES = Set.of("type", "title", "status", "detail", "instance");

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private MembershipFeeTypeManagementPort typePort;
    @Autowired
    private MembershipFeeTypeOptionsPort optionsPort;
    @Autowired
    private FeeSelectionCampaignManagementPort campaignPort;
    @Autowired
    private FeeYearLifecyclePort lifecyclePort;

    @BeforeEach
    void stubOptions() {
        when(optionsPort.listEventTypeOptions())
                .thenReturn(List.of(new HalFormsInlineOption(EVENT_TYPE_UUID.toString(), "Závod jednotlivců")));
        when(optionsPort.listRankingOptions()).thenReturn(List.of(new HalFormsInlineOption("A", "Ž A")));
    }

    private ResultActions addRule(String body) throws Exception {
        return mockMvc.perform(post("/api/membership-fee-types/{id}/rules", TYPE_UUID)
                .contentType("application/json")
                .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                .content(body));
    }

    private static final String ADD_PERCENT_RULE = """
            {"eventTypeId":"%s","rankingShortName":"A","ruleType":"PERCENTAGE","percentage":50}
            """.formatted(EVENT_TYPE_UUID);

    @SuppressWarnings("unchecked")
    private Map<String, Object> extensionProperties(ResultActions result) throws Exception {
        Map<String, Object> body = objectMapper.readValue(
                result.andReturn().getResponse().getContentAsString(), Map.class);
        Map<String, Object> extensions = new java.util.LinkedHashMap<>(body);
        extensions.keySet().removeAll(STANDARD_PROPERTIES);
        return extensions;
    }

    @Nested
    @DisplayName("duplicate payment rule")
    class DuplicateRule {

        @Test
        @DisplayName("names the event type and the ranking and carries no identifier in any parameter")
        @WithKlabisMockUser(memberId = ADMIN_ID, authorities = {Authority.MEMBERS_MANAGE})
        void namesEventTypeAndRanking() throws Exception {
            doThrow(new DuplicatePaymentRuleException(EventTypeReference.of(EVENT_TYPE_UUID), "A"))
                    .when(typePort).addRule(any(), any());

            ResultActions result = addRule(ADD_PERCENT_RULE)
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.type").value("/errors/duplicate-payment-rule"))
                    .andExpect(jsonPath("$.eventTypeName").value("Závod jednotlivců"))
                    .andExpect(jsonPath("$.rankingLabel").value("Ž A"));

            assertThat(extensionProperties(result).values().toString())
                    .doesNotContain(EVENT_TYPE_UUID.toString());
        }

        @Test
        @DisplayName("leaves a parameter out when its name cannot be resolved, never replacing it with the identifier")
        @WithKlabisMockUser(memberId = ADMIN_ID, authorities = {Authority.MEMBERS_MANAGE})
        void leavesOutUnresolvedParameters() throws Exception {
            when(optionsPort.listEventTypeOptions()).thenThrow(new IllegalStateException("events unavailable"));
            when(optionsPort.listRankingOptions()).thenThrow(new IllegalStateException("oris unavailable"));
            doThrow(new DuplicatePaymentRuleException(EventTypeReference.of(EVENT_TYPE_UUID), "A"))
                    .when(typePort).addRule(any(), any());

            ResultActions result = addRule(ADD_PERCENT_RULE)
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.type").value("/errors/duplicate-payment-rule"))
                    .andExpect(jsonPath("$.eventTypeName").doesNotExist())
                    .andExpect(jsonPath("$.rankingLabel").doesNotExist());

            assertThat(extensionProperties(result)).isEmpty();
        }

        @Test
        @DisplayName("names a ranking that is not among the known options by its short name, which the user entered")
        @WithKlabisMockUser(memberId = ADMIN_ID, authorities = {Authority.MEMBERS_MANAGE})
        void unknownRankingFallsBackToShortName() throws Exception {
            when(optionsPort.listRankingOptions()).thenReturn(List.of());
            doThrow(new DuplicatePaymentRuleException(EventTypeReference.of(EVENT_TYPE_UUID), "A"))
                    .when(typePort).addRule(any(), any());

            addRule(ADD_PERCENT_RULE)
                    .andExpect(jsonPath("$.rankingLabel").value("A"));
        }

        @Test
        @DisplayName("keeps the resolved parameter when only the other lookup fails")
        @WithKlabisMockUser(memberId = ADMIN_ID, authorities = {Authority.MEMBERS_MANAGE})
        void keepsResolvedParameter() throws Exception {
            when(optionsPort.listRankingOptions()).thenThrow(new IllegalStateException("oris unavailable"));
            doThrow(new DuplicatePaymentRuleException(EventTypeReference.of(EVENT_TYPE_UUID), "A"))
                    .when(typePort).addRule(any(), any());

            addRule(ADD_PERCENT_RULE)
                    .andExpect(jsonPath("$.eventTypeName").value("Závod jednotlivců"))
                    .andExpect(jsonPath("$.rankingLabel").doesNotExist());
        }
    }

    @Nested
    @DisplayName("payment rule not found")
    class RuleNotFound {

        @Test
        @DisplayName("names the event type and the ranking")
        @WithKlabisMockUser(memberId = ADMIN_ID, authorities = {Authority.MEMBERS_MANAGE})
        void namesEventTypeAndRanking() throws Exception {
            doThrow(new PaymentRuleNotFoundException(EventTypeReference.of(EVENT_TYPE_UUID), "A"))
                    .when(typePort).removeRule(any(), any());

            ResultActions result = mockMvc.perform(
                            delete("/api/membership-fee-types/{id}/rules/{eventTypeId}/{ranking}",
                                    TYPE_UUID, EVENT_TYPE_UUID, "A")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.type").value("/errors/payment-rule-not-found"))
                    .andExpect(jsonPath("$.eventTypeName").value("Závod jednotlivců"))
                    .andExpect(jsonPath("$.rankingLabel").value("Ž A"));

            assertThat(extensionProperties(result).values().toString())
                    .doesNotContain(EVENT_TYPE_UUID.toString());
        }

        @Test
        @DisplayName("leaves out names that cannot be resolved")
        @WithKlabisMockUser(memberId = ADMIN_ID, authorities = {Authority.MEMBERS_MANAGE})
        void leavesOutUnresolved() throws Exception {
            when(optionsPort.listEventTypeOptions()).thenReturn(List.of());
            when(optionsPort.listRankingOptions()).thenThrow(new IllegalStateException("oris unavailable"));
            doThrow(new PaymentRuleNotFoundException(EventTypeReference.of(EVENT_TYPE_UUID), "A"))
                    .when(typePort).removeRule(any(), any());

            ResultActions result = mockMvc.perform(
                            delete("/api/membership-fee-types/{id}/rules/{eventTypeId}/{ranking}",
                                    TYPE_UUID, EVENT_TYPE_UUID, "A")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(jsonPath("$.type").value("/errors/payment-rule-not-found"));

            assertThat(extensionProperties(result)).isEmpty();
        }
    }

    @Nested
    @DisplayName("input checks a user can trigger")
    class InputChecks {

        @Test
        @DisplayName("percentage rule without a percentage names the rule type")
        @WithKlabisMockUser(memberId = ADMIN_ID, authorities = {Authority.MEMBERS_MANAGE})
        void missingPercentage() throws Exception {
            doThrow(new PaymentRuleValueMissingException("PERCENTAGE")).when(typePort).addRule(any(), any());

            addRule("""
                    {"eventTypeId":"%s","rankingShortName":"A","ruleType":"PERCENTAGE"}
                    """.formatted(EVENT_TYPE_UUID))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.type").value("/errors/payment-rule-value-missing"))
                    .andExpect(jsonPath("$.ruleType").value("PERCENTAGE"));
        }

        @Test
        @DisplayName("fixed amount rule without an amount names the rule type")
        @WithKlabisMockUser(memberId = ADMIN_ID, authorities = {Authority.MEMBERS_MANAGE})
        void missingFixedAmount() throws Exception {
            doThrow(new PaymentRuleValueMissingException("FIXED_AMOUNT")).when(typePort).addRule(any(), any());

            addRule("""
                    {"eventTypeId":"%s","rankingShortName":"A","ruleType":"FIXED_AMOUNT"}
                    """.formatted(EVENT_TYPE_UUID))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.type").value("/errors/payment-rule-value-missing"))
                    .andExpect(jsonPath("$.ruleType").value("FIXED_AMOUNT"));
        }

        @Test
        @DisplayName("negative percentage carries the entered percentage")
        @WithKlabisMockUser(memberId = ADMIN_ID, authorities = {Authority.MEMBERS_MANAGE})
        void negativePercentage() throws Exception {
            doThrow(new NegativePaymentRulePercentageException(-5)).when(typePort).addRule(any(), any());

            addRule("""
                    {"eventTypeId":"%s","rankingShortName":"A","ruleType":"PERCENTAGE","percentage":-5}
                    """.formatted(EVENT_TYPE_UUID))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.type").value("/errors/negative-payment-rule-percentage"))
                    .andExpect(jsonPath("$.percent").value(-5));
        }
    }

    @Nested
    @DisplayName("campaign and group rules")
    class CampaignRules {

        @Test
        @WithKlabisMockUser(memberId = ADMIN_ID, authorities = {Authority.MEMBERS_MANAGE})
        @DisplayName("another campaign is active")
        void activeCampaignExists() throws Exception {
            when(campaignPort.publishYear(any())).thenThrow(new ActiveCampaignExistsException());

            mockMvc.perform(post("/api/fee-selection-campaigns")
                            .contentType("application/json")
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                            .content("""
                                    {"year": 2026, "votingDeadline": "2099-03-31", "typeIds": ["%s"]}
                                    """.formatted(TYPE_UUID)))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.type").value("/errors/active-campaign-exists"));
        }

        @Test
        @WithKlabisMockUser(memberId = ADMIN_ID, authorities = {Authority.MEMBERS_MANAGE})
        @DisplayName("campaign is closed")
        void campaignClosed() throws Exception {
            doThrow(new CampaignClosedException()).when(campaignPort).changeDeadline(any(), any());

            mockMvc.perform(patch("/api/fee-selection-campaigns/{id}/deadline", CAMPAIGN_UUID)
                            .contentType("application/json")
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                            .content("""
                                    {"votingDeadline": "2099-01-01"}
                                    """))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.type").value("/errors/campaign-closed"));
        }

        @Test
        @WithKlabisMockUser(memberId = ADMIN_ID, authorities = {Authority.MEMBERS_MANAGE})
        @DisplayName("campaign already processed")
        void campaignAlreadyProcessed() throws Exception {
            doThrow(new CampaignAlreadyProcessedException()).when(lifecyclePort).closeCampaign(any());

            mockMvc.perform(post("/api/fee-selection-campaigns/{id}/close", CAMPAIGN_UUID)
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.type").value("/errors/campaign-already-processed"));
        }

        @Test
        @WithKlabisMockUser(memberId = ADMIN_ID, authorities = {Authority.MEMBERS_MANAGE})
        @DisplayName("snapshot of a frozen group")
        void snapshotFrozen() throws Exception {
            doThrow(new SnapshotFrozenException()).when(campaignPort).editGroupSnapshot(any(), any());

            mockMvc.perform(patch("/api/membership-fee-groups/{id}", GROUP_UUID)
                            .contentType("application/json")
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                            .content("""
                                    {"yearlyFeeAmount": 1200}
                                    """))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.type").value("/errors/snapshot-frozen"));
        }

        @Test
        @WithKlabisMockUser(memberId = ADMIN_ID, selfGrants = SelfGrants.MEMBER)
        @DisplayName("voting is closed")
        void votingClosed() throws Exception {
            doThrow(new VotingClosedException()).when(lifecyclePort).chooseFeeLevel(any());

            mockMvc.perform(post("/api/members/{memberId}/fee-choice/{year}", ADMIN_ID, 2026)
                            .contentType("application/json")
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                            .content("""
                                    {"membershipFeeGroupId": "%s"}
                                    """.formatted(GROUP_UUID)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.type").value("/errors/voting-closed"));
        }
    }

    @Nested
    @DisplayName("records that do not exist")
    class NotFound {

        @Test
        @WithKlabisMockUser(memberId = ADMIN_ID)
        @DisplayName("fee type")
        void typeNotFound() throws Exception {
            when(typePort.getFeeType(TYPE_ID)).thenThrow(new MembershipFeeTypeNotFoundException(TYPE_ID));

            ResultActions result = mockMvc.perform(get("/api/membership-fee-types/{id}", TYPE_UUID)
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.type").value("/errors/membership-fee-type-not-found"));

            assertThat(extensionProperties(result)).isEmpty();
        }

        @Test
        @WithKlabisMockUser(memberId = ADMIN_ID)
        @DisplayName("fee group")
        void groupNotFound() throws Exception {
            when(campaignPort.getGroup(new MembershipFeeGroupId(GROUP_UUID)))
                    .thenThrow(new MembershipFeeGroupNotFoundException(new MembershipFeeGroupId(GROUP_UUID)));

            ResultActions result = mockMvc.perform(get("/api/membership-fee-groups/{id}", GROUP_UUID)
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.type").value("/errors/membership-fee-group-not-found"));

            assertThat(extensionProperties(result)).isEmpty();
        }

        @Test
        @WithKlabisMockUser(memberId = ADMIN_ID)
        @DisplayName("campaign by id")
        void campaignNotFoundById() throws Exception {
            FeeSelectionCampaignId id = new FeeSelectionCampaignId(CAMPAIGN_UUID);
            when(campaignPort.getPublication(id)).thenThrow(new FeeSelectionCampaignNotFoundException(id));

            ResultActions result = mockMvc.perform(get("/api/fee-selection-campaigns/{id}", CAMPAIGN_UUID)
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.type").value("/errors/fee-selection-campaign-not-found"));

            assertThat(extensionProperties(result)).isEmpty();
        }

        @Test
        @WithKlabisMockUser(memberId = ADMIN_ID)
        @DisplayName("campaign by year names the year")
        void campaignNotFoundByYear() throws Exception {
            when(campaignPort.getPublication(any(FeeSelectionCampaignId.class)))
                    .thenThrow(new FeeSelectionCampaignNotFoundException(2031));

            mockMvc.perform(get("/api/fee-selection-campaigns/{id}", CAMPAIGN_UUID)
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.type").value("/errors/fee-selection-campaign-not-found"))
                    .andExpect(jsonPath("$.year").value(2031));
        }
    }
}
