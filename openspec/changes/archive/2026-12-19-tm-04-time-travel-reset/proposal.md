# Proposal

## Why

Time travel (tm-03) lets testers move the application time forward, but never back: once a tester has travelled, the only way to get a clean "today" again is to restart the test environment. Simply resetting the clock is not enough, because data created while travelling (finished events, closed fee selections, registrations dated in the future) would then lie in the application's future. Testers need a way to return to real time together with the data exactly as it was before they started travelling.

## What Changes

- When time travel starts (the application time moves from real time to one day ahead), the application keeps an untouched copy of all business data as it was at that moment. There is at most one such copy and it exists only while time travel is active.
- New action **"Reset"** in the top bar, before the application time, for the system administrator while time travel is active. After a confirmation dialog it returns the application to real time and to the data kept when time travel started — everything created, changed or deleted while travelling is discarded.
- Time travel cannot be enabled together with ORIS synchronization: data sent to ORIS while travelling could not be taken back by the reset. The application refuses to start with both.
- Sign-in sessions are not part of the kept data: users who signed in during time travel stay signed in after the reset.
- If no kept copy exists (should not happen), the reset still returns the application to real time but keeps the current data and records an error in the application log.
- The application time in the top bar is **highlighted** while time travel is active and shown in the normal menu colours when the application runs on real time.
- Users who are not system administrators see the application time **only while time travel is active**. The system administrator sees it always (to be able to start time travel).
- **BREAKING (spec)**: the requirement "Time Never Moves Backwards" is replaced — time may return to real time, but only through the reset, which also returns the data.

```mermaid
stateDiagram-v2
    [*] --> RealTime
    RealTime --> Travelling: "+1 den" (keep copy of data)
    Travelling --> Travelling: "+1 den"
    Travelling --> RealTime: "Reset" (confirm, return kept data, discard copy)
```

## Capabilities

### New Capabilities

_None._

### Modified Capabilities

- `time-travel`: adds the reset back to real time with data returned to the start of travelling; application time visible to non-administrators only while travelling; highlighted time while travelling; replaces "Time Never Moves Backwards".

## Impact

- **Backend** `common.timetravel`: reset use case, starting/ending the kept data copy, new `resetTime` affordance and endpoint in `docs/openapi/spec/timetravel.yaml`, offset reported to every user so the frontend can decide visibility.
- **Backend infrastructure**: an H2 database snapshot stored as a script file when time travel starts and replayed into the same database on reset (H2 only — the only database in use); OAuth2 authorizations are carried over the restore. Only with the `time-travel` profile; DataSource wiring unchanged.
- **Frontend**: `TimeTravelIndicator` — reset button with confirmation dialog, highlight while travelling, visibility rules; full data refetch after the reset.
- **PostgreSQL**: not supported by this change (not deployed anywhere yet); solved when PostgreSQL is introduced.
