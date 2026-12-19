# Spec Delta

## ADDED Requirements

### Requirement: Accommodation Capacity And Substitutes On An Event

For an event with the shared accommodation offer on, a manager or event coordinator SHALL be able to set an optional accommodation capacity (number of beds) and an optional number of substitutes under the same rules as the bus capacity: whole numbers, capacity at least 1, substitutes at least 0 and only with a capacity, empty means no limit, changeable while DRAFT or ACTIVE, and kept, only hidden, while the offer is off.

#### Scenario: Manager sets accommodation capacity and substitutes

- **WHEN** a manager creates an event, ticks "Nabídnout společné ubytování", enters capacity 20 and 3 substitutes
- **THEN** the event is created with 20 beds and 3 substitutes

#### Scenario: Capacity and substitutes are left empty

- **WHEN** a manager turns on the accommodation offer and leaves capacity and substitutes empty
- **THEN** the event has no limit on the number of members who can use the shared accommodation

#### Scenario: Capacity fields are hidden without the accommodation offer

- **WHEN** a manager or coordinator edits an event with the shared accommodation offer off
- **THEN** the form shows no accommodation capacity and no substitutes field

#### Scenario: Capacity is kept while the offer is off

- **GIVEN** an event with the accommodation offer on, capacity 20 and 3 substitutes
- **WHEN** a manager turns the offer off and later on again
- **THEN** the event again has capacity 20 and 3 substitutes

#### Scenario: Coordinator lowers accommodation capacity of an active event

- **GIVEN** an ACTIVE event with accommodation capacity 12 and 3 substitutes where 12 members have a bed
- **WHEN** the event coordinator lowers the capacity to 10
- **THEN** the 10 members who asked first keep their bed and the other 2 are "náhradník"

#### Scenario: Invalid accommodation capacity is rejected

- **WHEN** a manager enters accommodation capacity 0, a negative number or a fractional number
- **THEN** the form shows an error that capacity must be a whole number of at least 1

#### Scenario: Accommodation substitutes without a capacity are rejected

- **WHEN** a manager enters 3 accommodation substitutes and leaves the capacity empty
- **THEN** the form shows an error that substitutes can only be set together with a capacity

#### Scenario: Accommodation capacity cannot be changed on a finished or cancelled event

- **WHEN** a user attempts to change the accommodation capacity or substitutes of a FINISHED or CANCELLED event
- **THEN** the system shows an error that the event can no longer be modified

## MODIFIED Requirements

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

#### Scenario: Excused members are not counted in the accommodation line

- **GIVEN** an ACTIVE event with the shared accommodation offer on where one of the members who asked for accommodation is excused
- **WHEN** the event coordinator opens the event detail page
- **THEN** the excused member is not counted in the accommodation line

#### Scenario: Accommodation line shows capacity and substitutes

- **GIVEN** an ACTIVE event with the shared accommodation offer on, an accommodation capacity of 20, 20 members with a bed and 3 members waiting as substitutes
- **WHEN** the event coordinator opens the event detail page
- **THEN** the page shows the line "Společné ubytování: 20 z 20 míst, 3 náhradníci"
