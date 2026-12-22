# Spec Delta

## MODIFIED Requirements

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
