# Design

## Context

See proposal.md for motivation. The relevant state of the code:

- `EventRegistration` is a value inside the `Event` aggregate with SI card, category, services, notes, `wantsToRentSi` and `missingInOris`. It has no participation state; unregistering removes it.
- ORIS synchronisation updates registration fields from ORIS and marks registrations missing in ORIS instead of deleting them.
- The accommodation list is a read model (`AccommodationListService`, `AccommodationList`) served by `getAccommodationList`, which also answers `Accept: text/csv` through `AccommodationListCsvRenderer` (UTF-8 BOM, semicolons). Access: `EventAffordanceSupport.canOverviewRegistrations` (registrations manager over all, or the coordinator authority over the event).
- The members spec "Effective Contact Of A Member" defines which telephone to show for a minor.
- Events become FINISHED through the automatic completion process after their date.
- The coordinator authority is `EVENTS_REGISTRATIONS_OVERVIEW` today; `manage-registrations-for-others` renames it to `EVENTS_MANAGE_REGISTRATIONS`. This design calls it "the coordinator authority" and works under either name.

## Goals / Non-Goals

**Goals:**
- One participation model inside the registration: an excuse and a presence mark; absence and attendance are derived.
- Klabis-only fields that ORIS synchronisation never touches.
- The two new lists reuse the accommodation list pattern, including its CSV renderer style.

**Non-Goals:**
- Notifications about excuses or absence.
- Roll-call for people who are not registered; the coordinator registers them first (part D).
- Statistics (part F) beyond exposing the derived state.

## Glossary

| Term | Meaning |
|------|---------|
| Omluvenka (excuse) | Reason and time recorded on a registration after the deadline; the member stays registered. |
| Prezenčka (roll-call) | The per-event list where the coordinator marks who is present. One per event. |
| Present | A registration checked in the roll-call. |
| Roll-call used | At least one registration of the event is present. |
| Participation state | Derived per registration: `EXCUSED`, `PRESENT`, `ABSENT` (roll-call used, not checked, not excused) or `ATTENDED_UNRECORDED` (roll-call not used, not excused). |

## Decisions

### D1. Excuse and presence live on `EventRegistration`

```mermaid
classDiagram
  class Event {
    excuseRegistration(MemberId, ExcuseReason, LocalDate today)
    withdrawExcuse(MemberId, LocalDate today)
    markPresence(MemberId, boolean present, LocalDate today)
    isRollCallUsed() boolean
    participationOf(MemberId) ParticipationState
  }
  class EventRegistration {
    Excuse excuse
    boolean present
  }
  class Excuse {
    ExcuseReason reason
    Instant excusedAt
  }
  class ParticipationState {
    <<enumeration>>
    EXCUSED
    PRESENT
    ABSENT
    ATTENDED_UNRECORDED
  }
  Event "1" *-- "*" EventRegistration
  EventRegistration o-- Excuse
  Event ..> ParticipationState
```

| Element | Change |
|---------|--------|
| `Excuse`, `ExcuseReason` | Added. Reason required, 1–500 characters. |
| `EventRegistration` | Changed: optional `excuse`, `present` flag. |
| `ParticipationState` | Added, derived only, never stored. |
| `Event` | Changed: excuse, withdraw, presence operations with their timing invariants; `isRollCallUsed`, `participationOf`. |

Invariants in `Event`: excuse and withdraw only for ACTIVE events, after the deadline and up to and including the event date; presence only from the event date on, for ACTIVE or FINISHED events, and never for an excused registration (excusing clears `present`). Excusing an already excused registration replaces the reason.

*Alternative:* a separate participation aggregate. Rejected: it would duplicate the registration lifecycle, and the counts are small.

### D2. "Roll-call used" is derived, not stored

Absence depends on whether anybody was checked. Deriving it from the registrations avoids a second flag that could disagree with them. Unchecking the last present member returns the event to "not used", so everyone counts as attended again; this matches the spec's definition.

### D3. ORIS synchronisation leaves the new fields alone

The registration update path from ORIS copies only ORIS-owned fields; `excuse` and `present` are carried over unchanged, like `internalNote`. A registration marked missing in ORIS keeps them too.

### D4. Who may do what

| Operation | Authorities (any) | Target |
|-----------|-------------------|--------|
| Excuse, withdraw | `EVENTS_REGISTER_MEMBER`, coordinator authority | `memberId` (MEMBER), `eventId` (EVENT) |
| Roll-call read and change, registered list, transport list | `EVENTS_REGISTER_MEMBER` over all, coordinator authority | `eventId` (EVENT) |

The excuse is outside the registration window, so `RegistrationEligibility` gets two more actions, `EXCUSE` and `WITHDRAW_EXCUSE`, decided by the aggregate's timing rules. Excused rows in the registrations list carry the reason only when `canOverviewRegistrations` holds (field-level security on the reason).

### D5. Lists as read models next to the accommodation list

`RegisteredListService` and `TransportListService` follow `AccommodationListService`: load the event, drop excused registrations where the spec says so, fetch names, registration numbers and effective telephones from the members module in one call, and return rows. Each endpoint answers `application/prs.hal-forms+json` and `text/csv`, rendered by a CSV renderer per list in the style of `AccommodationListCsvRenderer`. The accommodation list service gains the filter for excused registrations.

The telephone comes from a members primary port method returning effective contacts for several members (extend `MemberContactPort` if it does not already resolve guardians' telephones).

## REST API

| Operation | Method and path | Body / response |
|-----------|-----------------|-----------------|
| `excuseRegistration` | `PUT /api/events/{eventId}/registrations/{memberId}/excuse` | `{ "reason": "Nemoc" }` (required, max 500) → 204 |
| `withdrawExcuse` | `DELETE /api/events/{eventId}/registrations/{memberId}/excuse` | → 204 |
| `getRollCall` | `GET /api/events/{eventId}/roll-call` | `[{ memberId, firstName, lastName, telephone, present }]` |
| `markPresence` | `PUT /api/events/{eventId}/roll-call/{memberId}` | `{ "present": true }` → 204 |
| `getRegisteredList` | `GET /api/events/{eventId}/registered-list` (also `Accept: text/csv`) | `[{ firstName, lastName, registrationNumber, category, siCardNumber, wantsToRentSi, participationState, excuseReason, internalNote }]` |
| `getTransportList` | `GET /api/events/{eventId}/transport-list` (also `Accept: text/csv`) | `{ count, rows: [{ firstName, lastName, telephone }] }` |

`RegistrationSummaryDto` and `RegistrationDto` gain `excused: boolean` and `excuseReason` (reason readable only with the overview rights). The event detail gets links `rollCall`, `registeredList` and, when shared transport is offered, `transportList`, each only for users allowed by D4; `rollCall` only from the event date on. Registration rows and the registration detail get the affordances `excuseRegistration` and `withdrawExcuse` when `RegistrationEligibility` allows them. Each roll-call row carries the `markPresence` affordance.

## Risks / Trade-offs

- [A half-finished roll-call turns everyone unchecked into "absent"] → accepted by David; the coordinator can correct it at any time, also after the event.
- [Roll-call needs signal] → accepted; offline use is out of scope.
- [Two writers on one roll-call overwrite each other's checks] → each check is one small request on one registration; the last click wins per member, which is acceptable.

## Migration Plan

One Flyway migration adds `excuse_reason varchar(500)`, `excused_at timestamp` and `present boolean not null default false` to the event registrations table. Existing registrations become "not excused, not present", so past events count as attended without a roll-call. Rollback drops the columns.
