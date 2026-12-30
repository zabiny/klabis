# B06: common: security, ui, mvc, encryption

Line numbers are those of the reviewed version and may drift; the method name decides.

## B06-P1

- **test:** backend/src/test/java/com/klabis/common/ui/WebContentRoutingIntegrationTest.java#silentRenewHtmlIsReachable (line 104)
- **asserts:** GET /silent-renew.html with Accept text/html returns 200 with the "Silent Renew" page.
- **problem:** Same request and assertions repeated in another @SpringBootTest method of the same class (same layer).
- **target:** backend/src/test/java/com/klabis/common/ui/WebContentRoutingIntegrationTest.java#filterPreservesSuccessfulHtmlResponses (line 154)
- **action:** remove (duplicate of #filterPreservesSuccessfulHtmlResponses, which also asserts not forwarded to /index.html and no SPA root)
- **why:** Identical path and Accept header; the other method is a strict superset.

## B06-P2

- **test:** backend/src/test/java/com/klabis/common/logging/MdcFilterIntegrationTest.java#shouldCleanupMDCAfterRequest (line 71)
- **asserts:** MDC is empty after an unauthenticated API request.
- **problem:** @SpringBootTest -> plain unit. MockMvc and the test run on one thread, so the test also passes if RequestLoggingFilter is not registered at all; the filter cleanup is already proven without Spring.
- **target:** backend/src/test/java/com/klabis/common/logging/RequestLoggingFilterTest.java#skipsAnonymousAuthentication, #clearsMdcWhenChainThrows
- **action:** remove (duplicate of RequestLoggingFilterTest#skipsAnonymousAuthentication; the second integration test keeps the tracing wiring)
- **why:** backend/src/main/java/com/klabis/common/logging/RequestLoggingFilter.java removes its keys in finally; the unit tests run it for real. The only extra is that framework tracing leaves no traceId behind.

## B06-C1

- **test:** backend/src/test/java/com/klabis/common/security/OidcUserInfoEndpointTest.java (all 6 tests, class @Disabled at line 58)
- **asserts:** /userinfo claims per scope and 401/403 for bad tokens.
- **problem:** Class is @Disabled ("not updated after PKCE migration"): the tests can never fail. It also uses the pre-PKCE client-secret flow and a client_credentials client "test".
- **target:** backend/src/test/java/com/klabis/authorizationserver/KlabisAuthorizationServerCustomizerTest.java (customizeOidcUserInfo, lines 259-393)
- **action:** remove (duplicate of KlabisAuthorizationServerCustomizerTest "should add only is_member=false for user without member" (338) and "should not add profile/email claims without ... scope" (356, 375); no replacement for expired token / missing header / missing openid scope: Spring Authorization Server behaviour)
- **why:** Claim content is decided by the customizer and tested there at unit level; AccessTokenAudienceFlowTest#oidcOnlyTokenIsNotForTheApi calls /userinfo for real.

## B06-C2

- **test:** backend/src/test/java/com/klabis/common/observability/MonitoringEndpointsTests.java#healthEndpointIsAccessible, #infoEndpointIsAccessible, #modulithEndpointIsAccessible (class @Disabled at line 76)
- **asserts:** Actuator health, info and modulith endpoints answer.
- **problem:** Class is @Disabled: the tests never run.
- **target:** backend/src/test/java/com/klabis/common/observability/ActuatorMetricsTest.java#healthStaysPublic
- **action:** remove (no replacement: info/modulith are framework endpoints; health reachability is asserted by ActuatorMetricsTest#healthStaysPublic, only as "not 401/403")
- **why:** Disabled tests give no coverage.

## B06-C3

- **test:** backend/src/test/java/com/klabis/common/ui/HalCollectionCrossModuleLeakIntegrationTest.java#legalGuardianGroupsCollectionCarriesOnlyItsOwnAffordanceWhenEmpty (line 49), #legalGuardianGroupsCollectionStaysIsolatedAfterAnotherCollectionEndpoint (line 69)
- **asserts:** _templates.createLegalGuardianGroup is absent.
- **problem:** No method or spec operation named createLegalGuardianGroup exists, so this assertion is always true.
- **target:** same test class
- **action:** rewrite (delete the two createLegalGuardianGroup lines; the other template names exist and keep the test meaningful)
- **why:** grep of backend/src/main and docs/openapi/spec finds no createLegalGuardianGroup.

## B06-C4

- **test:** backend/src/test/java/com/klabis/common/ui/HalFormsCustomizationTest.java#patchWithoutRequireIsNotDisguised (line 115)
- **asserts:** HalFormsSupport.PutDisguise.neededBy(PATCH, none()) is empty.
- **problem:** Tests a package-private internal enum, not an entry point; the test itself notes the serialized template looks the same either way.
- **target:** backend/src/test/java/com/klabis/common/ui/HalFormsCustomizationTest.java#patchWithoutRequire
- **action:** remove (no replacement: internal decision with no observable effect; rendered behaviour asserted by #patchWithoutRequire)
- **why:** backend/src/main/java/com/klabis/common/ui/HalFormsSupport.java:138-160 PutDisguise is an implementation detail of klabisAfford.

## B06-C5

- **test:** backend/src/test/java/com/klabis/common/security/fieldsecurity/FieldLevelAuthorizationTest.java (all methods annotated @WithMockUser, lines 200-600, 18 occurrences); #userWithoutAuthoritySeesOnlyPublicField (line 480)
- **asserts:** Field visibility and PATCH authorization for users with/without authorities.
- **problem:** Uses @WithMockUser, which testing-guide.md forbids: the principal is never a KlabisJwtAuthenticationToken in production, so the tests exercise a path that cannot occur. #userWithoutAuthoritySeesOnlyPublicField then only repeats #userWithoutGrantSeesOnlyPublicField (line 459) with that principal.
- **target:** same class, @WithKlabisMockUser
- **action:** rewrite (switch to @WithKlabisMockUser(authorities=...)) and remove #userWithoutAuthoritySeesOnlyPublicField (duplicate of #userWithoutGrantSeesOnlyPublicField)
- **why:** testing-guide.md, section Security: "Never use @WithMockUser". No other test file in the repository uses it.

## B06-C6

- **test:** backend/src/test/java/com/klabis/common/patch/JsonNullableValidationTest.java (all 14 tests)
- **asserts:** JSR 303 constraints apply to JsonNullable fields, via META-INF/services discovery according to the class Javadoc.
- **problem:** Tests third-party code (org.openapitools JsonNullableJakartaValueExtractor + Hibernate Validator). The extractor is registered explicitly (addValueExtractor), so deleting the project META-INF/services file would not fail it: it passes for the wrong reason.
- **target:** backend/src/test/java/com/klabis/common/validation/MoneyTextTest.java#validatesTheContentOfJsonNullable
- **action:** remove (no replacement: library constraint semantics; the project wiring is covered by MoneyTextTest#validatesTheContentOfJsonNullable, which uses Validation.buildDefaultValidatorFactory())
- **why:** The only project artefact is backend/src/main/resources/META-INF/services/jakarta.validation.valueextraction.ValueExtractor; MoneyTextTest relies on its discovery.

## B06-C7

- **test:** backend/src/test/java/com/klabis/common/security/JwtParamsTest.java (all 17 tests)
- **asserts:** Factories, withers, grantedAuthorities() and toKlabisClaims() of JwtParams.
- **problem:** JwtParams is itself test code (backend/src/test/java/com/klabis/common/security/JwtParams.java): a dedicated test of a test fixture, covering record copying and one-line factories.
- **target:** none
- **action:** remove (no replacement: test helper; its output is exercised by every test using KlabisAuthenticationFactory / @WithKlabisMockUser)
- **why:** No production class named JwtParams exists.

## B06-C8

- **test:** backend/src/test/java/com/klabis/common/encryption/StringEncryptionConverterTest.java (all 12 tests)
- **asserts:** EncryptedString converters encrypt, decrypt, pass null through and round-trip birth numbers.
- **problem:** Dedicated test of package-private converters (testing-guide: no converter tests). Five RoundTrip birth-number cases are one behaviour written as separate tests; #shouldHandleCzechBirthNumberFormat, #shouldMaintainOriginalValueAfterEncryptDecryptCycle and Decryption#shouldDecryptEncryptedStringToOriginalValue use the identical input 900101/1235.
- **target:** backend/src/test/java/com/klabis/common/encryption/SharedEncryptionServiceTest.java; backend/src/test/java/com/klabis/members/infrastructure/jdbc/MemberRepositoryTest.java BirthNumberEncryptionAtRest (lines 193-225)
- **action:** remove (duplicate of SharedEncryptionServiceTest#shouldRoundTrip, #shouldHandleNull, #shouldBeNonDeterministic; add an empty-string round trip there first; no unit replacement for the converters' one-line delegation and null guard, persistence covered by MemberRepositoryTest, which is a DataJdbc test)
- **why:** backend/src/main/java/com/klabis/common/encryption/*Converter.java only null-check and delegate to EncryptionService.

## B06-C10

- **test:** backend/src/test/java/com/klabis/common/security/KlabisJwtAuthenticationTokenTest.java#shouldCreateTokenWithMemberIdNull (line 76), #shouldCreateTokenWithUserIdOnly (line 32), #shouldCreateTokenWithUserIdAndMemberId (line 53), #shouldExtendJwtAuthenticationToken (line 96), #shouldExposeSnapshotAuthoritiesAsGrantedAuthorities (line 133)
- **asserts:** Constructor arguments are returned by getters; authorities come from the snapshot.
- **problem:** #shouldCreateTokenWithMemberIdNull is identical to #shouldCreateTokenWithUserIdOnly; the others repeat KlabisJwtAuthenticationConverterTest, which builds the same token through the entry point; #shouldExtend... tests compile-time typing/super getter.
- **target:** backend/src/test/java/com/klabis/common/security/KlabisJwtAuthenticationConverterTest.java
- **action:** split (keep #shouldIdentifySelfByUserAndMemberId); remove the five, duplicates of #shouldConvertJwtWithUserIdOnly (47), #shouldConvertJwtWithUserIdAndMemberId, #shouldTakeUserAuthoritiesFromSnapshotNotFromClaim (65); no replacement for getToken() (superclass)
- **why:** backend/src/main/java/com/klabis/common/security/KlabisJwtAuthenticationConverter.java:52 returns new KlabisJwtAuthenticationToken; authorities mapping runs in the converter test.

## B06-C11

- **test:** backend/src/test/java/com/klabis/common/security/KlabisJwtAuthenticationConverterTest.java#shouldConvertJwtWithoutMemberId (line 200)
- **asserts:** A JWT without member_id yields a token with no member id.
- **problem:** Exact duplicate: same claims as #shouldConvertJwtWithUserIdOnly, which asserts the same plus more.
- **target:** backend/src/test/java/com/klabis/common/security/KlabisJwtAuthenticationConverterTest.java#shouldConvertJwtWithUserIdOnly
- **action:** remove (duplicate of #shouldConvertJwtWithUserIdOnly)
- **why:** Claims maps are identical (sub, user_id, authorities).

## B06-C12

- **test:** backend/src/test/java/com/klabis/common/mvc/MvcExceptionHandlerTest.java#constraintViolation (line 255)
- **asserts:** An empty ConstraintViolationException maps to 400 /errors/validation-failed.
- **problem:** Same input (new ConstraintViolationException("boom", Set.of())) as MvcExceptionHandlerConstraintViolationTest#shouldOmitParameterErrorsWhenNoViolations.
- **target:** backend/src/test/java/com/klabis/common/mvc/MvcExceptionHandlerConstraintViolationTest.java#shouldOmitParameterErrorsWhenNoViolations (line 65)
- **action:** remove (duplicate, after adding the type assertion to #shouldOmitParameterErrorsWhenNoViolations)
- **why:** Both call MvcExceptionHandler#handleConstraintViolationException.

## B06-C13

- **test:** backend/src/test/java/com/klabis/common/email/infrastructure/JavaMailEmailServiceAdapterTest.java#shouldHandleSendFailuresGracefully (line 146)
- **asserts:** A failing JavaMailSender does not make send() throw.
- **problem:** Covered by the next failure test, which would also fail on a thrown exception and additionally asserts the log.
- **target:** backend/src/test/java/com/klabis/common/email/infrastructure/JavaMailEmailServiceAdapterTest.java#shouldLogSendFailureWithoutPersonalData (line 162)
- **action:** remove (duplicate of #shouldLogSendFailureWithoutPersonalData)
- **why:** backend/src/main/java/com/klabis/common/email/JavaMailEmailService catches Exception; RuntimeException and MailSendException take the same branch.

## B06-C14

- **test:** backend/src/test/java/com/klabis/common/settings/OrisClubKeyManagementServiceTest.java#storeDelegates (line 21), #clearDelegates (29), #isSetDelegates (37)
- **asserts:** The service forwards each call to OrisClubKeyPort.
- **problem:** Tests one-line delegation (testing-guide: not tested).
- **target:** none
- **action:** remove (no replacement: one-line delegation; keep #hasNoGetter)
- **why:** backend/src/main/java/com/klabis/common/settings/OrisClubKeyManagementService.java: each method is a single forwarding call. Port behaviour is tested in OrisClubKeySettingsTest.
