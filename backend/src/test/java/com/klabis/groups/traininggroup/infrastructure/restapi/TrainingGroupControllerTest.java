package com.klabis.groups.traininggroup.infrastructure.restapi;

import com.klabis.common.TargetGrant;
import com.klabis.common.WithKlabisMockUser;
import com.klabis.common.authorization.TargetType;
import com.klabis.common.groups.domain.*;
import com.klabis.common.users.Authority;
import com.klabis.common.users.UserId;
import com.klabis.groups.traininggroup.TrainingGroupWebMvcTest;
import com.klabis.groups.traininggroup.TrainingGroupId;
import com.klabis.groups.traininggroup.application.MemberAlreadyInTrainingGroupException;
import com.klabis.groups.traininggroup.application.TrainingGroupManagementPort;
import com.klabis.groups.traininggroup.domain.AgeRange;
import com.klabis.groups.traininggroup.domain.TrainingGroup;
import com.klabis.members.LegalGuardians;
import com.klabis.members.MemberDtoBuilder;
import com.klabis.members.MemberId;
import com.klabis.members.Members;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.hateoas.MediaTypes;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Clock;
import java.time.LocalDate;
import java.util.*;

import static com.klabis.common.ProblemDetailAssertions.noIdentifiersInParameters;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@DisplayName("TrainingGroupController API tests")
@TrainingGroupWebMvcTest
class TrainingGroupControllerTest {

    private static final String MEMBER_ID = "aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa";
    private static final String ACCOUNT_USER_ID = "eeeeeeee-eeee-eeee-eeee-eeeeeeeeeeee";
    private static final String TRAINER_ID = "bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb";
    private static final String GUARDIAN_ID = "ffffffff-ffff-ffff-ffff-ffffffffffff";
    private static final String NON_MEMBER_GUARDIAN_USER_ID = "11111111-1111-1111-1111-111111111111";
    private static final UUID GROUP_UUID = UUID.fromString("cccccccc-cccc-cccc-cccc-cccccccccccc");
    private static final UUID OTHER_GROUP_UUID = UUID.fromString("eeeeeeee-eeee-eeee-eeee-eeeeeeeeeeee");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TrainingGroupManagementPort trainingGroupManagementService;

    @Autowired
    private MemberNameLookup memberNames;

    @Autowired
    private Members members;

    @Autowired
    private LegalGuardians legalGuardians;

    @Autowired
    private Clock clock;

    @BeforeEach
    void stubMemberName() {
        when(memberNames.nameOf(any())).thenReturn(Optional.of("Jan Novák"));
    }

    private void stubTrainee(int birthYear) {
        MemberId member = new MemberId(UUID.fromString(MEMBER_ID));
        when(members.findByIds(any())).thenReturn(Map.of(member,
                MemberDtoBuilder.builder().memberId(member.uuid()).firstName("Adam").lastName("Dlouhý").build()));
        when(members.birthDatesOf(any())).thenReturn(Map.of(member, LocalDate.of(birthYear, 6, 1)));
    }

    private TrainingGroup buildTrainingGroup(UUID groupUuid, String name, AgeRange ageRange, String trainerUuidStr) {
        MemberId trainer = new MemberId(UUID.fromString(trainerUuidStr));
        return TrainingGroup.reconstruct(
                new TrainingGroupId(groupUuid), name, Set.of(trainer), Set.of(), ageRange, null);
    }

    private TrainingGroup buildTrainingGroupWithMember(UUID groupUuid, String name, AgeRange ageRange, String trainerUuidStr, String memberUuidStr) {
        MemberId trainer = new MemberId(UUID.fromString(trainerUuidStr));
        MemberId member = new MemberId(UUID.fromString(memberUuidStr));
        GroupMembership membership = GroupMembership.of(member);
        return TrainingGroup.reconstruct(
                new TrainingGroupId(groupUuid), name, Set.of(trainer), Set.of(membership), ageRange, null);
    }

    @Nested
    @DisplayName("POST /api/training-groups")
    class CreateTrainingGroupTests {

        @Test
        @DisplayName("should return 403 when user lacks GROUPS:TRAINING authority")
        @WithKlabisMockUser(memberId = MEMBER_ID)
        void shouldReturn403WhenMissingTrainingAuthority() throws Exception {
            when(trainingGroupManagementService.createTrainingGroup(any(TrainingGroup.CreateTrainingGroup.class)))
                    .thenReturn(buildTrainingGroup(GROUP_UUID, "Juniors", new AgeRange(10, 18), TRAINER_ID));

            mockMvc.perform(
                            post("/api/training-groups")
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("""
                                            {"name": "Juniors", "trainerId": "%s", "minAge": 10, "maxAge": 18}
                                            """.formatted(TRAINER_ID))
                    )
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("should return 201 with Location header when user has GROUPS:TRAINING")
        @WithKlabisMockUser(memberId = MEMBER_ID, authorities = {Authority.GROUPS_TRAINING})
        void shouldCreateTrainingGroupAndReturn201() throws Exception {
            TrainingGroup created = buildTrainingGroup(GROUP_UUID, "Juniors", new AgeRange(10, 18), TRAINER_ID);
            when(trainingGroupManagementService.createTrainingGroup(any(TrainingGroup.CreateTrainingGroup.class)))
                    .thenReturn(created);

            mockMvc.perform(
                            post("/api/training-groups")
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("""
                                            {"name": "Juniors", "trainerId": "%s", "minAge": 10, "maxAge": 18}
                                            """.formatted(TRAINER_ID))
                    )
                    .andExpect(status().isCreated())
                    .andExpect(header().exists("Location"));
        }

        @Test
        @DisplayName("should return 400 when trainerId is missing")
        @WithKlabisMockUser(memberId = MEMBER_ID, authorities = {Authority.GROUPS_TRAINING})
        void shouldReturn400WhenTrainerIdMissing() throws Exception {
            mockMvc.perform(
                            post("/api/training-groups")
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("""
                                            {"name": "Juniors", "minAge": 10, "maxAge": 18}
                                            """)
                    )
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("should return 401 when unauthenticated")
        void shouldReturn401WhenUnauthenticated() throws Exception {
            mockMvc.perform(
                            post("/api/training-groups")
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("""
                                            {"name": "Juniors", "trainerId": "%s", "minAge": 10, "maxAge": 18}
                                            """.formatted(TRAINER_ID))
                    )
                    .andExpect(status().isUnauthorized());
        }
    }

    @Nested
    @DisplayName("GET /api/training-groups")
    class ListTrainingGroupsTests {

        @Test
        @DisplayName("should return 403 when user lacks GROUPS:TRAINING authority")
        @WithKlabisMockUser(memberId = MEMBER_ID)
        void shouldReturn403WhenMissingTrainingAuthority() throws Exception {
            when(trainingGroupManagementService.listTrainingGroups())
                    .thenReturn(List.of(buildTrainingGroup(GROUP_UUID, "Juniors", new AgeRange(10, 18), TRAINER_ID)));

            mockMvc.perform(
                            get("/api/training-groups")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("should return 200 with collection when user has GROUPS:TRAINING")
        @WithKlabisMockUser(memberId = MEMBER_ID, authorities = {Authority.GROUPS_TRAINING})
        void shouldReturnCollectionWhenAuthorized() throws Exception {
            TrainingGroup group = buildTrainingGroup(GROUP_UUID, "Juniors", new AgeRange(10, 18), TRAINER_ID);
            when(trainingGroupManagementService.listTrainingGroups()).thenReturn(List.of(group));

            mockMvc.perform(
                            get("/api/training-groups")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk());
        }

        @Test
        @DisplayName("should return every group to GROUPS:TRAINING")
        @WithKlabisMockUser(memberId = MEMBER_ID, authorities = {Authority.GROUPS_TRAINING})
        void shouldReturnAllGroupsToTrainingAuthority() throws Exception {
            when(trainingGroupManagementService.listTrainingGroups()).thenReturn(List.of(
                    buildTrainingGroup(GROUP_UUID, "Juniors", new AgeRange(10, 18), TRAINER_ID),
                    buildTrainingGroup(OTHER_GROUP_UUID, "Seniors", new AgeRange(19, 40), TRAINER_ID)));

            mockMvc.perform(get("/api/training-groups").accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._embedded.trainingGroupSummaryResponseList.length()").value(2));
        }

        @Test
        @DisplayName("should return only the trained groups to a trainer, without the create template")
        @WithKlabisMockUser(memberId = TRAINER_ID,
                targetGrants = @TargetGrant(authority = Authority.GROUPS_OWNER, type = TargetType.GROUP,
                        ids = "cccccccc-cccc-cccc-cccc-cccccccccccc"))
        void shouldReturnOnlyTrainedGroupsToTrainer() throws Exception {
            when(trainingGroupManagementService.listTrainingGroups()).thenReturn(List.of(
                    buildTrainingGroup(GROUP_UUID, "Juniors", new AgeRange(10, 18), TRAINER_ID),
                    buildTrainingGroup(OTHER_GROUP_UUID, "Seniors", new AgeRange(19, 40), MEMBER_ID)));

            mockMvc.perform(get("/api/training-groups").accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._embedded.trainingGroupSummaryResponseList.length()").value(1))
                    .andExpect(jsonPath("$._embedded.trainingGroupSummaryResponseList[0].name").value("Juniors"))
                    .andExpect(jsonPath("$._templates.createTrainingGroup").doesNotExist());
        }

        @Test
        @DisplayName("should return 403 to a holder of GROUPS:OWNER over a group that is not a training group")
        @WithKlabisMockUser(memberId = MEMBER_ID,
                targetGrants = @TargetGrant(authority = Authority.GROUPS_OWNER, type = TargetType.GROUP,
                        ids = "dddddddd-dddd-dddd-dddd-dddddddddddd"))
        void shouldReturn403ToOwnerOfNonTrainingGroup() throws Exception {
            when(trainingGroupManagementService.listTrainingGroups()).thenReturn(List.of(
                    buildTrainingGroup(GROUP_UUID, "Juniors", new AgeRange(10, 18), TRAINER_ID)));

            mockMvc.perform(get("/api/training-groups").accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("createTrainingGroup template should expose trainerId property with an options.link pointing at the member options endpoint")
        @WithKlabisMockUser(memberId = MEMBER_ID, authorities = {Authority.GROUPS_TRAINING})
        void shouldExposeTrainerIdOptionsLinkOnCreateTemplate() throws Exception {
            when(trainingGroupManagementService.listTrainingGroups()).thenReturn(List.of());

            mockMvc.perform(
                            get("/api/training-groups")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._templates.createTrainingGroup.properties[?(@.name=='trainerId')].options.link.href")
                            .value("http://localhost/api/members/options"))
                    .andExpect(jsonPath("$._templates.createTrainingGroup.properties[?(@.name=='trainerId')].type")
                            .value("MemberId"));
        }

        @Test
        @DisplayName("createTrainingGroup template should offer no choice of delegated permissions")
        @WithKlabisMockUser(memberId = MEMBER_ID, authorities = {Authority.GROUPS_TRAINING})
        void shouldNotOfferDelegationOnCreateTemplate() throws Exception {
            when(trainingGroupManagementService.listTrainingGroups()).thenReturn(List.of());

            mockMvc.perform(
                            get("/api/training-groups")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._templates.createTrainingGroup.properties[?(@.name=='name')]").isNotEmpty())
                    .andExpect(jsonPath("$._templates.createTrainingGroup.properties[?(@.name=='delegatedAuthorities')]")
                            .isEmpty());
        }

        @Test
        @DisplayName("should return 401 when unauthenticated")
        void shouldReturn401WhenUnauthenticated() throws Exception {
            mockMvc.perform(
                            get("/api/training-groups")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isUnauthorized());
        }
    }

    @Nested
    @DisplayName("GET /api/training-groups/{id}")
    class GetTrainingGroupTests {

        @Test
        @DisplayName("should return 200 with full group details when user has GROUPS:TRAINING")
        @WithKlabisMockUser(memberId = MEMBER_ID, authorities = {Authority.MEMBERS_READ, Authority.GROUPS_TRAINING})
        void shouldReturnFullGroupDetailsWithTrainingAuthority() throws Exception {
            TrainingGroup group = buildTrainingGroup(GROUP_UUID, "Juniors", new AgeRange(10, 18), TRAINER_ID);
            when(trainingGroupManagementService.getTrainingGroup(any(TrainingGroupId.class))).thenReturn(group);

            mockMvc.perform(
                            get("/api/training-groups/{id}", GROUP_UUID)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.name").value("Juniors"))
                    .andExpect(jsonPath("$.id").exists())
                    .andExpect(jsonPath("$.ageRange.minAge").value(10))
                    .andExpect(jsonPath("$.ageRange.maxAge").value(18))
                    .andExpect(jsonPath("$.trainers").isArray())
                    .andExpect(jsonPath("$.members").isArray())
                    .andExpect(jsonPath("$.owners").doesNotExist());
        }

        @Test
        @DisplayName("should return 200 when user is a group member (non-GROUPS:TRAINING)")
        @WithKlabisMockUser(memberId = MEMBER_ID, authorities = {Authority.MEMBERS_READ})
        void shouldReturnGroupDetailsForGroupMember() throws Exception {
            TrainingGroup group = buildTrainingGroupWithMember(GROUP_UUID, "Juniors", new AgeRange(10, 18), TRAINER_ID, MEMBER_ID);
            when(trainingGroupManagementService.getTrainingGroup(any(TrainingGroupId.class))).thenReturn(group);

            mockMvc.perform(
                            get("/api/training-groups/{id}", GROUP_UUID)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.id").exists())
                    .andExpect(jsonPath("$.name").value("Juniors"))
                    .andExpect(jsonPath("$.trainers").isArray());
        }

        @Test
        @DisplayName("should return members with names and age fields to a trainer of the group, without GROUPS:TRAINING templates")
        @WithKlabisMockUser(memberId = TRAINER_ID, authorities = {Authority.MEMBERS_READ},
                targetGrants = @TargetGrant(authority = Authority.GROUPS_OWNER, type = TargetType.GROUP,
                        ids = "cccccccc-cccc-cccc-cccc-cccccccccccc"))
        void shouldReturnFullDetailsWithTraineeNamesAndAgeToTrainer() throws Exception {
            TrainingGroup group = buildTrainingGroupWithMember(GROUP_UUID, "Juniors", new AgeRange(10, 18), TRAINER_ID, MEMBER_ID);
            when(trainingGroupManagementService.getTrainingGroup(any(TrainingGroupId.class))).thenReturn(group);
            when(trainingGroupManagementService.existsAnyTrainingGroup(Set.of(new TrainingGroupId(GROUP_UUID)))).thenReturn(true);
            stubTrainee(LocalDate.now(clock).getYear() - 12);

            mockMvc.perform(get("/api/training-groups/{id}", GROUP_UUID).accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.ageRange.minAge").value(10))
                    .andExpect(jsonPath("$.members.length()").value(1))
                    .andExpect(jsonPath("$.members[0].firstName").value("Adam"))
                    .andExpect(jsonPath("$.members[0].lastName").value("Dlouhý"))
                    .andExpect(jsonPath("$.members[0].ageThisYear").value(12))
                    .andExpect(jsonPath("$.members[0].outsideAgeRange").value(false))
                    .andExpect(jsonPath("$.members[0]._links.member.href").exists())
                    .andExpect(jsonPath("$.members[0]._templates.removeTrainingGroupMember").doesNotExist())
                    .andExpect(jsonPath("$._templates.updateTrainingGroup").doesNotExist())
                    .andExpect(jsonPath("$._templates.deleteTrainingGroup").doesNotExist())
                    .andExpect(jsonPath("$._templates.addTrainingGroupMember").doesNotExist())
                    .andExpect(jsonPath("$._templates.addTrainer").doesNotExist())
                    .andExpect(jsonPath("$.trainers[0]._templates").doesNotExist())
                    .andExpect(jsonPath("$._links.collection.href").exists());
        }

        @Test
        @DisplayName("should mark a member outside the age range of the group")
        @WithKlabisMockUser(memberId = MEMBER_ID, authorities = {Authority.GROUPS_TRAINING})
        void shouldMarkTraineeOutsideAgeRange() throws Exception {
            TrainingGroup group = buildTrainingGroupWithMember(GROUP_UUID, "Juniors", new AgeRange(10, 18), TRAINER_ID, MEMBER_ID);
            when(trainingGroupManagementService.getTrainingGroup(any(TrainingGroupId.class))).thenReturn(group);
            stubTrainee(LocalDate.now(clock).getYear() - 9);

            mockMvc.perform(get("/api/training-groups/{id}", GROUP_UUID).accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.members[0].ageThisYear").value(9))
                    .andExpect(jsonPath("$.members[0].outsideAgeRange").value(true));
        }

        @Test
        @DisplayName("should return 403 when the GROUPS:OWNER grant of the user is over another group")
        @WithKlabisMockUser(memberId = MEMBER_ID, authorities = {Authority.MEMBERS_READ},
                targetGrants = @TargetGrant(authority = Authority.GROUPS_OWNER, type = TargetType.GROUP,
                        ids = "dddddddd-dddd-dddd-dddd-dddddddddddd"))
        void shouldReturn403WhenOwnershipIsOverAnotherGroup() throws Exception {
            TrainingGroup group = buildTrainingGroup(GROUP_UUID, "Juniors", new AgeRange(10, 18), TRAINER_ID);
            when(trainingGroupManagementService.getTrainingGroup(any(TrainingGroupId.class))).thenReturn(group);

            mockMvc.perform(
                            get("/api/training-groups/{id}", GROUP_UUID)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("should return 403 when user is not a member of the training group and lacks GROUPS:TRAINING")
        @WithKlabisMockUser(memberId = MEMBER_ID, authorities = {Authority.MEMBERS_READ})
        void shouldReturn403WhenNonMemberLacksTrainingAuthority() throws Exception {
            TrainingGroup group = buildTrainingGroup(GROUP_UUID, "Juniors", new AgeRange(10, 18), TRAINER_ID);
            when(trainingGroupManagementService.getTrainingGroup(any(TrainingGroupId.class))).thenReturn(group);

            mockMvc.perform(
                            get("/api/training-groups/{id}", GROUP_UUID)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("should return 403 for an administrator with only MEMBERS:MANAGE who is not in the group")
        @WithKlabisMockUser(memberId = MEMBER_ID, authorities = {Authority.MEMBERS_MANAGE})
        void shouldReturn403ForMembersManageOnly() throws Exception {
            TrainingGroup group = buildTrainingGroup(GROUP_UUID, "Juniors", new AgeRange(10, 18), TRAINER_ID);
            when(trainingGroupManagementService.getTrainingGroup(any(TrainingGroupId.class))).thenReturn(group);

            mockMvc.perform(
                            get("/api/training-groups/{id}", GROUP_UUID)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("should offer addTrainer template to an administrator with MEMBERS:MANAGE and GROUPS:TRAINING")
        @WithKlabisMockUser(memberId = MEMBER_ID, authorities = {Authority.MEMBERS_MANAGE, Authority.GROUPS_TRAINING})
        void shouldOfferAddTrainerToMembersManageWithTrainingAuthority() throws Exception {
            TrainingGroup group = buildTrainingGroup(GROUP_UUID, "Juniors", new AgeRange(10, 18), TRAINER_ID);
            when(trainingGroupManagementService.getTrainingGroup(any(TrainingGroupId.class))).thenReturn(group);

            mockMvc.perform(
                            get("/api/training-groups/{id}", GROUP_UUID)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._templates.addTrainer").exists());
        }

        @Test
        @DisplayName("should return 401 when unauthenticated")
        void shouldReturn401WhenUnauthenticated() throws Exception {
            mockMvc.perform(
                            get("/api/training-groups/{id}", GROUP_UUID)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("training group detail and its edit template should offer no delegated permissions")
        @WithKlabisMockUser(memberId = MEMBER_ID, authorities = {Authority.MEMBERS_READ, Authority.GROUPS_TRAINING})
        void shouldNotOfferDelegationOnDetailAndEditTemplate() throws Exception {
            TrainingGroup group = buildTrainingGroup(GROUP_UUID, "Juniors", new AgeRange(10, 18), TRAINER_ID);
            when(trainingGroupManagementService.getTrainingGroup(any(TrainingGroupId.class))).thenReturn(group);

            mockMvc.perform(
                            get("/api/training-groups/{id}", GROUP_UUID)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.delegatedAuthorities").doesNotExist())
                    .andExpect(jsonPath("$._templates.updateTrainingGroup.properties[?(@.name=='name')]").isNotEmpty())
                    .andExpect(jsonPath("$._templates.updateTrainingGroup.properties[?(@.name=='delegatedAuthorities')]")
                            .isEmpty());
        }

        @Test
        @DisplayName("updateTrainingGroup, addTrainingGroupMember and addTrainer templates should expose member fields with an options.link pointing at the member options endpoint")
        @WithKlabisMockUser(memberId = MEMBER_ID, authorities = {Authority.MEMBERS_READ, Authority.GROUPS_TRAINING})
        void shouldExposeMemberOptionsLinkOnTemplates() throws Exception {
            TrainingGroup group = buildTrainingGroup(GROUP_UUID, "Juniors", new AgeRange(10, 18), TRAINER_ID);
            when(trainingGroupManagementService.getTrainingGroup(any(TrainingGroupId.class))).thenReturn(group);

            mockMvc.perform(
                            get("/api/training-groups/{id}", GROUP_UUID)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._templates.updateTrainingGroup.properties[?(@.name=='trainers')].options.link.href")
                            .value("http://localhost/api/members/options"))
                    .andExpect(jsonPath("$._templates.updateTrainingGroup.properties[?(@.name=='trainers')].type")
                            .value("MemberId"))
                    .andExpect(jsonPath("$._templates.addTrainingGroupMember.properties[?(@.name=='memberId')].options.link.href")
                            .value("http://localhost/api/members/options"))
                    .andExpect(jsonPath("$._templates.addTrainingGroupMember.properties[?(@.name=='memberId')].type")
                            .value("MemberId"))
                    .andExpect(jsonPath("$._templates.addTrainer.properties[?(@.name=='memberId')].options.link.href")
                            .value("http://localhost/api/members/options"))
                    .andExpect(jsonPath("$._templates.addTrainer.properties[?(@.name=='memberId')].type")
                            .value("MemberId"));
        }

        @Test
        @DisplayName("should not look up the caller's wards when the GROUPS:OWNER trainer path already grants the full view")
        @WithKlabisMockUser(memberId = TRAINER_ID, authorities = {Authority.MEMBERS_READ},
                targetGrants = @TargetGrant(authority = Authority.GROUPS_OWNER, type = TargetType.GROUP,
                        ids = "cccccccc-cccc-cccc-cccc-cccccccccccc"))
        void shouldNotLookUpWardsForTrainer() throws Exception {
            TrainingGroup group = buildTrainingGroupWithMember(GROUP_UUID, "Juniors", new AgeRange(10, 18), TRAINER_ID, MEMBER_ID);
            when(trainingGroupManagementService.getTrainingGroup(any(TrainingGroupId.class))).thenReturn(group);
            when(trainingGroupManagementService.existsAnyTrainingGroup(Set.of(new TrainingGroupId(GROUP_UUID)))).thenReturn(true);
            stubTrainee(LocalDate.now(clock).getYear() - 12);

            mockMvc.perform(get("/api/training-groups/{id}", GROUP_UUID).accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.members.length()").value(1));

            verify(legalGuardians, never()).wardsOf(any());
        }

        @Test
        @DisplayName("should return the reduced group details to a legal guardian of a trainee")
        @WithKlabisMockUser(memberId = GUARDIAN_ID, authorities = {Authority.MEMBERS_READ})
        void shouldReturnReducedDetailsToGuardianOfTrainee() throws Exception {
            TrainingGroup group = buildTrainingGroupWithMember(GROUP_UUID, "Juniors", new AgeRange(10, 18), TRAINER_ID, MEMBER_ID);
            when(trainingGroupManagementService.getTrainingGroup(any(TrainingGroupId.class))).thenReturn(group);
            when(legalGuardians.wardsOf(new UserId(UUID.fromString(GUARDIAN_ID))))
                    .thenReturn(Set.of(new MemberId(UUID.fromString(MEMBER_ID))));

            mockMvc.perform(get("/api/training-groups/{id}", GROUP_UUID).accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.name").value("Juniors"))
                    .andExpect(jsonPath("$.trainers[0].memberId").value(TRAINER_ID))
                    .andExpect(jsonPath("$.members").doesNotExist())
                    .andExpect(jsonPath("$.ageRange").doesNotExist())
                    .andExpect(jsonPath("$._templates.updateTrainingGroup").doesNotExist())
                    .andExpect(jsonPath("$._templates.addTrainer").doesNotExist());
        }

        @Test
        @DisplayName("should return 403 to a legal guardian whose ward belongs to another group")
        @WithKlabisMockUser(memberId = GUARDIAN_ID, authorities = {Authority.MEMBERS_READ})
        void shouldReturn403ToGuardianOfMemberOfAnotherGroup() throws Exception {
            TrainingGroup group = buildTrainingGroup(GROUP_UUID, "Juniors", new AgeRange(10, 18), TRAINER_ID);
            when(trainingGroupManagementService.getTrainingGroup(any(TrainingGroupId.class))).thenReturn(group);
            when(legalGuardians.wardsOf(new UserId(UUID.fromString(GUARDIAN_ID))))
                    .thenReturn(Set.of(new MemberId(UUID.fromString(MEMBER_ID))));

            mockMvc.perform(get("/api/training-groups/{id}", GROUP_UUID).accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("should return the reduced group details to a legal guardian without a member profile")
        @WithKlabisMockUser(userId = NON_MEMBER_GUARDIAN_USER_ID, authorities = {Authority.MEMBERS_READ})
        void shouldReturnReducedDetailsToGuardianWithoutMemberProfile() throws Exception {
            TrainingGroup group = buildTrainingGroupWithMember(GROUP_UUID, "Juniors", new AgeRange(10, 18), TRAINER_ID, MEMBER_ID);
            when(trainingGroupManagementService.getTrainingGroup(any(TrainingGroupId.class))).thenReturn(group);
            when(legalGuardians.wardsOf(new UserId(UUID.fromString(NON_MEMBER_GUARDIAN_USER_ID))))
                    .thenReturn(Set.of(new MemberId(UUID.fromString(MEMBER_ID))));

            mockMvc.perform(get("/api/training-groups/{id}", GROUP_UUID).accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.name").value("Juniors"))
                    .andExpect(jsonPath("$.trainers").isArray())
                    .andExpect(jsonPath("$.members").doesNotExist())
                    .andExpect(jsonPath("$.ageRange").doesNotExist());
        }
    }

    @Nested
    @DisplayName("PATCH /api/training-groups/{id}")
    class UpdateTrainingGroupTests {

        private TrainingGroup stubGroup() {
            return buildTrainingGroup(GROUP_UUID, "Original", new AgeRange(10, 18), TRAINER_ID);
        }

        private void stubPrefill() {
            when(trainingGroupManagementService.prefilledUpdateCommand(any(TrainingGroupId.class)))
                    .thenReturn(com.klabis.groups.traininggroup.application.UpdateTrainingGroupCommand.from(stubGroup()));
        }

        private com.klabis.groups.traininggroup.application.UpdateTrainingGroupCommand capturedCommand() {
            var captor = org.mockito.ArgumentCaptor.forClass(
                    com.klabis.groups.traininggroup.application.UpdateTrainingGroupCommand.class);
            org.mockito.Mockito.verify(trainingGroupManagementService)
                    .updateTrainingGroup(any(TrainingGroupId.class), captor.capture());
            return captor.getValue();
        }

        @Test
        @DisplayName("should return 204 when updating name only; other fields keep the baseline value")
        @WithKlabisMockUser(memberId = MEMBER_ID, authorities = {Authority.GROUPS_TRAINING})
        void shouldReturn204WhenUpdatingNameOnly() throws Exception {
            stubPrefill();
            when(trainingGroupManagementService.updateTrainingGroup(any(TrainingGroupId.class), any()))
                    .thenReturn(stubGroup());

            mockMvc.perform(
                            patch("/api/training-groups/{id}", GROUP_UUID)
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("""
                                            {"name": "Updated"}
                                            """)
                    )
                    .andExpect(status().isNoContent());

            var command = capturedCommand();
            org.assertj.core.api.Assertions.assertThat(command.name()).isEqualTo("Updated");
            org.assertj.core.api.Assertions.assertThat(command.ageRange()).isEqualTo(new AgeRange(10, 18));
            org.assertj.core.api.Assertions.assertThat(command.trainers())
                    .containsExactly(new MemberId(UUID.fromString(TRAINER_ID)));
        }

        @Test
        @DisplayName("an explicit null for a non-clearable field retains the baseline value (HAL forms sends null for untouched list)")
        @WithKlabisMockUser(memberId = MEMBER_ID, authorities = {Authority.GROUPS_TRAINING})
        void shouldRetainBaselineWhenExplicitNullTrainers() throws Exception {
            stubPrefill();
            when(trainingGroupManagementService.updateTrainingGroup(any(TrainingGroupId.class), any()))
                    .thenReturn(stubGroup());

            mockMvc.perform(
                            patch("/api/training-groups/{id}", GROUP_UUID)
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("""
                                            {"name": "Updated", "trainers": null}
                                            """)
                    )
                    .andExpect(status().isNoContent());

            var command = capturedCommand();
            org.assertj.core.api.Assertions.assertThat(command.name()).isEqualTo("Updated");
            org.assertj.core.api.Assertions.assertThat(command.trainers())
                    .containsExactly(new MemberId(UUID.fromString(TRAINER_ID)));
        }

        @Test
        @DisplayName("should return 400 with trainer-required bound to the trainers field when replacing trainers with none")
        @WithKlabisMockUser(memberId = MEMBER_ID, authorities = {Authority.GROUPS_TRAINING})
        void shouldReturn400WhenReplacingTrainersWithNone() throws Exception {
            stubPrefill();

            mockMvc.perform(
                            patch("/api/training-groups/{id}", GROUP_UUID)
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("""
                                            {"trainers": []}
                                            """)
                    )
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.type").value("/errors/trainer-required"))
                    .andExpect(jsonPath("$.field").value("trainers"));
        }

        @Test
        @DisplayName("should return 204 and pass trainer MemberIds to command when trainers list is provided")
        @WithKlabisMockUser(memberId = MEMBER_ID, authorities = {Authority.GROUPS_TRAINING})
        void shouldReturn204WhenUpdatingTrainersList() throws Exception {
            stubPrefill();
            when(trainingGroupManagementService.updateTrainingGroup(any(TrainingGroupId.class), any()))
                    .thenReturn(stubGroup());

            mockMvc.perform(
                            patch("/api/training-groups/{id}", GROUP_UUID)
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("""
                                            {"trainers": ["%s"]}
                                            """.formatted(TRAINER_ID))
                    )
                    .andExpect(status().isNoContent());

            org.assertj.core.api.Assertions.assertThat(capturedCommand().trainers())
                    .containsExactly(new MemberId(UUID.fromString(TRAINER_ID)));
        }

        @Test
        @DisplayName("should map ageRange to the domain type when provided")
        @WithKlabisMockUser(memberId = MEMBER_ID, authorities = {Authority.GROUPS_TRAINING})
        void shouldMapAgeRangeWhenProvided() throws Exception {
            stubPrefill();
            when(trainingGroupManagementService.updateTrainingGroup(any(TrainingGroupId.class), any()))
                    .thenReturn(stubGroup());

            mockMvc.perform(
                            patch("/api/training-groups/{id}", GROUP_UUID)
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("""
                                            {"ageRange": {"minAge": 12, "maxAge": 20}}
                                            """)
                    )
                    .andExpect(status().isNoContent());

            org.assertj.core.api.Assertions.assertThat(capturedCommand().ageRange())
                    .isEqualTo(new AgeRange(12, 20));
        }

        @Test
        @DisplayName("an explicit null ageRange retains the baseline value")
        @WithKlabisMockUser(memberId = MEMBER_ID, authorities = {Authority.GROUPS_TRAINING})
        void shouldRetainBaselineForExplicitNullAgeRange() throws Exception {
            stubPrefill();
            when(trainingGroupManagementService.updateTrainingGroup(any(TrainingGroupId.class), any()))
                    .thenReturn(stubGroup());

            mockMvc.perform(
                            patch("/api/training-groups/{id}", GROUP_UUID)
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("""
                                            {"ageRange": null}
                                            """)
                    )
                    .andExpect(status().isNoContent());

            org.assertj.core.api.Assertions.assertThat(capturedCommand().ageRange())
                    .isEqualTo(new AgeRange(10, 18));
        }

        @Test
        @DisplayName("an empty body applies the baseline command unchanged")
        @WithKlabisMockUser(memberId = MEMBER_ID, authorities = {Authority.GROUPS_TRAINING})
        void shouldApplyBaselineForEmptyBody() throws Exception {
            stubPrefill();
            when(trainingGroupManagementService.updateTrainingGroup(any(TrainingGroupId.class), any()))
                    .thenReturn(stubGroup());

            mockMvc.perform(
                            patch("/api/training-groups/{id}", GROUP_UUID)
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("{}")
                    )
                    .andExpect(status().isNoContent());

            var command = capturedCommand();
            org.assertj.core.api.Assertions.assertThat(command.name()).isEqualTo("Original");
            org.assertj.core.api.Assertions.assertThat(command.ageRange()).isEqualTo(new AgeRange(10, 18));
            org.assertj.core.api.Assertions.assertThat(command.trainers())
                    .containsExactly(new MemberId(UUID.fromString(TRAINER_ID)));
        }

        @Test
        @DisplayName("should deduplicate repeated trainer ids instead of failing")
        @WithKlabisMockUser(memberId = MEMBER_ID, authorities = {Authority.GROUPS_TRAINING})
        void shouldDeduplicateRepeatedTrainerIds() throws Exception {
            stubPrefill();
            when(trainingGroupManagementService.updateTrainingGroup(any(TrainingGroupId.class), any()))
                    .thenReturn(stubGroup());

            mockMvc.perform(
                            patch("/api/training-groups/{id}", GROUP_UUID)
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("""
                                            {"trainers": ["%s", "%s"]}
                                            """.formatted(TRAINER_ID, TRAINER_ID))
                    )
                    .andExpect(status().isNoContent());

            org.assertj.core.api.Assertions.assertThat(capturedCommand().trainers())
                    .containsExactly(new MemberId(UUID.fromString(TRAINER_ID)));
        }

        @Test
        @DisplayName("should return 403 when user lacks GROUPS:TRAINING authority")
        @WithKlabisMockUser(memberId = MEMBER_ID)
        void shouldReturn403WhenMissingTrainingAuthority() throws Exception {
            stubPrefill();
            when(trainingGroupManagementService.updateTrainingGroup(any(TrainingGroupId.class), any()))
                    .thenReturn(stubGroup());

            mockMvc.perform(
                            patch("/api/training-groups/{id}", GROUP_UUID)
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("""
                                            {"name": "Updated"}
                                            """)
                    )
                    .andExpect(status().isForbidden());
        }
    }

    @Nested
    @DisplayName("POST /api/training-groups/{id}/members")
    class AddTrainingGroupMemberTests {

        @Test
        @DisplayName("should return 422 when domain rejects direct member addition")
        @WithKlabisMockUser(memberId = MEMBER_ID, authorities = {Authority.GROUPS_TRAINING})
        void shouldReturn422WhenDirectMemberAdditionNotAllowed() throws Exception {
            doThrow(new DirectMemberAdditionNotAllowedException("Žáci"))
                    .when(trainingGroupManagementService).addMemberToTrainingGroup(any(TrainingGroupId.class), any(MemberId.class), any());

            mockMvc.perform(
                            post("/api/training-groups/{id}/members", GROUP_UUID)
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("""
                                            {"memberId": "%s"}
                                            """.formatted(UUID.randomUUID()))
                    )
                    .andExpect(status().is(422))
                    .andExpect(jsonPath("$.type").value("/errors/direct-member-addition-not-allowed"))
                    .andExpect(jsonPath("$.groupName").value("Žáci"));
        }

        @Test
        @DisplayName("7.8 should return 409 when member is already a trainee of another training group")
        @WithKlabisMockUser(memberId = MEMBER_ID, authorities = {Authority.GROUPS_TRAINING})
        void shouldReturn409WhenMemberAlreadyInAnotherTrainingGroup() throws Exception {
            MemberId conflictMember = new MemberId(UUID.fromString(MEMBER_ID));
            TrainingGroupId conflictGroup = new TrainingGroupId(UUID.randomUUID());
            doThrow(new MemberAlreadyInTrainingGroupException(conflictMember, conflictGroup, "Mladší žáci"))
                    .when(trainingGroupManagementService).addMemberToTrainingGroup(any(TrainingGroupId.class), any(MemberId.class), any());

            mockMvc.perform(
                            post("/api/training-groups/{id}/members", GROUP_UUID)
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("""
                                            {"memberId": "%s"}
                                            """.formatted(MEMBER_ID))
                    )
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.type").value("/errors/member-already-in-training-group"))
                    .andExpect(jsonPath("$.field").value("memberId"))
                    .andExpect(jsonPath("$.groupName").value("Mladší žáci"))
                    .andExpect(jsonPath("$.memberName").value("Jan Novák"))
                    .andExpect(noIdentifiersInParameters());
        }

        @Test
        @DisplayName("should leave memberName out when the lookup finds nobody")
        @WithKlabisMockUser(memberId = MEMBER_ID, authorities = {Authority.GROUPS_TRAINING})
        void shouldLeaveMemberNameOutWhenLookupEmpty() throws Exception {
            when(memberNames.nameOf(any())).thenReturn(Optional.empty());

            performOwnerCannotBeMember()
                    .andExpect(status().is(422))
                    .andExpect(jsonPath("$.type").value("/errors/owner-cannot-be-member"))
                    .andExpect(jsonPath("$.groupName").value("Žáci"))
                    .andExpect(jsonPath("$.memberName").doesNotExist());
        }

        @Test
        @DisplayName("should leave memberName out when the lookup fails")
        @WithKlabisMockUser(memberId = MEMBER_ID, authorities = {Authority.GROUPS_TRAINING})
        void shouldLeaveMemberNameOutWhenLookupThrows() throws Exception {
            when(memberNames.nameOf(any())).thenThrow(new IllegalStateException("lookup down"));

            performOwnerCannotBeMember()
                    .andExpect(status().is(422))
                    .andExpect(jsonPath("$.type").value("/errors/owner-cannot-be-member"))
                    .andExpect(jsonPath("$.memberName").doesNotExist());
        }

        private org.springframework.test.web.servlet.ResultActions performOwnerCannotBeMember() throws Exception {
            doThrow(new OwnerCannotBeMemberException(new MemberId(UUID.fromString(MEMBER_ID)), "Žáci"))
                    .when(trainingGroupManagementService).addMemberToTrainingGroup(any(TrainingGroupId.class), any(MemberId.class), any());
            return mockMvc.perform(
                    post("/api/training-groups/{id}/members", GROUP_UUID)
                            .contentType("application/json")
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                            .content("""
                                    {"memberId": "%s"}
                                    """.formatted(MEMBER_ID)));
        }

        @Test
        @DisplayName("should return 422 when the member is a trainer of this group")
        @WithKlabisMockUser(memberId = MEMBER_ID, authorities = {Authority.GROUPS_TRAINING})
        void shouldReturn422WhenMemberIsTrainerOfThisGroup() throws Exception {
            MemberId trainer = new MemberId(UUID.fromString(MEMBER_ID));
            doThrow(new OwnerCannotBeMemberException(trainer, "Žáci"))
                    .when(trainingGroupManagementService).addMemberToTrainingGroup(any(TrainingGroupId.class), any(MemberId.class), any());

            mockMvc.perform(
                            post("/api/training-groups/{id}/members", GROUP_UUID)
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("""
                                            {"memberId": "%s"}
                                            """.formatted(MEMBER_ID))
                    )
                    .andExpect(status().is(422))
                    .andExpect(jsonPath("$.title").value("Owner Cannot Be Member"))
                    .andExpect(jsonPath("$.type").value("/errors/owner-cannot-be-member"))
                    .andExpect(jsonPath("$.groupName").value("Žáci"))
                    .andExpect(jsonPath("$.memberName").value("Jan Novák"))
                    .andExpect(noIdentifiersInParameters());
        }
    }

    @Nested
    @DisplayName("Moving a trainee")
    class MoveTrainingGroupMemberTests {

        private static final String TARGET_ID = "dddddddd-dddd-dddd-dddd-dddddddddddd";
        private static final String OTHER_TRAINEE_TRAINS_ID = "ffffffff-ffff-ffff-ffff-ffffffffffff";

        private org.springframework.test.web.servlet.ResultActions performMove() throws Exception {
            return mockMvc.perform(
                    post("/api/training-groups/{id}/members/{memberId}/move", GROUP_UUID, MEMBER_ID)
                            .contentType("application/json")
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                            .content("""
                                    {"targetGroupId": "%s"}
                                    """.formatted(TARGET_ID)));
        }

        @Test
        @DisplayName("a trainer of the group moves the trainee as the acting member")
        @WithKlabisMockUser(memberId = TRAINER_ID,
                targetGrants = @TargetGrant(authority = Authority.GROUPS_OWNER, type = TargetType.GROUP,
                        ids = "cccccccc-cccc-cccc-cccc-cccccccccccc"))
        void trainerOfGroupMoves() throws Exception {
            performMove().andExpect(status().isNoContent());

            verify(trainingGroupManagementService).moveTrainingGroupMember(
                    new TrainingGroupId(GROUP_UUID), new MemberId(UUID.fromString(MEMBER_ID)),
                    new TrainingGroupId(UUID.fromString(TARGET_ID)), new UserId(UUID.fromString(TRAINER_ID)));
        }

        @Test
        @DisplayName("a GROUPS:TRAINING account without a member profile moves the trainee recorded under their user id")
        @WithKlabisMockUser(userId = ACCOUNT_USER_ID, authorities = {Authority.GROUPS_TRAINING})
        void accountWithoutMemberProfileMoves() throws Exception {
            performMove().andExpect(status().isNoContent());

            verify(trainingGroupManagementService).moveTrainingGroupMember(
                    new TrainingGroupId(GROUP_UUID), new MemberId(UUID.fromString(MEMBER_ID)),
                    new TrainingGroupId(UUID.fromString(TARGET_ID)), new UserId(UUID.fromString(ACCOUNT_USER_ID)));
        }

        @Test
        @DisplayName("a trainer of another group is forbidden")
        @WithKlabisMockUser(memberId = TRAINER_ID,
                targetGrants = @TargetGrant(authority = Authority.GROUPS_OWNER, type = TargetType.GROUP,
                        ids = "dddddddd-dddd-dddd-dddd-dddddddddddd"))
        void trainerOfAnotherGroupIsForbidden() throws Exception {
            performMove().andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("a plain member is forbidden")
        @WithKlabisMockUser(memberId = MEMBER_ID)
        void plainMemberIsForbidden() throws Exception {
            performMove().andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("a member who is not a trainee of the group yields 400")
        @WithKlabisMockUser(memberId = MEMBER_ID, authorities = {Authority.GROUPS_TRAINING})
        void nonTraineeYields400() throws Exception {
            doThrow(new MemberNotInGroupException(new MemberId(UUID.fromString(MEMBER_ID)), "Dorost"))
                    .when(trainingGroupManagementService)
                    .moveTrainingGroupMember(any(), any(), any(), any());

            performMove().andExpect(status().isBadRequest());
        }

        private void stubGroups() {
            TrainingGroup current = buildTrainingGroupWithMember(GROUP_UUID, "Dorost", new AgeRange(13, 15), TRAINER_ID, MEMBER_ID);
            TrainingGroup target = buildTrainingGroup(UUID.fromString(TARGET_ID), "Žáci", new AgeRange(10, 12), TRAINER_ID);
            TrainingGroup trainedByTrainee = buildTrainingGroup(UUID.fromString(OTHER_TRAINEE_TRAINS_ID), "Pulci",
                    new AgeRange(6, 9), MEMBER_ID);
            when(trainingGroupManagementService.getTrainingGroup(any(TrainingGroupId.class))).thenReturn(current);
            when(trainingGroupManagementService.listTrainingGroups()).thenReturn(List.of(current, target, trainedByTrainee));
            stubTrainee(LocalDate.now(clock).getYear() - 14);
        }

        @Test
        @DisplayName("the trainee item of a trainer of the group offers the template with options excluding the current group and the groups the trainee trains")
        @WithKlabisMockUser(memberId = TRAINER_ID, authorities = {Authority.MEMBERS_READ},
                targetGrants = @TargetGrant(authority = Authority.GROUPS_OWNER, type = TargetType.GROUP,
                        ids = "cccccccc-cccc-cccc-cccc-cccccccccccc"))
        void trainerSeesTemplateWithOptions() throws Exception {
            stubGroups();

            mockMvc.perform(get("/api/training-groups/{id}", GROUP_UUID).accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.members[0]._templates.moveTrainingGroupMember").exists())
                    .andExpect(jsonPath("$.members[0]._templates.removeTrainingGroupMember").doesNotExist())
                    .andExpect(jsonPath("$.members[0]._templates.moveTrainingGroupMember.target")
                            .value(org.hamcrest.Matchers.endsWith("/members/" + MEMBER_ID + "/move")))
                    .andExpect(jsonPath("$.members[0]._templates.moveTrainingGroupMember.properties[?(@.name=='targetGroupId')].options.inline[*].value")
                            .value(org.hamcrest.Matchers.contains(TARGET_ID)))
                    .andExpect(jsonPath("$.members[0]._templates.moveTrainingGroupMember.properties[?(@.name=='targetGroupId')].options.inline[*].prompt")
                            .value(org.hamcrest.Matchers.contains("Žáci")));
        }
    }

    @Nested
    @DisplayName("POST /api/training-groups/{id}/trainers")
    class AddTrainerTests {

        @Test
        @DisplayName("should return 204 when adding a trainer")
        @WithKlabisMockUser(memberId = MEMBER_ID, authorities = {Authority.GROUPS_TRAINING})
        void shouldReturn204WhenAddingTrainer() throws Exception {
            mockMvc.perform(
                            post("/api/training-groups/{id}/trainers", GROUP_UUID)
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("""
                                            {"memberId": "%s"}
                                            """.formatted(UUID.randomUUID()))
                    )
                    .andExpect(status().isNoContent());
        }

        @Test
        @DisplayName("should return 403 when user lacks GROUPS:TRAINING authority")
        @WithKlabisMockUser(memberId = MEMBER_ID)
        void shouldReturn403WhenMissingTrainingAuthority() throws Exception {
            mockMvc.perform(
                            post("/api/training-groups/{id}/trainers", GROUP_UUID)
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("""
                                            {"memberId": "%s"}
                                            """.formatted(UUID.randomUUID()))
                    )
                    .andExpect(status().isForbidden());
        }
    }

    @Nested
    @DisplayName("DELETE /api/training-groups/{id}/trainers/{memberId}")
    class RemoveTrainerTests {

        @Test
        @DisplayName("should return 422 when removing last trainer")
        @WithKlabisMockUser(memberId = MEMBER_ID, authorities = {Authority.GROUPS_TRAINING})
        void shouldReturn422WhenRemovingLastTrainer() throws Exception {
            doThrow(new CannotRemoveLastOwnerException(new MemberId(UUID.fromString(TRAINER_ID)), "Žáci"))
                    .when(trainingGroupManagementService).removeTrainer(any(TrainingGroupId.class), any(MemberId.class));

            mockMvc.perform(
                            delete("/api/training-groups/{id}/trainers/{memberId}", GROUP_UUID, UUID.fromString(TRAINER_ID))
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().is(422))
                    .andExpect(jsonPath("$.type").value("/errors/cannot-remove-last-owner"))
                    .andExpect(jsonPath("$.groupName").value("Žáci"))
                    .andExpect(jsonPath("$.memberName").value("Jan Novák"))
                    .andExpect(noIdentifiersInParameters());
        }

        @Test
        @DisplayName("should return 204 when removing a trainer successfully")
        @WithKlabisMockUser(memberId = MEMBER_ID, authorities = {Authority.GROUPS_TRAINING})
        void shouldReturn204WhenRemovingTrainer() throws Exception {
            mockMvc.perform(
                            delete("/api/training-groups/{id}/trainers/{memberId}", GROUP_UUID, UUID.fromString(TRAINER_ID))
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isNoContent());
        }

        @Test
        @DisplayName("should return 403 when user lacks GROUPS:TRAINING authority")
        @WithKlabisMockUser(memberId = MEMBER_ID)
        void shouldReturn403WhenMissingTrainingAuthority() throws Exception {
            mockMvc.perform(
                            delete("/api/training-groups/{id}/trainers/{memberId}", GROUP_UUID, UUID.fromString(TRAINER_ID))
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isForbidden());
        }
    }

    @Nested
    @DisplayName("DELETE /api/training-groups/{id}")
    class DeleteTrainingGroupTests {

        @Test
        @DisplayName("should return 204 when user has GROUPS:TRAINING authority")
        @WithKlabisMockUser(memberId = MEMBER_ID, authorities = {Authority.GROUPS_TRAINING})
        void shouldReturn204WhenAuthorized() throws Exception {
            mockMvc.perform(
                            delete("/api/training-groups/{id}", GROUP_UUID)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isNoContent());
        }

        @Test
        @DisplayName("should return 403 when user lacks GROUPS:TRAINING authority")
        @WithKlabisMockUser(memberId = MEMBER_ID)
        void shouldReturn403WhenMissingTrainingAuthority() throws Exception {
            mockMvc.perform(
                            delete("/api/training-groups/{id}", GROUP_UUID)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isForbidden());
        }
    }
}
