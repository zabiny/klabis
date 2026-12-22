package com.klabis.membershipfees.infrastructure.restapi;

import com.klabis.common.WithKlabisMockUser;
import com.klabis.common.users.Authority;
import com.klabis.finance.domain.Money;
import com.klabis.membershipfees.MembershipFeeGroupId;
import com.klabis.membershipfees.MembershipFeeTypeId;
import com.klabis.membershipfees.MembershipFeesWebMvcTest;
import com.klabis.membershipfees.application.FeeSelectionCampaignManagementPort;
import com.klabis.membershipfees.application.MembershipFeeTypeManagementPort;
import com.klabis.membershipfees.domain.MembershipFeeGroup;
import com.klabis.membershipfees.domain.MembershipFeeType;
import com.klabis.membershipfees.domain.PublishedLevelStatus;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.hateoas.MediaTypes;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@DisplayName("Collection postprocessors of membershipfees only fire for their own collection")
@MembershipFeesWebMvcTest
class CollectionPostprocessorScopingTest {

    private static final int YEAR = 2026;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private FeeSelectionCampaignManagementPort campaignManagement;

    @Autowired
    private MembershipFeeTypeManagementPort typeManagement;

    private static MembershipFeeGroup group() {
        return MembershipFeeGroup.reconstruct(
                new MembershipFeeGroupId(UUID.randomUUID()),
                new MembershipFeeTypeId(UUID.randomUUID()),
                "Dospělý", YEAR,
                Money.ofCzk(new BigDecimal("1200.00")),
                PublishedLevelStatus.EDITABLE,
                List.of(), Set.of(), null);
    }

    // FINANCE_MANAGE and no active campaign: a postprocessor leaking onto this collection would offer everything.
    @ParameterizedTest(name = "with {0} groups")
    @ValueSource(ints = {0, 1})
    @DisplayName("fee groups of a year carry no campaign list or type catalog affordances")
    @WithKlabisMockUser(memberId = "aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa", authorities = {Authority.FINANCE_MANAGE})
    void groupsOfYearGetNoForeignAffordances(int groupCount) throws Exception {
        List<MembershipFeeGroup> groups = Stream.generate(CollectionPostprocessorScopingTest::group)
                .limit(groupCount)
                .toList();
        when(campaignManagement.listGroupsForYear(YEAR)).thenReturn(groups);
        when(typeManagement.listFeeTypes()).thenReturn(List.of(MembershipFeeType.reconstruct(
                new MembershipFeeTypeId(UUID.randomUUID()), "Závodní",
                Money.ofCzk(new BigDecimal("1200.00")), List.of(), null)));

        mockMvc.perform(get("/api/fee-selection-campaigns/{year}/groups", YEAR).accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$._links.self.href").exists())
                .andExpect(jsonPath("$._templates.publishYear").doesNotExist())
                .andExpect(jsonPath("$._templates.createFeeType").doesNotExist())
                .andExpect(jsonPath("$._templates.addRule").doesNotExist())
                .andExpect(jsonPath("$._links.pastCampaigns").doesNotExist());
    }
}
