package com.klabis.membershipfees.infrastructure.restapi;

import com.klabis.common.WithKlabisMockUser;
import com.klabis.common.security.JwtParams;
import com.klabis.membershipfees.MembershipFeesWebMvcTest;
import com.klabis.common.users.Authority;
import com.klabis.common.domain.Money;
import com.klabis.members.MemberDto;
import com.klabis.members.MemberId;
import com.klabis.members.Members;
import com.klabis.membershipfees.MembershipFeeGroupId;
import com.klabis.membershipfees.MembershipFeeTypeId;
import com.klabis.membershipfees.application.FeeSelectionCampaignManagementPort;
import com.klabis.membershipfees.application.FeeYearLifecyclePort;
import com.klabis.membershipfees.domain.AssignmentSource;
import com.klabis.membershipfees.domain.FeeGroupMembership;
import com.klabis.membershipfees.domain.EventTypeReference;
import com.klabis.membershipfees.domain.MembershipFeeGroup;
import com.klabis.membershipfees.domain.MembershipPaymentRule;
import com.klabis.membershipfees.domain.PublishedLevelStatus;
import com.klabis.membershipfees.domain.SnapshotFrozenException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.hateoas.MediaTypes;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

import static com.klabis.common.security.KlabisMvcRequestBuilders.klabisAuthentication;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@DisplayName("MembershipFeeGroupController API tests")
@MembershipFeesWebMvcTest
class MembershipFeeGroupControllerTest {

    private static final UUID GROUP_UUID = UUID.fromString("cccccccc-cccc-cccc-cccc-cccccccccccc");
    private static final UUID MEMBER_UUID = UUID.fromString("aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa");
    private static final String ADMIN_MEMBER_ID = "00000000-0000-0000-0000-000000000001";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private FeeSelectionCampaignManagementPort managementPort;

    @Autowired
    private FeeYearLifecyclePort feeYearLifecyclePort;

    @Autowired
    private Members members;


    private MembershipFeeGroup buildFrozenGroup() {
        return MembershipFeeGroup.reconstruct(
                new MembershipFeeGroupId(GROUP_UUID),
                new MembershipFeeTypeId(UUID.randomUUID()),
                "Dospělý", 2026,
                Money.ofCzk(new BigDecimal("1200.00")),
                PublishedLevelStatus.FROZEN,
                List.of(), Set.of(), null);
    }

    private MembershipFeeGroup buildFrozenGroupWithMember() {
        MemberId memberId = new MemberId(MEMBER_UUID);
        FeeGroupMembership membership = new FeeGroupMembership(memberId, LocalDate.of(2026, 1, 15), AssignmentSource.MEMBER_CHOICE, null);
        return MembershipFeeGroup.reconstruct(
                new MembershipFeeGroupId(GROUP_UUID),
                new MembershipFeeTypeId(UUID.randomUUID()),
                "Dospělý", 2026,
                Money.ofCzk(new BigDecimal("1200.00")),
                PublishedLevelStatus.FROZEN,
                List.of(), Set.of(membership), null);
    }

    private MembershipFeeGroup buildEditableGroup() {
        return MembershipFeeGroup.reconstruct(
                new MembershipFeeGroupId(GROUP_UUID),
                new MembershipFeeTypeId(UUID.randomUUID()),
                "Dospělý", 2026,
                Money.ofCzk(new BigDecimal("1200.00")),
                PublishedLevelStatus.EDITABLE,
                List.of(), Set.of(), null);
    }

    @Nested
    @DisplayName("GET /api/membership-fee-groups/{id}/rules")
    class ListGroupRulesTests {

        @Test
        @DisplayName("should return the rules snapshot as a HAL collection without type rule management templates")
        @WithKlabisMockUser(authorities = {Authority.FINANCE_MANAGE})
        void shouldReturnRulesSnapshotAsHalCollection() throws Exception {
            UUID eventTypeUuid = UUID.fromString("eeeeeeee-eeee-eeee-eeee-eeeeeeeeeeee");
            MembershipFeeGroup group = MembershipFeeGroup.reconstruct(
                    new MembershipFeeGroupId(GROUP_UUID),
                    new MembershipFeeTypeId(UUID.randomUUID()),
                    "Dospělý", 2026,
                    Money.ofCzk(new BigDecimal("1200.00")),
                    PublishedLevelStatus.EDITABLE,
                    List.of(MembershipPaymentRule.percentage(EventTypeReference.of(eventTypeUuid), "A", 50)),
                    Set.of(), null);
            when(managementPort.getGroup(new MembershipFeeGroupId(GROUP_UUID))).thenReturn(group);

            mockMvc.perform(
                            get("/api/membership-fee-groups/{id}/rules", GROUP_UUID)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._embedded.paymentRuleResponseList[0].eventTypeId").value(eventTypeUuid.toString()))
                    .andExpect(jsonPath("$._embedded.paymentRuleResponseList[0].rankingShortName").value("A"))
                    .andExpect(jsonPath("$._embedded.paymentRuleResponseList[0].percentage").value(50))
                    .andExpect(jsonPath("$._embedded.paymentRuleResponseList[0]._templates").doesNotExist())
                    .andExpect(jsonPath("$._templates.addRule").doesNotExist());
        }
    }

    @Nested
    @DisplayName("GET /api/membership-fee-groups/{id}")
    class GetGroupTests {

        @Test
        @DisplayName("should return 200 with group details")
        @WithKlabisMockUser
        void shouldReturnGroupDetails() throws Exception {
            MembershipFeeGroup group = buildFrozenGroup();
            when(managementPort.getGroup(new MembershipFeeGroupId(GROUP_UUID))).thenReturn(group);
            when(members.findByIds(any())).thenReturn(Map.of());

            mockMvc.perform(
                            get("/api/membership-fee-groups/{id}", GROUP_UUID)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.name").value("Dospělý"))
                    .andExpect(jsonPath("$.year").value(2026));
        }

        @Test
        @DisplayName("should return embedded members list with name and registration number when group has members")
        @WithKlabisMockUser
        void shouldReturnEmbeddedMembersWithDetails() throws Exception {
            MembershipFeeGroup group = buildFrozenGroupWithMember();
            MemberDto memberDto = new MemberDto(MEMBER_UUID, "Jan", "Novák", "jan@example.com", "ZBM1234", LocalDateTime.of(2025, 1, 1, 0, 0), null);
            when(managementPort.getGroup(new MembershipFeeGroupId(GROUP_UUID))).thenReturn(group);
            when(members.findByIds(Set.of(new MemberId(MEMBER_UUID)))).thenReturn(Map.of(new MemberId(MEMBER_UUID), memberDto));

            mockMvc.perform(
                            get("/api/membership-fee-groups/{id}", GROUP_UUID)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._embedded.members").isArray())
                    .andExpect(jsonPath("$._embedded.members[0].memberId").value(MEMBER_UUID.toString()))
                    .andExpect(jsonPath("$._embedded.members[0].firstName").value("Jan"))
                    .andExpect(jsonPath("$._embedded.members[0].lastName").value("Novák"))
                    .andExpect(jsonPath("$._embedded.members[0].registrationNumber").value("ZBM1234"))
                    .andExpect(jsonPath("$._embedded.members[0].source").value("MEMBER_CHOICE"))
                    .andExpect(jsonPath("$._embedded.members[0].joinedAt").value("2026-01-15"));
        }

        @Test
        @DisplayName("should not include members in embedded when group has no members")
        @WithKlabisMockUser
        void shouldNotEmbedMembersWhenGroupHasNoMembers() throws Exception {
            MembershipFeeGroup group = buildFrozenGroup();
            when(managementPort.getGroup(new MembershipFeeGroupId(GROUP_UUID))).thenReturn(group);
            when(members.findByIds(any())).thenReturn(Map.of());

            mockMvc.perform(
                            get("/api/membership-fee-groups/{id}", GROUP_UUID)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.memberCount").value(0))
                    // The relation must survive an empty collection: the _embedded block is assembled
                    // from the controller's HalResponseContext.embedDeferred declaration, and without the
                    // itemType fallback an empty list would drop the "members" key entirely.
                    .andExpect(jsonPath("$._embedded.members").isArray())
                    .andExpect(jsonPath("$._embedded.members").isEmpty());
        }
    }

    @Nested
    @DisplayName("POST /api/membership-fee-groups/{groupId}/members — admin assignment")
    class AdminAssignTests {

        @Test
        @DisplayName("should return 204 when admin assigns a member to a group")
        @WithKlabisMockUser(memberId = ADMIN_MEMBER_ID, authorities = {Authority.FINANCE_MANAGE})
        void shouldReturn204WhenAdminAssigns() throws Exception {
            doNothing().when(feeYearLifecyclePort).assignLevel(any());

            mockMvc.perform(
                            post("/api/membership-fee-groups/{groupId}/members", GROUP_UUID)
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("""
                                            {"memberId": "%s", "year": 2026}
                                            """.formatted(MEMBER_UUID)))
                    .andExpect(status().isNoContent());

            verify(feeYearLifecyclePort).assignLevel(new FeeYearLifecyclePort.AssignFeeLevel(
                    new MemberId(UUID.fromString(ADMIN_MEMBER_ID)),
                    new MemberId(MEMBER_UUID),
                    new MembershipFeeGroupId(GROUP_UUID),
                    2026));
        }

        @Test
        @DisplayName("should return 400 when memberId is missing from request body")
        @WithKlabisMockUser(memberId = ADMIN_MEMBER_ID, authorities = {Authority.FINANCE_MANAGE})
        void shouldReturn400WhenMemberIdMissing() throws Exception {
            mockMvc.perform(
                            post("/api/membership-fee-groups/{groupId}/members", GROUP_UUID)
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("""
                                            {"year": 2026}
                                            """))
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("should return 400 when year is missing from request body")
        @WithKlabisMockUser(memberId = ADMIN_MEMBER_ID, authorities = {Authority.FINANCE_MANAGE})
        void shouldReturn400WhenYearMissing() throws Exception {
            mockMvc.perform(
                            post("/api/membership-fee-groups/{groupId}/members", GROUP_UUID)
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("""
                                            {"memberId": "%s"}
                                            """.formatted(MEMBER_UUID)))
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("assignMember template should expose memberId property with an options.link pointing at the member options endpoint")
        @WithKlabisMockUser(memberId = ADMIN_MEMBER_ID, authorities = {Authority.FINANCE_MANAGE})
        void shouldExposeMemberIdOptionsLinkOnAssignMemberTemplate() throws Exception {
            MembershipFeeGroup group = buildFrozenGroup();
            when(managementPort.getGroup(new MembershipFeeGroupId(GROUP_UUID))).thenReturn(group);
            when(members.findByIds(any())).thenReturn(Map.of());

            mockMvc.perform(
                            get("/api/membership-fee-groups/{id}", GROUP_UUID)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._templates.assignMember.properties[?(@.name=='memberId')].options.link.href")
                            .value("http://localhost/api/members/options"))
                    .andExpect(jsonPath("$._templates.assignMember.properties[?(@.name=='memberId')].type")
                            .value("MemberId"));
        }
    }

    @Nested
    @DisplayName("PATCH /api/membership-fee-groups/{id} — edit snapshot")
    class EditSnapshotTests {

        private static final String EDIT_BODY = """
                {"yearlyFee": "1500 CZK", "rules": []}
                """;

        @Test
        @DisplayName("should return 204 when admin edits an EDITABLE group")
        @WithKlabisMockUser(memberId = ADMIN_MEMBER_ID, authorities = {Authority.FINANCE_MANAGE})
        void shouldReturn204WhenEditable() throws Exception {
            doNothing().when(managementPort).editGroupSnapshot(any(), any());

            mockMvc.perform(
                            patch("/api/membership-fee-groups/{id}", GROUP_UUID)
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content(EDIT_BODY))
                    .andExpect(status().isNoContent());

            var captor = ArgumentCaptor.forClass(FeeSelectionCampaignManagementPort.EditGroupSnapshotCommand.class);
            verify(managementPort).editGroupSnapshot(eq(new MembershipFeeGroupId(GROUP_UUID)), captor.capture());
            assertThat(captor.getValue().yearlyFee()).isEqualTo(Money.ofCzk(new BigDecimal("1500")));
            assertThat(captor.getValue().rules()).isEmpty();
        }

        @Test
        @DisplayName("should pass absent rules on as absent")
        @WithKlabisMockUser(memberId = ADMIN_MEMBER_ID, authorities = {Authority.FINANCE_MANAGE})
        void shouldPassAbsentRulesAsAbsent() throws Exception {
            mockMvc.perform(
                            patch("/api/membership-fee-groups/{id}", GROUP_UUID)
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("{\"yearlyFee\": \"1500 CZK\"}"))
                    .andExpect(status().isNoContent());

            var captor = ArgumentCaptor.forClass(FeeSelectionCampaignManagementPort.EditGroupSnapshotCommand.class);
            verify(managementPort).editGroupSnapshot(eq(new MembershipFeeGroupId(GROUP_UUID)), captor.capture());
            assertThat(captor.getValue().rules()).isNull();
        }

        @ParameterizedTest(name = "yearlyFee {0}")
        @ValueSource(strings = {"2 EUR", "0", "-5", "abc"})
        @DisplayName("should refuse a yearly fee the field does not admit")
        @WithKlabisMockUser(memberId = ADMIN_MEMBER_ID, authorities = {Authority.FINANCE_MANAGE})
        void shouldRefuseInadmissibleYearlyFee(String yearlyFee) throws Exception {
            mockMvc.perform(
                            patch("/api/membership-fee-groups/{id}", GROUP_UUID)
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("""
                                            {"yearlyFee": "%s", "rules": []}
                                            """.formatted(yearlyFee)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.fieldErrors.yearlyFee").exists());
            verifyNoInteractions(managementPort);
        }

        @Test
        @DisplayName("should refuse a fixed amount of a rule with the path of that rule")
        @WithKlabisMockUser(memberId = ADMIN_MEMBER_ID, authorities = {Authority.FINANCE_MANAGE})
        void shouldRefuseInadmissibleFixedAmountOfRule() throws Exception {
            mockMvc.perform(
                            patch("/api/membership-fee-groups/{id}", GROUP_UUID)
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("""
                                            {"yearlyFee": "1500", "rules": [{"eventTypeId":"%s","rankingShortName":"B","ruleType":"FIXED_AMOUNT","fixedAmount":"2 EUR"}]}
                                            """.formatted(MEMBER_UUID)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.fieldErrors['rules[0].fixedAmount']").exists());
            verifyNoInteractions(managementPort);
        }

        @Test
        @DisplayName("GET should carry the yearly fee and the fixed amounts of the snapshot as text")
        @WithKlabisMockUser(memberId = ADMIN_MEMBER_ID, authorities = {Authority.FINANCE_MANAGE})
        void shouldReturnAmountsAsText() throws Exception {
            when(managementPort.getGroup(new MembershipFeeGroupId(GROUP_UUID))).thenReturn(MembershipFeeGroup.reconstruct(
                    new MembershipFeeGroupId(GROUP_UUID), new MembershipFeeTypeId(UUID.randomUUID()),
                    "Dospělý", 2026, Money.ofCzk(new BigDecimal("1200.00")), PublishedLevelStatus.EDITABLE,
                    List.of(MembershipPaymentRule.fixedAmount(EventTypeReference.of(MEMBER_UUID), "B",
                            Money.ofCzk(new BigDecimal("300.00")))),
                    Set.of(), null));
            when(members.findByIds(any())).thenReturn(Map.of());

            mockMvc.perform(
                            get("/api/membership-fee-groups/{id}", GROUP_UUID)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.yearlyFee").value("1200 CZK"))
                    .andExpect(jsonPath("$.rulesSnapshot[0].fixedAmount").value("300 CZK"));
        }

        @Test
        @DisplayName("should return 400 when group is FROZEN (SnapshotFrozenException)")
        @WithKlabisMockUser(memberId = ADMIN_MEMBER_ID, authorities = {Authority.FINANCE_MANAGE})
        void shouldReturn400WhenFrozen() throws Exception {
            doThrow(new SnapshotFrozenException())
                    .when(managementPort).editGroupSnapshot(any(), any());

            mockMvc.perform(
                            patch("/api/membership-fee-groups/{id}", GROUP_UUID)
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content(EDIT_BODY))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.type").value("/errors/snapshot-frozen"));
        }

        @Test
        @DisplayName("GET should include editSnapshot affordance only for EDITABLE groups")
        @WithKlabisMockUser(memberId = ADMIN_MEMBER_ID, authorities = {Authority.FINANCE_MANAGE})
        void shouldIncludeEditAffordanceOnlyForEditable() throws Exception {
            MembershipFeeGroup editableGroup = buildEditableGroup();
            when(managementPort.getGroup(new MembershipFeeGroupId(GROUP_UUID))).thenReturn(editableGroup);
            when(members.findByIds(any())).thenReturn(Map.of());

            mockMvc.perform(
                            get("/api/membership-fee-groups/{id}", GROUP_UUID)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._templates.editSnapshot").exists());
        }
    }

    static Stream<Arguments> forbiddenManagementRequests() {
        var operations = List.of(
                Map.entry("assign a member", post("/api/membership-fee-groups/{groupId}/members", GROUP_UUID)
                        .content("""
                                {"memberId": "%s", "year": 2026}
                                """.formatted(MEMBER_UUID))),
                Map.entry("edit a published type", patch("/api/membership-fee-groups/{id}", GROUP_UUID)
                        .content("""
                                {"yearlyFee": "1500 CZK", "rules": []}
                                """)));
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
        UUID memberId = UUID.fromString(ADMIN_MEMBER_ID);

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
    @WithKlabisMockUser(memberId = ADMIN_MEMBER_ID, authorities = {Authority.MEMBERS_MANAGE})
    class MemberAdministratorTests {

        @Test
        @DisplayName("is offered no affordances on an editable group")
        void isOfferedNoGroupAffordances() throws Exception {
            when(managementPort.getGroup(new MembershipFeeGroupId(GROUP_UUID))).thenReturn(buildEditableGroup());
            when(members.findByIds(any())).thenReturn(Map.of());

            mockMvc.perform(get("/api/membership-fee-groups/{id}", GROUP_UUID).accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._templates").doesNotExist());
        }
    }
}
