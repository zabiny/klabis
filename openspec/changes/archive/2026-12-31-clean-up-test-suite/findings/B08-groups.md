# B08: groups

Line numbers are those of the reviewed version and may drift; the method name decides.

## B08-P1

- **test:** - backend/src/test/java/com/klabis/groups/freegroup/FreeGroupAuthorizationIntegrationTest.java#delegatedInviterDoesNotSeeOwnersInvitee (:168) - backend/src/test/java/com/klabis/groups/freegroup/FreeGroupAuthorizationIntegrationTest.java#ownerOnly (:195) - backend/src/test/java/com/klabis/groups/freegroup/FreeGroupAuthorizationIntegrationTest.java#ownerOnly (:208) - backend/src/test/java/com/klabis/groups/freegroup/FreeGroupAuthorizationIntegrationTest.java#ownerOnly (:221) - backend/src/test/java/com/klabis/groups/freegroup/FreeGroupAuthorizationIntegrationTest.java#ownerOnly (:237) - backend/src/test/java/com/klabis/groups/freegroup/FreeGroupAuthorizationIntegrationTest.java#memberRejected (:247) - backend/src/test/java/com/klabis/groups/freegroup/FreeGroupAuthorizationIntegrationTest.java#ownerAllowedOutsiderRejected (:260) - backend/src/test/java/com/klabis/groups/freegroup/FreeGroupAuthorizationIntegrationTest.java#memberRejected (:269) - backend/src/test/java/com/klabis/groups/freegroup/FreeGroupAuthorizationIntegrationTest.java#ownerOnly (:281) - backend/src/test/java/com/klabis/groups/freegroup/FreeGroupAuthorizationIntegrationTest.java#ownerOrSelf (:297) - backend/src/test/java/com/klabis/groups/freegroup/FreeGroupAuthorizationIntegrationTest.java#ownerAndMemberOnly (:317) - backend/src/test/java/com/klabis/groups/freegroup/FreeGroupAuthorizationIntegrationTest.java#ownerTemplates (:325) - backend/src/test/java/com/klabis/groups/freegroup/FreeGroupAuthorizationIntegrationTest.java#memberTemplates (:336) - backend/src/test/java/com/klabis/groups/freegroup/FreeGroupAuthorizationIntegrationTest.java#pendingInvitations (:347)
- **asserts:** Which of owner / member / outsider may call each free group endpoint and which templates and invitations they see.
- **problem:** @SpringBootTest (14 tests, 4 to 5 real member registrations each) repeating the role matrix that unit tests already assert. Current: integration; target: none (already covered below).
- **target:** backend/src/test/java/com/klabis/groups/freegroup/infrastructure/restapi/FreeGroupControllerTest.java, backend/src/test/java/com/klabis/groups/freegroup/application/FreeGroupViewServiceTest.java, backend/src/test/java/com/klabis/groups/freegroup/application/FreeGroupManagementServiceTest.java, backend/src/test/java/com/klabis/groups/freegroup/infrastructure/FreeGroupRelationshipSourceTest.java
- **action:** remove (duplicate of: FreeGroupControllerTest RenameGroupTests/DeleteGroupTests/AddOwnerTests/RemoveOwnerTests 204 + shouldReturn403WhenNotOwner, shouldInviteMemberAndReturn204, shouldRefuseMemberWithoutInvitations, shouldCancelInvitationWithoutReasonAndReturn204, shouldReturn403WhenCallerIsNotOwner, shouldReturnOwnerAffordancesForGroupOwner, shouldNotReturnOwnerAffordancesForNonOwnerMember, shouldExposeSelfRemoveGroupMemberAffordanceForMember, shouldNotExposeSelfRemoveGroupMemberForOwner, shouldNotShowPendingInvitationsToMemberWithoutInvitations; FreeGroupViewServiceTest#ownerSeesGroup/memberSeesGroup/outsiderIsRefused/leavesOutNonInvitable; FreeGroupManagementServiceTest#shouldRemoveMemberAndSave/shouldLetMemberRemoveThemselves/shouldThrowWhenNotOwner; FreeGroupRelationshipSourceTest#shouldGrantGroupOwnershipOverOwnedGroupsOnly/shouldNotGrantGroupOwnershipToMembersAndInvitees/shouldNotGrantInvitationsToNonMembers). The real-token owner grant stays wired by SuspensionResolvedByFreeGroupOwnershipIntegrationTest and GroupDelegationIntegrationTest#memberInvitesWhenDelegated.
- **why:** Access is decided by the controller authorization annotations (slice), backend/src/main/java/com/klabis/groups/freegroup/application/FreeGroupManagementService.java removeMember (self or GROUPS_OWNER), FreeGroupViewService and FreeGroupRelationshipSource, each run for real by the listed tests. testing-guide: security and HAL affordances belong to unit level.

## B08-P2

- **test:** - backend/src/test/java/com/klabis/groups/freegroup/GroupDelegationIntegrationTest.java#ownerCannotEditOutsider (:186) - backend/src/test/java/com/klabis/groups/freegroup/GroupDelegationIntegrationTest.java#memberCannotEditOtherMember (:198) - backend/src/test/java/com/klabis/groups/freegroup/GroupDelegationIntegrationTest.java#ownerOfPlainGroupCannotEditMember (:209) - backend/src/test/java/com/klabis/groups/freegroup/GroupDelegationIntegrationTest.java#formerOwnerLosesPermission (:232)
- **asserts:** No edit grant over non-members, for plain members, for a group delegating nothing, or after ownership is given up.
- **problem:** Permission matrix in a @SpringBootTest (integration is happy path only). Current: integration; target: relationship source unit test (already there).
- **target:** backend/src/test/java/com/klabis/groups/freegroup/infrastructure/FreeGroupRelationshipSourceTest.java
- **action:** remove (duplicate of FreeGroupRelationshipSourceTest#shouldGrantOwnerOverEachMember, #shouldNotGrantMembers, #shouldGrantNothingWhenNothingDelegated, #shouldGrantNothingToRemovedOwner; "no grant => no updateMember template / 403" is covered by backend/src/test/java/com/klabis/members/infrastructure/restapi/GuardianEditsMinorApiTest.java:132 and :151). Keep ownerEditsMember (named as keeper by slim-members-test-suite task 3.1) and ownerLosesPermissionWhenMemberLeaves as the one revocation journey.
- **why:** Grants are computed only by backend/src/main/java/com/klabis/groups/freegroup/infrastructure/FreeGroupRelationshipSource.java grantsOf + common/authorization/DelegatedGrants.java.

## B08-P3

- **test:** - backend/src/test/java/com/klabis/groups/freegroup/GroupDelegationIntegrationTest.java#memberCannotInviteWithoutDelegation (:346) - backend/src/test/java/com/klabis/groups/freegroup/GroupDelegationIntegrationTest.java#memberCancelsOwnInvitation (:357) - backend/src/test/java/com/klabis/groups/freegroup/GroupDelegationIntegrationTest.java#founderCreatesDelegatingGroupThroughApi (:244)
- **asserts:** Invite refusal without delegation, a member seeing/cancelling only own invitations, and delegated authorities chosen at creation shown in the detail.
- **problem:** Assertions stay inside groups.freegroup but run in a @SpringBootTest. Current: integration; target: unit (already there).
- **target:** backend/src/test/java/com/klabis/groups/freegroup/infrastructure/restapi/FreeGroupControllerTest.java, backend/src/test/java/com/klabis/groups/freegroup/application/FreeGroupViewServiceTest.java, backend/src/test/java/com/klabis/groups/freegroup/infrastructure/FreeGroupRelationshipSourceTest.java
- **action:** remove (duplicate of FreeGroupControllerTest#shouldRefuseMemberWithoutInvitations, #shouldNotOfferInviteMemberToMemberWithoutInvitations, #shouldListOnlyOwnPendingInvitationsToMember, #shouldLetMemberHoldingInvitationsCancel, #shouldPassDelegatedAuthorities, #shouldShowDelegatedAuthorities; FreeGroupViewServiceTest#ownerSeesAll, #inviterSeesOwnOnly; FreeGroupTest#shouldLetInviterCancelOwnInvitation; FreeGroupRelationshipSourceTest#shouldNotGrantInvitationsToMemberWithoutDelegation; FreeGroupPersistenceTest#shouldPersistDelegatedAuthorities). memberInvitesWhenDelegated stays as the thin journey.
- **why:** FreeGroupViewService, FreeGroup.cancelInvitation and FreeGroupRelationshipSource run for real in the listed tests; the controller slice covers mapping and affordances.

## B08-P4

- **test:** - backend/src/test/java/com/klabis/groups/freegroup/GroupDelegationIntegrationTest.java#invitationShowsDelegatedAuthorities (:263)
- **asserts:** A pending invitation carries the authorities the owners will hold.
- **problem:** Single-module behaviour in a @SpringBootTest. The lower tests do not yet cover the service filling the value: the controller test builds PendingInvitationView by hand and the service test never asserts delegatedAuthorities() or owners().
- **target:** backend/src/test/java/com/klabis/groups/freegroup/application/FreeGroupManagementServiceTest.java#shouldReturnFlatListOfPendingInvitations
- **action:** move (give the group a delegated authority in that test and assert delegatedAuthorities() and owners(); then remove the integration test; rendering already in FreeGroupControllerTest#shouldShowDelegatedAuthoritiesOnInvitation)
- **why:** backend/src/main/java/com/klabis/groups/freegroup/application/FreeGroupManagementService.java getPendingInvitationsForMember builds PendingInvitationView(..., group.delegatedAuthorities(), group.getOwners()).

## B08-P5

- **test:** - backend/src/test/java/com/klabis/groups/freegroup/GroupDelegationIntegrationTest.java#ownerManagesRegistrationsOfMembers (:292)
- **asserts:** An owner of a group delegating EVENTS:REGISTER_MEMBER holds it over its members only.
- **problem:** Relationship rule checked through a @SpringBootTest and the snapshot loader; the source test only uses MEMBERS_EDIT_PROFILE and INVITATIONS as inputs. Current: integration; target: relationship source unit test.
- **target:** backend/src/test/java/com/klabis/groups/freegroup/infrastructure/FreeGroupRelationshipSourceTest.java
- **action:** move (add an EVENTS_REGISTER_MEMBER case: member granted, outsider not)
- **why:** backend/src/main/java/com/klabis/groups/freegroup/infrastructure/FreeGroupRelationshipSource.java -> DelegatedGrants.overMembersOf; snapshot union is covered by common/authorization/AuthorizationSnapshotTest.

## B08-P6

- **test:** - backend/src/test/java/com/klabis/groups/freegroup/GroupDelegationIntegrationTest.java#trainerCannotEditTrainee (:277)
- **asserts:** A trainer gets no profile-edit grant over a trainee.
- **problem:** Relationship rule of groups.traininggroup tested full-stack in the free group class. TrainingGroupRelationshipSourceTest asserts containsOnlyKeys only for groups without trainees, so the exact case is not yet covered below.
- **target:** backend/src/test/java/com/klabis/groups/traininggroup/application/TrainingGroupRelationshipSourceTest.java#shouldGrantRegistrationOverTraineesOfTrainedGroupsOnly
- **action:** move (add assertThat(grants).doesNotContainKey(Authority.MEMBERS_EDIT_PROFILE), then remove)
- **why:** backend/src/main/java/com/klabis/groups/traininggroup/application/TrainingGroupRelationshipSource is the only producer of trainer grants.

## B08-P7

- **test:** - backend/src/test/java/com/klabis/groups/freegroup/FreeGroupCreationIntegrationTest.java#shouldCreateFreeGroupAndReturn201 (:35) - backend/src/test/java/com/klabis/groups/traininggroup/TrainingGroupCreationIntegrationTest.java#shouldCreateTrainingGroupAndReturn201 (:36)
- **asserts:** POST of a new group returns 201.
- **problem:** Two @SpringBootTest classes asserting only the status code. Current: integration; target: WebMvc (already there).
- **target:** backend/src/test/java/com/klabis/groups/freegroup/infrastructure/restapi/FreeGroupControllerTest.java#shouldCreateGroupAndReturn201, backend/src/test/java/com/klabis/groups/traininggroup/infrastructure/restapi/TrainingGroupControllerTest.java#shouldCreateTrainingGroupAndReturn201
- **action:** remove both classes. Controller and service tests cover the parts; real creation with persistence stays covered by ImportMemberUsualConsequencesTest (POST /api/training-groups) and, through the port, by SuspensionResolvedByFreeGroupOwnershipIntegrationTest and GroupDelegationIntegrationTest#ownerEditsMember / #memberInvitesWhenDelegated
- **why:** Controller returns 201 + Location. Note: archive/2026-12-30-review-ar06-training-group-placement-policy/design.md:209 kept TrainingGroupCreationIntegrationTest as a safety net for that refactoring (now finished), and these came from a 2026-05 bug fix (500 on create); confirm with the user.

## B08-P8

- **test:** - backend/src/test/java/com/klabis/groups/freegroup/infrastructure/listeners/MemberSuspendedEventIntegrationTest.java#shouldPublishCancelledEventWithCorrectFields (:89)
- **asserts:** After MemberSuspendedEvent the invitation is cancelled with invitee and reason.
- **problem:** Subset of the sibling test with identical input; despite the name it never looks at a FreeGroupInvitationCancelledEvent (also a construction defect: title does not match assertions).
- **target:** backend/src/test/java/com/klabis/groups/freegroup/infrastructure/listeners/MemberSuspendedEventIntegrationTest.java#shouldCancelPendingInvitation (:56)
- **action:** remove (duplicate of shouldCancelPendingInvitation; the published event is asserted by FreeGroupManagementServiceTest#shouldCancelAllPendingInvitationsOfMember)
- **why:** Listener delegates to cancelInvitationsOf; a KlabisModuleTest needs one wiring test.

## B08-C1

- **test:** - backend/src/test/java/com/klabis/groups/freegroup/infrastructure/restapi/FreeGroupControllerTest.java#shouldReturn401WhenUnauthenticated (:276) - backend/src/test/java/com/klabis/groups/freegroup/infrastructure/restapi/FreeGroupControllerTest.java#shouldReturn401WhenUnauthenticated (:353) - backend/src/test/java/com/klabis/groups/freegroup/infrastructure/restapi/FreeGroupControllerTest.java#shouldReturn401WhenUnauthenticated (:773) - backend/src/test/java/com/klabis/groups/freegroup/infrastructure/restapi/FreeGroupControllerTest.java#shouldReturn401WhenUnauthenticated (:1171) - backend/src/test/java/com/klabis/groups/freegroup/infrastructure/restapi/FreeGroupControllerTest.java#shouldReturn401WhenUnauthenticated (:1263) - backend/src/test/java/com/klabis/groups/freegroup/infrastructure/restapi/FreeGroupControllerTest.java#shouldReturn401WhenUnauthenticated (:1447) - backend/src/test/java/com/klabis/groups/freegroup/infrastructure/restapi/FreeGroupControllerTest.java#shouldReturn401WhenUnauthenticated (:1544) - backend/src/test/java/com/klabis/groups/freegroup/infrastructure/restapi/FreeGroupControllerTest.java#shouldReturn401WhenUnauthenticated (:1632) - backend/src/test/java/com/klabis/groups/freegroup/infrastructure/restapi/FreeGroupControllerTest.java#shouldReturn401WhenUnauthenticated (:1730) - backend/src/test/java/com/klabis/groups/freegroup/infrastructure/restapi/FreeGroupControllerTest.java#shouldReturn401WhenUnauthenticated (:1837) - backend/src/test/java/com/klabis/groups/traininggroup/infrastructure/restapi/TrainingGroupControllerTest.java#shouldReturn401WhenUnauthenticated (:156) - backend/src/test/java/com/klabis/groups/traininggroup/infrastructure/restapi/TrainingGroupControllerTest.java#shouldReturn401WhenUnauthenticated (:284) - backend/src/test/java/com/klabis/groups/traininggroup/infrastructure/restapi/TrainingGroupControllerTest.java#shouldReturn401WhenUnauthenticated (:409) - backend/src/test/java/com/klabis/groups/freegroup/infrastructure/restapi/FreeGroupControllerTest.java#shouldReturn403WhenNoMemberProfile (:247) - backend/src/test/java/com/klabis/groups/freegroup/infrastructure/restapi/FreeGroupControllerTest.java#shouldReturn403WhenNoMemberProfile (:343) - backend/src/test/java/com/klabis/groups/freegroup/infrastructure/restapi/FreeGroupControllerTest.java#shouldReturn403WhenNoMemberProfile (:746) - backend/src/test/java/com/klabis/groups/freegroup/infrastructure/restapi/FreeGroupControllerTest.java#shouldReturn403WhenNoMemberProfile (:878) - backend/src/test/java/com/klabis/groups/freegroup/infrastructure/restapi/FreeGroupControllerTest.java#shouldReturn403WhenNoMemberProfile (:938) - backend/src/test/java/com/klabis/groups/freegroup/infrastructure/restapi/FreeGroupControllerTest.java#shouldReturn403WhenNoMemberProfile (:1059) - backend/src/test/java/com/klabis/groups/freegroup/infrastructure/restapi/FreeGroupControllerTest.java#shouldReturn403WhenNoMemberProfile (:1132) - backend/src/test/java/com/klabis/groups/freegroup/infrastructure/restapi/FreeGroupControllerTest.java#shouldReturn403WhenNoMemberProfile (:1433) - backend/src/test/java/com/klabis/groups/freegroup/infrastructure/restapi/FreeGroupControllerTest.java#shouldReturn403WhenNoMemberProfile (:1533) - backend/src/test/java/com/klabis/groups/freegroup/infrastructure/restapi/FreeGroupControllerTest.java#shouldReturn403WhenNoMemberProfile (:1621) - backend/src/test/java/com/klabis/groups/freegroup/infrastructure/restapi/FreeGroupControllerTest.java#shouldReturn403WhenNoMemberProfile (:1720) - backend/src/test/java/com/klabis/groups/freegroup/infrastructure/restapi/FreeGroupControllerTest.java#shouldReturn403WhenNoMemberProfile (:1827) - backend/src/test/java/com/klabis/groups/traininggroup/infrastructure/restapi/TrainingGroupControllerTest.java#shouldReturn403WhenMissingTrainingAuthority (:104) - backend/src/test/java/com/klabis/groups/traininggroup/infrastructure/restapi/TrainingGroupControllerTest.java#shouldReturn403WhenMissingTrainingAuthority (:705) - backend/src/test/java/com/klabis/groups/traininggroup/infrastructure/restapi/TrainingGroupControllerTest.java#shouldReturn403WhenMissingTrainingAuthority (:952) - backend/src/test/java/com/klabis/groups/traininggroup/infrastructure/restapi/TrainingGroupControllerTest.java#shouldReturn403WhenMissingTrainingAuthority (:1001) - backend/src/test/java/com/klabis/groups/traininggroup/infrastructure/restapi/TrainingGroupControllerTest.java#shouldReturn403WhenMissingTrainingAuthority (:1028)
- **asserts:** 401 without authentication; 403 without a member profile; 403 without GROUPS:TRAINING.
- **problem:** 401 (13), no-profile 403 (12) and missing-authority 403 (5) matrices written as separate methods.
- **target:** FreeGroupControllerTest and TrainingGroupControllerTest
- **action:** rewrite (one @ParameterizedTest per matrix per class, all endpoints as rows; drop the GET-detail no-profile row, see next finding)
- **why:** testing-guide "Matrices are one parameterized test: 401 per endpoint, 403 per required authority".

## B08-P9

- **test:** - backend/src/test/java/com/klabis/groups/freegroup/infrastructure/restapi/FreeGroupControllerTest.java#shouldReturn403WhenNoMemberProfile (:746) - backend/src/test/java/com/klabis/groups/freegroup/infrastructure/restapi/FreeGroupControllerTest.java#shouldReturn403WhenNotAllowedToInvite (:1402)
- **asserts:** GET detail / POST invitations answer 403.
- **problem:** GET detail: same stubbed InsufficientAuthorityException as the sibling, only maps a stub to 403. Invite: the caller has no GROUPS:INVITATIONS grant, so the filter rejects before the service and the doThrow stub is never reached; the test passes for another reason than its name says.
- **target:** backend/src/test/java/com/klabis/groups/freegroup/infrastructure/restapi/FreeGroupControllerTest.java
- **action:** remove (duplicate of #shouldReturn403WhenNotOwnerNorMember + #shouldPassNullViewerForCallerWithoutProfile + FreeGroupViewServiceTest#userWithoutProfileIsRefused; and of #shouldRefuseMemberWithoutInvitations)
- **why:** #shouldRefuseMemberWithoutInvitations (:1293) uses the same user and verifies verifyNoInteractions.

## B08-C2

- **test:** - backend/src/test/java/com/klabis/groups/freegroup/infrastructure/restapi/FreeGroupControllerTest.java#shouldNotIncludeCancelAffordanceForNonOwner (:804)
- **asserts:** A non-owner sees no cancel affordance.
- **problem:** Cannot fail: the group is built with Set.of() invitations, so pendingInvitations is empty for anybody.
- **target:** backend/src/test/java/com/klabis/groups/freegroup/infrastructure/restapi/FreeGroupControllerTest.java
- **action:** remove (duplicate of #shouldNotShowPendingInvitationsToMemberWithoutInvitations, which does seed an invitation)
- **why:** Fixture at the test itself has no invitation and no cancel template is ever asserted.

## B08-P10

- **test:** - backend/src/test/java/com/klabis/groups/freegroup/infrastructure/restapi/FreeGroupControllerTest.java#shouldNotOfferTemplateForSoleOwner (:1222) - backend/src/test/java/com/klabis/groups/freegroup/infrastructure/restapi/FreeGroupControllerTest.java#shouldIncludeCancelAffordanceOnPendingInvitationsForOwner (:784) - backend/src/test/java/com/klabis/groups/freegroup/infrastructure/restapi/FreeGroupControllerTest.java#shouldRejectPromotionOfNonMember (:2019)
- **asserts:** Sole owner has no removal template; owner sees cancel on invitations; promoting a non-member gives 409.
- **problem:** Same assertion in the same slice twice.
- **target:** backend/src/test/java/com/klabis/groups/freegroup/infrastructure/restapi/FreeGroupDetailHalParityTest.java, backend/src/test/java/com/klabis/groups/freegroup/infrastructure/restapi/FreeGroupControllerTest.java
- **action:** remove (duplicate of FreeGroupDetailHalParityTest#singleOwnerHasNoRemoval; of #pendingInvitationsForOwner and ReasonTemplates#cancelInvitationOffersReason; of AddOwnerTests#shouldReturn409WhenPromotingNonMemberToOwner - same stubbed exception, only the caller differs and #shouldAddOwner covers MEMBERS:MANAGE access)
- **why:** FreeGroupController postprocessors / GroupsExceptionHandler, same stubs.

## B08-P11

- **test:** - backend/src/test/java/com/klabis/groups/traininggroup/infrastructure/restapi/TrainingGroupControllerTest.java#shouldReturnCollectionWhenAuthorized (:190) - backend/src/test/java/com/klabis/groups/traininggroup/infrastructure/restapi/TrainingGroupControllerTest.java#shouldReturnGroupDetailsForGroupMember (:325) - backend/src/test/java/com/klabis/groups/traininggroup/infrastructure/restapi/TrainingGroupControllerTest.java#shouldOfferAddTrainerToMembersManageWithTrainingAuthority (:396) - backend/src/test/java/com/klabis/groups/traininggroup/infrastructure/restapi/TrainingGroupDetailHalParityTest.java#limitedResponseForGroupMember (:108)
- **asserts:** List returns 200; limited view is rendered; addTrainer template offered to a holder of GROUPS:TRAINING.
- **problem:** Each is a subset of a sibling in the same slice. MEMBERS:MANAGE adds nothing to the addTrainer case, and the slice cannot tell a trainee from a guardian (the port is stubbed).
- **target:** backend/src/test/java/com/klabis/groups/traininggroup/infrastructure/restapi/TrainingGroupControllerTest.java, backend/src/test/java/com/klabis/groups/traininggroup/infrastructure/restapi/TrainingGroupDetailHalParityTest.java
- **action:** remove (duplicate of #shouldReturnAllGroupsTheViewPortLists; #shouldReturnReducedDetails; #shouldExposeMemberOptionsLinkOnTemplates (asserts $._templates.addTrainer with GROUPS:TRAINING only); TrainingGroupDetailHalParityTest#limitedResponseForGuardian - same stub and grants, superset of assertions)
- **why:** TrainingGroupController postprocessors depend on the stubbed detail and the authorities only.

## B08-C4

- **test:** - backend/src/test/java/com/klabis/groups/freegroup/infrastructure/restapi/FreeGroupControllerTest.java#shouldReturnGroupsForMember (:296) - backend/src/test/java/com/klabis/groups/freegroup/infrastructure/restapi/FreeGroupControllerTest.java#shouldReturnPendingInvitations (:1746) - backend/src/test/java/com/klabis/groups/freegroup/infrastructure/restapi/FreeGroupControllerTest.java#shouldCancelInvitationWithReasonAndReturn204 (:1663)
- **asserts:** List of own groups; list of pending invitations; cancel with a reason.
- **problem:** Assertions cannot detect the behaviour named: status only (groups list), isArray only (invitations), reason never verified as passed to the port.
- **target:** backend/src/test/java/com/klabis/groups/freegroup/infrastructure/restapi/FreeGroupControllerTest.java
- **action:** rewrite (assert the group name in the list; verify cancelInvitation(..., "No longer needed")); remove shouldReturnPendingInvitations (duplicate of #shouldShowInviterAndOwnerNames)
- **why:** FreeGroupController.cancelInvitation reads request.reason(); dropping it keeps the test green.

## B08-C5

- **test:** - backend/src/test/java/com/klabis/groups/freegroup/infrastructure/jdbc/FreeGroupPersistenceTest.java#shouldReturnEmptyWhenMemberNotInAnyGroup (:436) - backend/src/test/java/com/klabis/groups/freegroup/infrastructure/jdbc/FreeGroupPersistenceTest.java#shouldReturnEmptyWhenNoPendingInvitations (:480) - backend/src/test/java/com/klabis/groups/freegroup/infrastructure/jdbc/FreeGroupPersistenceTest.java#shouldReturnEmptyWhenNoMatch (:494)
- **asserts:** Filters return nothing for a member with no group / invitation.
- **problem:** Run against a database with no groups at all, so a filter that ignores its argument still passes.
- **target:** backend/src/test/java/com/klabis/groups/freegroup/infrastructure/jdbc/FreeGroupPersistenceTest.java
- **action:** rewrite (seed a group of another member, with a pending invitation of another member, first)
- **why:** The class @Sql inserts members only; groups are cleaned by @CleanupTestData.

## B08-P12

- **test:** - backend/src/test/java/com/klabis/groups/freegroup/infrastructure/jdbc/FreeGroupPersistenceTest.java#shouldPersistAuditMetadataAfterSave (:93) - backend/src/test/java/com/klabis/groups/traininggroup/infrastructure/jdbc/TrainingGroupPersistenceTest.java#shouldPersistAuditMetadataAfterSave (:93) - backend/src/test/java/com/klabis/groups/traininggroup/infrastructure/jdbc/TrainingGroupPersistenceTest.java#shouldPreserveAgeRangeThroughRoundTrip (:105)
- **asserts:** Saved group has audit metadata; age range survives the round-trip.
- **problem:** Repeated round-trips of what shouldSaveAndRetrieve(Training)Group already asserts.
- **target:** shouldSaveAndRetrieveGroup / shouldSaveAndRetrieveTrainingGroup
- **action:** remove (duplicate; move the getCreatedAt() assertion into the round-trip test)
- **why:** Same repository save/findById.
- **note:** Move the getCreatedAt assertion first.

## B08-C6

- **test:** - backend/src/test/java/com/klabis/groups/freegroup/application/FreeGroupSuspensionBlockersAdapterTest.java#ignoresGroupWhenMemberIsNotLast (:53) - backend/src/test/java/com/klabis/groups/traininggroup/application/TrainingGroupSuspensionBlockersAdapterTest.java#ignoresGroupWhenMemberIsNotLast (:53)
- **asserts:** A group is not reported when the member is not its last owner/trainer.
- **problem:** The group is owned only by OTHER, so MEMBER is not an owner at all. Replacing isLastOwner/isLastTrainer by isOwner/isTrainer passes every test of both adapters.
- **target:** same two classes
- **action:** rewrite (group with two owners/trainers, one of them MEMBER)
- **why:** backend/src/main/java/com/klabis/groups/*/application/*SuspensionBlockersAdapter.java filter(group -> group.isLastOwner|isLastTrainer(memberId)).

## B08-P13

- **test:** - backend/src/test/java/com/klabis/groups/freegroup/application/FreeGroupManagementServiceTest.java#shouldThrowWhenRemovingLastOwner (:248) - backend/src/test/java/com/klabis/groups/freegroup/application/FreeGroupManagementServiceTest.java#shouldThrowWhenWrongMemberAccepts (:375) - backend/src/test/java/com/klabis/groups/freegroup/application/FreeGroupManagementServiceTest.java#shouldThrowWhenWrongMemberRejects (:420)
- **asserts:** Domain rules: last owner cannot step down; only the invitee accepts/rejects.
- **problem:** Service test re-asserting aggregate invariants with the same inputs. Target: domain test (already there).
- **target:** backend/src/test/java/com/klabis/groups/freegroup/domain/FreeGroupTest.java
- **action:** remove (duplicate of FreeGroupTest#shouldThrowWhenReturningLastOwner, #shouldThrowWhenNonInvitedMemberAccepts, #shouldThrowWhenNonInvitedMemberRejects)
- **why:** FreeGroup.returnOwnerToMembers / acceptInvitation / rejectInvitation decide; the service only delegates.

## B08-C8

- **test:** - backend/src/test/java/com/klabis/groups/freegroup/application/FreeGroupManagementServiceTest.java#shouldThrowWhenGroupNotFound (:118) - backend/src/test/java/com/klabis/groups/freegroup/application/FreeGroupManagementServiceTest.java#shouldThrowWhenGroupNotFound (:164) - backend/src/test/java/com/klabis/groups/freegroup/application/FreeGroupManagementServiceTest.java#shouldThrowWhenGroupNotFound (:191) - backend/src/test/java/com/klabis/groups/freegroup/application/FreeGroupManagementServiceTest.java#shouldThrowWhenGroupNotFound (:219) - backend/src/test/java/com/klabis/groups/freegroup/application/FreeGroupManagementServiceTest.java#shouldThrowWhenGroupNotFound (:258) - backend/src/test/java/com/klabis/groups/freegroup/application/FreeGroupManagementServiceTest.java#shouldThrowWhenGroupNotFound (:317) - backend/src/test/java/com/klabis/groups/freegroup/application/FreeGroupManagementServiceTest.java#shouldThrowWhenGroupNotFound (:345) - backend/src/test/java/com/klabis/groups/freegroup/application/FreeGroupManagementServiceTest.java#shouldThrowWhenGroupNotFound (:387) - backend/src/test/java/com/klabis/groups/freegroup/application/FreeGroupManagementServiceTest.java#shouldThrowWhenGroupNotFound (:432)
- **asserts:** GroupNotFoundException for an unknown group, per service operation.
- **problem:** 9 identical methods.
- **target:** backend/src/test/java/com/klabis/groups/freegroup/application/FreeGroupManagementServiceTest.java
- **action:** rewrite (one @ParameterizedTest over the operations)
- **why:** All go through FreeGroupManagementService.loadGroup.

## B08-C9

- **test:** - backend/src/test/java/com/klabis/groups/freegroup/application/FreeGroupManagementServiceTest.java#shouldRemoveMemberAndSave (:272) - backend/src/test/java/com/klabis/groups/freegroup/application/FreeGroupManagementServiceTest.java#shouldThrowWhenNotOwner (:303)
- **asserts:** Owner may remove another member, others may not.
- **problem:** Mocks AuthorizationEvaluator, a concrete common @Component and not a primary port; FreeGroupViewServiceTest uses the real SecurityContextAuthorizationEvaluator.
- **target:** backend/src/test/java/com/klabis/groups/freegroup/application/FreeGroupManagementServiceTest.java
- **action:** rewrite (real evaluator with a test authentication)
- **why:** testing-guide "Mock only boundaries"; testing-guide: plain tests use SecurityContextAuthorizationEvaluator.create().

## B08-P14

- **test:** - backend/src/test/java/com/klabis/groups/freegroup/infrastructure/FreeGroupRelationshipSourceTest.java#shouldDropMemberRemovedByOwner (:123)
- **asserts:** No grant over a removed member.
- **problem:** Same call, removeMember(x, null, null), as the "left the group" test.
- **target:** backend/src/test/java/com/klabis/groups/freegroup/infrastructure/FreeGroupRelationshipSourceTest.java#shouldDropMemberWhoLeft
- **action:** remove (duplicate of shouldDropMemberWhoLeft)
- **why:** The actor is null in both, so the inputs do not differ.

## B08-C10

- **test:** - backend/src/test/java/com/klabis/groups/freegroup/infrastructure/FreeGroupRelationshipSourceTest.java#shouldUniteWithGrantsOfOtherSources (:316)
- **asserts:** AuthorizationSnapshot unites grants of two sources.
- **problem:** Tests common AuthorizationSnapshot.fromSources, not the relationship source.
- **target:** backend/src/test/java/com/klabis/common/authorization/AuthorizationSnapshotTest.java:76
- **action:** remove (duplicate of AuthorizationSnapshotTest#shouldUniteGrantsOfSeveralSources)
- **why:** fromSources does the union.

## B08-P15

- **test:** - backend/src/test/java/com/klabis/groups/traininggroup/domain/TrainingGroupTest.java#shouldMatchAtMinAgeBoundary (:111) - backend/src/test/java/com/klabis/groups/traininggroup/domain/TrainingGroupTest.java#shouldCreateWithTrainerAsOwnerOnlyAndEmptyMembers (:402) - backend/src/test/java/com/klabis/groups/traininggroup/domain/TrainingGroupTest.java#shouldAddTrainer (:222)
- **asserts:** Age boundary 2017-12-31 matches 10-12 in 2027; a new group has trainer and no members; addTrainer adds a trainer.
- **problem:** Duplicates with the same inputs.
- **target:** TrainingGroupsTest, TrainingGroupTest
- **action:** remove (duplicate of TrainingGroupsTest#placesByAgeReachedInTodaysYear + AgeRangeTest row 2017-12-31; of TrainingGroupTest.CreateMethod#shouldCreateGroupWithCorrectProperties; of #shouldAddTrainerAsOwnerOnlyNotAsMember)
- **why:** Same aggregate methods and values.

## B08-C11

- **test:** - backend/src/test/java/com/klabis/groups/traininggroup/domain/TrainingGroupErrorTypesTest.java#boundFieldIsRequestProperty (:34) - backend/src/test/java/com/klabis/groups/traininggroup/domain/TrainingGroupErrorTypesTest.java#trainersIsRequestProperty (:77) - backend/src/test/java/com/klabis/groups/freegroup/domain/FreeGroupErrorTypesTest.java#boundFieldsAreRequestProperties (:44)
- **asserts:** Generated request records have the field names the exceptions bind to.
- **problem:** Reflection (Class.forName) on generated classes from a domain test.
- **target:** FreeGroupControllerTest#shouldExposeMemberIdOptionsLinkOnOwnerAndInviteTemplates, TrainingGroupControllerTest#shouldExposeMemberOptionsLinkOnTemplates
- **action:** remove (duplicate: those slice tests assert properties memberId / memberIds / trainers by name, and the success requests send them)
- **why:** Field name of the exception is asserted by the other error type tests; property name by the slice.

## B08-C12

- **test:** - backend/src/test/java/com/klabis/groups/freegroup/infrastructure/restapi/DelegatedAuthoritiesTest.java#administratorAuthoritiesAreNotDelegatable (:33) - backend/src/test/java/com/klabis/groups/freegroup/infrastructure/restapi/DelegatedAuthoritiesTest.java#absentMeansNothingDelegated (:43) - backend/src/test/java/com/klabis/groups/freegroup/infrastructure/restapi/DelegatedAuthoritiesTest.java#roundTrips (:49)
- **asserts:** Delegatable authority set; mapping of the request/response property.
- **problem:** Dedicated test of an internal mapper (DelegatedAuthorities); one method is a domain rule.
- **target:** backend/src/test/java/com/klabis/groups/freegroup/domain/FreeGroupTest.java, backend/src/test/java/com/klabis/groups/freegroup/infrastructure/restapi/FreeGroupControllerTest.java
- **action:** split (move the delegatable-set assertion to FreeGroupTest; remove the two mapping tests as duplicates of FreeGroupControllerTest#shouldDelegateNothingWhenOmitted, #shouldPassDelegatedAuthorities, #shouldShowDelegatedAuthorities; keep apiEnumMatchesDelegatableAuthorities as a drift guard)
- **why:** testing-guide: converters and mappers get no dedicated test.

## B08-P16

- **test:** - backend/src/test/java/com/klabis/groups/freegroup/domain/FreeGroupTest.java#shouldDelegateNothingByDefault (:86) - backend/src/test/java/com/klabis/groups/freegroup/domain/FreeGroupTest.java#shouldDelegateNothingWithEmptySet (:94) - backend/src/test/java/com/klabis/groups/freegroup/domain/FreeGroupTest.java#shouldThrowWhenRemovingOwner (:325) - backend/src/test/java/com/klabis/groups/freegroup/domain/FreeGroupTest.java#shouldThrowWhenRemovingMemberNotInGroup (:334) - backend/src/test/java/com/klabis/groups/freegroup/domain/FreeGroupTest.java#shouldRemoveOneOfMultipleMembers (:394) - backend/src/test/java/com/klabis/groups/freegroup/domain/FreeGroupTest.java#shouldReturnTrueForOwner (:991) - backend/src/test/java/com/klabis/groups/freegroup/domain/FreeGroupTest.java#shouldReturnTrueForMember (:1008)
- **asserts:** Aggregate creation, removal and query rules.
- **problem:** Duplicates inside one class with the same inputs.
- **target:** backend/src/test/java/com/klabis/groups/freegroup/domain/FreeGroupTest.java
- **action:** remove (duplicate of the "nothing" row of #shouldDelegateWhatWasChosenAtCreation (both); #shouldNotLetOwnerUseLeavePath; #shouldRejectLeavingWhenNotAMember; #shouldLetMemberLeaveThemselves; #shouldCreateGroupWithNameAndCreator; #shouldAddMemberWhenInvitedMemberAccepts)
- **why:** Same FreeGroup methods, same arguments, stronger assertions in the kept test.

## B08-P17

- **test:** - backend/src/test/java/com/klabis/groups/traininggroup/domain/AgeRangeTest.java#shouldReturnFalseWhenOtherIsEntirelyBelow (:95) - backend/src/test/java/com/klabis/groups/traininggroup/domain/AgeRangeTest.java#shouldReturnFalseWhenOtherIsEntirelyAbove (:101)
- **asserts:** 10-20 does not overlap 0-9 nor 21-30.
- **problem:** Both repeated verbatim by one sibling.
- **target:** AgeRangeTest#shouldReturnFalseForStrictlyAdjacentRanges
- **action:** remove (duplicate of shouldReturnFalseForStrictlyAdjacentRanges; optionally turn the overlaps() cases into one @CsvSource)
- **why:** Identical values.

## B08-C13

- **test:** - backend/src/test/java/com/klabis/groups/freegroup/domain/InvitationApplicationTimeTest.java#stampsCreatedAtFromApplicationClock (:27) - backend/src/test/java/com/klabis/groups/freegroup/domain/InvitationApplicationTimeTest.java#stampsCancelledAtFromApplicationClock (:36)
- **asserts:** Invitation timestamps follow ApplicationClock.
- **problem:** Tests the Invitation entity directly instead of the FreeGroup aggregate that creates and cancels it.
- **target:** backend/src/test/java/com/klabis/groups/freegroup/domain/FreeGroupTest.java
- **action:** move (same assertions via FreeGroup.invite / cancelInvitation under @FixedApplicationClock)
- **why:** FreeGroup.invite/cancelInvitation call Invitation.createPending/cancel.
