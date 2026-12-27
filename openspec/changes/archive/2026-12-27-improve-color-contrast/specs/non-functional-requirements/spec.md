# Spec Delta

## ADDED Requirements

### Requirement: Coloured Text Is Readable

Text in the success, warning, error, information and primary colours SHALL have a contrast of at least 4.5 : 1 against the background it is shown on, in light and dark mode. This covers badges, buttons with a tinted background, calendar entries and coloured messages, including their appearance under the mouse pointer.

#### Scenario: Member reads a warning badge in light mode

- **WHEN** a member with light mode opens an event registration marked with the warning badge "V ORISu nenalezena"
- **THEN** the text of the badge has a contrast of at least 4.5 : 1 against the background of the badge

#### Scenario: Member reads the unregister button

- **WHEN** a member points the mouse at the button for unregistering from an event
- **THEN** the text of the button keeps a contrast of at least 4.5 : 1 against the changed background

#### Scenario: Member reads an event in the calendar in dark mode

- **WHEN** a member with dark mode opens the calendar
- **THEN** the names of events have a contrast of at least 4.5 : 1 against the background of the calendar entries

### Requirement: Clickable Elements React To The Mouse Pointer

Buttons, text links and calendar entries SHALL visibly change their colour while the mouse pointer is over them, in light and dark mode. A disabled button SHALL NOT need to react.

#### Scenario: Member points at the registration button

- **WHEN** a member moves the mouse pointer over the button for registering to an event
- **THEN** the background of the button changes

#### Scenario: Member points at a calendar entry

- **WHEN** a member moves the mouse pointer over an event in the calendar
- **THEN** the background of the entry changes

#### Scenario: Administrator points at a member's name

- **WHEN** an administrator moves the mouse pointer over a member's name that links to the member's detail
- **THEN** the colour of the link changes
