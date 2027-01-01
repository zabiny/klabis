# Spec Delta

## ADDED Requirements

### Requirement: Registrations Changed At The Same Moment Are All Kept

The system SHALL keep every registration change of an event (registering, editing, unregistering, excusing, withdrawing an excuse, marking presence) when several of them happen at the same moment. Users SHALL NOT have to repeat their change because of another member's registration. The registration rules SHALL be applied to the state after the earlier change.

#### Scenario: Two members register at the same moment

- **GIVEN** an active event with open registrations
- **WHEN** members A and B submit their registrations for the event at the same moment
- **THEN** both are told that they are registered
- **AND** the event's registration list shows both A and B

#### Scenario: One member registers while another unregisters

- **GIVEN** member A is registered for an event
- **WHEN** A unregisters at the same moment as member B registers
- **THEN** the registration list shows B and does not show A

#### Scenario: Presence marked while a registration changes

- **GIVEN** members A and B are registered for an event whose roll call is open
- **WHEN** the coordinator marks A as present at the same moment as another coordinator marks B as present
- **THEN** both A and B are shown as present

#### Scenario: The same registration is submitted twice at once

- **WHEN** a member submits the registration for the same event from two browser windows at the same moment
- **THEN** the member is registered once
- **AND** the other window shows an error that the member is already registered

#### Scenario: Event cancelled while a member registers

- **GIVEN** an active event with open registrations
- **WHEN** the event is cancelled just before a registration submitted at the same moment is saved
- **THEN** the member sees an error that registration is only allowed for active events
- **AND** the event stays cancelled
