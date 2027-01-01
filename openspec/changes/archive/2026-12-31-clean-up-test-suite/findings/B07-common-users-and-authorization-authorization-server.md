# B07: common: users and authorization; authorization server

Line numbers are those of the reviewed version and may drift; the method name decides.

## B07-P1

- **test:** backend/src/test/java/com/klabis/authorizationserver/LocalDevRefreshTokenFlowTest.java#{shouldRegisterLocalDevClient(47), ...WithRefreshTokenGrant(57), ...WithAuthorizationCodeGrant(68), shouldNotHaveClientCredentialsGrant(78), ...WithClientSecretPost(89), ...WithPkce(100), ...WithLocalhostRedirectUri(111), ...WithPostLogoutRedirectUri(122), shouldBeIdempotentOnSecondBootstrap(133), ...WithFrontendScope(142)}; backend/src/test/java/com/klabis/authorizationserver/OidcRegisteredClientsBootstrapTest.java#{shouldRegisterBothPostLogoutRedirectUris(52), shouldNotRegisterLocalDevClientWithoutLocalDevProfile(63), shouldRegisterKlabisWebWithFrontendScope(73), shouldRegisterApispecWithoutClientCredentials(82), shouldRegisterGrafanaClient(95)}
- **asserts:** Bootstrap registers each OAuth2 client with the expected grants, scopes, auth method and URIs, depending on profile and configuration.
- **problem:** @SpringBootTest (two contexts) -> plain unit. 15 single-fact tests only read back what the bootstrap saved.
- **target:** backend/src/test/java/com/klabis/authorizationserver/TestClientBootstrapProfilesTest.java (already runs the real OidcRegisteredClientsBootstrap over InMemoryRegisteredClientRepository, lines 27-43); one test per client, profiles/grafana secret as arguments
- **action:** move: merge into about 4 tests, one per client, with profiles and the Grafana secret as arguments; call bootstrapData twice for the idempotency case. Accepted gap: the default addresses in application.yml (post-logout on 8443, Grafana on 9031) are not checked any more
- **why:** Decided entirely by backend/src/main/java/com/klabis/authorizationserver/OidcRegisteredClientsBootstrap.java; URI values come from OAuth2ClientProperties defaults (backend/src/main/java/com/klabis/common/bootstrap/OAuth2ClientProperties.java). Caveat: application.yml lines 243-250 repeats the same defaults and a plain unit test no longer checks the yml copy.

## B07-P2

- **test:** backend/src/test/java/com/klabis/common/users/infrastructure/restapi/PasswordChangeControllerTest.java#{successPath_returns204(67), passwordUpdatedInDatabase(79), wrongCurrentPassword_returns400(96), wrongCurrentPassword_doesNotChangeStoredPassword(111), weakNewPassword_tooShort_returns400(130), weakNewPassword_noUppercase_returns400(143), weakNewPassword_noSpecialChar_returns400(156), unauthenticated_returns401(169), blankCurrentPassword_returns400(180), blankNewPassword_returns400(192)}
- **asserts:** Password change: status codes, 401, request validation, error type, hash stored or not, complexity rules.
- **problem:** @SpringBootTest + H2 -> WebMvc slice + service unit test. PasswordChangeService has no unit test at all.
- **target:** new backend/src/test/java/com/klabis/common/users/infrastructure/restapi/PasswordChangeControllerTest as @CommonWebMvcTest (PasswordChangePort already mocked, common/CommonWebMvcMockitoBeans.java:35); new backend/src/test/java/com/klabis/common/users/application/PasswordChangeServiceTest
- **action:** split: WebMvc keeps 204 + command mapping, 401, blank fields (parameterized), incorrect-current-password and one password-requirements-not-met mapping; service test (write first) keeps new hash saved, wrong current password saves nothing, one weak password rejected. The other two weak-password cases are complexity rules owned by PasswordComplexityValidatorTest ("Short1!" is already an input there; add "nouppercase1!abc" and "NoSpecialChar123" rows)
- **why:** backend/src/main/java/com/klabis/common/users/application/PasswordChangeService.java:24-39 decides hash/matches/complexity; PasswordChangeController.java only maps the command.
- **note:** Write PasswordChangeServiceTest first.

## B07-P3

- **test:** backend/src/test/java/com/klabis/common/users/infrastructure/restapi/PasswordSetupRequestSecurityIntegrationTest.java#{foreignEmailGetsSameResponseAndSendsNoMail(75), matchingEmailGetsSameResponseAndSendsMail(98)}
- **asserts:** A foreign e-mail gets the same answer and no mail; the matching e-mail gets the link.
- **problem:** @KlabisModuleTest repeats lower-level coverage; the matching case is also a step of the cross-module lifecycle test.
- **target:** backend/src/test/java/com/klabis/common/users/application/PasswordSetupServiceTest, members/application/MemberActivationContactVerifierTest, backend/src/test/java/com/klabis/common/users/passwordsetup/PasswordSetupControllerTest
- **action:** remove (duplicate of PasswordSetupServiceTest#shouldSendNothingWhenEmailDoesNotMatchActivationContact(468) and #shouldGenerateNewTokenForPendingActivationUser(425), MemberActivationContactVerifierTest lines 58 and 74, PasswordSetupControllerTest#shouldReturnErrorForUnsupportedOperation(328, fixed response body); matching path also in members/MemberLifecycleCrossModuleTest step 2)
- **why:** backend/src/main/java/com/klabis/common/users/application/PasswordSetupServiceImpl.java:380-412 decides; PasswordSetupController.java returns a constant body whatever the service did. Only the real verifier wiring is module-specific and the lifecycle test covers it.

## B07-C1

- **test:** backend/src/test/java/com/klabis/common/users/infrastructure/jdbc/UserMementoTest.java#* (21 tests, lines 59-392)
- **asserts:** Memento <-> User conversion, isNew, audit metadata and domain-event delegation.
- **problem:** Dedicated test of an internal memento (testing-guide forbids it). shouldHandleClearDomainEventsWithNullUserReference(346) ends in assertThat(true).isTrue() and cannot fail on an assertion; two null-user tests use a state only reachable through the protected constructor. Meanwhile the repository test lacks the required domain-event publication assertion.
- **target:** backend/src/test/java/com/klabis/common/users/infrastructure/jdbc/UserJdbcRepositoryTest
- **action:** move: first add to UserJdbcRepositoryTest a recursive-comparison round trip (with and without altUsername, PENDING_ACTIVATION) and a DomainEvents test (@RecordApplicationEvents: save publishes UserCreatedEvent and clears it); then delete the class
- **why:** UserRepositoryAdapter goes through backend/src/main/java/com/klabis/common/users/infrastructure/jdbc/UserMemento.java for every save/load. No existing test asserts publication (EventPublishingIntegrationTest only reads the saved user).

## B07-C2

- **test:** backend/src/test/java/com/klabis/common/users/infrastructure/jdbc/UserJdbcRepositoryTest.java#{shouldSaveUserWithMultipleRoles(85), shouldSaveUserWithMultipleAuthorities(101), shouldLoadRolesCollection(170), shouldLoadAuthoritiesJson(187)}
- **asserts:** Claim roles/authorities persistence; assert only id not null or isPresent.
- **problem:** User has no roles or authorities; the tests cannot fail for the behaviour named.
- **target:** backend/src/test/java/com/klabis/common/users/infrastructure/jdbc/UserJdbcRepositoryTest#shouldFindUserById(137), UserPermissionsRepositoryTest#shouldInsertReadAndUpdate(49)
- **action:** remove (duplicate of shouldSaveNewUser(64), shouldFindUserById(137); authorities persistence is in UserPermissionsRepositoryTest)
- **why:** backend/src/main/java/com/klabis/common/users/domain/User.java fields: id, username, altUsername, passwordHash, accountStatus only.

## B07-C3

- **test:** backend/src/test/java/com/klabis/common/users/infrastructure/jdbc/PasswordSetupTokenJdbcRepositoryTest.java#{shouldCountAllSavedTokens(456), shouldReturnZeroWhenNoTokensExist(471), shouldPopulateCreatedAtOnSave(140), shouldCalculateCorrectExpirationTime(544)}; #{shouldFindActiveTokensForUser(248), shouldNotFindExpiredTokens(265), shouldNotFindUsedTokens(288), shouldReturnEmptyListWhenNoActiveTokens(304), shouldFindOnlyActiveTokensWhenMixedTokensExist(317)}
- **asserts:** Token counts via the test helper, createdAt/expiry, and findActiveTokensForUser.
- **problem:** 456/471 test the test-only countAllTokens helper; 140 and 544 repeat other tests; findActiveTokensForUser has no production caller (only the adapter and interface). shouldSaveNewToken(98) also prints the users table to stdout.
- **target:** backend/src/test/java/com/klabis/common/users/infrastructure/jdbc/PasswordSetupTokenJdbcRepositoryTest
- **action:** remove: 456, 471 (duplicate of save assertions / asserts nothing of production), 140 (duplicate of shouldSaveNewToken(98)), 544 (duplicate of PasswordSetupTokenTest#shouldCalculateCorrectExpirationTime(67) + shouldPersistExpiresAtCorrectly(502)); drop the table print in shouldSaveNewToken. The findActiveTokensForUser tests (248-317) belong to remove-unused-backend-code
- **why:** grep of backend/src/main finds findActiveTokensForUser only in PasswordSetupTokenRepository(Adapter) and PasswordSetupTokenJdbcRepository.

## B07-C4

- **test:** backend/src/test/java/com/klabis/common/users/infrastructure/restapi/HasAuthorityAspectTest.java#{shouldUseMethodLevelAuthorityWhenBothPresent(109), shouldPassWhenMethodLevelAuthorityRequirementIsMet(120)}
- **asserts:** Method-level @HasAuthority wins over class-level.
- **problem:** Passes for the wrong reason: methodOverridingClassAuthority lives in TestService, which has no class-level annotation, so precedence is never exercised.
- **target:** backend/src/test/java/com/klabis/common/users/infrastructure/restapi/HasAuthorityAspectTest (ClassLevelAuthorizedService)
- **action:** rewrite: put the overriding method (MEMBERS_MANAGE) on ClassLevelAuthorizedService (class MEMBERS_READ); a user with only MEMBERS_READ must be denied
- **why:** TestService declaration (class bottom) carries only @Service.

## B07-C5

- **test:** backend/src/test/java/com/klabis/common/users/passwordsetup/PasswordComplexityValidatorTest.java#ValidateBasicMethod.* (72 tests, lines 28-708)
- **asserts:** Each sample password is accepted, or rejected with a given rule.
- **problem:** Matrix written as 72 separate methods (about 30 differ only in one special character).
- **target:** backend/src/test/java/com/klabis/common/users/passwordsetup/PasswordComplexityValidatorTest
- **action:** rewrite: two @ParameterizedTest (accepted inputs; rejected input -> expected Violation set) plus a REQUIRED one over null/blank; keep every distinct input, assert violations instead of message text
- **why:** backend/src/main/java/com/klabis/common/users/application/PasswordComplexityValidator.java#validateBasic.
- **note:** Keep the ValidateMethodWithMemberContext tests (rule required by the users spec, see design.md).

## B07-C7

- **test:** backend/src/test/java/com/klabis/common/users/AuthorityValidatorTest.java#* (14 tests, lines 20-134)
- **asserts:** String and enum authority validation, private-constructor guard.
- **problem:** Dedicated test of an internal static helper; validate(Set<String>) has no production caller; the constructor test uses reflection.
- **target:** backend/src/test/java/com/klabis/common/users/application/PermissionServiceTest
- **action:** remove only the validateAuthorityEnums cases (96-122; duplicates of PermissionServiceTest#shouldThrowExceptionForNullAuthorities(221), #shouldAllowEmptyAuthorities(196) and the update tests) and the constructor guard (134, no replacement); the validate(Set<String>) cases belong to remove-unused-backend-code
- **why:** Only production use is PermissionServiceImpl:33 validateAuthorityEnums, a null check.

## B07-C8

- **test:** backend/src/test/java/com/klabis/common/users/TokenHashTest.java#{shouldUseConstantTimeComparisonForSecurity(147), timingIndependentOfDifferencePosition{Early(331),Middle(348),Late(365)}, timingVariationsMinimal...(382, @Disabled), constantTimeComparisonPreventsEarlyExitOnCompleteMatch(425), comparisonTimeShouldNotLeakTokenSimilarity(441, @Disabled), immediateRejectionForDifferentLengthHashesIsAcceptable(514), constantTimeComparisonReturnsTrue(287)/False(301), shouldProduceDeterministicHashes(96); plus 58/66/74 and 127/316}
- **asserts:** Intended constant-time comparison; match/no-match.
- **problem:** Timing tests assert duration > 0 or a 10 ms difference and cannot detect a non-constant-time compare; two are disabled; the rest repeat match tests; blank inputs are separate methods.
- **target:** backend/src/test/java/com/klabis/common/users/TokenHashTest
- **action:** remove 147, 287, 301, 331-441, 514, 96 (duplicates of shouldMatchCorrectPlainToken(117), shouldNotMatchIncorrectPlainToken(127), shouldProduceSameHashForSameInput(34); timing ones: no replacement, cannot fail). Parameterize 58/66/74 and 127/316
- **why:** Assertions at lines 331-530 are isGreaterThan(0) on System.nanoTime deltas.

## B07-C9

- **test:** backend/src/test/java/com/klabis/common/users/UserTest.java#lines 22,34,44,129,183,220,238,274,296,303,315,403,458,479,493
- **asserts:** Factory, activation, suspend/resume facts already asserted by a sibling.
- **problem:** Same factory call and same assertion twice (test builder delegates to createdUser).
- **target:** backend/src/test/java/com/klabis/common/users/UserTest
- **action:** remove: 22/34 (dup of shouldCreateUserWithActiveStatus(250), shouldStoreProvidedPasswordHash(262)); 44,129 (dup of 203 and shouldCreateUserWithPendingActivation - keep 203); 183 (dup of 154); 220 (dup of 115); 238 (dup of 142); 274 (dup of 95); 296 (dup of 65); 303 (dup of 73); 315 (dup of 55); 403,479 (dup of 371); 458,493 (dup of 422)
- **why:** backend/src/main/java/com/klabis/common/users/domain/User.java; UserTestDataBuilder.build() calls User.createdUser for ACTIVE/PENDING.

## B07-C10

- **test:** backend/src/test/java/com/klabis/common/users/PasswordSetupTokenTest.java#{shouldDetectNonExpiredToken(256), shouldDetectUsedToken(272), shouldDetectUnusedToken(284), shouldValidateTokenWhenNotExpiredAndNotUsed(300), shouldNotValidateTokenWhenExpired(311), shouldNotValidateTokenWhenUsed(327), 67/82/97, 423/449}
- **asserts:** isExpired/isUsed/isValid states, expiry computation, id equality.
- **problem:** Repeats of the generate/markAsUsed/expired tests; validity values written as separate tests; hashCode separate from equals. shouldProvideLocalDatetimeVariants(401) covers getters with no production caller.
- **target:** backend/src/test/java/com/klabis/common/users/PasswordSetupTokenTest
- **action:** remove 256,284,300 (dup of 28), 272,327 (dup of shouldMarkTokenAsUsed(158)), 311 (dup of 239); parameterize 67/82/97 over 4h,1s,7d; merge 449 into 423. shouldProvideLocalDatetimeVariants(401) belongs to remove-unused-backend-code
- **why:** backend/src/main/java/com/klabis/common/users/domain/PasswordSetupToken.java.

## B07-C11

- **test:** backend/src/test/java/com/klabis/common/users/application/PasswordSetupServiceTest.java#{shouldCompletePasswordSetupSuccessfully(288), shouldRejectInvalidPasswordComplexity(322), shouldMatchEmailTrimmedAndCaseInsensitive(511), shouldInvalidateExistingTokensBeforeGeneratingNewOne(62)}; PasswordSetupServiceTestBase.java:58
- **asserts:** Completion validates complexity; e-mail matched trimmed/case-insensitive; old tokens invalidated.
- **problem:** Mocks PasswordComplexityValidator, a class of its own module (322 asserts the stubbed throw). 511 stubs the verifier for the exact raw string, so trimming/case is never exercised and it asserts its own stub.
- **target:** backend/src/test/java/com/klabis/common/users/application/PasswordSetupServiceTest
- **action:** rewrite: use a real PasswordComplexityValidator (keep "weak" rejected, encoder never called). Remove 511 (duplicate of members/application/MemberActivationContactVerifierTest line 69, same " Member@Example.com " case) and 62 (duplicate of shouldGenerateTokenForPendingActivationUser(40), same verify)
- **why:** backend/src/main/java/com/klabis/common/users/application/PasswordSetupServiceImpl.java:398 passes the e-mail through untouched; matching is Member#isActivationContact.

## B07-C12

- **test:** backend/src/test/java/com/klabis/authorizationserver/KlabisAuthorizationServerCustomizerTest.java#* (mock at line 43); duplicates shouldAddUserIdClaimWhenUserDetailsExist(74), shouldAddMemberIdClaimWhenMemberExists(93), shouldAddAllClaimsWithBothScopes(317), shouldNotAddEmailClaimsWithoutEmailScope(375)
- **asserts:** Token, id token and userinfo claims per user kind and scope.
- **problem:** Mocks KlabisUserDetailsService, a class of the same module; several tests repeat identical inputs.
- **target:** backend/src/test/java/com/klabis/authorizationserver/KlabisAuthorizationServerCustomizerTest
- **action:** rewrite: real KlabisUserDetailsService over mocked UserService and PermissionService; remove 74, 93 (dup of shouldAddAllClaimsForUserWithMemberProfile(108)), 317 (dup of 262 + 281), 375 (same input as 262: merge the two doesNotContainKey there)
- **why:** backend/src/main/java/com/klabis/authorizationserver/KlabisUserDetailsService.java depends only on UserService and PermissionService.

## B07-C13

- **test:** backend/src/test/java/com/klabis/common/users/authorization/PermissionControllerTest.java#{shouldReturn204WhenAuthorized(152), shouldReturnLocationHeaderPointingToPermissionsResource(172), shouldReturn204WithNoBody(194), shouldAcceptColonFormatAuthorities(336), shouldAcceptGroupsTrainingWhenEnabled(350), shouldAcceptTagsAssign(369), shouldRemoveGroupsTrainingWhenDisabled(388)}
- **asserts:** PUT permissions returns 204 with Location, no body, accepts wire values.
- **problem:** Three identical requests; 388 asserts the service did not receive GROUPS:TRAINING which the request never contained (cannot fail in practice).
- **target:** backend/src/test/java/com/klabis/common/users/authorization/PermissionControllerTest
- **action:** rewrite: merge 152/172/194 into one; parameterize 369 over TAGS:ASSIGN, GROUPS:TRAINING, MEMBERS:READ+EVENTS:READ asserting the domain authorities passed (covers 336, 350); remove 388
- **why:** backend/src/main/java/com/klabis/common/users/infrastructure/restapi/PermissionController.java#updatePermissions only converts and delegates.

## B07-C14

- **test:** backend/src/test/java/com/klabis/common/users/application/UserServiceImplTest.java#{shouldReturnUserWhenFound(264), shouldReturnEmptyWhenNotFound(280), shouldDelegateToRepository(294)}
- **asserts:** findUserByAnyUsername returns what the repository returns.
- **problem:** Tests a one-line delegation (plus logging); 294 repeats 280.
- **target:** backend/src/test/java/com/klabis/common/users/infrastructure/jdbc/UserJdbcRepositoryTest#findByAnyUsername tests (209-237)
- **action:** remove (no replacement: one-line delegation; 294 is a duplicate of 280)
- **why:** backend/src/main/java/com/klabis/common/users/application/UserServiceImpl.java#findUserByAnyUsername.

## B07-C15

- **test:** backend/src/test/java/com/klabis/common/users/application/PermissionServiceTest.java#{shouldCreateNewPermissionsWhenUserHasNoExistingPermissions(117), shouldPreserveUserIdWhenUpdatingAuthorities(263)}
- **asserts:** Standard authorities merged for a new record; user id preserved.
- **problem:** Same inputs and assertions as sibling tests.
- **target:** backend/src/test/java/com/klabis/common/users/application/PermissionServiceTest
- **action:** remove (117 duplicate of shouldAlwaysPersistStandardAuthoritiesEvenWhenNotInRequest(95): both empty record + {MEMBERS_MANAGE}; add the userId check there. 263 duplicate of shouldUpdateUserAuthoritiesWithValidAuthorities(45), which verifies userId)
- **why:** backend/src/main/java/com/klabis/common/users/application/PermissionServiceImpl.java:212-232.

## B07-C17

- **test:** backend/src/test/java/com/klabis/common/users/UserPermissionsTest.java#{shouldGrantAuthority(86), shouldGrantAuthorityIdempotently(104), shouldFailToGrantNullAuthority(120), shouldRevokeAuthority(131), shouldRevokeAuthorityIdempotently(146), shouldFailToRevokeNullAuthority(162), shouldHaveReadableToString(299)}
- **asserts:** grant/revoke behaviour and toString.
- **problem:** grantAuthority and revokeAuthority have no production caller; toString test is trivial.
- **target:** none
- **action:** remove only shouldHaveReadableToString(299) (no replacement: trivial toString); the grantAuthority/revokeAuthority tests belong to remove-unused-backend-code
- **why:** grep of backend/src/main finds grantAuthority/revokeAuthority only at their definitions in common/users/domain/UserPermissions.java.

## B07-C18

- **test:** backend/src/test/java/com/klabis/common/users/domain/UserPermissionsGrantFormTest.java#{shouldRejectAuthorityNotGrantableOverAll(21), shouldAcceptAuthoritiesGrantableOverAll(33), shouldAcceptAllGrantableAuthoritiesOnEveryWritePath(41)}
- **asserts:** A non-grantable authority is rejected, naming only the offender.
- **problem:** Calls the package-private helper requireGrantableOverAll with an invented grantable set instead of the aggregate API.
- **target:** backend/src/test/java/com/klabis/common/users/UserPermissionsTest
- **action:** rewrite: move into UserPermissionsTest: create()/replaceAuthorities with MEMBERS_EDIT_PROFILE throws and names only it; drop 33 (covered by 41)
- **why:** backend/src/main/java/com/klabis/common/users/domain/UserPermissions.java: constructor and replaceAuthorities call the helper with Authority.grantableOverAll().

## B07-C19

- **test:** backend/src/test/java/com/klabis/common/users/AuthorityTest.java#lines 103,114,125,134,144,153,162,169,176,184
- **asserts:** Per-authority wire value and non-assignability.
- **problem:** Repeats the parameterized metadata table (50) and derived lists (66, 81, 91); wire values written as five separate tests.
- **target:** backend/src/test/java/com/klabis/common/users/AuthorityTest
- **action:** rewrite: one parameterized wire-value test (103,114,125,134,162: getValue/fromString); remove 144,153,169,176,184 (duplicates of shouldDeclareTargetTypeAndGrantForms(50) + shouldDeriveAssignableAuthoritiesFromGrantForms(66) + shouldDeriveGrantableOverAllFromGrantForms(81) + shouldHaveExpectedAuthoritiesHoldableOverTargets(91))
- **why:** backend/src/main/java/com/klabis/common/users/Authority.java derives the lists from grant forms.

## B07-C20

- **test:** backend/src/test/java/com/klabis/common/users/UserIdTest.java#lines 40-72, 80, 91, 100, 109, 118; backend/src/test/java/com/klabis/common/users/UserCreatedEventTest.java#shouldCreateEventWithExplicitValues(82), null-field tests(102-158), isPendingActivation(211,223)
- **asserts:** Record construction, equality, toString, null/blank rejection.
- **problem:** Tests compiler-generated record members; same matrix as separate methods.
- **target:** UserIdTest, UserCreatedEventTest
- **action:** remove 80,91,100 and event 82 (no replacement: record equals/hashCode/toString/accessors), 109,118 (duplicates of shouldCreateUserIdWithValidUUID(14)); parameterize 40/48/56, 64/72, 102-158, 211/223
- **why:** UserId and UserCreatedEvent are records; only the compact-constructor checks and custom toString (PII) are hand written.

## B07-C21

- **test:** backend/src/test/java/com/klabis/authorizationserver/OidcIdTokenGenerationTest.java#{shouldCreateAuthorizationServerSettings(33), shouldProvideJwtCustomizer(46)}
- **asserts:** Bean factory methods return non-null; issuer copied.
- **problem:** Framework wiring; isNotNull on a lambda cannot fail.
- **target:** backend/src/test/java/com/klabis/authorizationserver/AccessTokenAuthoritiesClaimTest
- **action:** remove (46 duplicate of AccessTokenAuthoritiesClaimTest, which calls jwtCustomizer(); 33 no replacement: one-line builder Move SimpleObjectProvider (same file) to its own file first
- **why:** AccessTokenAuthoritiesClaimTest.java:25 uses SimpleObjectProvider.

## B07-C22

- **test:** backend/src/test/java/com/klabis/authorizationserver/OidcFlowCrossModuleTest.java#shouldCompleteOidcFlow_authorize_token_userinfo(92)
- **asserts:** Discovery, authorize, token, userinfo.
- **problem:** Permanently @Disabled (pre-PKCE flow); never runs.
- **target:** backend/src/test/java/com/klabis/authorizationserver/OidcAltUsernameLoginTest, backend/src/test/java/com/klabis/authorizationserver/AccessTokenAudienceFlowTest
- **action:** remove (no replacement for the discovery metadata step; login/token/id-token claims are in OidcAltUsernameLoginTest#tokensCarryUsernameForUsernameLogin(93), userinfo sub in AccessTokenAudienceFlowTest#oidcOnlyTokenIsNotForTheApi(96))
- **why:** @Disabled at the method.

## B07-C23

- **test:** backend/src/test/java/com/klabis/common/authorization/InvocationRulesTest.java#{shouldKeepOneTargetParameterPerKind(29), shouldHaveNoTargetsWithoutTargetIdParameters(41), shouldRejectTwoTargetParametersOfTheSameKind(48)}; backend/src/test/java/com/klabis/common/authorization/AuthorizationSnapshotTest.java#shouldCoverTargetCreatedLater(42)
- **asserts:** Target parameter extraction; over-all grant covers any target.
- **problem:** Dedicated test of a package-private record; 42 repeats 32.
- **target:** backend/src/test/java/com/klabis/common/authorization/AuthorizationEvaluatorTest
- **action:** remove (duplicates of AuthorizationEvaluatorTest CanInvokeWithSeveralTargets 413-453, same method shapes; 42 duplicate of shouldCoverEveryTarget(32))
- **why:** backend/src/main/java/com/klabis/common/authorization/InvocationRules.java is used only by AuthorizationEvaluator.canInvoke/isGuarded.

## B07-C24

- **test:** backend/src/test/java/com/klabis/common/users/infrastructure/TokenCleanupJobTest.java#deletesExpiredTokens(20); backend/src/test/java/com/klabis/common/users/infrastructure/restapi/AuthorityToDtoConverterTest.java#shouldCoverEveryDomainAuthority(23)
- **asserts:** Job returns the service result; DTO converter covers the wire enum.
- **problem:** Trigger delegation needs no test; dedicated converter test for a converter with no production use.
- **target:** none
- **action:** remove only TokenCleanupJobTest#deletesExpiredTokens (no replacement: one-line @ScheduledJob delegation, cleanup logic is in PasswordSetupServiceTest 557-579); the converter test belongs to remove-unused-backend-code
- **why:** backend/src/main/java/com/klabis/common/users/infrastructure/TokenCleanupJob.java; PermissionController.java:73 uses Authority::getValue; KlabisConversionServiceAdapter#mapAuthorityToAuthority(domain) has no caller.

## B07-C25

- **test:** backend/src/test/java/com/klabis/common/users/passwordsetup/PasswordSetupControllerTest.java#shouldRejectRequestWithBlankToken(305, validate endpoint)
- **asserts:** Blank token parameter gives 400.
- **problem:** Asserts the localized Czech constraint message including the regex text.
- **target:** same
- **action:** rewrite: assert the parameter/field key, not the message
- **why:** testing-guide: assert field key, not localized text.
