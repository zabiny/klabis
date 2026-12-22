## ADDED Requirements

### Requirement: Event Form Is Shown Inline On The Page

Creating an event SHALL show the event form in place of the events list content, and editing SHALL show it in place of the event detail content, with the event name as the page heading and the line "Úprava akce" with the event status under it. While editing, the tab bar and the content under it are hidden. Leaving the form without saving changes nothing.

#### Scenario: Manager creates an event inline

- **WHEN** a user with EVENTS:MANAGE permission clicks "Přidat akci" on the events list
- **THEN** the page shows the form "Nová akce" instead of the list
- **AND** the form says that the event is created as a draft and can be published from its detail

#### Scenario: Manager edits an event inline

- **WHEN** a manager or coordinator clicks "Upravit" on the event detail
- **THEN** the page shows the form instead of the event detail content, under the event name and the line "Úprava akce" with the status
- **AND** the tab bar and the content under it are hidden

#### Scenario: Leaving the form without saving

- **GIVEN** the user has changed fields in the form
- **WHEN** the user clicks "Zrušit"
- **THEN** the page shows the list or the event detail again
- **AND** the event is not changed

#### Scenario: Form on a small screen

- **WHEN** a user opens the event form on a small screen
- **THEN** the sections are stacked in a single column

### Requirement: Event Form Sections

The event form SHALL be a single column of sections in this order: "Základní údaje", "Uzávěrky přihlášek", "Kategorie", "Doprava a ubytování", "Čipy SI" and "Informace pro členy". The buttons "Zrušit" and "Vytvořit akci" ("Uložit změny" when editing) are at the end of the form. A section is shown only when it has a field the user can see.

#### Scenario: Sections of an empty creation form

- **WHEN** a user with EVENTS:MANAGE permission opens the creation form
- **THEN** the form shows the six sections in the given order
- **AND** "Základní údaje" holds the event name, date, organizer code, location, web, event type, base entry fee and coordinators
- **AND** the event ranking is not offered

#### Scenario: Ranking is offered only when editing

- **WHEN** a manager opens the edit form of an event
- **THEN** "Základní údaje" also holds the event ranking as a single choice

#### Scenario: Event name can be changed in the edit form

- **WHEN** a manager changes the event name in the edit form and saves
- **THEN** the event detail shows the new name

### Requirement: Event Form Fields

The event form SHALL label its fields "Název akce", "Datum konání", "Pořadatel (kód)", "Místo", "Web", "Typ akce", "Základní startovné" and "Vedoucí akce". The ranking is chosen from the levels ORIS lists, the base entry fee is entered as an amount, a new fee in CZK. The deadlines are three fields "1. termín", "2. termín" and "3. termín", each opened only after the previous one is filled in, and "Informace pro členy" shows how many of its 2000 characters are used.

#### Scenario: Ranking is chosen from the levels ORIS lists

- **GIVEN** ORIS is connected
- **WHEN** a manager opens the edit form of an event
- **THEN** the ranking choice offers the ranking levels ORIS lists
- **AND** choosing one and saving shows that ranking on the event detail

#### Scenario: Ranking choice is empty without ORIS

- **GIVEN** ORIS is switched off or not reachable
- **WHEN** a manager opens the edit form of an event
- **THEN** the ranking choice offers no options

#### Scenario: Other changes keep the event's ranking

- **GIVEN** an event with a ranking
- **WHEN** a manager changes another field of the event, for example the location, and saves
- **THEN** the event keeps its ranking

#### Scenario: Ranking cannot be changed while ORIS does not answer

- **GIVEN** a manager chose a ranking level in the edit form and ORIS stops answering before the form is saved
- **WHEN** the manager saves the form
- **THEN** the form shows an error that the ranking could not be verified
- **AND** the event is not changed

#### Scenario: Deadlines are filled in order

- **GIVEN** the "1. termín" of the form is empty
- **WHEN** a manager looks at the "2. termín" and "3. termín"
- **THEN** they cannot be filled in until the previous deadline has a date

#### Scenario: Base entry fee in CZK

- **WHEN** a manager enters 250 as the base entry fee and saves
- **THEN** the event has the base entry fee 250 CZK

#### Scenario: Existing fee keeps its currency

- **GIVEN** an event imported from ORIS with a base entry fee of 20 EUR
- **WHEN** a manager changes another field and saves
- **THEN** the base entry fee is still 20 EUR

#### Scenario: Categories are edited in a table

- **WHEN** a manager edits the categories of an event
- **THEN** each category is a table row with its name and the optional own entry fee
- **AND** a row can be removed and a category added or a preset applied

#### Scenario: Transport and SI card policy are chosen by buttons

- **WHEN** a manager sets the transport and the SI card policy in the form
- **THEN** each is a row of buttons with the current choice highlighted, not a drop-down

#### Scenario: Character counter

- **WHEN** a manager types the information for members
- **THEN** the form shows the number of used characters out of 2000

### Requirement: Warning About Removing A Category With Registrations

When a manager removes a category that has registrations in the edit form, the form SHALL warn how many registrations will be left without a category. The registrations are kept (see event-registrations) and the warning does not block saving.

#### Scenario: Removing a category with registrations

- **GIVEN** a category with 3 registrations
- **WHEN** a manager removes that category in the edit form
- **THEN** the form warns that 3 registrations will be left without a category
- **AND** the manager can still save

#### Scenario: Replacing the categories by a preset

- **GIVEN** categories with registrations
- **WHEN** a manager replaces the categories by a preset
- **THEN** the form warns how many registrations will be left without a category

#### Scenario: Removing a category without registrations

- **WHEN** a manager removes a category that has no registrations
- **THEN** no warning is shown

### Requirement: ORIS Fields Are Marked In The Edit Form

The edit form of an event imported from ORIS SHALL mark every field that ORIS owns with an "ORIS" marker, show the badge "Importováno z ORIS" in its header, and add a note to the "Kategorie" section that it is taken from ORIS. A note at the end of the form says that changing a field marked "ORIS" pauses synchronisation until the manager decides.

#### Scenario: Imported event shows ORIS markers

- **GIVEN** an event imported from ORIS
- **WHEN** a manager opens its edit form
- **THEN** the name, date, organizer, location, web, ranking, base entry fee and the deadlines carry the "ORIS" marker
- **AND** fields Klabis owns, such as event type, transport, SI cards and information for members, carry no marker

#### Scenario: Categories section of an imported event

- **GIVEN** an event imported from ORIS
- **WHEN** a manager opens its edit form
- **THEN** the "Kategorie" section carries a note that explains that the list and names of categories come from ORIS
- **AND** a category's own entry fee and categories added by hand are not synchronised

#### Scenario: Event created in Klabis has no ORIS markers

- **GIVEN** an event created in Klabis
- **WHEN** a manager opens its edit form
- **THEN** no field carries an "ORIS" marker and the header shows no ORIS badge

#### Scenario: Note about paused synchronisation

- **WHEN** a manager opens the edit form of an imported event
- **THEN** a note at the end of the form explains that changing a field marked "ORIS" pauses synchronisation until the manager decides

## MODIFIED Requirements

### Requirement: Manual Editing Of Ranking And Base Entry Fee

An event manager SHALL be able to set or change an event's base entry fee manually when editing, and its ranking by choosing from the levels ORIS lists, for events imported from ORIS and for those that were not. A change of a value owned by ORIS pauses synchronisation of the event as described in "A Manager's Edit To An ORIS Field Is Never Silently Overwritten".

#### Scenario: Manager sets ranking and fee on a manually created event

- **GIVEN** ORIS is connected
- **WHEN** an event manager edits a manually created event and sets its ranking and base entry fee
- **THEN** the event detail shows the entered ranking and base entry fee

#### Scenario: Manager corrects an imported event's fee

- **WHEN** an event manager edits an imported event and changes its base entry fee
- **THEN** the event detail shows the corrected base entry fee

### Requirement: Registration Deadline

The system SHALL support up to three optional registration deadlines per event. When set, deadlines determine the last dates when members can register or unregister; the registration window remains open until the latest set deadline passes.

The deadlines are sequential. A second deadline may be set only if a first deadline is set; a third deadline only if both first and second are set. Each deadline must be on or before the event date and on or after the previous deadline.

When the event has at least one deadline, the system SHALL surface the deadline that is currently relevant — the earliest deadline still in the future, or the last deadline if all have passed — in summary views (e.g. event list); detailed views SHALL list all set deadlines chronologically.

#### Scenario: Event created with a single registration deadline

- **WHEN** event manager creates an event and sets only the first deadline
- **THEN** the event is saved with the first deadline; the second and third deadlines are not set
- **AND** registrations remain open until the first deadline passes

#### Scenario: Event created with three registration deadlines

- **WHEN** event manager creates an event and sets first, second, and third deadlines (each on or before the event date and chronologically increasing)
- **THEN** the event is saved with all three deadlines
- **AND** registrations remain open until the third deadline passes

#### Scenario: Event created without a registration deadline

- **WHEN** event manager creates an event without setting any deadline
- **THEN** registration availability is determined solely by the event status and event date

#### Scenario: Second deadline cannot be set without a first deadline

- **WHEN** event manager opens the event form with the first deadline empty
- **THEN** the second deadline field cannot be filled in until the first deadline has a date

#### Scenario: Third deadline cannot be set without a second deadline

- **WHEN** event manager opens the event form with the second deadline empty
- **THEN** the third deadline field cannot be filled in until the second deadline has a date

#### Scenario: Clearing a deadline clears the later ones

- **GIVEN** an event with two deadlines
- **WHEN** a manager clears the first deadline in the form and saves
- **THEN** the event has no deadlines

#### Scenario: Deadlines must be chronologically ordered

- **WHEN** event manager sets a later deadline to a date earlier than a previous deadline
- **THEN** the form shows an error that deadlines must be in chronological order

#### Scenario: Each deadline must be on or before event date

- **WHEN** event manager sets any deadline to a date after the event date
- **THEN** the form shows an error that the deadline must be on or before the event date

#### Scenario: Registrations are closed after the last deadline passes

- **WHEN** the current date is past the latest set deadline
- **THEN** the registration action is no longer available for that event

#### Scenario: Registrations remain open while at least one deadline is in the future

- **WHEN** the first deadline has passed but a later deadline is still in the future
- **THEN** the registration action is available for members

#### Scenario: No deadline means default open/close behaviour

- **WHEN** an event has no registration deadline set
- **THEN** registrations are open when the event is active and the event date is in the future

#### Scenario: Event list shows the currently relevant deadline

- **GIVEN** an event has multiple deadlines and the first has already passed
- **WHEN** a user views the event list
- **THEN** the deadline column shows the next future deadline
- **AND** the row indicates that additional deadlines exist (e.g. through an icon or badge)

#### Scenario: Event detail lists all set deadlines

- **GIVEN** an event has multiple deadlines
- **WHEN** a user views the event detail
- **THEN** all set deadlines are listed chronologically
- **AND** the deadline that is currently relevant is visually highlighted


### Requirement: Create Event

The system SHALL allow users with EVENTS:MANAGE permission to create events. Required fields: name, event date, organizer code. Optional: location, website URL, coordinators, registration deadline, categories, base entry fee.

#### Scenario: Manager creates an event with all required fields

- **WHEN** user with EVENTS:MANAGE permission submits the event creation form with name, event date, and organizer code
- **THEN** the event is created in DRAFT status
- **AND** appears in the event list

#### Scenario: Manager creates an event with optional fields

- **WHEN** user with EVENTS:MANAGE permission fills in optional fields (location, website URL, coordinators, registration deadline, categories) and submits
- **THEN** the event is created with all provided data

#### Scenario: Manager creates an event without a location

- **WHEN** user with EVENTS:MANAGE permission submits the event creation form without a location
- **THEN** the event is created successfully with no location

#### Scenario: Create event button not shown without permission

- **WHEN** user without EVENTS:MANAGE permission views the events list
- **THEN** no create event button is shown

#### Scenario: Form shows validation errors for invalid data

- **WHEN** user submits the event form with missing required fields or invalid formats
- **THEN** the form shows inline validation errors for each issue

#### Scenario: Invalid website URL shows error

- **WHEN** user enters a website URL that is not a valid http/https URL
- **THEN** the form shows an error that the URL must be a valid web address

#### Scenario: Non-existent coordinator shows error

- **WHEN** user references a coordinator member that does not exist
- **THEN** the form shows an error that the coordinator was not found

#### Scenario: Duplicate coordinator in collection is deduplicated

- **WHEN** user adds the same member to the coordinators field more than once and submits
- **THEN** the event is created with that member listed once

#### Scenario: Registration deadline after event date shows error

- **WHEN** user sets a registration deadline after the event date
- **THEN** the form shows an error that the deadline must be on or before the event date

#### Scenario: Manager creates event with multiple coordinators

- **WHEN** user with EVENTS:MANAGE permission adds two distinct members to the coordinators field and submits
- **THEN** the event is created with both members as coordinators

#### Scenario: Manager creates an event with a base entry fee

- **WHEN** user with EVENTS:MANAGE permission fills in the base entry fee and submits the creation form
- **THEN** the event is created with that base entry fee
