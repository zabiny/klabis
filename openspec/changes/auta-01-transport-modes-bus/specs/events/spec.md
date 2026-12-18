# Spec Delta

## ADDED Requirements

### Requirement: Bus Capacity And Substitutes On An Event

For an event in the "Společná" transport mode, a manager or event coordinator SHALL be able to set an optional capacity (number of seats) and an optional number of substitutes. An empty value means no limit. Both are whole numbers; capacity is at least 1, substitutes at least 0. They can be changed while the event is DRAFT or ACTIVE, even when members have already asked for transport, and cannot be changed once the event is FINISHED or CANCELLED.

#### Scenario: Manager sets bus capacity and substitutes

- **WHEN** a manager creates an event, chooses the "Společná" mode, enters capacity 15 and 3 substitutes
- **THEN** the event is created with 15 seats and 3 substitutes

#### Scenario: Capacity and substitutes are left empty

- **WHEN** a manager chooses the "Společná" mode and leaves capacity and substitutes empty
- **THEN** the event has no limit on the number of members who can use the shared transport

#### Scenario: Capacity fields are shown only for the "Společná" mode

- **WHEN** a manager or coordinator edits an event whose transport mode is "Bez dopravy"
- **THEN** the form shows no capacity and no substitutes field

#### Scenario: Coordinator changes capacity of an active event

- **GIVEN** an ACTIVE event in the "Společná" mode with capacity 15 where members already asked for transport
- **WHEN** the event coordinator changes the capacity to 20
- **THEN** the event is updated
- **AND** the seat status of every member who asked for transport is recalculated

#### Scenario: Capacity lower than the number of members who already have a seat

- **GIVEN** an ACTIVE event with capacity 15 where 15 members have a seat
- **WHEN** a manager lowers the capacity to 10
- **THEN** the event is updated without an error
- **AND** the five members who asked for transport last lose their seat and become substitutes, or see "již není kapacita pro dopravu" when the substitutes are used up

#### Scenario: Invalid capacity is rejected

- **WHEN** a manager enters capacity 0, a negative number or a fractional number
- **THEN** the form shows an error that capacity must be a whole number of at least 1

#### Scenario: Invalid number of substitutes is rejected

- **WHEN** a manager enters a negative number or a fractional number of substitutes
- **THEN** the form shows an error that the number of substitutes must be a whole number of at least 0

#### Scenario: Capacity cannot be changed on a finished or cancelled event

- **WHEN** a user attempts to change the capacity or the number of substitutes of a FINISHED or CANCELLED event
- **THEN** the system shows an error that the event can no longer be modified

## MODIFIED Requirements

### Requirement: Shared Transport And Shared Accommodation Options On An Event

A manager or event coordinator SHALL be able to choose, per event, a transport mode — "Bez dopravy" or "Společná" (club bus) — and turn on or off an offer of shared accommodation. The transport mode and the accommodation offer are independent. The default is "Bez dopravy" and no accommodation offer. They can be changed while the event is in DRAFT or ACTIVE status, and cannot be changed once the event is FINISHED or CANCELLED.

Switching to "Bez dopravy" or turning the accommodation offer off is always allowed, even when members have already asked to use it. Those member choices are kept but stop being shown anywhere; choosing "Společná" again or turning the offer back on makes them visible again.

#### Scenario: Manager turns on shared transport when creating an event

- **WHEN** a user with EVENTS:MANAGE permission creates an event and chooses the transport mode "Společná"
- **THEN** the event is created with the transport mode "Společná"
- **AND** the shared accommodation offer stays off unless also ticked

#### Scenario: Event is created with both offers off by default

- **WHEN** a user with EVENTS:MANAGE permission creates an event without touching the transport mode or shared accommodation fields
- **THEN** the event is created with the transport mode "Bez dopravy" and the shared accommodation offer off

#### Scenario: Manager turns on shared accommodation on an existing event

- **GIVEN** an ACTIVE event with the shared accommodation offer off
- **WHEN** a user with EVENTS:MANAGE permission edits the event and ticks "Nabídnout společné ubytování"
- **THEN** the event is updated with the shared accommodation offer turned on

#### Scenario: Coordinator changes the offers without EVENTS:MANAGE

- **GIVEN** a DRAFT or ACTIVE event that lists the current user as a coordinator
- **WHEN** the coordinator edits the event and changes the transport mode or the shared accommodation offer
- **THEN** the event is updated with the new setting
- **AND** no EVENTS:MANAGE permission is required

#### Scenario: Inline edit on the event detail page includes the two offers

- **WHEN** a manager or coordinator edits an event inline on the detail page
- **THEN** the form shows a transport mode choice and a "Nabídnout společné ubytování" tick box reflecting the current settings

#### Scenario: Switching to "Bez dopravy" after members asked for transport

- **GIVEN** an ACTIVE event in the "Společná" mode with several members who asked for transport
- **WHEN** a manager or coordinator changes the transport mode to "Bez dopravy"
- **THEN** the event is updated
- **AND** no error is shown
- **AND** the transport choices made by those members are retained but no longer shown

#### Scenario: Switching back to "Společná" restores earlier transport choices

- **GIVEN** an event whose transport mode was changed to "Bez dopravy" after members had asked for transport
- **WHEN** a manager or coordinator changes the mode back to "Společná"
- **THEN** the earlier transport choices are shown again, together with the seat status of each of them

#### Scenario: Turning off an offer that members have already chosen

- **GIVEN** an ACTIVE event with the shared accommodation offer on and several members who asked to use shared accommodation
- **WHEN** a manager or coordinator turns the shared accommodation offer off
- **THEN** the event is updated with the offer off
- **AND** no error is shown
- **AND** the accommodation choices made by those members are retained but no longer shown

#### Scenario: Turning an offer back on restores earlier choices

- **GIVEN** an event where the shared accommodation offer was turned off after members had chosen it
- **WHEN** a manager or coordinator turns the shared accommodation offer back on
- **THEN** the earlier accommodation choices are shown again in the count summary and the accommodation list

#### Scenario: Existing events keep their transport behaviour

- **GIVEN** an event that had the shared transport offer turned on before the transport modes were introduced
- **WHEN** a user opens the event
- **THEN** the event has the transport mode "Společná" with no capacity limit
- **AND** an event that had the offer turned off has the transport mode "Bez dopravy"

#### Scenario: Offers cannot be changed on a finished or cancelled event

- **WHEN** a user attempts to change the transport mode or the shared accommodation offer on a FINISHED or CANCELLED event
- **THEN** the system shows an error that the event can no longer be modified

### Requirement: Shared Transport And Accommodation Count Summary On The Event Detail Page

On the detail page of an ACTIVE event, for each offer that is turned on (transport mode "Společná", shared accommodation), the event coordinator and users with the EVENTS:REGISTER_MEMBER authority SHALL see how many registered members have asked to use that offer. The summary shows a separate line per turned-on offer and is shown even when the count is zero. Members without the EVENTS:REGISTER_MEMBER authority who are not the coordinator do not see the summary. The summary is not shown for DRAFT, FINISHED, or CANCELLED events, nor for an offer that is turned off.

When the event has a transport capacity, the transport line shows how many seats are taken out of the capacity and, if some members are waiting as substitutes, how many substitutes there are.

#### Scenario: Coordinator sees the count summary for both offers

- **GIVEN** an ACTIVE event in the "Společná" mode without capacity and with the shared accommodation offer turned on
- **WHEN** the event coordinator opens the event detail page
- **THEN** the page shows a line "Společná doprava: N členů" with the number of registered members who asked for shared transport
- **AND** a line "Společné ubytování: M členů" with the number of registered members who asked for shared accommodation

#### Scenario: Transport line shows capacity

- **GIVEN** an ACTIVE event in the "Společná" mode with capacity 15 where 12 members have a seat
- **WHEN** the event coordinator opens the event detail page
- **THEN** the page shows the line "Společná doprava: 12 z 15 míst"

#### Scenario: Transport line shows substitutes

- **GIVEN** an ACTIVE event in the "Společná" mode with capacity 15, 15 members with a seat and 2 members waiting as substitutes
- **WHEN** the event coordinator opens the event detail page
- **THEN** the page shows the line "Společná doprava: 15 z 15 míst, 2 náhradníci"

#### Scenario: Excused members are not counted in the transport line

- **GIVEN** an ACTIVE event in the "Společná" mode where one of the members who asked for transport is excused
- **WHEN** the event coordinator opens the event detail page
- **THEN** the excused member is not counted in the transport line

#### Scenario: User with EVENTS:REGISTRATIONS sees the count summary

- **GIVEN** an ACTIVE event with at least one offer turned on
- **WHEN** a user with the EVENTS:REGISTER_MEMBER authority opens the event detail page
- **THEN** the count summary is shown for each turned-on offer

#### Scenario: Summary line is shown even when nobody has chosen the offer

- **GIVEN** an ACTIVE event in the "Společná" mode without capacity where no member has asked to use the transport
- **WHEN** the event coordinator opens the event detail page
- **THEN** the page shows "Společná doprava: 0 členů"

#### Scenario: Only turned-on offers appear in the summary

- **GIVEN** an ACTIVE event in the "Společná" mode with the shared accommodation offer off
- **WHEN** the event coordinator opens the event detail page
- **THEN** the summary shows the shared transport line
- **AND** no shared accommodation line is shown

#### Scenario: Regular member does not see the count summary

- **GIVEN** an ACTIVE event with an offer turned on
- **WHEN** an authenticated member who is not the coordinator and has no EVENTS:REGISTER_MEMBER authority opens the event detail page
- **THEN** no count summary is shown

#### Scenario: Summary is not shown for a non-active event

- **GIVEN** a DRAFT event with an offer turned on
- **WHEN** the event coordinator opens the event detail page
- **THEN** no count summary is shown

### Requirement: Event List Rows Expose Shared-Offer Flags

The event list representation (used by the events table rows and the dashboard closing-deadlines widget rows) SHALL include, for each event, its transport mode and whether the shared accommodation offer is turned on, so that a registration form opened from a list row can show each shared-service choice exactly when the event offers it (per the event-registrations specification).

#### Scenario: Event list rows carry the shared-offer flags

- **GIVEN** an event in the "Společná" transport mode with the shared accommodation offer off
- **WHEN** the events list is fetched
- **THEN** that event's list row shows the transport mode "Společná"
- **AND** the same row shows the shared accommodation offer as off

#### Scenario: Registration dialog opened from a list row shows choices per the offers

- **GIVEN** a list row (events table or dashboard closing-deadlines widget) of an event with the shared accommodation offer on and the transport mode "Bez dopravy"
- **WHEN** a member opens the registration dialog from that row
- **THEN** the dialog shows the shared accommodation tick box
- **AND** no shared transport tick box is shown
