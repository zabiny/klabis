## 1. Application clock foundation

- [x] 1.1 Write failing unit tests for `ApplicationClock` (default source is the system clock, `useSource` replaces it, `reset` restores the system clock, `today()` uses the source's zone), then implement it in `common`; verify the tests pass
- [x] 1.2 Make the `Clock` bean in `ClockConfiguration` return `ApplicationClock.asClock()`; verify with a test that a bean injecting `Clock` sees a source installed through `useSource`
- [x] 1.3 Add the test-support `FixedApplicationClockExtension` (pins the application time for one test, resets after each test); verify with a test that a pinned time does not leak into the next test

## 2. Events module

- [x] 2.1 Category A in the events domain (`Event`, `EventRegistration`) and application layer (`EventRegistrationService`, `RegistrationEligibility`, `RegistrationManagementQuery`): replace direct `now()` by `ApplicationClock` (domain) or injected `Clock` (beans); add or adjust tests that pin the time around a registration deadline and the excuse window; verify events module tests pass
- [x] 2.2 Category A in events infrastructure (`EventRepositoryAdapter`, `MemberRegistrationBlockRepositoryAdapter`, `EventController`, `DashboardUpcomingRegistrationsLinkProcessor`, `EventCompletionScheduler`, `EventsDataBootstrap`): inject `Clock`; verify a test that `EventCompletionScheduler` uses the clock's date
- [x] 2.3 Category B: `occurredAt` of the events domain events (`EventFinishedEvent`, `EventCancelledEvent`, `EventPublishedEvent`, `EventUpdatedEvent`, `MemberRegisteredForEventEvent`, `MemberUnregisteredFromEventEvent`, `RegistrationEditedEvent`, `DisciplineArchivedEvent`) from `ApplicationClock`; verify with a pinned-time test on one event factory and the events module tests

## 3. Members module

- [ ] 3.1 Category A in `Member`, `PersonalInformation` (age, minor check, date of birth in the future), `MinorAgeOutJob`, `GuardianCandidatesService`, `MembersDataBootstrap`; add tests pinning the time around an 18th birthday; verify members module tests pass
- [ ] 3.2 Category B: `MemberCreatedEvent` from `ApplicationClock`; keep `BirthNumberAccessedEvent` on real time (category C); verify members module tests pass

## 4. Finance and membership fees

- [ ] 4.1 Category A in `DepositService`, `ChargeService`, `ReverseService`, `MemberAccountController`, `YearlyFeeChargeMarkerRepositoryAdapter`: inject `Clock`; verify finance and membership fees module tests pass

## 5. Groups and common building blocks

- [ ] 5.1 `AuditMetadata`, `GroupMembership`, `Invitation` from `ApplicationClock`; verify with pinned-time tests on joining a group and accepting/cancelling an invitation
- [ ] 5.2 Category B: `UserCreatedEvent`, `FreeGroupDeletedEvent`, `FreeGroupInvitationEvent`, `FreeGroupMembershipChangedEvent`, `TrainingGroupCreatedEvent`, `MemberPlacedInTrainingGroupEvent`, `MemberMovedBetweenTrainingGroupsEvent` from `ApplicationClock`; verify groups and common module tests pass

## 6. Calendar and ORIS

- [ ] 6.1 `CalendarController` and `IcalFeedController` (date window, not the feed token) and `OrisController` (date range of offered ORIS events): inject `Clock`; keep `CalendarFeedToken` on real time; verify calendar and ORIS module tests pass

## 7. Regression guard and verification

- [ ] 7.1 Add an ArchUnit rule forbidding `Instant/LocalDate/LocalDateTime/ZonedDateTime/OffsetDateTime/LocalTime/Year/YearMonth.now()` without a `Clock` argument in `com.klabis..`, with an allow-list for category C (`PasswordSetupToken`, `PasswordSetupTokenRepositoryAdapter`, `CalendarFeedToken`, `NotificationDevice`, `CustomMetricsTrackingAspect`, `BirthNumberAccessedEvent`) and `ApplicationClock`; verify it passes and fails when a direct `now()` is added to a domain class
- [ ] 7.2 Run the full backend test suite and confirm no behaviour change (existing assertions unchanged, only mechanical updates)

## Workflow follow-up

- Review the change (code-review agent), run simplify over its commits, archive it and open the PR.
