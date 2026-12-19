# Spec Delta

## ADDED Requirements

### Requirement: Bus Capacity In The "Kombinovaná" Mode

The "Kombinovaná" transport mode SHALL include the club bus, so the optional bus capacity and number of substitutes are available in it under the same rules as in the "Společná" mode. The "Sdílená" mode has no bus and hides the capacity fields; a capacity set earlier is kept and applies again when a mode with the bus is chosen.

#### Scenario: Manager sets bus capacity in the "Kombinovaná" mode

- **WHEN** a manager creates an event, chooses the "Kombinovaná" mode and enters capacity 15 and 3 substitutes
- **THEN** the event is created with 15 bus seats and 3 substitutes

#### Scenario: No capacity fields in the "Sdílená" mode

- **WHEN** a manager edits an event whose transport mode is "Sdílená"
- **THEN** the form shows no capacity and no substitutes field

#### Scenario: Capacity is kept when switching through the "Sdílená" mode

- **GIVEN** an event in the "Kombinovaná" mode with capacity 15 and 3 substitutes
- **WHEN** a manager changes the mode to "Sdílená" and later to "Kombinovaná"
- **THEN** the event again has capacity 15 and 3 substitutes

## MODIFIED Requirements

### Requirement: Shared Transport And Shared Accommodation Options On An Event

A manager or event coordinator SHALL be able to choose, per event, a transport mode — "Bez dopravy", "Společná" (club bus), "Sdílená" (private cars) or "Kombinovaná" (club bus and private cars) — and turn on or off an offer of shared accommodation. The transport mode and the accommodation offer are independent. The default is "Bez dopravy" and no accommodation offer. They can be changed while the event is in DRAFT or ACTIVE status, and cannot be changed once the event is FINISHED or CANCELLED.

Switching to "Bez dopravy" or turning the accommodation offer off is always allowed, even when members have already asked to use it. Those member choices are kept but stop being shown anywhere; choosing a mode with transport again or turning the offer back on makes them visible again.

#### Scenario: Manager turns on shared transport when creating an event

- **WHEN** a user with EVENTS:MANAGE permission creates an event and chooses the transport mode "Společná"
- **THEN** the event is created with the transport mode "Společná"
- **AND** the shared accommodation offer stays off unless also ticked

#### Scenario: Manager chooses a mode with private cars

- **WHEN** a manager creates an event and chooses the transport mode "Sdílená" or "Kombinovaná"
- **THEN** the event is created with that mode
- **AND** members can offer cars on the event's "Doprava" tab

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

#### Scenario: Offers cannot be changed on a finished or cancelled event

- **WHEN** a user attempts to change the transport mode or the shared accommodation offer on a FINISHED or CANCELLED event
- **THEN** the system shows an error that the event can no longer be modified

### Requirement: Shared Transport And Accommodation Count Summary On The Event Detail Page

On the detail page of an ACTIVE event, for each offer that is turned on (any transport mode except "Bez dopravy", shared accommodation), the event coordinator and users with the EVENTS:REGISTER_MEMBER authority SHALL see how many members use that offer: the number of members who asked for it, or, when the number of places is limited, the places taken out of all places and the substitutes waiting. For transport, all places are the bus capacity plus the seats offered in cars, and places taken are the members with a bus seat plus the passengers seated in cars; an unlimited bus makes the line show the number of members. The summary shows a separate line per turned-on offer and is shown even when the count is zero. Members without the EVENTS:REGISTER_MEMBER authority who are not the coordinator do not see the summary. The summary is not shown for DRAFT, FINISHED, or CANCELLED events, nor for an offer that is turned off.

#### Scenario: Coordinator sees the count summary for both offers

- **GIVEN** an ACTIVE event in the "Společná" mode without capacity and with the shared accommodation offer turned on
- **WHEN** the event coordinator opens the event detail page
- **THEN** the page shows a line "Doprava: N členů" with the number of registered members who asked for shared transport
- **AND** a line "Společné ubytování: M členů" with the number of registered members who asked for shared accommodation

#### Scenario: Transport line shows capacity

- **GIVEN** an ACTIVE event in the "Společná" mode with capacity 15 where 12 members have a seat
- **WHEN** the event coordinator opens the event detail page
- **THEN** the page shows the line "Doprava: 12 z 15 míst"

#### Scenario: Transport line shows substitutes

- **GIVEN** an ACTIVE event in the "Společná" mode with capacity 15, 15 members with a seat and 2 members waiting as substitutes
- **WHEN** the event coordinator opens the event detail page
- **THEN** the page shows the line "Doprava: 15 z 15 míst, 2 náhradníci"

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
- **THEN** the page shows "Doprava: 0 členů"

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

#### Scenario: Transport line counts car seats in the "Sdílená" mode

- **GIVEN** an ACTIVE event in the "Sdílená" mode with two cars offering 3 and 2 seats, 4 passengers seated in them and 2 more members who want transport but sit in no car
- **WHEN** the event coordinator opens the event detail page
- **THEN** the page shows the line "Doprava: 4 z 5 míst"

#### Scenario: Transport line counts bus and car seats in the "Kombinovaná" mode

- **GIVEN** an ACTIVE event in the "Kombinovaná" mode with a bus capacity of 10, all bus seats taken, 2 bus substitutes waiting and one car offering 3 seats with 3 passengers
- **WHEN** the event coordinator opens the event detail page
- **THEN** the page shows the line "Doprava: 13 z 13 míst, 2 náhradníci"

#### Scenario: Transport line in the "Kombinovaná" mode with an unlimited bus

- **GIVEN** an ACTIVE event in the "Kombinovaná" mode without a bus capacity where 8 members want transport and 3 of them sit in cars
- **WHEN** the event coordinator opens the event detail page
- **THEN** the page shows the line "Doprava: 8 členů"

#### Scenario: Transport line in the "Sdílená" mode before any car is offered

- **GIVEN** an ACTIVE event in the "Sdílená" mode without cars where 3 members want transport
- **WHEN** the event coordinator opens the event detail page
- **THEN** the page shows the line "Doprava: 0 z 0 míst"
