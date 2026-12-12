# Proposal

## Why

Many rules in Klabis depend on dates passing: registration deadlines, event completion, membership fee selection deadlines, members coming of age. Testing them in a running application today means waiting days in real time. Testers need to move the application's time forward on demand, as the automated tests already do with a fixed `Clock`. This must never be possible in production.

## What Changes

- **Time travel behind a Spring profile (`time-travel`).** Without the profile the application uses the real system clock, offers no way to shift time and shows no application time. With the profile active the application time is real time plus a stored offset.
- **Forward only, one whole day at a time.** A user with `SYSTEM:ADMINISTRATOR` can advance the application time by one calendar day. It can never move backwards, so the application never holds data dated "in the future" of its own time. No confirmation dialog.
- **The offset survives a restart.** It is stored through the system settings store introduced by `tm-02-system-administrator-authority`.
- **Shifting time takes effect immediately.** After each shift the system announces that time has advanced, and the date-driven work (completing past events, closing the fee selection, coming of age) runs straight away, before the shift is answered, instead of waiting for its next real-time schedule.
- **Application time in the top bar.** With the profile active, every signed-in user sees the application's current date and time in the top bar. A system administrator also sees the "+1 den" button.
- **The frontend uses the application's time.** With the profile active, the API root links to a dedicated time-travel resource that returns the application time and the offset. Without the link the frontend uses the browser time unchanged. The frontend derives "now" from it (calendar default month, default years of filters and the attendance overview, minor check, relative dates), so the UI and the backend agree on what "today" is.

```mermaid
sequenceDiagram
    actor SA as System administrator
    participant UI as Frontend top bar
    participant ROOT as GET /api
    participant TT as /api/time-travel
    participant JOBS as Date-driven jobs
    UI->>ROOT: load root
    ROOT-->>UI: link timeTravel (only with profile)
    UI->>TT: GET
    TT-->>UI: applicationTime, offset, advanceTime template
    SA->>UI: clicks "+1 den"
    UI->>TT: POST
    TT->>TT: offset + 1 day, stored
    TT->>JOBS: time advanced (synchronous)
    JOBS->>JOBS: complete events, close fee selection, age-out minors
    TT-->>UI: new applicationTime, offset
```
## Capabilities

### New Capabilities

- `time-travel`: moving the application's time forward in test environments. Covers the profile gate, who may advance time and by how much, forward-only rule, persistence across restart, immediate effect on date-driven work, and how the application time is shown and used in the user interface.

### Modified Capabilities

None. Existing date rules keep their wording ("today", "after the deadline"). They now evaluate against the application time, which equals real time unless the profile is active.

## Impact

- Backend: new `common.timetravel` package (time offset, time-travel service installing a shifted source of the application clock from `tm-01`, offset stored through `SystemSettings` from `tm-02`), new `/api/time-travel` resource with the `advanceTime` affordance, `timeTravel` root link, new "time advanced" event with synchronous listeners in events, membership fees and members that trigger their date-driven jobs.
- Frontend: `useNow()` hook based on the time-travel resource (browser time when the root has no `timeTravel` link), top bar clock and "+1 den" button, about six places switched from `new Date()` to `useNow()`, queries invalidated after advancing.
- Configuration: new `time-travel` profile, enabled only on test environments and optionally in `runLocalEnvironment.sh`.
- Depends on `tm-01-refactor-clock-injection` (without it the shifted clock does not reach most rules) and `tm-02-system-administrator-authority` (authority and settings table).
- Relation to `introduce-quartz-scheduler`: if the jobs move to Quartz, the "time advanced" listeners trigger the Quartz jobs instead of calling the application ports directly.
