# Tasks — align modules with Modulith Insight

## 1. Test infrastructure — auto-proxy creator leak (D1)

- [x] 1.1 Change `HasAuthorityAspectTest.HasAuthorityInterceptorTestConfiguration` to `@TestConfiguration` and import it explicitly in its test. Check `SnapshotAuthoritiesInMethodSecurityTest` and `HasAuthorityMethodInterceptorTargetTest` for the same leak and fix them the same way if needed.
- [x] 1.2 Verify that no full-context test fails with `NoUniqueBeanDefinitionException … AbstractAutoProxyCreator` (for example `LocalDevRefreshTokenFlowTest`, `OidcLogoutTest`, `AccountOwnerAccessIntegrationTest`).

## 2. Test infrastructure — `common` without a module (D6)

- [x] 2.1 Add `CommonComponentsTestConfiguration`: a component scan of `com.klabis.common` with an exclude filter mirroring Boot's `TestTypeExcludeFilter`, without `TypeExcludeFilter`. Meta-import it from `@KlabisModuleTest`.
- [x] 2.2 Add a test asserting that a `@KlabisModuleTest` context contains a `common` bean (for example `TaggingPort`) and does not contain a known nested test configuration from a `common` test.
- [x] 2.3 Verify that module tests with missing `Clock`, `TaggingPort`, `GroupJdbcRepository` or `TemplateRenderer` start again (sync, members, calendar, groups, notifications tests). This includes the `@TestBean Clock` overrides in `SyncSchedulerTest` and `SyncHistoryRetentionJobTest`.
- [x] 2.4 Add `ModuleTypesExcludeFilter` (excludes types belonging to any `ApplicationModule`) and the `@CommonSliceTest` annotation that registers it via `@TypeExcludeFilters`.
- [x] 2.5 Replace `@ModuleSlicing(module = "common")` in `CommonWebMvcTest` and `CommonInfrastructureWebMvcSetup` with `@CommonSliceTest`.
- [x] 2.6 Replace `@KlabisModuleTest(module = "common")` (`EventLoggingTests`, `ModularEventsTest`) and `@KlabisModuleTest` on classes in `common.*` packages (`MdcFilterIntegrationTest`, `CustomMetricsIntegrationTest`, `HalFormsExpectationsTest`, `HalFormsSupportOptionsDefTest`, `EnumOptionsAutoConfigurationTest`, `OidcUserInfoEndpointTest`, `PasswordSetupRequestSecurityIntegrationTest`) with `@SpringBootTest` + `@CommonSliceTest`, or with the existing common setup annotations.
- [x] 2.7 Verify that no test fails with "Unable to find module common" or "is not part of any module". Assertions stay unchanged.

## 3. Group API placement (D2)

- [x] 3.1 Extend `openApiModule` (buildSrc) with optional `apiPackage` and `apis` (tag filter) parameters and a models-only mode. Keep current behaviour as the default.
- [x] 3.2 Register the `groups` task as models-only, plus `freegroupApi` (tags `Groups`, `Invitations` → `groups.freegroup.infrastructure.restapi`) and `traininggroupApi` (tag `TrainingGroups` → `groups.traininggroup.infrastructure.restapi`). Verify that the generated APIs import models from `common.groups.infrastructure.restapi`. If the tag filter does not work, apply the D2 fallback and note it here.
- [x] 3.3 Update the imports in `FreeGroupController`, `PendingInvitationsController`, `TrainingGroupController`, `FreeGroupItemPostprocessors`, `MemberTrainingGroupLinkProcessor` and other users of the moved APIs.
- [x] 3.4 Move the `FREE` / `TRAINING` group-link branches from `MembersExceptionHandler` into `FreeGroupExceptionHandler` / `TrainingGroupExceptionHandler`. Verify that the problem responses (type, parameters, links) are unchanged in the existing exception tests.
- [x] 3.5 Verify that `common` has no import of any module package, including generated sources: grep `build/generated/openapi/*/…/com/klabis/common`.

## 4. Ports for cross-module links and options (D3)

- [x] 4.1 Extend `members.MemberLinks` with `memberOptions()` and group-member options (resolve the open question: `MemberLinks` vs. a separate port). Implement it in `MemberLinksAdapter`.
- [x] 4.2 Replace `methodOn(MembersApi…)` / `methodOn(GroupMemberOptionsApi…)` / `GroupRole` usages in events, finance, groups (freegroup, traininggroup) and membershipfees with `MemberLinks`.
- [x] 4.3 Add the `events.EventLinks` port and its adapter, and switch `CalendarController` to it.
- [x] 4.4 Add the `groups.traininggroup.TrainingGroupLinks` port and its adapter, and switch `EventRegistrationController` to it.
- [x] 4.5 Verify that the WebMvc and integration tests of the affected controllers pass with unchanged link and options assertions.

## 5. Member link contributors (D4)

- [ ] 5.1 Add `members.MemberLinkContributor`, and in `members.infrastructure.restapi` add processors for `MemberDetailsResponse` / `MemberSummaryResponse` that apply all contributors.
- [ ] 5.2 Convert `AccountMemberDetailLinkProcessor` / `AccountMemberSummaryLinkProcessor` (finance), `MemberFeeHistoryLinkProcessor` (membershipfees) and `MemberTrainingGroupLinkProcessor` (traininggroup) into contributors. Keep the rels and the authorization conditions.
- [ ] 5.3 Verify that member detail and list responses contain the same `account` / `feeHistory` / `trainingGroup` links for the same users, using the existing access integration tests (`AccountOwnerAccessIntegrationTest`, `MemberFeeHistoryAccessIntegrationTest`, `GuardianTrainingGroupDetailIntegrationTest`, …).

## 6. Sync REST SPI (D5)

- [ ] 6.1 Move `SyncEntityDescriber` and `EntityDescription` to `com.klabis.sync`, and update the implementations in events and members.
- [ ] 6.2 Extract the `com.klabis.sync.SyncLinks` port (`@PrimaryPort`), turn the current class into its adapter in `sync.infrastructure.restapi`, and update callers in events and members.
- [ ] 6.3 Verify that the sync and events/members sync link tests pass unchanged.

## 7. Module structure gate

- [ ] 7.1 Run `ModuleStructureVerificationTest` and `FinanceModuleStructureTest`. Fix any remaining cross-module `restapi` reference using the patterns from sections 4–6, without adding allowed dependencies or named interfaces for `restapi`.
- [ ] 7.2 Update the Javadoc of `ModuleStructureVerificationTest` and `common/package-info.java` to describe the new rules.

## 8. Observability cleanup (D7)

- [ ] 8.1 Remove the `Tracer` dependency and the MDC trace writes from `RequestLoggingFilter` and `MvcConfiguration`. Adjust `RequestLoggingFilterTest`: trace id coverage moves to an integration test that asserts `traceId` in MDC/log output during a traced API request.
- [ ] 8.2 Replace `TracedRequestFilter` / `TracedRequestScope` with the single `ObservationPredicate` from D7 (traced path prefixes for server requests, no root observations except scheduled tasks). Delete both classes.
- [ ] 8.3 Verify with the `metrics` profile locally: an actuator scrape produces no trace and no JDBC/security spans; an API request produces a server span with security and JDBC children and Insight module spans; a scheduled job produces its own trace. Check in Tempo via Grafana.
- [ ] 8.4 Check the remaining manual instrumentation (for example `CustomMetricsTrackingAspect`, `@Observed` usages) against Boot/Modulith defaults, and remove any duplicates.

## 9. Documentation and final verification

- [ ] 9.1 Add an ADR to `docs/design-decisions.md`: `common` is not a module and depends on no module; `restapi` is private; cross-module links go through ports and member link contributors; group APIs are generated next to their implementor.
- [ ] 9.2 Update the `backend-patterns` skill rules on cross-module HAL links and processors on foreign DTOs.
- [ ] 9.3 Run the full backend test suite (final run with Modulith test optimizations disabled) and confirm 0 failures.
- [ ] 9.4 Run the frontend lint and build to confirm that the generated `klabis-full.json` and the frontend types are unchanged.
