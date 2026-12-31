# B12: members

Line numbers are those of the reviewed version and may drift; the method name decides.

## B12-P1

- **test:** backend/src/test/java/com/klabis/members/infrastructure/restapi/MemberListAccessIntegrationTest.java#regularCallerIsForcedToActive (l.67); #managerGetsRequestedStatus (l.74)
- **asserts:** A caller without MEMBERS:MANAGE asking for INACTIVE gets ACTIVE members; a manager asking for INACTIVE does not get the active one.
- **problem:** @SpringBootTest (own context) -> already covered by Mockito service test + repository test + slice binding test. The manager case also uses only doesNotExist, so an empty list passes it.
- **target:** backend/src/test/java/com/klabis/members/application/MemberViewServiceTest.java#regularCallerIsRestricted (l.102, same INACTIVE input, non-manager) and #managerGetsRequestedFilter (l.82, manager, ALL)
- **action:** remove (duplicate of MemberViewServiceTest#regularCallerIsRestricted / #managerGetsRequestedFilter, domain/MemberFilterTest (l.23, l.30), infrastructure/jdbc/MemberRepositoryTest#shouldReturnOnlyMembersMatchingFilter rows "status ACTIVE/INACTIVE" (l.252-253), MemberListFilterApiTest#requestedStatusReachesService (l.67))
- **why:** MemberViewService#listMembers passes authorizationEvaluator.has(MEMBERS_MANAGE) into MemberFilter.forViewer and the repository applies the filter. Only the real evaluator wiring is specific to this layer, and that is generic authority checking.
- **note:** No extra row is needed: MemberFilterTest#managerKeepsRequestedStatus runs all statuses including INACTIVE.

## B12-P2

- **test:** backend/src/test/java/com/klabis/members/infrastructure/mvc/CurrentUserIntegrationTest.java#shouldInjectCurrentUserDataWithMemberIdInController, #shouldInjectCurrentUserDataWithoutMemberIdInController, #shouldInjectMemberIdViaActingMember, #shouldReturn403WhenActingMemberHasNoMemberProfile (l.29-30 for the context)
- **asserts:** @ActingUser / @ActingMember resolve from the token, and @ActingMember without a member profile gives 403, through a test-only controller.
- **problem:** @Import(TestController.class) on @MembersWebMvcTest builds a second Spring context for the module, which testing-webmvc.md forbids. The resolver is exercised by real endpoints in the shared contexts. (slim-members design D5 kept the class and only dropped its media-type parameter; the extra context was not addressed.)
- **target:** existing real-endpoint tests, e.g. backend/src/test/java/com/klabis/events/infrastructure/restapi/EventRegistrationControllerTest.java#shouldReturn403WhenUserHasNoMemberProfile (l.268-285) for the 403; members endpoint tests in MembersWebMvcTest for injected ids
- **action:** remove (duplicate of real-endpoint slice tests: FreeGroupControllerTest refuses a caller without a member profile on POST and GET /api/groups, #shouldPassNullViewerForCallerWithoutProfile covers the missing member id)
- **why:** CurrentUserArgumentResolver (backend/src/main/java/com/klabis/members/infrastructure/mvc/CurrentUserArgumentResolver.java) is loaded for real in every slice that includes members.

## B12-C1

- **test:** backend/src/test/java/com/klabis/members/infrastructure/jdbc/BirthNumberAuditLogJdbcRepositoryTest.java#shouldPersistAuditEntry (l.40-55)
- **asserts:** A saved audit memento is stored with user, member, action and time.
- **problem:** Autowires the Spring Data interface and builds the memento itself, bypassing BirthNumberAuditLogAdapter. A userId/memberId swap in the adapter passes every test (BirthNumberAuditServiceTest mocks the port).
- **target:** same class, autowire the BirthNumberAuditLog port and call append(...)
- **action:** rewrite (the adapter is @Component, so the include filter must also pick it up)
- **why:** backend/src/main/java/com/klabis/members/infrastructure/jdbc/BirthNumberAuditLogAdapter.java does the parameter mapping; testing-guide.md says to autowire the repository adapter.

## B12-C2

- **test:** backend/src/test/java/com/klabis/members/infrastructure/restapi/MemberLegalGuardianGroupLinksApiTest.java#addsNoGuardiansLinkForAdult (l.124)
- **asserts:** No legalGuardians link for an 18-year-old still in a group.
- **problem:** passes for the wrong reason: mayListGuardians is not stubbed, so the mock returns false and the age check is never exercised. Deleting `minor &&` from production keeps it green.
- **target:** same test, stub legalGuardianGroupPort.mayListGuardians(...) to true
- **action:** rewrite
- **why:** backend/src/main/java/com/klabis/members/legalguardiangroup/infrastructure/restapi/MemberLegalGuardianGroupLinkProcessor.java l.49 `if (minor && legalGuardianGroupPort.mayListGuardians(group))`.

## B12-P3

- **test:** backend/src/test/java/com/klabis/members/infrastructure/restapi/MemberLegalGuardianGroupLinksApiTest.java#addsGuardiansLinkForTheMinorThemself (l.105)
- **asserts:** The minor sees the legalGuardians link on their own detail.
- **problem:** stubs mayListGuardians to true, so the caller identity in the annotation is irrelevant; it repeats #addsGuardiansLinkForAdmin (l.93). #addsNoGuardiansLinkForOthers (l.115) is the needed "port says no" case but its name claims a rule it does not test (rename it).
- **target:** backend/src/test/java/com/klabis/members/legalguardiangroup/application/LegalGuardianGroupServiceTest.java#minorLists (l.554), #otherMemberIsRefused (l.596)
- **action:** remove (duplicate of #addsGuardiansLinkForAdmin at this layer and LegalGuardianGroupServiceTest#minorLists for the rule)
- **why:** the processor only calls mayListGuardians; the who-may-see rule is in LegalGuardianGroupService#mayListGuardians (l.153).

## B12-C3

- **test:** backend/src/test/java/com/klabis/members/infrastructure/restapi/MemberDetailApiTest.java#memberDetailShouldNotIncludeIcalTokenLink (l.448)
- **asserts:** Member detail has no ical-token link.
- **problem:** cannot realistically fail: no code adds ical-token to a member representation.
- **target:** none
- **action:** remove (no replacement: the only producer is the calendar list postprocessor)
- **why:** the only "ical-token" link in main code is backend/src/main/java/com/klabis/calendar/infrastructure/restapi/CalendarController.java l.255 (CalendarItemListPostprocessor, on the calendar item collection).

## B12-C4

- **test:** backend/src/test/java/com/klabis/members/infrastructure/restapi/UpdateMemberApiTest.java#shouldReturn400WhenFieldViolatesLengthOrFormat (l.337, 10 rows)
- **asserts:** Over-long or malformed PATCH values give 400.
- **problem:** asserts only $.title "Bad Request", so any 400 passes, whichever field or reason caused it. testing-guide.md asks to assert the field key.
- **target:** same test; add an expected field key per row (as MemberRegistrationApiTest#shouldReturn400ForInvalidField, l.143-152)
- **action:** rewrite
- **why:** the rows exist to prove one constraint each; only a field-level assertion shows that the named constraint rejected the request. Check the actual error shape per row when rewriting.

## B12-P4

- **test:** backend/src/test/java/com/klabis/members/application/MemberActivationContactVerifierTest.java#matchesTrimmedAndCaseInsensitively (l.66), #rejectsOtherAddress (l.74), #rejectsMinor (l.82), #rejectsForeignAddressOfLegalGuardian (l.104)
- **asserts:** E-mail matching, trimming and minor refusal for activation.
- **problem:** Mockito service test repeats the domain rules with the same inputs.
- **target:** backend/src/test/java/com/klabis/members/domain/MemberTest.java#matchesOwnEmail (l.1022), #rejectsOtherAddress (l.1031), #rejectsMinor (l.1043); backend/src/test/java/com/klabis/members/legalguardian/domain/LegalGuardianTest.java#isActivationContactMatchesOwnEmail (l.25)
- **action:** remove (duplicate of the domain tests; keep the member match, guardian match, unknown user and null e-mail cases)
- **why:** MemberActivationContactVerifier#isActivationContact only delegates to Member.isActivationContact / LegalGuardian.isActivationContact.

## B12-P5

- **test:** backend/src/test/java/com/klabis/members/infrastructure/scheduler/MinorAgeOutJobTest.java#shouldDelegateToPort (l.21), #shouldRunOnTimeAdvanced (l.29); backend/src/test/java/com/klabis/members/infrastructure/scheduler/MemberDiscoveryTriggerTest.java#shouldDelegateToPort (l.21); backend/src/test/java/com/klabis/members/legalguardiangroup/infrastructure/GuardianSuspendedListenerTest.java#shouldRemoveSuspendedMemberFromGuardians (l.30); backend/src/test/java/com/klabis/members/legalguardiangroup/infrastructure/MinorAgedOutListenerTest.java#shouldRemoveMinorThroughGroupPort (l.29)
- **asserts:** A trigger or listener calls one port method.
- **problem:** tests one-line delegation. MinorAgeOutJobTest was deleted by slim-members task 2.7 and has returned; #shouldRunOnTimeAdvanced calls on() directly, so it does not test the @EventListener wiring either.
- **target:** port behaviour is tested in MemberAgeOutServiceTest, MemberDiscoveryServiceTest, LegalGuardianGroupServiceTest (removeGuardianFromGroupsWithOtherGuardians l.192+, removeMinor l.466+)
- **action:** first add an integration test: publishing MinorAgedOutEvent really removes the member from the legal guardian group; then remove all listed tests (no replacement for the others: one-line delegation; the guardian listener is also covered by MemberSuspensionGuardianInvariantIntegrationTest#suspensionRemovesGuardianFromGroupWithAnotherGuardian)
- **why:** each production method body is a single port call (plus logging and, for the guardian listener, toUserId()).

## B12-P6

- **test:** backend/src/test/java/com/klabis/members/application/BirthNumberAuditServiceTest.java#appendsAccess; backend/src/test/java/com/klabis/members/application/sync/MemberSynchronizationTest.java#returnsSourceProjection (l.170), #propagatesNotFound (l.179); backend/src/test/java/com/klabis/members/legalguardian/application/LegalGuardiansImplTest.java#wardsOfDelegatesToGroups (l.66)
- **asserts:** A one-line method forwards to its collaborator and returns or throws what the mock was told to.
- **problem:** tests one-line delegation; the three readers assert the mock's own stub.
- **target:** behaviour behind readExternal: infrastructure/orissync/OrisMemberSourceAdapterTest#mapsMatchingEntryIntoProjection (l.89), #throwsWhenNoEntryMatches (l.101); audit persistence: B12-C1
- **action:** remove (no replacement: delegation; readExternal behaviour covered by OrisMemberSourceAdapterTest)
- **why:** BirthNumberAuditService#recordAccess, MemberSynchronization#readExternal (l.99) and LegalGuardiansImpl#wardsOf (l.49) each make one forwarding call.

## B12-P8

- **test:** backend/src/test/java/com/klabis/members/domain/TrainerLicenseTest.java#shouldCreateForEveryLevel (l.26); backend/src/test/java/com/klabis/members/domain/RefereeLicenseTest.java#shouldCreateForEveryLevel (l.26); backend/src/test/java/com/klabis/members/domain/NationalityTest.java#shouldCreateValidAlpha2Nationality (l.13), #shouldWrapCountry (l.34); backend/src/test/java/com/klabis/members/domain/CountryTest.java#shouldBeEqualAfterNormalization (l.25)
- **asserts:** Record accessors return the constructor values; records with equal components are equal.
- **problem:** tests compiler-generated record behaviour; normalization itself is already in CountryTest#shouldNormalizeToUpperCase (l.19).
- **target:** none
- **action:** remove (no replacement: generated record accessors/equals)
- **why:** TrainerLicense, RefereeLicense, Nationality, Country are records with no hand-written accessor or equals; their constructor validation keeps its own tests.

## B12-C5

- **test:** backend/src/test/java/com/klabis/members/domain/MemberTest.java#shouldAllowSettingBirthNumberOnCzechMember (l.517)
- **asserts:** A birth number can be set on a Czech member.
- **problem:** cannot fail: createAdultMember() (l.374) already has birth number 900515/1234 and the test only asserts isNotNull, so an ignored update passes.
- **target:** backend/src/test/java/com/klabis/members/domain/MemberTest.java#updateWithoutUpdatedByPublishesNoEvent (l.991)
- **action:** remove (duplicate of #updateWithoutUpdatedByPublishesNoEvent, which changes the number on a CZ member and asserts the new value)
- **why:** that test asserts getBirthNumber() equals 900515/1235 after the update.

## B12-P9

- **test:** backend/src/test/java/com/klabis/members/domain/MemberCompletenessTest.java#neverMissesGuardian (l.38)
- **asserts:** An adult is never missing GUARDIAN.
- **problem:** identical input to #complete (l.30), which asserts the result is empty, a stronger assertion.
- **target:** same class #complete
- **action:** remove (duplicate of MemberCompletenessTest#complete)
- **why:** both build an adult SK member and call missingData(member, GuardianContacts.NONE).

## B12-P10

- **test:** backend/src/test/java/com/klabis/members/domain/MemberImportFromOrisTest.java#doesNotFlagCompleteAdultAsIncomplete (l.94)
- **asserts:** A complete imported adult is not flagged data incomplete.
- **problem:** same input (1990-05-15, CZ, 900515/1234) as #createsCompleteMemberWhenDataIsComplete (l.42); one scenario written as two tests.
- **target:** same class #createsCompleteMemberWhenDataIsComplete (add the isDataIncomplete assertion)
- **action:** remove (duplicate of #createsCompleteMemberWhenDataIsComplete after merging the assertion)
- **why:** Member.importFromOris is called with the same command in both.
