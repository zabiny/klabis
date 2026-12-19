# Proposal

## Source

- **GitHub issue:** https://github.com/zabiny/klabis/issues/330 — "Kapacita společného ubytování / dopravy + notifikace koordinátorovi" (accommodation part and notification)
- **Milestone:** review-6
- **Labels:** enhancement, vedoucí akce, Events, Notifications
- **Last synced:** 2026-12-11T01:26:27Z
- **Issue updated_at at sync:** 2026-11-18T21:24:45Z

## Why

Shared accommodation has a limited number of beds, but the offer is a plain yes/no, so members do not know whether they got a bed and the coordinator learns that the limit was reached only by counting ([#330](https://github.com/zabiny/klabis/issues/330)). Depends on `auta-01-transport-modes-bus`, which introduces capacity, substitutes and seat status for the bus; this change applies the same rules to accommodation and adds the notification for both.

## What Changes

- **Accommodation capacity and substitutes.** The shared accommodation offer gets an optional capacity and an optional number of substitutes, editable while the event is DRAFT or ACTIVE. An empty value means no limit.
- **Bed status of each member who wants accommodation.** Same rules as the bus in `auta-01-transport-modes-bus`: ordered by the time accommodation was asked for; within capacity a bed, then "náhradník", then "již není kapacita pro ubytování". Shown in the registration form before submitting, on the registration detail and in the registrations list. Never blocks a registration. Recalculated on every change; excused members are not counted.
- **Accommodation list and count summary** take the capacity and bed status into account.
- **Notification to the coordinator.** When the transport or the accommodation limit is reached, the event's coordinators receive a notification ("byl dosažen limit ubytování" / "byl dosažen limit dopravy"). Only coordinators are notified (a minor coordinator's guardians as for any notification). See Decisions for what "reached" means per mode.

## Capabilities

### New Capabilities

_None._

### Modified Capabilities

- `events`: accommodation capacity and substitutes on the shared accommodation offer, capacity in the count summary.
- `event-registrations`: bed status in the registration form, the registration detail and the registrations list, "Generate Accommodation List for Event Registrations" with bed status.
- `notifications`: new notification type "capacity reached" for the event coordinators.

## Impact

- **Backend:** events module (accommodation capacity, substitutes, bed status, domain event when a capacity is reached), notifications module (new notification type, templates, listener).
- **API:** `docs/openapi/spec/events.yaml` — event forms and representations, registration representations; the accommodation choice becomes the enum `accommodationChoice`, symmetric with `transportChoice`. Regenerate bundle and frontend types.
- **Frontend:** event form, registration dialog, registrations list, accommodation list, count summary.

## Decisions

- **Notification channels:** a new notification type "Naplněná kapacita akce", push and e-mail on by default; it always appears in the feed and coordinators can switch channels off per type.
- **When it is sent:** every time a limit becomes reached again, not only the first time.
  - Accommodation: the last bed is taken (substitutes do not count).
  - Transport in the "Společná" mode: the last bus seat is taken.
  - Transport in the "Sdílená" and "Kombinovaná" modes: more members want transport than all seats offered (bus capacity plus car seats). With an unlimited bus, or before any seat exists (no car and no limited bus), it is never sent. The threshold differs from "Společná" on purpose: car seats are offered and seated by the members themselves, so all seats taken is the normal state; only a member left without any seat needs the coordinator.
  - Only for ACTIVE events, and only while the offer is shown; showing a hidden offer that is already full counts as reaching it.
- **Accommodation list** works like the transport list: members with a bed, then a section "Náhradníci" in order; members beyond the substitutes are not listed; the CSV marks substitutes.
