## Why

The infrastructure layer should only adapt a technology (HTTP, JDBC, scheduler, Modulith events, ORIS, web push) to the application. An audit of all ~360 infrastructure classes found that about 40 of them do more:
- they decide what "today" is;
- they compute business defaults;
- they run transaction scripts over several ports and repositories;
- they evaluate business and access rules in Java.

The consequences:
- **Rules are scattered.** The same rule lives in a controller, a postprocessor and an adapter. For example, the current-month calendar window is computed four times, and the "nearest relevant deadline" is computed both in SQL and in `RegistrationDeadlines`.
- **Rules are untestable below the web layer.** Listeners and schedulers that select data, loop and save can only be tested through Spring wiring.
- **Time is decided in the wrong place.** `tm-03-time-travel-clock` needs every date-driven job to be triggerable as an application call without a date argument. Today the schedulers compute the date themselves, and listeners and controllers read the clock.

After `tm-01` application time is reachable from every layer. This change makes infrastructure stop reading it, without exception. It also moves the other application logic found in the audit to application services and domain objects.

## What Changes

- **No time in infrastructure.** No class in an `..infrastructure..` package reads `Clock`, `ApplicationClock` or `now()`.
  - Schedulers call port methods without a date.
  - The application layer resolves "today" for controllers, link processors and query filters, so the URLs of HAL links stay identical.
  - Technical real time (the iCal `DTSTAMP`, password setup token expiry) also moves behind the application layer.
- **Stamps are filled by auditing.** Repository adapters no longer stamp times: `blockedAt` of registration blocks and `charged_at` of yearly fee charge markers become `@CreatedDate` audit fields, filled through the application-time `DateTimeProvider` (PR #488).
- **Thin listeners, schedulers and jobs.** Each of them calls exactly one application port method:
  - the training-group placement listeners;
  - the free-group invitation cancellation on member suspension;
  - the ORIS discovery jobs for members, event registrations and disciplines (today `@Application` classes in infrastructure);
  - token cleanup;
  - e-mail and push notification delivery.
- **Thin controllers.** Controllers map HTTP to primary ports and build HAL links, nothing else. The following move to application services or domain methods:
  - business defaults: occurredAt today, ORIS region and date window, member status ACTIVE, calendar window;
  - view assembly: member detail, training group view, notification settings and feed, registrations list sorting, registration prefill;
  - access and visibility rules: training groups, free groups, guardian lists, member list filter, viewable finance accounts, draft events;
  - rules computed inline, such as `trainers.size() > 1` and the password confirmation.
  `OrisController` stops calling the ORIS client directly.
- **Synchronisation adapters are split.** The four `SynchronizationAdapter` implementations move to `<module>.application.sync` with their local side and projections. The ORIS side (client calls, DTO mapping) stays in `infrastructure.orissync` as secondary adapters behind new ports. ADR-005's `@Application`-in-infrastructure precedent is withdrawn.
- **Data bootstraps move to `application.bootstrap`.** The six `BootstrapDataInitializer` implementations seed data through ports and repositories, so they are application code.
- **Implementations of another module's port move to `application`.** This covers suspension blockers, the guardian cascade, the activation contact verifier and group participants. Their rules become domain predicates.
- **Enforcement.**
  - The hexagonal classification is completed: domain repositories become `@SecondaryPort`, and infrastructure packages are classified as primary or secondary adapters. The existing jMolecules `ensureHexagonal()` rule then forbids a controller, listener or scheduler to use a repository. New rules derive the classification from `implements` relations, never from names.
  - A new rule forbids time sources in primary and secondary adapters. Every class in infrastructure is a primary or secondary adapter; no `@Application` is left there. A further rule forbids ORIS client types in the application layer.
  - `backend-code.md`, the `backend-patterns` skill and ADR-016 are updated.

```mermaid
flowchart LR
    subgraph infrastructure
        C[REST controller<br/>link processor]
        L[listener / scheduler / job]
        R[JDBC adapter]
    end
    subgraph application
        S[application service<br/>decides today, defaults,<br/>orchestration, access]
    end
    subgraph domain
        D[aggregates<br/>rules, ApplicationClock]
    end
    C -->|one port call| S
    L -->|one port call| S
    S --> D
    S -->|repository port| R
```

## No Behavior Change Justification

**Specs reviewed:**
- `openspec/specs/calendar-items/spec.md`: unaffected. The default month window and the `collection`/root/next/prev links keep the same dates and URLs. Only where they are computed changes.
- `openspec/specs/dashboard/spec.md`: unaffected. The upcoming-registrations link keeps `dateFrom` = today.
- `openspec/specs/events/spec.md`, `event-registrations/spec.md`: unaffected. Roll-call link visibility, the deadline-within filter, event completion, registration sorting and fallbacks, registration prefill and the shared-services summary keep their rules. They are evaluated in the application layer instead.
- `openspec/specs/user-groups/spec.md`: unaffected. Automatic placement of new members and initial trainees, invitation cancellation on suspension, and visibility of training and free groups keep the same outcomes and the same 403/404 responses.
- `openspec/specs/members/spec.md`, `legal-guardians/spec.md`: unaffected. Coming of age, the member list status filter, member detail content, guardian list access and activation contact matching are unchanged.
- `openspec/specs/member-accounts/spec.md`, `membership-fees/spec.md`: unaffected. Default `occurredAt`, closing the fee selection and the yearly charge marker behave the same.
- `openspec/specs/notifications/spec.md`, `push-notifications/spec.md`: unaffected. Delivery policy, guardian copies, settings, feed and preferences return the same data.
- `openspec/specs/data-synchronization/spec.md`, `member-synchronization/spec.md`: unaffected. Discovery jobs run on the same schedules with the same selection. The split sync adapters read and write the same data, and their projections (and therefore change detection and conflict hashes) stay identical.

**Why no spec update is needed:**
Every item moves existing logic between layers of the backend. No request or response shape, status code, link URL, authorization outcome or business rule changes. Existing WebMvc, module and cross-module tests are the regression net. A moved rule gets its test at the new entry point (application service or domain) before the old code is removed.

## Impact

- Backend modules: events, members (incl. legal guardians and guardian groups), groups (training, free), calendar, oris, finance, membershipfees, notifications, sync, common (users, tagging).
- New or changed primary port methods; scheduler ports lose their date parameter. Tests calling `completeExpiredEvents(LocalDate)` and similar move to the application service with `@FixedApplicationClock`.
- Hexagonal annotations on repositories and infrastructure packages; new ArchUnit rules in `JMoleculesArchitectureTest`, frozen (`FreezingArchRule`) until the slices are done; `ApplicationClockArchitectureTest` allow-list changes (the iCal and password-token entries move from infrastructure to application classes).
- Documentation and agent guidance: ADR-016 and ADR-005 amendments plus a new ADR (infrastructure = technology adapters), `.claude/rules/backend-code.md` and `backend-tests.md`, the `backend-patterns`, `code-review`, `test-review` and `developer-manual-maintainer` skills, the developer manual, and a review of Claude memory files (outside the repository).
- No frontend, API spec or database change.
- Relation to other changes:
  - `tm-03-time-travel-clock`: its "time advanced" listeners call the date-less ports introduced here.
  - `introduce-quartz-scheduler`: Quartz jobs would wrap the same one-call triggers.
