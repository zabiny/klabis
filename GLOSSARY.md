# Klabis

Club management for an orienteering club: members, events, registrations, fees, and synchronisation with external systems such as ORIS.

## Language

### Events

**Event category**:
A fee level of an event — for example a class a competitor registers for. It has a name, an optional fee and a stable identity that survives a rename, so a registration stays attached to the same category.
_Avoid_: class, event class, price group

**Category identity** (identita kategorie):
The rule that ties a requested category row to an existing one: a row carrying an id means that category renamed and repriced, a row without an id is a new category, and a category of the event that no row names is removed from the event.
_Avoid_: category merge, category matching

**Category change**:
A requested name and fee for a known category, or a new category when no id is named.
_Avoid_: category update DTO, category patch

**Registration eligibility** (způsobilost k přihlášce):
Which actions a member may take on their registration to an event right now — register, edit, unregister — and why the others are refused. It combines the event's registration window, the member's registration sanction and whether the member is already registered. Separate from authorization, which decides who may act for which member.
_Avoid_: registration permission, can-register check

**Registrations manager** (správce přihlášek):
A user who holds the right to manage the registrations of every member, on every event; may also register, edit and unregister after the deadline until the event date, sees event-wide registration data, may change or cancel any car and sees every member on "Správa přihlášek".
_Avoid_: admin, registration admin, global REGISTER_MEMBER

**Acting for a member** (správa přihlášek člena):
Managing a member's registrations — registering, editing, unregistering, seating them in a car and unseating them from it. Held by the member themself, their legal guardians, the trainers of their training group, leaders of a free group that delegates it, and the registrations manager; on one event also by its coordinators.
_Avoid_: on behalf of, managed member check, can-register-other

**Shared service** (společná služba):
Transport or accommodation that an event offers to its registered members, with an optional capacity (bus places, beds); transport may also offer seats in members' cars when the transport mode allows cars. Registered members who are not excused ask for it in their registration and get a place (for transport a bus place or a car seat), a substitute position or nothing, in the order of their requests.
_Avoid_: offer (that is the event's setting), extra service

**Transport choice** (volba dopravy):
What a member says about transport in their registration: no transport, wants transport, or offers a car with a number of seats. A car is offered, changed or cancelled only by the member themself and only while the transport mode allows cars; an edit by someone else keeps the member's car.
_Avoid_: transport flag, wants-shared-transport, transport request (that is the recorded request)

### Groups

**Trainee** (svěřenec):
A member of a training group who is trained there; a member is a trainee of at most one training group. The group's trainers are never its trainees.
_Avoid_: member of a training group (ambiguous with club member), student

**Placement** (zařazení):
Making a member a trainee of a training group — by age when the member registers or a group is created, by hand, or by moving them from another group. Placement never takes a member out of another group except by a move. All placement goes through `TrainingGroups`.
_Avoid_: assignment, auto-assign, enrolment

### Members

**Membership suspension** (ukončení členství):
Ending a member's membership with a reason, done by a member administrator. It goes through only when no suspension blocker stands in its way; the administrator resolves the blockers from the warning dialog without leaving the suspension.
_Avoid_: deactivation, member termination

**Suspension blocker** (překážka ukončení členství):
A reason the membership suspension cannot go through yet: a negative balance of the member's account, the member being the last owner or trainer of a group, or the last legal guardian of a group with minors. In a whole-group suspension, a minor's own negative balance or last ownership blocks too.
_Avoid_: suspension warning, suspension error

**Whole-group suspension** (pozastavení celé skupiny):
Suspending the last legal guardian of a group together with all the group's minors, chosen instead of designating a successor guardian. It can be cancelled until the suspension is finished.
_Avoid_: cascade suspension

### Membership fees

**Finance manager** (správce financí):
A user holding the finance management permission, who handles club money including the whole membership fee administration; specifications also call them a membership administrator. A member administrator cannot administer fees.
_Avoid_: member administrator, fee administrator

**Fee year** (příspěvkový rok):
One year of membership fees: the fee selection campaign for that year, the fee groups published from its levels, and the yearly charge raised once the campaign closes. A member belongs to at most one fee group per fee year.
_Avoid_: campaign year, publication

**Fee year state** (stav příspěvkového roku):
Where a fee year stands today: *open* while members may choose a fee type (up to and including the voting deadline), *closed* once the deadline has passed but the year is not yet processed, *processed* once its fee groups are frozen and the yearly charge is raised — by the nightly job or by an administrator closing the campaign. An *active campaign* is an open one.
_Avoid_: campaign status, voting status, publication state

### Synchronisation

**ORIS event import**:
Bringing events from the ORIS feed into Klabis in one batch, with a per-event result; events Klabis already has are not offered.
_Avoid_: ORIS sync, ORIS event sync, event import

**Sync pairing**:
The link between a Klabis entity and its counterpart in an external system. An entity's pairing is either none, active or retired.
_Avoid_: enrollment, enrolled, sync binding

**Active pairing**:
A sync pairing the system still keeps in step with the external system.
_Avoid_: enrolled, live pairing

**Retired pairing**:
A sync pairing that is no longer kept in step, for example after an event finished or a discipline was archived. Its synchronisation history stays available.
_Avoid_: deleted pairing, unpaired

**Outage failure**:
A failed synchronisation attempt caused by the external system being unreachable; it never brings a sync pairing closer to stopping.
_Avoid_: network error, downtime error

**Retryable failure**:
A failure that may pass by itself (external hiccup, a dependency not synchronised yet, a concurrent local change); tried again later with a growing delay.
_Avoid_: soft failure, transient error

**Terminal failure**:
A failure that will not pass without someone looking at it (bad data, rejected write); the record stops immediately.
_Avoid_: hard failure, fatal error
