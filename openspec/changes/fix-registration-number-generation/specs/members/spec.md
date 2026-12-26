# Spec Delta

## MODIFIED Requirements

### Requirement: Registration Number Generation

The system SHALL automatically assign a unique registration number in format XXXYYSS (club code + 2-digit birth year + 2-digit sequence), except where the member is registered with a registration number already issued elsewhere — as happens for a member brought in from ORIS, which issues the number identifying them across the whole sport. In that case the system SHALL adopt the number supplied and SHALL NOT assign one of its own.

#### Scenario: Registration number assigned on first member for a birth year

- **WHEN** the first man born in 2001 is registered
- **THEN** his registration number ends with 0100 (e.g., ZBM0100 for club ZBM)
- **AND** the first woman born in 2001 gets a registration number ending with 0150 (e.g., ZBM0150)

#### Scenario: Subsequent members born in the same year get incremented numbers

- **WHEN** additional men born in 2001 are registered
- **THEN** each receives the next sequence number (e.g., ZBM0101, ZBM0102)
- **AND** additional women born in 2001 receive the next numbers of their own sequence (e.g., ZBM0151, ZBM0152)

#### Scenario: Each birth year has its own sequence

- **WHEN** a man born in 2005 is registered after a man born in 2001
- **THEN** the new member's registration number starts a fresh sequence for 2005 (e.g., ZBM0500)

#### Scenario: A registration number issued elsewhere is adopted

- **WHEN** a member is registered with a registration number already issued to them elsewhere
- **THEN** they carry that registration number
- **AND** no number is assigned from the club's own sequence

#### Scenario: A registration number already in use is refused

- **WHEN** a member is registered with a registration number another member already carries
- **THEN** the registration is refused
- **AND** no member is created

## ADDED Requirements

### Requirement: Men And Women Have Separate Number Sequences

Within a birth year, the system SHALL assign men the sequence numbers from 00 to 49 and women the sequence numbers from 50 to 99.

#### Scenario: Man and woman born in the same year

- **GIVEN** no member born in 2003 is in the club
- **WHEN** an administrator registers a man and then a woman, both born in 2003
- **THEN** the man gets the number ZBM0300
- **AND** the woman gets the number ZBM0350

### Requirement: Next Registration Number Skips Numbers In Use

The system SHALL assign the number following the highest one in use in the member's sequence. When the last number of the sequence is in use, the system SHALL assign the lowest free number of the sequence. Birth years with the same last two digits share their sequences. Numbers of suspended members count as in use.

#### Scenario: New number follows the highest one in use

- **GIVEN** men with the numbers ZBM9500, ZBM9501 and ZBM9507 are in the club
- **WHEN** an administrator registers a man born in 1995
- **THEN** he gets the number ZBM9508

#### Scenario: Gaps are used when the end of the sequence is taken

- **GIVEN** men with the numbers ZBM9500 and ZBM9549 are in the club
- **WHEN** an administrator registers a man born in 1995
- **THEN** he gets the number ZBM9501

#### Scenario: Number adopted from ORIS does not block a registration

- **GIVEN** the only man born in 1995 was brought in from ORIS with the number ZBM9501
- **WHEN** an administrator registers another man born in 1995
- **THEN** he gets the number ZBM9502

#### Scenario: Members born a hundred years apart

- **GIVEN** a man born in 1920 has the number ZBM2000
- **WHEN** an administrator registers a man born in 2020
- **THEN** he gets the number ZBM2001

#### Scenario: Number of a suspended member is not reused

- **GIVEN** the only woman born in 1995 has the number ZBM9550 and her membership is suspended
- **WHEN** an administrator registers a woman born in 1995
- **THEN** she gets the number ZBM9551

### Requirement: Registration Is Refused When No Number Is Free

When every number of the member's sequence is in use, the system SHALL refuse the registration and tell the user that no registration number is free for the given birth year and gender.

#### Scenario: Sequence is full

- **GIVEN** all numbers from ZBM9500 to ZBM9549 are in use
- **WHEN** an administrator submits the registration form for a man born in 1995
- **THEN** the member is not registered
- **AND** the form shows a message that no registration number is free for men born in this year
- **AND** the entered data stay in the form

### Requirement: Assigned Registration Number Does Not Change

The system SHALL keep the registration number a member already has, even when it does not match the member's gender or birth date.

#### Scenario: Correcting the birth date keeps the number

- **GIVEN** a member with the number ZBM9500 has a wrong birth date entered
- **WHEN** an administrator changes the birth year in the member's profile from 1995 to 1996
- **THEN** the member still has the number ZBM9500

#### Scenario: Woman with a number from the men's sequence keeps it

- **GIVEN** a woman has the number ZBM9500 assigned before the sequences were separated
- **WHEN** an administrator registers another woman born in 1995 as the first one with a number from the women's sequence
- **THEN** the new member gets the number ZBM9550
- **AND** the first woman still has the number ZBM9500
