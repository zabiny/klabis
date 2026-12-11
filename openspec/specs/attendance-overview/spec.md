# attendance-overview Specification

## Purpose

Gives the finance manager and the registrations manager an overview of how often each member took part in club events in a year, as a basis for decisions such as fee discounts and for participation statistics by event type.

## Requirements

### Requirement: Attendance Overview Access

The page "Přehled účasti" SHALL be available only to holders of FINANCE:MANAGE and to the registrations manager (EVENTS:REGISTER_MEMBER over all members). Members SHALL NOT see their own numbers anywhere.

#### Scenario: Registrations manager opens the overview

- **WHEN** the registrations manager follows "Přehled účasti" in the main menu
- **THEN** the attendance overview page opens

#### Scenario: Ordinary member cannot open the overview

- **GIVEN** a member without FINANCE:MANAGE who is not the registrations manager
- **WHEN** the member tries to open the attendance overview page directly
- **THEN** access is refused

### Requirement: Attendance Counts Per Member

The overview SHALL show one row per member who was active at any time in the chosen year, including members with no participation, with the number of events attended, excused and absent in that year. Only events that already took place count; cancelled events do not. Attended means registered, not excused and not absent according to the event's roll-call; on an event whose roll-call was not used every registered member who is not excused counts as attended.

#### Scenario: Counts for one member

- **GIVEN** in 2026 member M was registered for four past events: checked in the roll-call of one, unchecked on another with a used roll-call, excused from the third, and registered for the fourth whose roll-call was not used
- **WHEN** the user opens the overview for 2026
- **THEN** M's row shows 2 attended, 1 excused and 1 absent

#### Scenario: Member without participation is listed

- **GIVEN** member N was active in 2026 and registered for no event
- **WHEN** the user opens the overview for 2026
- **THEN** N's row shows 0 attended, 0 excused and 0 absent

#### Scenario: Future and cancelled events do not count

- **GIVEN** member M is registered for an event next week and was registered for a cancelled event
- **WHEN** the user opens the overview for the current year
- **THEN** neither event is counted in M's row

### Requirement: Attendance Overview Filters, Sorting And Export

The overview SHALL offer a year picker, defaulting to the current calendar year, a filter by event type and a filter by training group. The table SHALL be sortable by every column and SHALL offer "Stáhnout CSV" with the rows and columns currently shown, opening in the Czech locale of MS Excel.

#### Scenario: Filtering by event type

- **GIVEN** member M attended two trainings and one race in 2026
- **WHEN** the user chooses the event type "Trénink"
- **THEN** M's row shows 2 attended

#### Scenario: Filtering by training group

- **WHEN** the user chooses the training group "Žáci"
- **THEN** only the current trainees of "Žáci" are listed

#### Scenario: Choosing another year

- **WHEN** the user picks the year 2025
- **THEN** the counts cover only events of 2025 and the rows cover members active in 2025

#### Scenario: Sorting by attended events

- **WHEN** the user clicks the attended column header
- **THEN** the rows are ordered by the number of attended events

#### Scenario: Downloading the overview

- **GIVEN** the user filtered the overview by the training group "Žáci"
- **WHEN** the user clicks "Stáhnout CSV"
- **THEN** the downloaded file holds the same rows and columns as the table, with Czech column labels
