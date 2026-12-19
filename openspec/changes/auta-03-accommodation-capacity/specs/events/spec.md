# Spec Delta

## ADDED Requirements

### Requirement: Accommodation Capacity And Substitutes On An Event

For an event with the shared accommodation offer on, a manager or event coordinator SHALL be able to set an optional accommodation capacity (number of beds, at least 1) and an optional number of substitutes (at least 0). An empty value means no limit. Both can be changed while the event is DRAFT or ACTIVE, even when members already asked for accommodation, and not once it is FINISHED or CANCELLED.

#### Scenario: Manager sets accommodation capacity and substitutes

- **WHEN** a manager creates an event, ticks "Nabídnout společné ubytování", enters capacity 20 and 3 substitutes
- **THEN** the event is created with 20 beds and 3 substitutes

#### Scenario: Capacity and substitutes are left empty

- **WHEN** a manager turns on the accommodation offer and leaves capacity and substitutes empty
- **THEN** the event has no limit on the number of members who can use the shared accommodation

#### Scenario: Capacity fields are shown only with the accommodation offer

- **WHEN** a manager or coordinator edits an event with the shared accommodation offer off
- **THEN** the form shows no accommodation capacity and no substitutes field

#### Scenario: Coordinator changes accommodation capacity of an active event

- **GIVEN** an ACTIVE event with accommodation capacity 20 where members already asked for accommodation
- **WHEN** the event coordinator changes the capacity to 25
- **THEN** the event is updated
- **AND** the bed status of every member who asked for accommodation is recalculated

#### Scenario: Invalid accommodation capacity is rejected

- **WHEN** a manager enters accommodation capacity 0, a negative number or a fractional number
- **THEN** the form shows an error that capacity must be a whole number of at least 1

#### Scenario: Invalid number of accommodation substitutes is rejected

- **WHEN** a manager enters a negative number or a fractional number of accommodation substitutes
- **THEN** the form shows an error that the number of substitutes must be a whole number of at least 0

#### Scenario: Accommodation capacity cannot be changed on a finished or cancelled event

- **WHEN** a user attempts to change the accommodation capacity or substitutes of a FINISHED or CANCELLED event
- **THEN** the system shows an error that the event can no longer be modified

## MODIFIED Requirements

### Requirement: Shared Transport And Accommodation Count Summary On The Event Detail Page

On the detail page of an ACTIVE event, for each offer that is turned on (any transport mode except "Bez dopravy", shared accommodation), the event coordinator and users with the EVENTS:REGISTER_MEMBER authority SHALL see how many registered members have asked to use that offer. The summary shows a separate line per turned-on offer and is shown even when the count is zero. Members without the EVENTS:REGISTER_MEMBER authority who are not the coordinator do not see the summary. The summary is not shown for DRAFT, FINISHED, or CANCELLED events, nor for an offer that is turned off.

When the event has a limited number of seats, the transport line shows how many seats are taken out of all seats and, if some members are waiting as bus substitutes, how many substitutes there are. All seats are the bus capacity plus the free seats offered in cars; taken seats are the members with a bus seat plus the passengers seated in cars. In the "Sdílená" mode the seats are only those in cars; in the "Kombinovaná" mode without a bus capacity everybody has a seat and the line shows the number of members. The accommodation line follows the same rules with the accommodation capacity: beds taken out of the capacity and the accommodation substitutes waiting, or the number of members without a capacity.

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

#### Scenario: Transport line counts car seats in the "Sdílená" mode

- **GIVEN** an ACTIVE event in the "Sdílená" mode with two cars offering 3 and 2 seats, 4 passengers seated in them and 2 more members who want transport but sit in no car
- **WHEN** the event coordinator opens the event detail page
- **THEN** the page shows the line "Společná doprava: 4 z 5 míst"

#### Scenario: Transport line counts bus and car seats in the "Kombinovaná" mode

- **GIVEN** an ACTIVE event in the "Kombinovaná" mode with a bus capacity of 10, all bus seats taken, 2 bus substitutes waiting and one car offering 3 seats with 3 passengers
- **WHEN** the event coordinator opens the event detail page
- **THEN** the page shows the line "Společná doprava: 13 z 13 míst, 2 náhradníci"

#### Scenario: Accommodation line shows capacity and substitutes

- **GIVEN** an ACTIVE event with the shared accommodation offer on, an accommodation capacity of 20, 20 members with a bed and 3 members waiting as substitutes
- **WHEN** the event coordinator opens the event detail page
- **THEN** the page shows the line "Společné ubytování: 20 z 20 míst, 3 náhradníci"
