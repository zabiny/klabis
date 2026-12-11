## Why

Only about a fifth of the backend reads the current time through the shared `Clock` bean; the rest (~80 calls in ~50 classes) calls `Instant.now()` / `LocalDate.now()` directly. Registration deadlines, event completion, coming of age and similar rules therefore cannot be driven by a controlled clock. This blocks `tm-03-time-travel-clock`, which shifts the application's time forward for testing, and it keeps such rules harder to test than they need to be.

## What Changes

Every place where the current time feeds a business rule or a business timestamp obtains it from the injected `Clock`. Technical time stays on the real system clock.

```mermaid
flowchart LR
    CLK["Clock bean<br/>(still the system clock)"]
    A["A: business rules<br/>deadlines, age, event state,<br/>default periods, jobs"]
    B["B: business timestamps<br/>domain event occurredAt,<br/>audit metadata, membership since"]
    C["C: technical time<br/>tokens, metrics, GDPR access audit"]
    REAL["real system time"]
    CLK --> A
    CLK --> B
    REAL --> C
```

- **A – business rules** (move to `Clock`):
  - events: `Event`, `EventRegistration`, `EventRegistrationService`, `RegistrationEligibility`, `RegistrationManagementQuery`, `EventRepositoryAdapter`, `MemberRegistrationBlockRepositoryAdapter`, `EventController`, `DashboardUpcomingRegistrationsLinkProcessor`, `EventCompletionScheduler`, `EventsDataBootstrap`
  - members: `Member`, `PersonalInformation`, `MinorAgeOutJob`, `GuardianCandidatesService`, `MembersDataBootstrap`
  - finance: `DepositService`, `ChargeService`, `ReverseService`, `MemberAccountController`
  - membership fees: `YearlyFeeChargeMarkerRepositoryAdapter`
  - groups: `Invitation`
  - calendar: `CalendarController`, `IcalFeedController` (the date window of the feed, not the feed token)
  - oris: `OrisController`
- **B – business timestamps** (move to `Clock`): `occurredAt` of the module domain events (`MemberCreatedEvent`, `UserCreatedEvent`, `Event*Event`, `MemberRegisteredForEventEvent`, `MemberUnregisteredFromEventEvent`, `RegistrationEditedEvent`, `DisciplineArchivedEvent`, `FreeGroup*Event`, `TrainingGroupCreatedEvent`, `MemberPlacedInTrainingGroupEvent`, `MemberMovedBetweenTrainingGroupsEvent`), `AuditMetadata`, `GroupMembership`.
- **C – technical time** (stays on real time, deliberately unchanged): `PasswordSetupToken` and its repository adapter, `CalendarFeedToken`, `NotificationDevice`, `CustomMetricsTrackingAspect`, `BirthNumberAccessedEvent` (a GDPR access record must state when the access really happened). Security and OAuth2 token lifetimes are untouched.
- Aggregates, value objects and domain event records, which cannot get a bean injected, read the time from a single process-wide application clock that the `Clock` bean also delegates to (see design.md D1).
- A guard (ArchUnit rule or equivalent) prevents new direct `now()` calls outside an explicit allow-list for category C.

## No Behavior Change Justification

The `Clock` bean stays `Clock.systemDefaultZone()`, so every converted call returns the same instant as before. Only the source of the value changes.

**Specs reviewed:**
- `openspec/specs/events/spec.md`, `event-registrations/spec.md`: unaffected, because deadlines and event completion evaluate against the same current time.
- `openspec/specs/members/spec.md`, `legal-guardians/spec.md`: unaffected, because age and coming of age are computed from the same date.
- `openspec/specs/membership-fees/spec.md`, `member-accounts/spec.md`: unaffected, because transaction and charge dates are unchanged.
- `openspec/specs/user-groups/spec.md`, `calendar-items/spec.md`, `attendance-overview/spec.md`, `notifications/spec.md`: unaffected, because timestamps and default periods are unchanged.
- `openspec/specs/users-authentication/spec.md`: unaffected, because token time stays on the system clock (category C).

**Why no spec update is needed:** this is a pure dependency-injection refactoring. Tests can now pin the time with a fixed `Clock` where they previously relied on the real date.

## Impact

- Backend only: the module domains listed above, their application services and the tests that construct those aggregates or events (constructor/factory signatures gain a time or `Clock` argument).
- No API, database or frontend change.
- Prerequisite for `tm-03-time-travel-clock`. Independent of `tm-02-system-administrator-authority`.
