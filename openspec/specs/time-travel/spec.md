# time-travel Specification

## Purpose

Lets testers move the application's own time forward in a test environment, so that rules depending on dates passing (registration deadlines, event completion, membership fee deadlines, coming of age) can be tried out without waiting for real days to pass. Never available in production.

## Requirements

### Requirement: Time Travel Is Available Only Where Enabled

Time travel SHALL be available only in an environment where it has been deliberately enabled by configuration. Where it is not enabled, the application SHALL always run on real time, SHALL NOT show the application time and SHALL NOT offer any way to change it, to anyone.

#### Scenario: Production does not offer time travel

- **GIVEN** time travel is not enabled in the environment
- **WHEN** a system administrator uses the application
- **THEN** no application time is shown in the top bar
- **AND** no action to move time forward is offered

#### Scenario: Test environment offers time travel

- **GIVEN** time travel is enabled in the environment
- **WHEN** a system administrator uses the application
- **THEN** the top bar shows the application's current date and time
- **AND** the action "+1 den" is offered

### Requirement: Application Time Is Shown In The Top Bar

Where time travel is enabled, a system administrator SHALL always see the application's current date and time in the top bar. Every other signed-in user SHALL see it only while time travel is active, so that anyone testing knows which day the application believes it is. The shown time SHALL keep running and SHALL reflect every shift and reset.

#### Scenario: Member sees the application time

- **GIVEN** time travel is enabled and the application time was moved 3 days ahead
- **WHEN** a member without any administrative permission opens the application
- **THEN** the top bar shows a date 3 days after today's real date
- **AND** no action to move time forward is offered to them

#### Scenario: Member does not see the time on real time

- **GIVEN** time travel is enabled and the application runs on real time
- **WHEN** a member without any administrative permission opens the application
- **THEN** no application time is shown in the top bar

#### Scenario: System administrator sees the time on real time

- **GIVEN** time travel is enabled and the application runs on real time
- **WHEN** a system administrator opens the application
- **THEN** the top bar shows the current real date and time

#### Scenario: Shown time keeps running

- **WHEN** a user keeps the application open for several minutes
- **THEN** the time shown in the top bar advances with it

### Requirement: System Administrator Moves Time Forward By One Day

Where time travel is enabled, a system administrator SHALL be able to move the application time forward by exactly one day with the action "+1 den" in the top bar, without any confirmation. The application time SHALL keep the time of day and move to the next calendar day.

#### Scenario: System administrator moves time forward

- **GIVEN** the application time is 14 March, 10:30
- **WHEN** a system administrator clicks "+1 den"
- **THEN** the top bar shows 15 March, 10:30
- **AND** the whole application now behaves as on 15 March

#### Scenario: Several shifts add up

- **WHEN** a system administrator clicks "+1 den" three times
- **THEN** the application time is three days ahead of where it was

#### Scenario: Other users cannot move time

- **WHEN** a user who is not a system administrator views the top bar
- **THEN** the action "+1 den" is not shown

#### Scenario: Time travel does not start when the data cannot be restored

- **GIVEN** the application runs on real time
- **AND** the data as they are now cannot be kept for a later reset
- **WHEN** a system administrator clicks "+1 den"
- **THEN** the administrator sees an error message
- **AND** the application time stays on real time and all data stay unchanged

### Requirement: Moving Time Takes Effect Immediately

When the application time moves forward, everything that depends on dates passing SHALL happen straight away, as if the application had lived through the skipped days, rather than waiting for the next scheduled real-time run.

#### Scenario: An event in the past becomes finished

- **GIVEN** an active event takes place tomorrow
- **WHEN** a system administrator moves time forward by two days
- **THEN** the event is shown as finished without waiting

#### Scenario: Membership fee selection closes on its deadline

- **GIVEN** the membership fee selection deadline is today
- **WHEN** a system administrator moves time forward by one day
- **THEN** the fee selection is closed as it would be after the real deadline

#### Scenario: A minor comes of age

- **GIVEN** a member turns 18 tomorrow
- **WHEN** a system administrator moves time forward by one day
- **THEN** the member is treated as an adult, exactly as on a real birthday

### Requirement: The Whole Application Uses The Application Time

Wherever the application relies on today's date or the current time — deadlines, ages, event states, default periods shown in the user interface — it SHALL use the application time, so that what the user sees agrees with what the system enforces. Sign-in sessions, the validity of links sent by e-mail, and the schedules and run times of scheduled jobs SHALL keep running on real time.

#### Scenario: Registration deadline follows the application time

- **GIVEN** an event's registration deadline is tomorrow
- **WHEN** a system administrator moves time forward by two days
- **AND** a member opens the event
- **THEN** registration for the event is no longer offered

#### Scenario: Calendar opens on the application's current month

- **GIVEN** the application time was moved into the next month
- **WHEN** a member opens the calendar
- **THEN** the calendar shows the application's current month

#### Scenario: Default year follows the application time

- **GIVEN** the application time was moved into the next year
- **WHEN** a member opens the attendance overview
- **THEN** the year preselected in the filter is the application's current year
- **AND** the year selector of the event list offers years around the application's current year, with no year preselected

#### Scenario: Users stay signed in after a shift

- **WHEN** a system administrator moves time forward by one day
- **THEN** signed-in users stay signed in

#### Scenario: Schedules of jobs do not move

- **WHEN** a system administrator moves time forward by one day
- **THEN** the next planned runs of the scheduled jobs stay the same as before the shift

### Requirement: System Administrator Returns To Real Time

Where time travel is active, a system administrator SHALL be able to return the application to real time with the action "Reset", shown in the top bar before the application time. After the administrator confirms it, the application time SHALL equal real time again and all data SHALL be exactly as it was just before time travel started.

#### Scenario: Reset is offered while travelling

- **GIVEN** the application time was moved 2 days ahead
- **WHEN** a system administrator views the top bar
- **THEN** the action "Reset" is shown before the application time

#### Scenario: Reset is not offered on real time

- **GIVEN** the application runs on real time
- **WHEN** a system administrator views the top bar
- **THEN** the action "Reset" is not shown

#### Scenario: Other users cannot reset

- **GIVEN** the application time was moved ahead
- **WHEN** a user who is not a system administrator views the top bar
- **THEN** the action "Reset" is not shown

#### Scenario: Reset asks for confirmation

- **GIVEN** the application time was moved ahead
- **WHEN** a system administrator clicks "Reset"
- **THEN** a confirmation dialog explains that everything created, changed or deleted since time travel started will be lost
- **AND** nothing changes until the administrator confirms

#### Scenario: Cancelled reset keeps the travelled time

- **GIVEN** the reset confirmation dialog is open
- **WHEN** the system administrator cancels it
- **THEN** the application time and all data stay as they were

#### Scenario: Reset returns time and data

- **GIVEN** a member list with 20 members and an active event taking place tomorrow
- **AND** a system administrator moved time forward by three days, one day at a time
- **AND** meanwhile the event became finished, a new member was registered and another member was edited
- **WHEN** the system administrator clicks "Reset" and confirms
- **THEN** the top bar shows today's real date and time
- **AND** the event is active again
- **AND** the member list contains the original 20 members with their original details

#### Scenario: Deleted data comes back

- **GIVEN** time travel is active
- **AND** a system administrator deleted a group while travelling
- **WHEN** the system administrator resets time
- **THEN** the group is shown again as before time travel started

#### Scenario: Users stay signed in after a reset

- **GIVEN** a member signed in while time travel was active
- **WHEN** a system administrator resets time
- **THEN** the member stays signed in
- **AND** the administrator stays signed in

#### Scenario: Time travel can start again after a reset

- **GIVEN** a system administrator reset time
- **WHEN** the system administrator clicks "+1 den"
- **THEN** time travel starts again and a later reset returns the data to the state at this new start

### Requirement: Application Time Is Highlighted While Travelling

The application time in the top bar SHALL be visually highlighted while time travel is active, so that nobody mistakes the application time for real time. On real time it SHALL be shown in the same colours as the other top bar items.

#### Scenario: Highlighted while travelling

- **GIVEN** the application time was moved ahead
- **WHEN** a user views the top bar
- **THEN** the application time is shown highlighted

#### Scenario: Normal colours on real time

- **GIVEN** the application runs on real time
- **WHEN** a system administrator views the top bar
- **THEN** the application time is shown in the same colours as the other top bar items
