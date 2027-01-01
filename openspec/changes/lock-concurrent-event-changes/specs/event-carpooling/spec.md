# Spec Delta

## ADDED Requirements

### Requirement: Carpool Changes Made At The Same Moment Are All Kept

The system SHALL keep every change of cars and seating of an event when several of them, or a registration change, happen at the same moment. The carpool rules SHALL be applied to the state after the earlier change, so a car never has more passengers than seats.

#### Scenario: Two members offer a car at the same moment

- **GIVEN** an event in a mode with cars
- **WHEN** members D and E offer their cars at the same moment
- **THEN** the "Doprava" tab shows both cars

#### Scenario: Two passengers seated at the same moment

- **GIVEN** a car with two free seats and members M and N who want transport
- **WHEN** M and N are seated in the car at the same moment
- **THEN** both are shown in the car

#### Scenario: Last free seat taken by two passengers at once

- **GIVEN** a car with one free seat and members M and N who want transport
- **WHEN** M and N are seated in the car at the same moment
- **THEN** only one of them is shown in the car
- **AND** whoever seated the other one sees an error that the car is full

#### Scenario: Driver offers a car while another member registers

- **WHEN** member D offers a car at the same moment as member M registers for the event
- **THEN** the car is shown on the "Doprava" tab
- **AND** M is shown in the registration list
