package com.klabis.membershipfees.infrastructure.restapi;

import com.klabis.common.WithKlabisMockUser;
import com.klabis.membershipfees.MembershipFeesWebMvcTest;
import com.klabis.common.users.Authority;
import com.klabis.finance.domain.Money;
import com.klabis.members.Members;
import com.klabis.membershipfees.FeeSelectionCampaignId;
import com.klabis.membershipfees.MembershipFeeGroupId;
import com.klabis.membershipfees.MembershipFeeTypeId;
import com.klabis.membershipfees.application.CampaignAlreadyProcessedException;
import com.klabis.membershipfees.application.CampaignStatusFilter;
import com.klabis.membershipfees.application.FeeSelectionCampaignManagementPort;
import com.klabis.membershipfees.application.FeeSelectionCampaignNotFoundException;
import com.klabis.membershipfees.application.FeeYearLifecyclePort;
import com.klabis.membershipfees.application.FeeYearStates;
import com.klabis.membershipfees.application.MembershipFeeTypeManagementPort;
import com.klabis.membershipfees.domain.CampaignClosedException;
import com.klabis.membershipfees.domain.DeadlineNotInFutureException;
import com.klabis.membershipfees.domain.FeeSelectionCampaign;
import com.klabis.membershipfees.domain.FeeYearState;
import com.klabis.membershipfees.domain.MembershipFeeGroup;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.hateoas.MediaTypes;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@DisplayName("FeeSelectionCampaignController API tests")
@MembershipFeesWebMvcTest
class FeeSelectionCampaignControllerTest {

    private static final String MEMBER_ID = "aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa";
    private static final UUID PUBLICATION_UUID = UUID.fromString("cccccccc-cccc-cccc-cccc-cccccccccccc");
    private static final FeeSelectionCampaignId PUBLICATION_ID = new FeeSelectionCampaignId(PUBLICATION_UUID);
    private static final UUID GROUP_UUID = UUID.fromString("dddddddd-dddd-dddd-dddd-dddddddddddd");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private FeeSelectionCampaignManagementPort managementPort;

    @Autowired
    private MembershipFeeTypeManagementPort levelManagementPort;

    @Autowired
    private FeeYearStates feeYearStates;

    @Autowired
    private FeeYearLifecyclePort feeYearLifecyclePort;

    @Autowired
    private Members members;

    private FeeSelectionCampaign buildPublication(UUID id, int year) {
        return FeeSelectionCampaign.reconstruct(
                new FeeSelectionCampaignId(id),
                year,
                LocalDate.of(year, 3, 31),
                null,
                List.of(new MembershipFeeGroupId(GROUP_UUID)));
    }

    private FeeSelectionCampaign buildActiveCampaign(UUID id) {
        return FeeSelectionCampaign.reconstruct(
                new FeeSelectionCampaignId(id),
                2099,
                LocalDate.of(2099, 12, 31),
                null,
                List.of(new MembershipFeeGroupId(GROUP_UUID)));
    }

    private FeeSelectionCampaign buildClosedCampaign(UUID id) {
        return FeeSelectionCampaign.reconstruct(
                new FeeSelectionCampaignId(id),
                2020,
                LocalDate.of(2020, 3, 31),
                Instant.parse("2020-04-01T00:00:00Z"),
                List.of(new MembershipFeeGroupId(GROUP_UUID)));
    }

    private MembershipFeeGroup buildGroup(UUID id, int year) {
        return MembershipFeeGroup.reconstruct(
                new MembershipFeeGroupId(id),
                new MembershipFeeTypeId(UUID.randomUUID()),
                "Dospělý", year,
                Money.ofCzk(new BigDecimal("1200.00")),
                com.klabis.membershipfees.domain.PublishedLevelStatus.EDITABLE,
                List.of(), java.util.Set.of(), null);
    }

    @Nested
    @DisplayName("POST /api/fee-selection-campaigns")
    class PublishYearTests {

        @Test
        @DisplayName("should return 403 when user lacks FINANCE:MANAGE authority")
        @WithKlabisMockUser(memberId = MEMBER_ID)
        void shouldReturn403WhenMissingAuthority() throws Exception {
            when(managementPort.publishYear(any())).thenReturn(PUBLICATION_ID);

            mockMvc.perform(
                            post("/api/fee-selection-campaigns")
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("""
                                            {"year": 2026, "votingDeadline": "2026-03-31", "typeIds": ["%s"]}
                                            """.formatted(UUID.randomUUID())))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("should return 201 with Location header when user has FINANCE:MANAGE")
        @WithKlabisMockUser(memberId = MEMBER_ID, authorities = {Authority.FINANCE_MANAGE})
        void shouldPublishYearAndReturn201() throws Exception {
            when(managementPort.publishYear(any())).thenReturn(PUBLICATION_ID);

            mockMvc.perform(
                            post("/api/fee-selection-campaigns")
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("""
                                            {"year": 2026, "votingDeadline": "2026-03-31", "typeIds": ["%s"]}
                                            """.formatted(UUID.randomUUID())))
                    .andExpect(status().isCreated())
                    .andExpect(header().string("Location",
                            org.hamcrest.Matchers.endsWith("/api/fee-selection-campaigns/" + PUBLICATION_UUID)));
        }

        @Test
        @DisplayName("should return 400 with type, deadline and field when deadline is not in the future")
        @WithKlabisMockUser(memberId = MEMBER_ID, authorities = {Authority.FINANCE_MANAGE})
        void shouldReturn400WhenDeadlineNotInFuture() throws Exception {
            when(managementPort.publishYear(any()))
                    .thenThrow(DeadlineNotInFutureException.onStart(LocalDate.of(2026, 10, 18)));

            mockMvc.perform(
                            post("/api/fee-selection-campaigns")
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("""
                                            {"year": 2026, "votingDeadline": "2026-10-18", "typeIds": ["%s"]}
                                            """.formatted(UUID.randomUUID())))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.type").value("/errors/voting-deadline-not-in-future"))
                    .andExpect(jsonPath("$.deadline").value("2026-10-18"))
                    .andExpect(jsonPath("$.field").value("votingDeadline"))
                    .andExpect(jsonPath("$.detail").value("Voting deadline must be in the future, but was: 2026-10-18"));
        }

        @Test
        @DisplayName("should return 400 when typeIds is empty")
        @WithKlabisMockUser(memberId = MEMBER_ID, authorities = {Authority.FINANCE_MANAGE})
        void shouldReturn400WhenTypeIdsIsEmpty() throws Exception {
            mockMvc.perform(
                            post("/api/fee-selection-campaigns")
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("""
                                            {"year": 2026, "votingDeadline": "2026-03-31", "typeIds": []}
                                            """))
                    .andExpect(status().isBadRequest());
        }
    }

    @Nested
    @DisplayName("GET /api/fee-selection-campaigns")
    class ListPublicationsTests {

        @Test
        @DisplayName("should return 200 with list of publications")
        @WithKlabisMockUser(memberId = MEMBER_ID)
        void shouldReturnListOfPublications() throws Exception {
            when(managementPort.listPublications(null)).thenReturn(List.of(
                    buildPublication(PUBLICATION_UUID, 2026),
                    buildPublication(UUID.randomUUID(), 2025)
            ));

            mockMvc.perform(
                            get("/api/fee-selection-campaigns")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(content().contentTypeCompatibleWith(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(jsonPath("$._embedded.feeSelectionCampaignResponseList").isArray())
                    .andExpect(jsonPath("$._embedded.feeSelectionCampaignResponseList.length()").value(2));
        }

        @Test
        @DisplayName("should include publishYear affordance for FINANCE:MANAGE user")
        @WithKlabisMockUser(memberId = MEMBER_ID, authorities = {Authority.FINANCE_MANAGE})
        void shouldIncludePublishAffordance() throws Exception {
            when(managementPort.listPublications(null)).thenReturn(List.of());

            mockMvc.perform(
                            get("/api/fee-selection-campaigns")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._templates.publishYear").exists());
        }

        @Test
        @DisplayName("should not offer publishYear template while a campaign is active")
        @WithKlabisMockUser(memberId = MEMBER_ID, authorities = {Authority.FINANCE_MANAGE})
        void shouldNotOfferPublishYearWhenCampaignActive() throws Exception {
            when(managementPort.listPublications(null)).thenReturn(List.of());
            when(feeYearStates.activeCampaign()).thenReturn(Optional.of(buildActiveCampaign(UUID.randomUUID())));

            mockMvc.perform(
                            get("/api/fee-selection-campaigns")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._templates.publishYear").doesNotExist());
        }

        @Test
        @DisplayName("should return only closed campaigns when status=closed is provided")
        @WithKlabisMockUser(memberId = MEMBER_ID)
        void shouldReturnOnlyClosedCampaignsWhenStatusClosed() throws Exception {
            when(managementPort.listPublications(CampaignStatusFilter.CLOSED)).thenReturn(List.of(
                    buildClosedCampaign(PUBLICATION_UUID)
            ));

            mockMvc.perform(
                            get("/api/fee-selection-campaigns")
                                    .param("status", "closed")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(content().contentTypeCompatibleWith(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(jsonPath("$._embedded.feeSelectionCampaignResponseList").isArray())
                    .andExpect(jsonPath("$._embedded.feeSelectionCampaignResponseList.length()").value(1));
        }

        @Test
        @DisplayName("should return all campaigns when no status parameter is provided")
        @WithKlabisMockUser(memberId = MEMBER_ID)
        void shouldReturnAllCampaignsWithoutStatusParam() throws Exception {
            when(managementPort.listPublications(null)).thenReturn(List.of(
                    buildActiveCampaign(UUID.randomUUID()),
                    buildClosedCampaign(PUBLICATION_UUID)
            ));

            mockMvc.perform(
                            get("/api/fee-selection-campaigns")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._embedded.feeSelectionCampaignResponseList.length()").value(2));
        }

        @Test
        @DisplayName("each closed campaign in status=closed response should carry a self link")
        @WithKlabisMockUser(memberId = MEMBER_ID)
        void eachClosedCampaignShouldHaveSelfLink() throws Exception {
            when(managementPort.listPublications(CampaignStatusFilter.CLOSED)).thenReturn(List.of(
                    buildClosedCampaign(PUBLICATION_UUID)
            ));

            mockMvc.perform(
                            get("/api/fee-selection-campaigns")
                                    .param("status", "closed")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._embedded.feeSelectionCampaignResponseList[0]._links.self.href")
                            .value(org.hamcrest.Matchers.endsWith("/api/fee-selection-campaigns/" + PUBLICATION_UUID)));
        }
    }

    @Nested
    @DisplayName("GET /api/fee-selection-campaigns/{id}")
    class GetPublicationTests {

        @Test
        @DisplayName("should return 200 with publication details")
        @WithKlabisMockUser(memberId = MEMBER_ID)
        void shouldReturnPublicationDetails() throws Exception {
            when(managementPort.getPublication(PUBLICATION_ID))
                    .thenReturn(buildPublication(PUBLICATION_UUID, 2026));

            mockMvc.perform(
                            get("/api/fee-selection-campaigns/{id}", PUBLICATION_UUID)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.year").value(2026))
                    .andExpect(jsonPath("$.votingDeadline").value("2026-03-31"));
        }

        @Test
        @DisplayName("should return 404 when publication not found")
        @WithKlabisMockUser(memberId = MEMBER_ID)
        void shouldReturn404WhenNotFound() throws Exception {
            when(managementPort.getPublication(PUBLICATION_ID))
                    .thenThrow(new FeeSelectionCampaignNotFoundException(PUBLICATION_ID));

            mockMvc.perform(
                            get("/api/fee-selection-campaigns/{id}", PUBLICATION_UUID)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isNotFound());
        }
    }

    @Nested
    @DisplayName("GET /api/fee-selection-campaigns/{year}/groups")
    class ListGroupsForYearTests {

        @Test
        @DisplayName("should return 200 with list of groups for a year")
        @WithKlabisMockUser(memberId = MEMBER_ID)
        void shouldReturnGroupsForYear() throws Exception {
            when(managementPort.listGroupsForYear(2026))
                    .thenReturn(List.of(buildGroup(GROUP_UUID, 2026)));

            mockMvc.perform(
                            get("/api/fee-selection-campaigns/{year}/groups", 2026)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._embedded.membershipFeeGroupResponseList").isArray())
                    .andExpect(jsonPath("$._embedded.membershipFeeGroupResponseList.length()").value(1));
        }
    }

    @Nested
    @DisplayName("PATCH /api/fee-selection-campaigns/{id}/deadline")
    class ChangeDeadlineTests {

        @Test
        @DisplayName("should return 403 when user lacks FINANCE:MANAGE authority")
        @WithKlabisMockUser(memberId = MEMBER_ID)
        void shouldReturn403WhenMissingAuthority() throws Exception {
            when(managementPort.changeDeadline(any(), any())).thenReturn(buildActiveCampaign(PUBLICATION_UUID));

            mockMvc.perform(
                            patch("/api/fee-selection-campaigns/{id}/deadline", PUBLICATION_UUID)
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("""
                                            {"votingDeadline": "2099-12-31"}
                                            """))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("should return 200 with updated campaign when deadline changed successfully")
        @WithKlabisMockUser(memberId = MEMBER_ID, authorities = {Authority.FINANCE_MANAGE})
        void shouldReturn200WithUpdatedCampaign() throws Exception {
            FeeSelectionCampaign activeCampaign = buildActiveCampaign(PUBLICATION_UUID);
            when(managementPort.changeDeadline(eq(PUBLICATION_ID), any())).thenReturn(activeCampaign);

            mockMvc.perform(
                            patch("/api/fee-selection-campaigns/{id}/deadline", PUBLICATION_UUID)
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("""
                                            {"votingDeadline": "2099-12-31"}
                                            """))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.year").value(2099))
                    .andExpect(jsonPath("$.votingDeadline").value("2099-12-31"));
        }

        @Test
        @DisplayName("should return 400 when deadline is in the past (DeadlineNotInFutureException)")
        @WithKlabisMockUser(memberId = MEMBER_ID, authorities = {Authority.FINANCE_MANAGE})
        void shouldReturn400WhenDeadlineInPast() throws Exception {
            doThrow(DeadlineNotInFutureException.onChange(LocalDate.of(2020, 1, 1)))
                    .when(managementPort).changeDeadline(eq(PUBLICATION_ID), any());

            mockMvc.perform(
                            patch("/api/fee-selection-campaigns/{id}/deadline", PUBLICATION_UUID)
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("""
                                            {"votingDeadline": "2020-01-01"}
                                            """))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.type").value("/errors/voting-deadline-in-past"))
                    .andExpect(jsonPath("$.deadline").value("2020-01-01"))
                    .andExpect(jsonPath("$.field").value("votingDeadline"));
        }

        @Test
        @DisplayName("should return 409 when campaign is closed (CampaignClosedException)")
        @WithKlabisMockUser(memberId = MEMBER_ID, authorities = {Authority.FINANCE_MANAGE})
        void shouldReturn409WhenCampaignClosed() throws Exception {
            doThrow(new CampaignClosedException())
                    .when(managementPort).changeDeadline(eq(PUBLICATION_ID), any());

            mockMvc.perform(
                            patch("/api/fee-selection-campaigns/{id}/deadline", PUBLICATION_UUID)
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("""
                                            {"votingDeadline": "2020-01-01"}
                                            """))
                    .andExpect(status().isConflict());
        }

        @Test
        @DisplayName("should include changeDeadline affordance for active campaign")
        @WithKlabisMockUser(memberId = MEMBER_ID, authorities = {Authority.FINANCE_MANAGE})
        void shouldIncludeChangeDeadlineAffordanceForActiveCampaign() throws Exception {
            when(managementPort.getPublication(PUBLICATION_ID))
                    .thenReturn(buildActiveCampaign(PUBLICATION_UUID));
            when(feeYearStates.of(any())).thenReturn(FeeYearState.OPEN);

            mockMvc.perform(
                            get("/api/fee-selection-campaigns/{id}", PUBLICATION_UUID)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._templates.changeDeadline").exists());
        }

        @ParameterizedTest
        @EnumSource(value = FeeYearState.class, names = {"CLOSED", "PROCESSED"})
        @DisplayName("should NOT include changeDeadline affordance for closed or processed campaign")
        @WithKlabisMockUser(memberId = MEMBER_ID, authorities = {Authority.FINANCE_MANAGE})
        void shouldNotIncludeChangeDeadlineAffordanceForClosedCampaign(FeeYearState state) throws Exception {
            when(managementPort.getPublication(PUBLICATION_ID))
                    .thenReturn(buildClosedCampaign(PUBLICATION_UUID));
            when(feeYearStates.of(any())).thenReturn(state);

            mockMvc.perform(
                            get("/api/fee-selection-campaigns/{id}", PUBLICATION_UUID)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._templates.changeDeadline").doesNotExist());
        }
    }

    @Nested
    @DisplayName("HAL affordance: close")
    class CloseAffordanceTests {

        @Test
        @DisplayName("should include close affordance for active unprocessed campaign")
        @WithKlabisMockUser(memberId = MEMBER_ID, authorities = {Authority.FINANCE_MANAGE})
        void shouldIncludeCloseAffordanceForActiveCampaign() throws Exception {
            when(managementPort.getPublication(PUBLICATION_ID))
                    .thenReturn(buildActiveCampaign(PUBLICATION_UUID));
            when(feeYearStates.of(any())).thenReturn(FeeYearState.OPEN);

            mockMvc.perform(
                            get("/api/fee-selection-campaigns/{id}", PUBLICATION_UUID)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._templates.closeCampaign").exists());
        }

        @ParameterizedTest
        @EnumSource(value = FeeYearState.class, names = {"CLOSED", "PROCESSED"})
        @DisplayName("should NOT include close affordance for closed or processed campaign")
        @WithKlabisMockUser(memberId = MEMBER_ID, authorities = {Authority.FINANCE_MANAGE})
        void shouldNotIncludeCloseAffordanceForClosedCampaign(FeeYearState state) throws Exception {
            when(managementPort.getPublication(PUBLICATION_ID))
                    .thenReturn(buildClosedCampaign(PUBLICATION_UUID));
            when(feeYearStates.of(any())).thenReturn(state);

            mockMvc.perform(
                            get("/api/fee-selection-campaigns/{id}", PUBLICATION_UUID)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._templates.closeCampaign").doesNotExist());
        }
    }

    @Nested
    @DisplayName("POST /api/fee-selection-campaigns/{id}/close")
    class CloseCampaignTests {

        @Test
        @DisplayName("should return 204 when campaign closed successfully with FINANCE:MANAGE authority")
        @WithKlabisMockUser(memberId = MEMBER_ID, authorities = {Authority.FINANCE_MANAGE})
        void shouldReturn204WhenClosedSuccessfully() throws Exception {
            mockMvc.perform(
                            post("/api/fee-selection-campaigns/{id}/close", PUBLICATION_UUID)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isNoContent());
        }

        @Test
        @DisplayName("should return 409 when campaign was already processed (CampaignAlreadyProcessedException)")
        @WithKlabisMockUser(memberId = MEMBER_ID, authorities = {Authority.FINANCE_MANAGE})
        void shouldReturn409WhenAlreadyProcessed() throws Exception {
            doThrow(new CampaignAlreadyProcessedException())
                    .when(feeYearLifecyclePort).closeCampaign(PUBLICATION_ID);

            mockMvc.perform(
                            post("/api/fee-selection-campaigns/{id}/close", PUBLICATION_UUID)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isConflict());
        }

        @Test
        @DisplayName("should return 403 when user lacks FINANCE:MANAGE authority")
        @WithKlabisMockUser(memberId = MEMBER_ID)
        void shouldReturn403WhenMissingAuthority() throws Exception {
            mockMvc.perform(
                            post("/api/fee-selection-campaigns/{id}/close", PUBLICATION_UUID)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isForbidden());
        }
    }

    @Nested
    @DisplayName("member administrator without FINANCE:MANAGE")
    @WithKlabisMockUser(memberId = MEMBER_ID, authorities = {Authority.MEMBERS_MANAGE})
    class MemberAdministratorTests {

        @Test
        @DisplayName("cannot publish a year")
        void cannotPublishYear() throws Exception {
            mockMvc.perform(post("/api/fee-selection-campaigns")
                            .contentType("application/json")
                            .content("""
                                    {"year": 2026, "votingDeadline": "2099-03-31", "typeIds": ["cccccccc-cccc-cccc-cccc-cccccccccccc"]}
                                    """)
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("cannot change the deadline")
        void cannotChangeDeadline() throws Exception {
            mockMvc.perform(patch("/api/fee-selection-campaigns/{id}/deadline", PUBLICATION_UUID)
                            .contentType("application/json")
                            .content("""
                                    {"votingDeadline": "2099-12-31"}
                                    """)
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("cannot close a campaign")
        void cannotCloseCampaign() throws Exception {
            mockMvc.perform(post("/api/fee-selection-campaigns/{id}/close", PUBLICATION_UUID)
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("is offered no publishYear while no campaign is active")
        void isOfferedNoPublishYear() throws Exception {
            when(managementPort.listPublications(null)).thenReturn(List.of());

            mockMvc.perform(get("/api/fee-selection-campaigns").accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._templates").doesNotExist());
        }

        @Test
        @DisplayName("is offered no affordances on an active campaign")
        void isOfferedNoCampaignAffordances() throws Exception {
            when(managementPort.getPublication(PUBLICATION_ID)).thenReturn(buildActiveCampaign(PUBLICATION_UUID));
            when(feeYearStates.of(any())).thenReturn(FeeYearState.OPEN);

            mockMvc.perform(get("/api/fee-selection-campaigns/{id}", PUBLICATION_UUID).accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._templates").doesNotExist());
        }
    }
}
