package com.klabis.groups.freegroup.infrastructure.restapi;

import com.klabis.common.WithKlabisMockUser;
import com.klabis.common.exceptions.InsufficientAuthorityException;
import com.klabis.common.groups.domain.CannotRemoveLastOwnerException;
import com.klabis.common.groups.domain.GroupMembership;
import com.klabis.common.groups.domain.GroupNotFoundException;
import com.klabis.common.groups.domain.MemberNameLookup;
import com.klabis.common.users.Authority;
import com.klabis.groups.freegroup.FreeGroupWebMvcTest;
import com.klabis.groups.freegroup.WithGroupInviter;
import com.klabis.groups.freegroup.WithGroupOwner;
import com.klabis.groups.freegroup.FreeGroupId;
import com.klabis.groups.freegroup.application.FreeGroupDetail;
import com.klabis.groups.freegroup.application.FreeGroupManagementPort;
import com.klabis.groups.freegroup.application.FreeGroupViewPort;
import com.klabis.groups.freegroup.application.PendingInvitationView;
import com.klabis.groups.freegroup.domain.*;
import com.klabis.members.MemberDto;
import com.klabis.members.MemberDtoBuilder;
import com.klabis.members.MemberId;
import com.klabis.members.Members;
import com.klabis.groups.freegroup.domain.Invitation;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.hateoas.MediaTypes;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static com.klabis.common.ProblemDetailAssertions.noIdentifiersInParameters;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@DisplayName("FreeGroupController API tests")
@FreeGroupWebMvcTest
class FreeGroupControllerTest {

    private static final String MEMBER_ID = "aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa";
    private static final String OTHER_MEMBER_ID = "bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb";
    private static final UUID GROUP_UUID = UUID.fromString("cccccccc-cccc-cccc-cccc-cccccccccccc");
    private static final UUID INVITATION_UUID = UUID.fromString("dddddddd-dddd-dddd-dddd-dddddddddddd");
    private static final FreeGroupId GROUP_ID = new FreeGroupId(GROUP_UUID);
    private static final InvitationId INVITATION_ID = new InvitationId(INVITATION_UUID);

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private FreeGroupManagementPort membersGroupManagementService;

    @Autowired
    private FreeGroupViewPort groupViews;

    @Autowired
    private MemberNameLookup memberNames;

    // The view port decides access and invitation visibility (FreeGroupViewServiceTest); here it only serves the
    // group as the owner or member the request is made by.
    private void stubDetail(FreeGroup group) {
        when(groupViews.getGroupDetail(any(FreeGroupId.class), any())).thenAnswer(call -> {
            MemberId viewer = call.getArgument(1);
            boolean owner = viewer != null && group.isOwner(viewer);
            return new FreeGroupDetail(group, owner, owner ? group.getPendingInvitations() : List.of());
        });
    }

    private void stubDetailListingManageableInvitations(FreeGroup group) {
        when(groupViews.getGroupDetail(any(FreeGroupId.class), any())).thenAnswer(call -> {
            MemberId viewer = call.getArgument(1);
            return new FreeGroupDetail(group, group.isOwner(viewer), group.pendingInvitationsVisibleTo(viewer));
        });
    }

    @Autowired
    private Members members;

    @BeforeEach
    void stubMemberName() {
        when(memberNames.nameOf(any())).thenReturn(Optional.of("Jan Novák"));
    }

    private static MemberDto memberDto(MemberId id, String firstName, String lastName) {
        return MemberDtoBuilder.builder().memberId(id.uuid()).firstName(firstName).lastName(lastName).build();
    }

    private FreeGroup buildGroup(UUID groupUuid, String name, String ownerUuidStr) {
        MemberId owner = new MemberId(UUID.fromString(ownerUuidStr));
        return FreeGroup.reconstruct(
                new FreeGroupId(groupUuid), name, Set.of(owner), Set.of(), Set.of(), Set.of(), null);
    }

    private FreeGroup buildGroupWithMember(UUID groupUuid, String name, String ownerUuidStr, String memberUuidStr) {
        MemberId owner = new MemberId(UUID.fromString(ownerUuidStr));
        MemberId member = new MemberId(UUID.fromString(memberUuidStr));
        GroupMembership membership = GroupMembership.of(member);
        return FreeGroup.reconstruct(
                new FreeGroupId(groupUuid), name, Set.of(owner), Set.of(membership), Set.of(), Set.of(), null);
    }

    @Nested
    @DisplayName("POST /api/groups")
    class CreateGroupTests {

        @Test
        @DisplayName("should return 201 with Location header when member creates group")
        @WithKlabisMockUser(memberId = MEMBER_ID)
        void shouldCreateGroupAndReturn201() throws Exception {
            FreeGroup created = buildGroup(GROUP_UUID, "Trail Runners", MEMBER_ID);
            when(membersGroupManagementService.createGroup(any(String.class), any(MemberId.class), anySet()))
                    .thenReturn(created);

            mockMvc.perform(
                            post("/api/groups")
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("""
                                            {"name": "Trail Runners"}
                                            """)
                    )
                    .andExpect(status().isCreated())
                    .andExpect(header().exists("Location"));
        }

        @Test
        @DisplayName("should pass the delegated authorities chosen by the founder to the service")
        @WithKlabisMockUser(memberId = MEMBER_ID)
        void shouldPassDelegatedAuthorities() throws Exception {
            FreeGroup created = buildGroup(GROUP_UUID, "Trail Runners", MEMBER_ID);
            when(membersGroupManagementService.createGroup(any(String.class), any(MemberId.class), anySet()))
                    .thenReturn(created);

            mockMvc.perform(
                            post("/api/groups")
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("""
                                            {"name": "Trail Runners", "delegatedAuthorities": ["MEMBERS:EDIT_PROFILE"]}
                                            """)
                    )
                    .andExpect(status().isCreated());

            verify(membersGroupManagementService).createGroup("Trail Runners",
                    new MemberId(UUID.fromString(MEMBER_ID)), Set.of(Authority.MEMBERS_EDIT_PROFILE));
        }

        @Test
        @DisplayName("should pass the delegated right to invite to the service")
        @WithKlabisMockUser(memberId = MEMBER_ID)
        void shouldPassDelegatedInvitations() throws Exception {
            FreeGroup created = buildGroup(GROUP_UUID, "Trail Runners", MEMBER_ID);
            when(membersGroupManagementService.createGroup(any(String.class), any(MemberId.class), anySet()))
                    .thenReturn(created);

            mockMvc.perform(
                            post("/api/groups")
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("""
                                            {"name": "Trail Runners", "delegatedAuthorities": ["GROUPS:INVITATIONS"]}
                                            """)
                    )
                    .andExpect(status().isCreated());

            verify(membersGroupManagementService).createGroup("Trail Runners",
                    new MemberId(UUID.fromString(MEMBER_ID)), Set.of(Authority.GROUPS_INVITATIONS));
        }

        @Test
        @DisplayName("should delegate nothing when the founder chooses no delegated authorities")
        @WithKlabisMockUser(memberId = MEMBER_ID)
        void shouldDelegateNothingWhenOmitted() throws Exception {
            FreeGroup created = buildGroup(GROUP_UUID, "Trail Runners", MEMBER_ID);
            when(membersGroupManagementService.createGroup(any(String.class), any(MemberId.class), anySet()))
                    .thenReturn(created);

            mockMvc.perform(
                            post("/api/groups")
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("""
                                            {"name": "Trail Runners"}
                                            """)
                    )
                    .andExpect(status().isCreated());

            verify(membersGroupManagementService).createGroup("Trail Runners",
                    new MemberId(UUID.fromString(MEMBER_ID)), Set.of());
        }

        @Test
        @DisplayName("should return 400 when an administrator authority is requested for delegation")
        @WithKlabisMockUser(memberId = MEMBER_ID)
        void shouldReject400WhenAdministratorAuthorityRequested() throws Exception {
            mockMvc.perform(
                            post("/api/groups")
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("""
                                            {"name": "Trail Runners", "delegatedAuthorities": ["MEMBERS:MANAGE"]}
                                            """)
                    )
                    .andExpect(status().isBadRequest());

            verify(membersGroupManagementService, never()).createGroup(any(), any(), any());
        }

        @Test
        @DisplayName("should return 400 when the domain rejects the delegated authority")
        @WithKlabisMockUser(memberId = MEMBER_ID)
        void shouldReturn400WhenDomainRejectsDelegatedAuthority() throws Exception {
            when(membersGroupManagementService.createGroup(any(String.class), any(MemberId.class), anySet()))
                    .thenThrow(new InvalidDelegatedAuthorityException(Authority.MEMBERS_MANAGE));

            mockMvc.perform(
                            post("/api/groups")
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("""
                                            {"name": "Trail Runners", "delegatedAuthorities": ["MEMBERS:EDIT_PROFILE"]}
                                            """)
                    )
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("should return 403 when user has no member profile")
        @WithKlabisMockUser
        void shouldReturn403WhenNoMemberProfile() throws Exception {
            mockMvc.perform(
                            post("/api/groups")
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("""
                                            {"name": "Trail Runners"}
                                            """)
                    )
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("should return 400 when name is blank")
        @WithKlabisMockUser(memberId = MEMBER_ID)
        void shouldReturn400WhenNameIsBlank() throws Exception {
            mockMvc.perform(
                            post("/api/groups")
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("""
                                            {"name": ""}
                                            """)
                    )
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("should return 401 when unauthenticated")
        void shouldReturn401WhenUnauthenticated() throws Exception {
            mockMvc.perform(
                            post("/api/groups")
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("""
                                            {"name": "Trail Runners"}
                                            """)
                    )
                    .andExpect(status().isUnauthorized());
        }
    }

    @Nested
    @DisplayName("GET /api/groups")
    class ListGroupsTests {

        @Test
        @DisplayName("should return 200 with list of groups for member")
        @WithKlabisMockUser(memberId = MEMBER_ID)
        void shouldReturnGroupsForMember() throws Exception {
            FreeGroup group = buildGroup(GROUP_UUID, "Trail Runners", MEMBER_ID);
            when(membersGroupManagementService.listGroupsForMember(any(MemberId.class))).thenReturn(List.of(group));

            mockMvc.perform(
                            get("/api/groups")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk());
        }

        @Test
        @DisplayName("should offer only delegatable member permissions, unselected, in the create template")
        @WithKlabisMockUser(memberId = MEMBER_ID)
        void shouldOfferDelegatablePermissionsInCreateTemplate() throws Exception {
            when(membersGroupManagementService.listGroupsForMember(any(MemberId.class))).thenReturn(List.of());

            mockMvc.perform(
                            get("/api/groups")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._templates.createGroup.properties[?(@.name=='delegatedAuthorities')].options.inline[*]")
                            .value(org.hamcrest.Matchers.containsInAnyOrder("MEMBERS:EDIT_PROFILE", "EVENTS:REGISTER_MEMBER", "GROUPS:INVITATIONS")))
                    .andExpect(jsonPath("$._templates.createGroup.properties[?(@.name=='membersMayInvite')]").isEmpty())
                    .andExpect(jsonPath("$._templates.createGroup.properties[?(@.name=='delegatedAuthorities')].required")
                            .isEmpty())
                    .andExpect(jsonPath("$._templates.createGroup.properties[?(@.name=='delegatedAuthorities')].value")
                            .isEmpty());
        }

        @Test
        @DisplayName("should return 200 with empty collection when member has no groups")
        @WithKlabisMockUser(memberId = MEMBER_ID)
        void shouldReturnEmptyCollectionWhenNoGroups() throws Exception {
            when(membersGroupManagementService.listGroupsForMember(any(MemberId.class))).thenReturn(List.of());

            mockMvc.perform(
                            get("/api/groups")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk());
        }

        @Test
        @DisplayName("should return 403 when user has no member profile")
        @WithKlabisMockUser
        void shouldReturn403WhenNoMemberProfile() throws Exception {
            mockMvc.perform(
                            get("/api/groups")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("should return 401 when unauthenticated")
        void shouldReturn401WhenUnauthenticated() throws Exception {
            mockMvc.perform(
                            get("/api/groups")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isUnauthorized());
        }
    }

    @Nested
    @DisplayName("GET /api/groups/{id}")
    class GetGroupTests {

        @Test
        @DisplayName("should return 200 with group details including owners and members")
        @WithGroupOwner
        void shouldReturnGroupDetails() throws Exception {
            FreeGroup group = buildGroup(GROUP_UUID, "Sprint Team", MEMBER_ID);
            stubDetail(group);

            mockMvc.perform(
                            get("/api/groups/{id}", GROUP_UUID)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.name").value("Sprint Team"))
                    .andExpect(jsonPath("$.id").exists())
                    .andExpect(jsonPath("$.owners").isArray())
                    .andExpect(jsonPath("$.members").isArray());
        }

        @Test
        @DisplayName("should show the permissions the owners hold over members")
        @WithGroupOwner
        void shouldShowDelegatedAuthorities() throws Exception {
            MemberId owner = new MemberId(UUID.fromString(MEMBER_ID));
            FreeGroup group = FreeGroup.reconstruct(GROUP_ID, "Sprint Team", Set.of(owner), Set.of(), Set.of(),
                    Set.of(Authority.MEMBERS_EDIT_PROFILE), null);
            stubDetail(group);

            mockMvc.perform(get("/api/groups/{id}", GROUP_UUID).accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.delegatedAuthorities.length()").value(1))
                    .andExpect(jsonPath("$.delegatedAuthorities[0]").value("MEMBERS:EDIT_PROFILE"));
        }

        @Test
        @DisplayName("should show the delegated permissions to a plain member too")
        @WithKlabisMockUser(memberId = OTHER_MEMBER_ID)
        void shouldShowDelegatedAuthoritiesToMember() throws Exception {
            MemberId owner = new MemberId(UUID.fromString(MEMBER_ID));
            MemberId member = new MemberId(UUID.fromString(OTHER_MEMBER_ID));
            FreeGroup group = FreeGroup.reconstruct(GROUP_ID, "Sprint Team", Set.of(owner),
                    Set.of(GroupMembership.of(member)), Set.of(), Set.of(Authority.MEMBERS_EDIT_PROFILE), null);
            stubDetail(group);

            mockMvc.perform(get("/api/groups/{id}", GROUP_UUID).accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.delegatedAuthorities[0]").value("MEMBERS:EDIT_PROFILE"));
        }

        @Test
        @DisplayName("should show an empty set for a group delegating nothing")
        @WithGroupOwner
        void shouldShowNoDelegatedAuthorities() throws Exception {
            FreeGroup group = buildGroup(GROUP_UUID, "Sprint Team", MEMBER_ID);
            stubDetail(group);

            mockMvc.perform(get("/api/groups/{id}", GROUP_UUID).accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.delegatedAuthorities").isArray())
                    .andExpect(jsonPath("$.delegatedAuthorities.length()").value(0));
        }

        @Test
        @DisplayName("should show first and last names of owners, members and invitees in the detail")
        @WithGroupOwner
        void shouldShowNamesOfOwnersMembersAndInvitees() throws Exception {
            MemberId owner = new MemberId(UUID.fromString(MEMBER_ID));
            MemberId member = new MemberId(UUID.fromString(OTHER_MEMBER_ID));
            MemberId invitee = new MemberId(UUID.fromString("eeeeeeee-eeee-eeee-eeee-eeeeeeeeeeee"));
            FreeGroup group = FreeGroup.reconstruct(GROUP_ID, "Sprint Team", Set.of(owner),
                    Set.of(GroupMembership.of(member)),
                    Set.of(Invitation.reconstruct(INVITATION_ID, invitee, owner, InvitationStatus.PENDING,
                            Instant.now(), null, null, null)),
                    Set.of(), null);
            stubDetail(group);
            when(members.findByIds(anyCollection())).thenReturn(Map.of(
                    owner, memberDto(owner, "Olga", "Ownerová"),
                    member, memberDto(member, "Martin", "Členský"),
                    invitee, memberDto(invitee, "Ivan", "Pozvaný")));

            mockMvc.perform(get("/api/groups/{id}", GROUP_UUID).accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.owners[0].firstName").value("Olga"))
                    .andExpect(jsonPath("$.owners[0].lastName").value("Ownerová"))
                    .andExpect(jsonPath("$.members[0].firstName").value("Martin"))
                    .andExpect(jsonPath("$.members[0].lastName").value("Členský"))
                    .andExpect(jsonPath("$.pendingInvitations[0].memberId").value(invitee.uuid().toString()))
                    .andExpect(jsonPath("$.pendingInvitations[0].firstName").value("Ivan"))
                    .andExpect(jsonPath("$.pendingInvitations[0].lastName").value("Pozvaný"));
        }

        @Test
        @DisplayName("should show the delegated permissions on the pending invitations embedded in the detail")
        @WithGroupOwner
        void shouldShowDelegatedAuthoritiesOnEmbeddedInvitations() throws Exception {
            MemberId owner = new MemberId(UUID.fromString(MEMBER_ID));
            MemberId invited = new MemberId(UUID.fromString(OTHER_MEMBER_ID));
            FreeGroup group = FreeGroup.reconstruct(GROUP_ID, "Sprint Team", Set.of(owner), Set.of(),
                    Set.of(Invitation.reconstruct(INVITATION_ID, invited, owner, InvitationStatus.PENDING,
                            Instant.now(), null, null, null)),
                    Set.of(Authority.MEMBERS_EDIT_PROFILE), null);
            stubDetail(group);

            mockMvc.perform(get("/api/groups/{id}", GROUP_UUID).accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.pendingInvitations[0].delegatedAuthorities[0]")
                            .value("MEMBERS:EDIT_PROFILE"));
        }

        @Test
        @DisplayName("should not offer changing the delegated permissions in the edit form")
        @WithGroupOwner
        void shouldNotOfferChangingDelegatedAuthorities() throws Exception {
            FreeGroup group = buildGroup(GROUP_UUID, "Sprint Team", MEMBER_ID);
            stubDetail(group);

            mockMvc.perform(get("/api/groups/{id}", GROUP_UUID).accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._templates.updateGroup.properties[?(@.name=='delegatedAuthorities')]")
                            .isEmpty())
                    .andExpect(jsonPath("$._templates.updateGroup.properties[?(@.name=='name')]").isNotEmpty());
        }

        @Test
        @DisplayName("should return 200 when non-owner group member views group detail")
        @WithKlabisMockUser(memberId = OTHER_MEMBER_ID)
        void shouldReturnGroupDetailsForNonOwnerMember() throws Exception {
            FreeGroup group = buildGroupWithMember(GROUP_UUID, "Sprint Team", MEMBER_ID, OTHER_MEMBER_ID);
            stubDetail(group);

            mockMvc.perform(
                            get("/api/groups/{id}", GROUP_UUID)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.name").value("Sprint Team"))
                    .andExpect(jsonPath("$.id").exists())
                    .andExpect(jsonPath("$.owners").isArray())
                    .andExpect(jsonPath("$.members").isArray());
        }

        @Test
        @DisplayName("should not list the owner among the members")
        @WithGroupOwner
        void shouldNotListOwnerAmongMembers() throws Exception {
            MemberId owner = new MemberId(UUID.fromString(MEMBER_ID));
            MemberId member = new MemberId(UUID.fromString(OTHER_MEMBER_ID));
            FreeGroup group = FreeGroup.reconstruct(GROUP_ID, "Sprint Team", Set.of(owner),
                    Set.of(GroupMembership.of(member)), Set.of(), Set.of(), null);
            stubDetail(group);

            mockMvc.perform(
                            get("/api/groups/{id}", GROUP_UUID)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.owners.length()").value(1))
                    .andExpect(jsonPath("$.owners[0].memberId").value(MEMBER_ID))
                    .andExpect(jsonPath("$.members.length()").value(1))
                    .andExpect(jsonPath("$.members[0].memberId").value(OTHER_MEMBER_ID));
        }

        @Test
        @DisplayName("should return no members for a freshly created group — the creator is its owner only")
        @WithGroupOwner
        void shouldReturnNoMembersForFreshlyCreatedGroup() throws Exception {
            MemberId creator = new MemberId(UUID.fromString(MEMBER_ID));
            FreeGroup group = FreeGroup.create(new FreeGroup.CreateFreeGroup("Sprint Team", creator, Set.of()));
            stubDetail(group);

            mockMvc.perform(
                            get("/api/groups/{id}", GROUP_UUID)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.owners[0].memberId").value(MEMBER_ID))
                    .andExpect(jsonPath("$.members.length()").value(0));
        }

        @Test
        @DisplayName("should return owner-only affordances on self link when acting member is owner")
        @WithGroupOwner
        void shouldReturnOwnerAffordancesForGroupOwner() throws Exception {
            FreeGroup group = buildGroup(GROUP_UUID, "Sprint Team", MEMBER_ID);
            stubDetail(group);

            mockMvc.perform(
                            get("/api/groups/{id}", GROUP_UUID)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._templates.updateGroup.method").exists())
                    .andExpect(jsonPath("$._templates.deleteGroup.method").exists())
                    .andExpect(jsonPath("$._templates.addGroupOwner.method").exists())
                    .andExpect(jsonPath("$._templates.inviteMember.method").exists());
        }

        @Test
        @DisplayName("addGroupOwner options list the current members of the group, inviteMember options list the invitation candidates")
        @WithGroupOwner
        void shouldExposeMemberIdOptionsLinkOnOwnerAndInviteTemplates() throws Exception {
            FreeGroup group = buildGroup(GROUP_UUID, "Sprint Team", MEMBER_ID);
            stubDetail(group);

            mockMvc.perform(
                            get("/api/groups/{id}", GROUP_UUID)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._templates.addGroupOwner.properties[?(@.name=='memberId')].options.link.href")
                            .value("http://localhost/api/groups/" + GROUP_UUID + "/member-options?role=MEMBER"))
                    .andExpect(jsonPath("$._templates.addGroupOwner.properties[?(@.name=='memberId')].type")
                            .value("MemberId"))
                    .andExpect(jsonPath("$._templates.inviteMember.properties[?(@.name=='memberIds')].options.link.href")
                            .value("http://localhost/api/groups/" + GROUP_UUID + "/invitation-candidates"))
                    .andExpect(jsonPath("$._templates.inviteMember.properties[?(@.name=='memberIds')].type")
                            .value("MemberId"));
        }

        @Test
        @DisplayName("should NOT return owner-only affordances on self link when acting member is not owner")
        @WithKlabisMockUser(memberId = OTHER_MEMBER_ID)
        void shouldNotReturnOwnerAffordancesForNonOwnerMember() throws Exception {
            FreeGroup group = buildGroupWithMember(GROUP_UUID, "Sprint Team", MEMBER_ID, OTHER_MEMBER_ID);
            stubDetail(group);

            mockMvc.perform(
                            get("/api/groups/{id}", GROUP_UUID)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._links.self.href").exists())
                    .andExpect(jsonPath("$._templates.updateGroup").doesNotExist())
                    .andExpect(jsonPath("$._templates.deleteGroup").doesNotExist())
                    .andExpect(jsonPath("$._templates.addGroupOwner").doesNotExist())
                    .andExpect(jsonPath("$._templates.inviteMember").doesNotExist());
        }

        @Test
        @DisplayName("should offer inviteMember to a member holding GROUPS_INVITATIONS")
        @WithGroupInviter
        void shouldOfferInviteMemberToMemberHoldingInvitations() throws Exception {
            stubDetail(groupWithMember());

            mockMvc.perform(get("/api/groups/{id}", GROUP_UUID).accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._templates.inviteMember.method").exists())
                    .andExpect(jsonPath("$._templates.updateGroup").doesNotExist())
                    .andExpect(jsonPath("$._templates.addGroupOwner").doesNotExist());
        }

        @Test
        @DisplayName("should not offer inviteMember to a member without GROUPS_INVITATIONS")
        @WithKlabisMockUser(memberId = OTHER_MEMBER_ID)
        void shouldNotOfferInviteMemberToMemberWithoutInvitations() throws Exception {
            stubDetail(groupWithMember());

            mockMvc.perform(get("/api/groups/{id}", GROUP_UUID).accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.membersMayInvite").doesNotExist())
                    .andExpect(jsonPath("$._templates.inviteMember").doesNotExist());
        }

        @Test
        @DisplayName("should list to a member holding GROUPS_INVITATIONS only the invitations they sent, each with cancel")
        @WithGroupInviter
        void shouldListOnlyOwnPendingInvitationsToMember() throws Exception {
            MemberId owner = new MemberId(UUID.fromString(MEMBER_ID));
            MemberId member = new MemberId(UUID.fromString(OTHER_MEMBER_ID));
            MemberId ownInvitee = new MemberId(UUID.randomUUID());
            MemberId foreignInvitee = new MemberId(UUID.randomUUID());
            InvitationId ownInvitationId = InvitationId.newId();
            FreeGroup group = FreeGroup.reconstruct(GROUP_ID, "Sprint Team", Set.of(owner),
                    Set.of(GroupMembership.of(member)),
                    Set.of(Invitation.reconstruct(ownInvitationId, ownInvitee, member, InvitationStatus.PENDING,
                                    Instant.now(), null, null, null),
                            Invitation.reconstruct(InvitationId.newId(), foreignInvitee, owner,
                                    InvitationStatus.PENDING, Instant.now(), null, null, null)),
                    Set.of(Authority.GROUPS_INVITATIONS), null);
            stubDetailListingManageableInvitations(group);

            mockMvc.perform(get("/api/groups/{id}", GROUP_UUID).accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.pendingInvitations.length()").value(1))
                    .andExpect(jsonPath("$.pendingInvitations[0].memberId").value(ownInvitee.uuid().toString()))
                    .andExpect(jsonPath("$.pendingInvitations[0]._templates.cancelInvitation").exists());
        }

        @Test
        @DisplayName("should not show pending invitations to a member without GROUPS_INVITATIONS")
        @WithKlabisMockUser(memberId = OTHER_MEMBER_ID)
        void shouldNotShowPendingInvitationsToMemberWithoutInvitations() throws Exception {
            FreeGroup group = groupWithMember();
            group.invite(new MemberId(UUID.fromString(MEMBER_ID)), Set.of(new MemberId(UUID.randomUUID())));
            stubDetail(group);

            mockMvc.perform(get("/api/groups/{id}", GROUP_UUID).accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.pendingInvitations").isEmpty());
        }

        private FreeGroup groupWithMember() {
            return FreeGroup.reconstruct(new FreeGroupId(GROUP_UUID), "Sprint Team",
                    Set.of(new MemberId(UUID.fromString(MEMBER_ID))),
                    Set.of(GroupMembership.of(new MemberId(UUID.fromString(OTHER_MEMBER_ID)))),
                    Set.of(), Set.of(Authority.GROUPS_INVITATIONS), null);
        }

        @Test
        @DisplayName("should expose removeGroupMember on the self link, targeting the caller's own memberId, for a member")
        @WithKlabisMockUser(memberId = OTHER_MEMBER_ID)
        void shouldExposeSelfRemoveGroupMemberAffordanceForMember() throws Exception {
            FreeGroup group = buildGroupWithMember(GROUP_UUID, "Sprint Team", MEMBER_ID, OTHER_MEMBER_ID);
            stubDetail(group);

            mockMvc.perform(
                            get("/api/groups/{id}", GROUP_UUID)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._templates.removeGroupMember.method").value("DELETE"))
                    .andExpect(jsonPath("$._templates.removeGroupMember.target")
                            .value("http://localhost/api/groups/" + GROUP_UUID + "/members/" + OTHER_MEMBER_ID));
        }

        @Test
        @DisplayName("should not expose removeGroupMember on the self link to an owner")
        @WithGroupOwner
        void shouldNotExposeSelfRemoveGroupMemberForOwner() throws Exception {
            FreeGroup group = buildGroupWithMember(GROUP_UUID, "Sprint Team", MEMBER_ID, OTHER_MEMBER_ID);
            stubDetail(group);

            mockMvc.perform(
                            get("/api/groups/{id}", GROUP_UUID)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._templates.removeGroupMember").doesNotExist());
        }

        @Test
        @DisplayName("should pass the member id of the caller to the port as the viewer")
        @WithKlabisMockUser(userId = "eeeeeeee-eeee-eeee-eeee-eeeeeeeeeeee", memberId = MEMBER_ID)
        void shouldPassViewerToPort() throws Exception {
            stubDetail(buildGroup(GROUP_UUID, "Sprint Team", MEMBER_ID));

            mockMvc.perform(get("/api/groups/{id}", GROUP_UUID).accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk());

            verify(groupViews).getGroupDetail(eq(GROUP_ID), eq(new MemberId(UUID.fromString(MEMBER_ID))));
        }

        @Test
        @DisplayName("should pass no viewer to the port for a caller without a member profile")
        @WithKlabisMockUser(userId = "eeeeeeee-eeee-eeee-eeee-eeeeeeeeeeee")
        void shouldPassNullViewerForCallerWithoutProfile() throws Exception {
            stubDetail(buildGroup(GROUP_UUID, "Sprint Team", MEMBER_ID));

            mockMvc.perform(get("/api/groups/{id}", GROUP_UUID).accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk());

            verify(groupViews).getGroupDetail(eq(GROUP_ID), isNull());
        }

        @Test
        @DisplayName("should return 403 when user is neither owner nor member of the group")
        @WithKlabisMockUser(memberId = OTHER_MEMBER_ID)
        void shouldReturn403WhenNotOwnerNorMember() throws Exception {
            when(groupViews.getGroupDetail(any(FreeGroupId.class), any()))
                    .thenThrow(new InsufficientAuthorityException("not allowed"));

            mockMvc.perform(
                            get("/api/groups/{id}", GROUP_UUID)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("should return 403 when user has no member profile")
        @WithKlabisMockUser
        void shouldReturn403WhenNoMemberProfile() throws Exception {
            when(groupViews.getGroupDetail(any(FreeGroupId.class), any()))
                    .thenThrow(new InsufficientAuthorityException("not allowed"));

            mockMvc.perform(
                            get("/api/groups/{id}", GROUP_UUID)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("should return 404 when group not found")
        @WithGroupOwner
        void shouldReturn404WhenGroupNotFound() throws Exception {
            when(groupViews.getGroupDetail(any(FreeGroupId.class), any()))
                    .thenThrow(new GroupNotFoundException("Members", GROUP_ID));

            mockMvc.perform(
                            get("/api/groups/{id}", GROUP_UUID)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isNotFound());
        }

        @Test
        @DisplayName("should return 401 when unauthenticated")
        void shouldReturn401WhenUnauthenticated() throws Exception {
            mockMvc.perform(
                            get("/api/groups/{id}", GROUP_UUID)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("should include cancel affordance on each pending invitation row when acting member is owner")
        @WithGroupOwner
        void shouldIncludeCancelAffordanceOnPendingInvitationsForOwner() throws Exception {
            MemberId owner = new MemberId(UUID.fromString(MEMBER_ID));
            MemberId invitee = new MemberId(UUID.fromString(OTHER_MEMBER_ID));
            com.klabis.groups.freegroup.domain.Invitation invitation = com.klabis.groups.freegroup.domain.Invitation.reconstruct(
                    INVITATION_ID, invitee, owner, InvitationStatus.PENDING, Instant.now(), null, null, null);
            FreeGroup group = FreeGroup.reconstruct(
                    GROUP_ID, "Sprint Team", Set.of(owner), Set.of(), Set.of(invitation), Set.of(), null);
            stubDetail(group);

            mockMvc.perform(
                            get("/api/groups/{id}", GROUP_UUID)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.pendingInvitations[0]._templates.cancelInvitation").exists());
        }

        @Test
        @DisplayName("should NOT include cancel affordance on pending invitations when acting member is not owner")
        @WithKlabisMockUser(memberId = OTHER_MEMBER_ID)
        void shouldNotIncludeCancelAffordanceForNonOwner() throws Exception {
            MemberId owner = new MemberId(UUID.fromString(MEMBER_ID));
            MemberId nonOwner = new MemberId(UUID.fromString(OTHER_MEMBER_ID));
            GroupMembership membership = GroupMembership.of(nonOwner);
            FreeGroup group = FreeGroup.reconstruct(
                    GROUP_ID, "Sprint Team", Set.of(owner), Set.of(membership), Set.of(), Set.of(), null);
            stubDetail(group);

            mockMvc.perform(
                            get("/api/groups/{id}", GROUP_UUID)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.pendingInvitations").isArray())
                    .andExpect(jsonPath("$.pendingInvitations").isEmpty());
        }
    }

    @Nested
    @DisplayName("PATCH /api/groups/{id}")
    class RenameGroupTests {

        @Test
        @DisplayName("should return 204 when owner renames group")
        @WithGroupOwner
        void shouldRenameGroupAndReturn204() throws Exception {
            FreeGroup renamedGroup = buildGroup(GROUP_UUID, "New Name", MEMBER_ID);
            when(membersGroupManagementService.renameGroup(any(FreeGroupId.class), any(String.class)))
                    .thenReturn(renamedGroup);

            mockMvc.perform(
                            patch("/api/groups/{id}", GROUP_UUID)
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("""
                                            {"name": "New Name"}
                                            """)
                    )
                    .andExpect(status().isNoContent());
        }

        @Test
        @DisplayName("should return 403 when acting member is not owner")
        @WithKlabisMockUser(memberId = OTHER_MEMBER_ID)
        void shouldReturn403WhenNotOwner() throws Exception {
            mockMvc.perform(
                            patch("/api/groups/{id}", GROUP_UUID)
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("""
                                            {"name": "New Name"}
                                            """)
                    )
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("should return 400 when name is blank")
        @WithGroupOwner
        void shouldReturn400WhenNameIsBlank() throws Exception {
            mockMvc.perform(
                            patch("/api/groups/{id}", GROUP_UUID)
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("""
                                            {"name": ""}
                                            """)
                    )
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("should return 403 when user has no member profile")
        @WithKlabisMockUser
        void shouldReturn403WhenNoMemberProfile() throws Exception {
            mockMvc.perform(
                            patch("/api/groups/{id}", GROUP_UUID)
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("""
                                            {"name": "New Name"}
                                            """)
                    )
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("should return 404 when group not found")
        @WithGroupOwner
        void shouldReturn404WhenGroupNotFound() throws Exception {
            doThrow(new GroupNotFoundException("Members", GROUP_ID))
                    .when(membersGroupManagementService).renameGroup(any(FreeGroupId.class), any(String.class));

            mockMvc.perform(
                            patch("/api/groups/{id}", GROUP_UUID)
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("""
                                            {"name": "New Name"}
                                            """)
                    )
                    .andExpect(status().isNotFound());
        }
    }

    @Nested
    @DisplayName("DELETE /api/groups/{id}")
    class DeleteGroupTests {

        @Test
        @DisplayName("should return 204 when owner deletes group")
        @WithGroupOwner
        void shouldDeleteGroupAndReturn204() throws Exception {
            mockMvc.perform(
                            delete("/api/groups/{id}", GROUP_UUID)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isNoContent());
        }

        @Test
        @DisplayName("should return 403 when acting member is not owner")
        @WithKlabisMockUser(memberId = OTHER_MEMBER_ID)
        void shouldReturn403WhenNotOwner() throws Exception {
            mockMvc.perform(
                            delete("/api/groups/{id}", GROUP_UUID)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("should return 403 when user has no member profile")
        @WithKlabisMockUser
        void shouldReturn403WhenNoMemberProfile() throws Exception {
            mockMvc.perform(
                            delete("/api/groups/{id}", GROUP_UUID)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("should return 404 when group not found")
        @WithGroupOwner
        void shouldReturn404WhenGroupNotFound() throws Exception {
            doThrow(new GroupNotFoundException("Members", GROUP_ID))
                    .when(membersGroupManagementService).deleteGroup(any(FreeGroupId.class), any());

            mockMvc.perform(
                            delete("/api/groups/{id}", GROUP_UUID)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isNotFound());
        }
    }

    @Nested
    @DisplayName("POST /api/groups/{id}/members (removed endpoint)")
    class AddMemberTests {

        @Test
        @DisplayName("should return 404 — endpoint was removed, membership is invitation-only")
        @WithKlabisMockUser(memberId = MEMBER_ID)
        void shouldReturn404BecauseEndpointWasRemoved() throws Exception {
            mockMvc.perform(
                            post("/api/groups/{id}/members", GROUP_UUID)
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("""
                                            {"memberId": "%s"}
                                            """.formatted(UUID.randomUUID()))
                    )
                    .andExpect(status().isNotFound());
        }
    }

    @Nested
    @DisplayName("DELETE /api/groups/{id}/members/{memberId}")
    class RemoveMemberTests {

        @Test
        @DisplayName("should return 204 when owner removes member")
        @WithKlabisMockUser(memberId = MEMBER_ID)
        void shouldRemoveMemberAndReturn204() throws Exception {
            mockMvc.perform(
                            delete("/api/groups/{id}/members/{memberId}", GROUP_UUID, UUID.fromString(OTHER_MEMBER_ID))
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isNoContent());
        }

        @Test
        @DisplayName("should pass the reason from the optional body to the service")
        @WithGroupOwner
        void shouldPassReasonFromBody() throws Exception {
            MemberId owner = new MemberId(UUID.fromString(MEMBER_ID));

            mockMvc.perform(
                            delete("/api/groups/{id}/members/{memberId}", GROUP_UUID, UUID.fromString(OTHER_MEMBER_ID))
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("""
                                            {"reason": "Neaktivní"}
                                            """)
                    )
                    .andExpect(status().isNoContent());
            verify(membersGroupManagementService).removeMember(GROUP_ID, new MemberId(UUID.fromString(OTHER_MEMBER_ID)),
                    owner, "Neaktivní");
        }

        @Test
        @DisplayName("should return 400 when the reason is longer than 500 characters")
        @WithGroupOwner
        void shouldRejectTooLongReason() throws Exception {
            mockMvc.perform(
                            delete("/api/groups/{id}/members/{memberId}", GROUP_UUID, UUID.fromString(OTHER_MEMBER_ID))
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("{\"reason\": \"" + "x".repeat(501) + "\"}")
                    )
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("should pass the caller through as both the target and the acting member when leaving")
        @WithKlabisMockUser(memberId = OTHER_MEMBER_ID)
        void shouldReturn204WhenMemberLeavesGroup() throws Exception {
            MemberId self = new MemberId(UUID.fromString(OTHER_MEMBER_ID));

            mockMvc.perform(
                            delete("/api/groups/{id}/members/{memberId}", GROUP_UUID, UUID.fromString(OTHER_MEMBER_ID))
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isNoContent());
            verify(membersGroupManagementService).removeMember(GROUP_ID, self, self, null);
        }

        @Test
        @DisplayName("should return 403 when acting member is not owner")
        @WithKlabisMockUser(memberId = OTHER_MEMBER_ID)
        void shouldReturn403WhenNotOwner() throws Exception {
            doThrow(new InsufficientAuthorityException("GROUPS:OWNER"))
                    .when(membersGroupManagementService).removeMember(any(FreeGroupId.class), any(MemberId.class), any(MemberId.class), any());

            mockMvc.perform(
                            delete("/api/groups/{id}/members/{memberId}", GROUP_UUID, UUID.fromString(MEMBER_ID))
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("should return 403 when user has no member profile")
        @WithKlabisMockUser
        void shouldReturn403WhenNoMemberProfile() throws Exception {
            mockMvc.perform(
                            delete("/api/groups/{id}/members/{memberId}", GROUP_UUID, UUID.randomUUID())
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("should return 404 when group not found")
        @WithKlabisMockUser(memberId = MEMBER_ID)
        void shouldReturn404WhenGroupNotFound() throws Exception {
            doThrow(new GroupNotFoundException("Members", GROUP_ID))
                    .when(membersGroupManagementService).removeMember(any(FreeGroupId.class), any(MemberId.class), any(MemberId.class), any());

            mockMvc.perform(
                            delete("/api/groups/{id}/members/{memberId}", GROUP_UUID, UUID.randomUUID())
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isNotFound());
        }
    }

    @Nested
    @DisplayName("POST /api/groups/{id}/owners")
    class AddOwnerTests {

        @Test
        @DisplayName("should return 204 when owner adds another owner")
        @WithGroupOwner
        void shouldReturn204WhenAddingOwner() throws Exception {
            mockMvc.perform(
                            post("/api/groups/{id}/owners", GROUP_UUID)
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("""
                                            {"memberId": "%s"}
                                            """.formatted(OTHER_MEMBER_ID))
                    )
                    .andExpect(status().isNoContent());
        }

        @Test
        @DisplayName("should return 403 when acting member is not owner")
        @WithKlabisMockUser(memberId = OTHER_MEMBER_ID)
        void shouldReturn403WhenNotOwner() throws Exception {
            mockMvc.perform(
                            post("/api/groups/{id}/owners", GROUP_UUID)
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("""
                                            {"memberId": "%s"}
                                            """.formatted(OTHER_MEMBER_ID))
                    )
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("should return 400 when body is missing memberId")
        @WithGroupOwner
        void shouldReturn400WhenMissingMemberId() throws Exception {
            mockMvc.perform(
                            post("/api/groups/{id}/owners", GROUP_UUID)
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("{}")
                    )
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("should return 403 when user has no member profile")
        @WithKlabisMockUser
        void shouldReturn403WhenNoMemberProfile() throws Exception {
            mockMvc.perform(
                            post("/api/groups/{id}/owners", GROUP_UUID)
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("""
                                            {"memberId": "%s"}
                                            """.formatted(OTHER_MEMBER_ID))
                    )
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("should return 409 when promoting a non-member to owner")
        @WithGroupOwner
        void shouldReturn409WhenPromotingNonMemberToOwner() throws Exception {
            MemberId nonMemberId = new MemberId(java.util.UUID.fromString(OTHER_MEMBER_ID));
            doThrow(new CannotPromoteNonMemberToOwnerException(nonMemberId, "Pátečníci"))
                    .when(membersGroupManagementService).addOwner(any(FreeGroupId.class), any(MemberId.class), any());

            mockMvc.perform(
                            post("/api/groups/{id}/owners", GROUP_UUID)
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("""
                                            {"memberId": "%s"}
                                            """.formatted(OTHER_MEMBER_ID))
                    )
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.detail").value(containsString("member must already be in the group")))
                    .andExpect(jsonPath("$.type").value("/errors/cannot-promote-non-member-to-owner"))
                    .andExpect(jsonPath("$.field").value("memberId"))
                    .andExpect(jsonPath("$.groupName").value("Pátečníci"))
                    .andExpect(jsonPath("$.memberName").value("Jan Novák"))
                    .andExpect(noIdentifiersInParameters());
        }

        @Test
        @DisplayName("should return 401 when unauthenticated")
        void shouldReturn401WhenUnauthenticated() throws Exception {
            mockMvc.perform(
                            post("/api/groups/{id}/owners", GROUP_UUID)
                                    .contentType("application/json")
                                    .content("""
                                            {"memberId": "%s"}
                                            """.formatted(OTHER_MEMBER_ID))
                    )
                    .andExpect(status().isUnauthorized());
        }
    }

    @Nested
    @DisplayName("DELETE /api/groups/{id}/owners/{memberId}")
    class RemoveOwnerTests {

        @Test
        @DisplayName("should return 204 and return the owner to the members on behalf of the acting member")
        @WithGroupOwner
        void shouldReturn204WhenReturningOwnerToMembers() throws Exception {
            mockMvc.perform(
                            delete("/api/groups/{id}/owners/{memberId}", GROUP_UUID, UUID.fromString(OTHER_MEMBER_ID))
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isNoContent());

            verify(membersGroupManagementService).returnOwnerToMembers(GROUP_ID,
                    new MemberId(UUID.fromString(OTHER_MEMBER_ID)), new MemberId(UUID.fromString(MEMBER_ID)));
        }

        @ParameterizedTest(name = "{0}")
        @ValueSource(strings = {"the caller's own row", "another owner's row"})
        @DisplayName("should offer the removeGroupOwner template on every owner row when there are more owners")
        @WithGroupOwner
        void shouldOfferTemplateOnEveryOwnerRow(String row) throws Exception {
            MemberId caller = new MemberId(UUID.fromString(MEMBER_ID));
            MemberId other = new MemberId(UUID.fromString(OTHER_MEMBER_ID));
            FreeGroup group = FreeGroup.reconstruct(GROUP_ID, "Sprint Team", Set.of(caller, other), Set.of(),
                    Set.of(), Set.of(), null);
            stubDetail(group);
            String rowOwner = row.startsWith("the caller") ? MEMBER_ID : OTHER_MEMBER_ID;

            mockMvc.perform(get("/api/groups/{id}", GROUP_UUID).accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.owners[?(@.memberId=='%s')]._templates.removeGroupOwner.method"
                            .formatted(rowOwner)).value("DELETE"));
        }

        @Test
        @DisplayName("should not offer the removeGroupOwner template when the group has a single owner")
        @WithGroupOwner
        void shouldNotOfferTemplateForSoleOwner() throws Exception {
            stubDetail(buildGroup(GROUP_UUID, "Sprint Team", MEMBER_ID));

            mockMvc.perform(get("/api/groups/{id}", GROUP_UUID).accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.owners[0]._templates").doesNotExist());
        }

        @Test
        @DisplayName("should return 403 when acting member is not owner")
        @WithKlabisMockUser(memberId = OTHER_MEMBER_ID)
        void shouldReturn403WhenNotOwner() throws Exception {
            mockMvc.perform(
                            delete("/api/groups/{id}/owners/{memberId}", GROUP_UUID, UUID.fromString(OTHER_MEMBER_ID))
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("should return 422 when attempting to remove last owner")
        @WithGroupOwner
        void shouldReturn422WhenRemovingLastOwner() throws Exception {
            MemberId lastOwnerMemberId = new MemberId(UUID.fromString(MEMBER_ID));
            doThrow(new CannotRemoveLastOwnerException(lastOwnerMemberId, "Pátečníci"))
                    .when(membersGroupManagementService)
                    .returnOwnerToMembers(any(FreeGroupId.class), any(MemberId.class), any(MemberId.class));

            mockMvc.perform(
                            delete("/api/groups/{id}/owners/{memberId}", GROUP_UUID, UUID.fromString(MEMBER_ID))
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().is(422))
                    .andExpect(jsonPath("$.type").value("/errors/cannot-remove-last-owner"))
                    .andExpect(jsonPath("$.groupName").value("Pátečníci"))
                    .andExpect(jsonPath("$.memberName").value("Jan Novák"))
                    .andExpect(noIdentifiersInParameters());
        }

        @Test
        @DisplayName("should return 401 when unauthenticated")
        void shouldReturn401WhenUnauthenticated() throws Exception {
            mockMvc.perform(
                            delete("/api/groups/{id}/owners/{memberId}", GROUP_UUID, UUID.randomUUID())
                    )
                    .andExpect(status().isUnauthorized());
        }
    }

    @Nested
    @DisplayName("POST /api/groups/{id}/invitations")
    class InviteMemberTests {

        @Test
        @DisplayName("should return 204 when a member holding GROUPS_INVITATIONS invites")
        @WithGroupInviter
        void shouldLetMemberHoldingInvitationsInvite() throws Exception {
            mockMvc.perform(
                            post("/api/groups/{id}/invitations", GROUP_UUID)
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("""
                                            {"memberIds": ["%s"]}
                                            """.formatted(MEMBER_ID))
                    )
                    .andExpect(status().isNoContent());
        }

        @Test
        @DisplayName("should return 403 when a member without GROUPS_INVITATIONS invites")
        @WithKlabisMockUser(memberId = OTHER_MEMBER_ID)
        void shouldRefuseMemberWithoutInvitations() throws Exception {
            mockMvc.perform(
                            post("/api/groups/{id}/invitations", GROUP_UUID)
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("""
                                            {"memberIds": ["%s"]}
                                            """.formatted(MEMBER_ID))
                    )
                    .andExpect(status().isForbidden());

            verifyNoInteractions(membersGroupManagementService);
        }

        @Test
        @DisplayName("should return 204 when owner invites a member")
        @WithGroupOwner
        void shouldInviteMemberAndReturn204() throws Exception {
            mockMvc.perform(
                            post("/api/groups/{id}/invitations", GROUP_UUID)
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("""
                                            {"memberIds": ["%s"]}
                                            """.formatted(OTHER_MEMBER_ID))
                    )
                    .andExpect(status().isNoContent());
        }

        @Test
        @DisplayName("should pass all invited members to the service")
        @WithGroupOwner
        void shouldInviteSeveralMembers() throws Exception {
            mockMvc.perform(
                            post("/api/groups/{id}/invitations", GROUP_UUID)
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("""
                                            {"memberIds": ["%s", "%s"]}
                                            """.formatted(OTHER_MEMBER_ID, MEMBER_ID))
                    )
                    .andExpect(status().isNoContent());

            verify(membersGroupManagementService).inviteMembers(any(FreeGroupId.class), any(MemberId.class),
                    eq(Set.of(new MemberId(UUID.fromString(OTHER_MEMBER_ID)), new MemberId(UUID.fromString(MEMBER_ID)))));
        }

        @Test
        @DisplayName("should return 400 when no member is selected")
        @WithGroupOwner
        void shouldRejectEmptyMemberIds() throws Exception {
            mockMvc.perform(
                            post("/api/groups/{id}/invitations", GROUP_UUID)
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("""
                                            {"memberIds": []}
                                            """)
                    )
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("should bind an invitation of an existing member to the member field")
        @WithGroupOwner
        void shouldBindInviteOfExistingMemberToMemberField() throws Exception {
            doThrow(new CannotInviteExistingMemberException(new MemberId(UUID.fromString(OTHER_MEMBER_ID)), "Pátečníci"))
                    .when(membersGroupManagementService).inviteMembers(any(FreeGroupId.class), any(MemberId.class), anySet());

            mockMvc.perform(
                            post("/api/groups/{id}/invitations", GROUP_UUID)
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("""
                                            {"memberIds": ["%s"]}
                                            """.formatted(OTHER_MEMBER_ID))
                    )
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.type").value("/errors/cannot-invite-existing-member"))
                    .andExpect(jsonPath("$.field").value("memberIds"))
                    .andExpect(jsonPath("$.groupName").value("Pátečníci"))
                    .andExpect(jsonPath("$.memberName").value("Jan Novák"))
                    .andExpect(noIdentifiersInParameters());
        }

        @Test
        @DisplayName("should bind a duplicate pending invitation to the member field")
        @WithGroupOwner
        void shouldBindDuplicateInvitationToMemberField() throws Exception {
            doThrow(new DuplicatePendingInvitationException(new MemberId(UUID.fromString(OTHER_MEMBER_ID)), "Pátečníci"))
                    .when(membersGroupManagementService).inviteMembers(any(FreeGroupId.class), any(MemberId.class), anySet());

            mockMvc.perform(
                            post("/api/groups/{id}/invitations", GROUP_UUID)
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("""
                                            {"memberIds": ["%s"]}
                                            """.formatted(OTHER_MEMBER_ID))
                    )
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.type").value("/errors/duplicate-pending-invitation"))
                    .andExpect(jsonPath("$.field").value("memberIds"))
                    .andExpect(jsonPath("$.memberName").value("Jan Novák"));
        }

        @Test
        @DisplayName("should return 403 when the service refuses the acting member")
        @WithKlabisMockUser(memberId = OTHER_MEMBER_ID)
        void shouldReturn403WhenNotAllowedToInvite() throws Exception {
            doThrow(new InsufficientAuthorityException("Not allowed to invite"))
                    .when(membersGroupManagementService).inviteMembers(any(FreeGroupId.class), any(MemberId.class), anySet());

            mockMvc.perform(
                            post("/api/groups/{id}/invitations", GROUP_UUID)
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("""
                                            {"memberIds": ["%s"]}
                                            """.formatted(OTHER_MEMBER_ID))
                    )
                    .andExpect(status().isForbidden());
        }

    @Test
        @DisplayName("should return 400 when memberId is missing")
        @WithGroupOwner
        void shouldReturn400WhenMemberIdIsNull() throws Exception {
            mockMvc.perform(
                            post("/api/groups/{id}/invitations", GROUP_UUID)
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("{}")
                    )
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("should return 403 when user has no member profile")
        @WithKlabisMockUser
        void shouldReturn403WhenNoMemberProfile() throws Exception {
            mockMvc.perform(
                            post("/api/groups/{id}/invitations", GROUP_UUID)
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("""
                                            {"memberIds": ["%s"]}
                                            """.formatted(OTHER_MEMBER_ID))
                    )
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("should return 401 when unauthenticated")
        void shouldReturn401WhenUnauthenticated() throws Exception {
            mockMvc.perform(
                            post("/api/groups/{id}/invitations", GROUP_UUID)
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("""
                                            {"memberIds": ["%s"]}
                                            """.formatted(OTHER_MEMBER_ID))
                    )
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("should return 404 when group not found")
        @WithGroupOwner
        void shouldReturn404WhenGroupNotFound() throws Exception {
            doThrow(new GroupNotFoundException("Members", GROUP_ID))
                    .when(membersGroupManagementService).inviteMembers(any(FreeGroupId.class), any(MemberId.class), anySet());

            mockMvc.perform(
                            post("/api/groups/{id}/invitations", GROUP_UUID)
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("""
                                            {"memberIds": ["%s"]}
                                            """.formatted(OTHER_MEMBER_ID))
                    )
                    .andExpect(status().isNotFound());
        }
    }

    @Nested
    @DisplayName("POST /api/groups/{id}/invitations/{invitationId}/accept")
    class AcceptInvitationTests {

        @Test
        @DisplayName("should return 204 when invited member accepts invitation")
        @WithKlabisMockUser(memberId = OTHER_MEMBER_ID)
        void shouldAcceptInvitationAndReturn204() throws Exception {
            mockMvc.perform(
                            post("/api/groups/{id}/invitations/{invitationId}/accept",
                                    GROUP_UUID, INVITATION_UUID)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isNoContent());
        }

        @Test
        @DisplayName("should return 400 when non-invited member tries to accept")
        @WithKlabisMockUser(memberId = MEMBER_ID)
        void shouldReturn400WhenNonInvitedMemberAccepts() throws Exception {
            MemberId notInvited = new MemberId(UUID.fromString(MEMBER_ID));
            doThrow(new NotInvitedMemberException(notInvited, INVITATION_ID, "Pátečníci"))
                    .when(membersGroupManagementService).acceptInvitation(any(), any(), eq(notInvited));

            mockMvc.perform(
                            post("/api/groups/{id}/invitations/{invitationId}/accept",
                                    GROUP_UUID, INVITATION_UUID)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.type").value("/errors/not-invited-member"))
                    .andExpect(jsonPath("$.groupName").value("Pátečníci"))
                    .andExpect(noIdentifiersInParameters());
        }

        @Test
        @DisplayName("should return 404 when the invitation does not exist")
        @WithKlabisMockUser(memberId = MEMBER_ID)
        void shouldReturn404WhenInvitationMissing() throws Exception {
            doThrow(new InvitationNotFoundException(INVITATION_ID))
                    .when(membersGroupManagementService).acceptInvitation(any(), any(), any());

            mockMvc.perform(
                            post("/api/groups/{id}/invitations/{invitationId}/accept",
                                    GROUP_UUID, INVITATION_UUID)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.type").value("/errors/invitation-not-found"))
                    .andExpect(noIdentifiersInParameters());
        }

        @Test
        @DisplayName("should return 403 when user has no member profile")
        @WithKlabisMockUser
        void shouldReturn403WhenNoMemberProfile() throws Exception {
            mockMvc.perform(
                            post("/api/groups/{id}/invitations/{invitationId}/accept",
                                    GROUP_UUID, INVITATION_UUID)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("should return 401 when unauthenticated")
        void shouldReturn401WhenUnauthenticated() throws Exception {
            mockMvc.perform(
                            post("/api/groups/{id}/invitations/{invitationId}/accept",
                                    GROUP_UUID, INVITATION_UUID)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isUnauthorized());
        }
    }

    @Nested
    @DisplayName("POST /api/groups/{id}/invitations/{invitationId}/reject")
    class RejectInvitationTests {

        @Test
        @DisplayName("should return 204 when invited member rejects invitation")
        @WithKlabisMockUser(memberId = OTHER_MEMBER_ID)
        void shouldRejectInvitationAndReturn204() throws Exception {
            mockMvc.perform(
                            post("/api/groups/{id}/invitations/{invitationId}/reject",
                                    GROUP_UUID, INVITATION_UUID)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isNoContent());
        }

        @Test
        @DisplayName("should pass no reason when rejecting without a body")
        @WithKlabisMockUser(memberId = OTHER_MEMBER_ID)
        void shouldRejectWithoutReason() throws Exception {
            mockMvc.perform(
                            post("/api/groups/{id}/invitations/{invitationId}/reject",
                                    GROUP_UUID, INVITATION_UUID)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isNoContent());

            verify(membersGroupManagementService).rejectInvitation(GROUP_ID, INVITATION_ID,
                    new MemberId(UUID.fromString(OTHER_MEMBER_ID)), null);
        }

        @Test
        @DisplayName("should pass the reason when rejecting with a body")
        @WithKlabisMockUser(memberId = OTHER_MEMBER_ID)
        void shouldRejectWithReason() throws Exception {
            mockMvc.perform(
                            post("/api/groups/{id}/invitations/{invitationId}/reject",
                                    GROUP_UUID, INVITATION_UUID)
                                    .contentType("application/json")
                                    .content("{\"reason\": \"Nemám čas\"}")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isNoContent());

            verify(membersGroupManagementService).rejectInvitation(GROUP_ID, INVITATION_ID,
                    new MemberId(UUID.fromString(OTHER_MEMBER_ID)), "Nemám čas");
        }

        @Test
        @DisplayName("should return 400 when non-invited member tries to reject")
        @WithKlabisMockUser(memberId = MEMBER_ID)
        void shouldReturn400WhenNonInvitedMemberRejects() throws Exception {
            MemberId notInvited = new MemberId(UUID.fromString(MEMBER_ID));
            doThrow(new NotInvitedMemberException(notInvited, INVITATION_ID, "Pátečníci"))
                    .when(membersGroupManagementService).rejectInvitation(any(), any(), eq(notInvited), any());

            mockMvc.perform(
                            post("/api/groups/{id}/invitations/{invitationId}/reject",
                                    GROUP_UUID, INVITATION_UUID)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("should return 403 when user has no member profile")
        @WithKlabisMockUser
        void shouldReturn403WhenNoMemberProfile() throws Exception {
            mockMvc.perform(
                            post("/api/groups/{id}/invitations/{invitationId}/reject",
                                    GROUP_UUID, INVITATION_UUID)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("should return 401 when unauthenticated")
        void shouldReturn401WhenUnauthenticated() throws Exception {
            mockMvc.perform(
                            post("/api/groups/{id}/invitations/{invitationId}/reject",
                                    GROUP_UUID, INVITATION_UUID)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isUnauthorized());
        }
    }

    @Nested
    @DisplayName("DELETE /api/groups/{id}/invitations/{invitationId}")
    class CancelInvitationTests {

        @Test
        @DisplayName("should return 204 when owner cancels invitation without reason body")
        @WithGroupOwner
        void shouldCancelInvitationWithoutReasonAndReturn204() throws Exception {
            mockMvc.perform(
                            delete("/api/groups/{id}/invitations/{invitationId}", GROUP_UUID, INVITATION_UUID)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isNoContent());

            verify(membersGroupManagementService).cancelInvitation(GROUP_ID, INVITATION_ID,
                    new MemberId(UUID.fromString(MEMBER_ID)), null);
        }

        @Test
        @DisplayName("should return 204 when owner cancels invitation with reason body")
        @WithGroupOwner
        void shouldCancelInvitationWithReasonAndReturn204() throws Exception {
            mockMvc.perform(
                            delete("/api/groups/{id}/invitations/{invitationId}", GROUP_UUID, INVITATION_UUID)
                                    .contentType("application/json")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                    .content("""
                                            {"reason": "No longer needed"}
                                            """)
                    )
                    .andExpect(status().isNoContent());
        }

        @Test
        @DisplayName("should return 409 when invitation is not in PENDING state")
        @WithGroupOwner
        void shouldReturn409WhenInvitationNotCancellable() throws Exception {
            doThrow(new InvitationNotCancellableException(INVITATION_ID, InvitationStatus.ACCEPTED))
                    .when(membersGroupManagementService).cancelInvitation(
                            any(FreeGroupId.class), any(InvitationId.class), any(MemberId.class), isNull());

            mockMvc.perform(
                            delete("/api/groups/{id}/invitations/{invitationId}", GROUP_UUID, INVITATION_UUID)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.type").value("/errors/invitation-not-cancellable"))
                    .andExpect(jsonPath("$.invitationStatus").value("ACCEPTED"));
        }

        @Test
        @DisplayName("should return 204 when a member holding GROUPS_INVITATIONS cancels")
        @WithGroupInviter
        void shouldLetMemberHoldingInvitationsCancel() throws Exception {
            mockMvc.perform(
                            delete("/api/groups/{id}/invitations/{invitationId}", GROUP_UUID, INVITATION_UUID)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isNoContent());

            verify(membersGroupManagementService).cancelInvitation(GROUP_ID, INVITATION_ID,
                    new MemberId(UUID.fromString(OTHER_MEMBER_ID)), null);
        }

        @Test
        @DisplayName("should return 403 when caller holds no GROUPS_INVITATIONS")
        @WithKlabisMockUser(memberId = OTHER_MEMBER_ID)
        void shouldReturn403WhenCallerIsNotOwner() throws Exception {
            mockMvc.perform(
                            delete("/api/groups/{id}/invitations/{invitationId}", GROUP_UUID, INVITATION_UUID)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("should return 403 when user has no member profile")
        @WithKlabisMockUser
        void shouldReturn403WhenNoMemberProfile() throws Exception {
            mockMvc.perform(
                            delete("/api/groups/{id}/invitations/{invitationId}", GROUP_UUID, INVITATION_UUID)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("should return 401 when unauthenticated")
        void shouldReturn401WhenUnauthenticated() throws Exception {
            mockMvc.perform(
                            delete("/api/groups/{id}/invitations/{invitationId}", GROUP_UUID, INVITATION_UUID)
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isUnauthorized());
        }
    }

    @Nested
    @DisplayName("GET /api/invitations/pending")
    class GetPendingInvitationsTests {

        @Test
        @DisplayName("should return 200 with list of pending invitations")
        @WithKlabisMockUser(memberId = OTHER_MEMBER_ID)
        void shouldReturnPendingInvitations() throws Exception {
            MemberId owner = new MemberId(UUID.fromString(MEMBER_ID));
            MemberId invitedMember = new MemberId(UUID.fromString(OTHER_MEMBER_ID));
            com.klabis.groups.freegroup.domain.Invitation invitation = com.klabis.groups.freegroup.domain.Invitation.reconstruct(
                    INVITATION_ID, invitedMember, owner, InvitationStatus.PENDING, Instant.now(), null, null, null);
            PendingInvitationView view = new PendingInvitationView(GROUP_ID, "Trail Runners", invitation, Set.of(), Set.of());
            when(membersGroupManagementService.getPendingInvitationsForMember(any(MemberId.class)))
                    .thenReturn(List.of(view));

            mockMvc.perform(
                            get("/api/invitations/pending")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._embedded.pendingInvitationResponseList").isArray());
        }

        @Test
        @DisplayName("should show the names of the inviter and of the group owners")
        @WithKlabisMockUser(memberId = OTHER_MEMBER_ID)
        void shouldShowInviterAndOwnerNames() throws Exception {
            MemberId inviter = new MemberId(UUID.fromString(MEMBER_ID));
            MemberId otherOwner = new MemberId(UUID.randomUUID());
            MemberId invitedMember = new MemberId(UUID.fromString(OTHER_MEMBER_ID));
            Invitation invitation = Invitation.reconstruct(
                    INVITATION_ID, invitedMember, inviter, InvitationStatus.PENDING, Instant.now(), null, null, null);
            when(membersGroupManagementService.getPendingInvitationsForMember(any(MemberId.class)))
                    .thenReturn(List.of(new PendingInvitationView(GROUP_ID, "Trail Runners", invitation, Set.of(),
                            new java.util.LinkedHashSet<>(List.of(inviter, otherOwner)))));
            when(members.findByIds(anyCollection())).thenReturn(Map.of(
                    inviter, memberDto(inviter, "Olga", "Ownerová"),
                    otherOwner, memberDto(otherOwner, "Karel", "Druhý")));

            mockMvc.perform(get("/api/invitations/pending").accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._embedded.pendingInvitationResponseList[0].invitedByName")
                            .value("Olga Ownerová"))
                    .andExpect(jsonPath("$._embedded.pendingInvitationResponseList[0].owners",
                            org.hamcrest.Matchers.containsInAnyOrder("Olga Ownerová", "Karel Druhý")));
        }

        @Test
        @DisplayName("should show what the owners of the group will hold over the invited member")
        @WithKlabisMockUser(memberId = OTHER_MEMBER_ID)
        void shouldShowDelegatedAuthoritiesOnInvitation() throws Exception {
            MemberId owner = new MemberId(UUID.fromString(MEMBER_ID));
            MemberId invitedMember = new MemberId(UUID.fromString(OTHER_MEMBER_ID));
            Invitation invitation = Invitation.reconstruct(
                    INVITATION_ID, invitedMember, owner, InvitationStatus.PENDING, Instant.now(), null, null, null);
            when(membersGroupManagementService.getPendingInvitationsForMember(any(MemberId.class)))
                    .thenReturn(List.of(
                            new PendingInvitationView(GROUP_ID, "Trail Runners", invitation,
                                    Set.of(Authority.MEMBERS_EDIT_PROFILE), Set.of()),
                            new PendingInvitationView(new FreeGroupId(UUID.randomUUID()), "Plain Group", invitation,
                                    Set.of(), Set.of())));

            mockMvc.perform(get("/api/invitations/pending").accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._embedded.pendingInvitationResponseList[0].delegatedAuthorities[0]")
                            .value("MEMBERS:EDIT_PROFILE"))
                    .andExpect(jsonPath("$._embedded.pendingInvitationResponseList[1].delegatedAuthorities.length()")
                            .value(0));
        }

        @Test
        @DisplayName("should return 200 with empty list when no pending invitations")
        @WithKlabisMockUser(memberId = MEMBER_ID)
        void shouldReturnEmptyListWhenNoPendingInvitations() throws Exception {
            when(membersGroupManagementService.getPendingInvitationsForMember(any(MemberId.class)))
                    .thenReturn(List.of());

            mockMvc.perform(
                            get("/api/invitations/pending")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isOk());
        }

        @Test
        @DisplayName("should return 403 when user has no member profile")
        @WithKlabisMockUser
        void shouldReturn403WhenNoMemberProfile() throws Exception {
            mockMvc.perform(
                            get("/api/invitations/pending")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("should return 401 when unauthenticated")
        void shouldReturn401WhenUnauthenticated() throws Exception {
            mockMvc.perform(
                            get("/api/invitations/pending")
                                    .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                    )
                    .andExpect(status().isUnauthorized());
        }
    }

    @Nested
    @DisplayName("GET /api/groups/{id}/invitation-candidates")
    class InvitationCandidatesTests {

        private static final String PATH = "/api/groups/{id}/invitation-candidates";

        private void stubCandidates() {
            when(groupViews.listInvitationCandidates(GROUP_ID)).thenReturn(List.of(
                    new Members.MemberOption(new MemberId(UUID.fromString(OTHER_MEMBER_ID)), "Jan Novák (ZBM0001)")));
        }

        private void expectCandidates() throws Exception {
            stubCandidates();

            mockMvc.perform(get(PATH, GROUP_UUID).accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.length()").value(1))
                    .andExpect(jsonPath("$[0].value").value(OTHER_MEMBER_ID))
                    .andExpect(jsonPath("$[0].prompt").value("Jan Novák (ZBM0001)"));
        }

        @Test
        @DisplayName("returns the candidates to an owner")
        @WithGroupOwner
        void returnsCandidatesToOwner() throws Exception {
            expectCandidates();
        }

        @Test
        @DisplayName("returns the candidates to a member who may invite")
        @WithGroupInviter
        void returnsCandidatesToDelegatedInviter() throws Exception {
            expectCandidates();
        }

        @Test
        @DisplayName("returns 403 without GROUPS:INVITATIONS over the group")
        @WithKlabisMockUser(memberId = OTHER_MEMBER_ID)
        void forbiddenWithoutInvitations() throws Exception {
            mockMvc.perform(get(PATH, GROUP_UUID).accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isForbidden());

            verifyNoInteractions(groupViews);
        }

        @Test
        @DisplayName("returns 404 for an unknown group once authorization succeeds")
        @WithGroupOwner
        void notFoundForUnknownGroup() throws Exception {
            when(groupViews.listInvitationCandidates(GROUP_ID))
                    .thenThrow(new GroupNotFoundException("Members", GROUP_ID));

            mockMvc.perform(get(PATH, GROUP_UUID).accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isNotFound());
        }
    }

    @Nested
    @DisplayName("Removal, leave and cancellation templates")
    class ReasonTemplates {

        private static final String REASON = ".properties[?(@.name=='reason')]";

        private FreeGroup groupWithMemberAndInvitation() {
            MemberId owner = new MemberId(UUID.fromString(MEMBER_ID));
            MemberId member = new MemberId(UUID.fromString(OTHER_MEMBER_ID));
            Invitation invitation = Invitation.reconstruct(INVITATION_ID, new MemberId(UUID.randomUUID()), owner,
                    InvitationStatus.PENDING, Instant.now(), null, null, null);
            return FreeGroup.reconstruct(GROUP_ID, "Sprint Team", Set.of(owner),
                    Set.of(GroupMembership.of(member)), Set.of(invitation), Set.of(), null);
        }

        private ResultActions getDetail() throws Exception {
            stubDetail(groupWithMemberAndInvitation());
            return mockMvc.perform(get("/api/groups/{id}", GROUP_UUID).accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk());
        }

        private void expectOptionalReason(ResultActions result, String template) throws Exception {
            result.andExpect(jsonPath(template + ".method").value("DELETE"))
                    .andExpect(jsonPath(template + REASON + ".type").value("textarea"))
                    .andExpect(jsonPath(template + REASON + "[?(@.required==true)]").isEmpty());
        }

        @Test
        @DisplayName("removeGroupMember on a member row offers an optional reason")
        @WithGroupOwner
        void removeMemberOffersReason() throws Exception {
            expectOptionalReason(getDetail(), "$.members[0]._templates.removeGroupMember");
        }

        @Test
        @DisplayName("removeGroupMember on the self link (leave) offers an optional reason")
        @WithKlabisMockUser(memberId = OTHER_MEMBER_ID)
        void leaveOffersReason() throws Exception {
            expectOptionalReason(getDetail(), "$._templates.removeGroupMember");
        }

        @Test
        @DisplayName("cancelInvitation on an invitation row offers an optional reason")
        @WithGroupOwner
        void cancelInvitationOffersReason() throws Exception {
            expectOptionalReason(getDetail(), "$.pendingInvitations[0]._templates.cancelInvitation");
        }
    }

    @Nested
    @DisplayName("MEMBERS:MANAGE holder who is not a group owner and has no member profile")
    class ManagerTests {

        @Test
        @DisplayName("should read the group and see only addGroupOwner and deleteGroup templates, without pending invitations")
        @WithKlabisMockUser(authorities = {Authority.MEMBERS_MANAGE})
        void shouldReadGroupWithOnlyManagerTemplates() throws Exception {
            FreeGroup group = buildGroup(GROUP_UUID, "Sprint Team", MEMBER_ID);
            group.invite(new MemberId(UUID.fromString(MEMBER_ID)), Set.of(new MemberId(UUID.fromString(OTHER_MEMBER_ID))));
            stubDetail(group);

            mockMvc.perform(get("/api/groups/{id}", GROUP_UUID).accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._templates.addGroupOwner").exists())
                    .andExpect(jsonPath("$._templates.deleteGroup").exists())
                    .andExpect(jsonPath("$._templates.updateGroup").doesNotExist())
                    .andExpect(jsonPath("$._templates.inviteMember").doesNotExist())
                    .andExpect(jsonPath("$.pendingInvitations").isEmpty());
        }

        @Test
        @DisplayName("should add an owner")
        @WithKlabisMockUser(authorities = {Authority.MEMBERS_MANAGE})
        void shouldAddOwner() throws Exception {
            mockMvc.perform(post("/api/groups/{id}/owners", GROUP_UUID)
                            .contentType("application/json")
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                            .content("{\"memberId\": \"%s\"}".formatted(OTHER_MEMBER_ID)))
                    .andExpect(status().isNoContent());

            verify(membersGroupManagementService).addOwner(GROUP_ID,
                    new MemberId(UUID.fromString(OTHER_MEMBER_ID)), null);
        }

        @Test
        @DisplayName("should delete the group")
        @WithKlabisMockUser(authorities = {Authority.MEMBERS_MANAGE})
        void shouldDeleteGroup() throws Exception {
            mockMvc.perform(delete("/api/groups/{id}", GROUP_UUID).accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isNoContent());

            verify(membersGroupManagementService).deleteGroup(GROUP_ID, null);
        }

        @Test
        @DisplayName("should be rejected when renaming, inviting, removing an owner or cancelling an invitation")
        @WithKlabisMockUser(authorities = {Authority.MEMBERS_MANAGE})
        void shouldBeForbiddenOnOwnerOnlyOperations() throws Exception {
            mockMvc.perform(patch("/api/groups/{id}", GROUP_UUID).contentType("application/json")
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE).content("{\"name\": \"X\"}"))
                    .andExpect(status().isForbidden());
            mockMvc.perform(post("/api/groups/{id}/invitations", GROUP_UUID).contentType("application/json")
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                            .content("{\"memberIds\": [\"%s\"]}".formatted(OTHER_MEMBER_ID)))
                    .andExpect(status().isForbidden());
            mockMvc.perform(delete("/api/groups/{id}/owners/{memberId}", GROUP_UUID, UUID.fromString(MEMBER_ID))
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isForbidden());
            mockMvc.perform(delete("/api/groups/{id}/invitations/{invitationId}", GROUP_UUID, INVITATION_UUID)
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("should get 409 when promoting a non-member")
        @WithKlabisMockUser(authorities = {Authority.MEMBERS_MANAGE})
        void shouldRejectPromotionOfNonMember() throws Exception {
            doThrow(new CannotPromoteNonMemberToOwnerException(new MemberId(UUID.fromString(OTHER_MEMBER_ID)), "Pátečníci"))
                    .when(membersGroupManagementService).addOwner(any(FreeGroupId.class), any(MemberId.class), any());

            mockMvc.perform(post("/api/groups/{id}/owners", GROUP_UUID).contentType("application/json")
                            .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                            .content("{\"memberId\": \"%s\"}".formatted(OTHER_MEMBER_ID)))
                    .andExpect(status().isConflict());
        }
    }
}
