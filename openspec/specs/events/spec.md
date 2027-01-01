# Events Specification

## Purpose

Covers the creation, management, and lifecycle of club events. Defines how event managers create and update events, how events transition through statuses (draft, active, finished, cancelled), how members discover events in the list, and how registration deadlines control when members can sign up.

## Requirements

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

### Requirement: ORIS Import Includes Registration Deadlines

The system SHALL import all available registration deadlines from ORIS (mapping `EntryDate1`, `EntryDate2`, `EntryDate3` onto the first, second, and third deadlines of the imported event).

#### Scenario: Import event with one registration deadline from ORIS

- **WHEN** event manager imports an event from ORIS that has only `EntryDate1`
- **THEN** the imported event has the first deadline set to `EntryDate1`
- **AND** the second and third deadlines are not set

#### Scenario: Import event with multiple registration deadlines from ORIS

- **WHEN** event manager imports an event from ORIS that has `EntryDate1`, `EntryDate2`, and `EntryDate3`
- **THEN** the imported event has all three deadlines set, mapped to the corresponding ORIS entry dates

#### Scenario: Import event without a registration deadline from ORIS

- **WHEN** event manager imports an event from ORIS that has no entry deadline
- **THEN** the imported event has no deadlines set

### Requirement: ORIS Import Tolerates Missing Location

The system SHALL import events from ORIS even when the upstream ORIS event has no location. The imported event is created with an empty location and the import flow does not reject the event on account of the missing field.

#### Scenario: Manager imports an ORIS event without a location

- **WHEN** event manager imports an event from ORIS that has no location
- **THEN** the event is created successfully in DRAFT status with no location
- **AND** the imported event appears in the events list with an empty location cell

#### Scenario: Manager imports an ORIS event with a location

- **WHEN** event manager imports an event from ORIS that has a location
- **THEN** the event is created with the location from ORIS

### Requirement: Multi-Event ORIS Import

The system SHALL allow an event manager to select multiple ORIS events at once in the "Import from ORIS" dialog and import them in a single batch. The dialog SHALL only offer ORIS events that are not yet present in the application, so the manager never selects an event that is already imported. The import processes each selected event independently: a failure to import one event SHALL NOT prevent the others from being imported (no all-or-nothing). The dialog SHALL allow at most a fixed maximum number of events to be selected in a single batch and SHALL make this limit clear to the manager before submitting. After the batch completes, the manager SHALL see a per-event result indicating success or failure for each selected event, where successfully imported events are clearly marked as successful and failed events as failed. The number of currently selected events SHALL be shown to the manager without redundant duplication. Selecting a single event remains a valid case of this batch flow.

#### Scenario: Manager selects multiple events to import

- **WHEN** an event manager opens the "Import from ORIS" dialog
- **THEN** each available ORIS event is presented with a selection control allowing more than one event to be selected at the same time
- **AND** the manager can select several events before confirming

#### Scenario: Already imported events are not offered

- **WHEN** an event manager opens the "Import from ORIS" dialog
- **THEN** ORIS events that have already been imported into the application are not shown in the list of events available to import
- **AND** only events that can still be imported are presented for selection

#### Scenario: No events remain to import

- **WHEN** every ORIS event for the selected region has already been imported
- **THEN** the dialog shows an empty state indicating there are no events left to import

#### Scenario: Manager imports the selected events in one action

- **WHEN** an event manager has selected several ORIS events and confirms the import
- **THEN** all selected events are imported in a single operation
- **AND** the manager is not required to repeat the import for each event individually

#### Scenario: Selection is limited to the maximum batch size

- **WHEN** an event manager has selected the maximum allowed number of ORIS events in the dialog
- **THEN** the manager cannot add further events to the selection
- **AND** the dialog makes the maximum limit clear to the manager

#### Scenario: One event fails but the rest are imported

- **WHEN** an event manager imports several ORIS events and one of them cannot be imported
- **THEN** the remaining selected events are still imported successfully
- **AND** the failing event does not cancel the whole batch

#### Scenario: Manager sees a per-event result summary

- **WHEN** a batch import finishes
- **THEN** the manager sees a summary listing each selected event with its date and name
- **AND** each successfully imported event is clearly marked as imported successfully
- **AND** each failed event is clearly marked as failed and shows the reason it could not be imported

#### Scenario: Selected count is shown once

- **WHEN** an event manager has selected one or more ORIS events in the dialog
- **THEN** the number of selected events is presented to the manager a single time, without being repeated elsewhere in the same dialog area

#### Scenario: Importing a single selected event

- **WHEN** an event manager selects exactly one ORIS event and confirms the import
- **THEN** that event is imported
- **AND** the result summary lists the single event with its outcome

#### Scenario: Confirm action is unavailable when nothing is selected

- **WHEN** an event manager has not selected any ORIS event in the dialog
- **THEN** the import cannot be confirmed

### Requirement: Row-Level Management Actions in Events Table

The system SHALL expose row-level management actions for events directly in the events list for users with EVENTS:MANAGE permission, and for event coordinators on the rows of the events they coordinate. The available actions for each row depend on the event status and whether the event was imported from ORIS. The actions are driven by HAL-Forms affordances attached to each row and render only when the current user is authorized. For an ORIS-imported DRAFT or ACTIVE event, the row SHALL show a synchronisation status indicator instead of a direct "Synchronizovat" action; opening it lets the manager trigger synchronisation and see the current synchronisation state, consistent with the event detail page.

#### Scenario: Manager sees Upravit and Zrušit actions for a DRAFT event in the list

- **WHEN** user with EVENTS:MANAGE permission views the events list
- **THEN** each DRAFT event row shows "Upravit" and "Zrušit" actions

#### Scenario: Manager sees Upravit and Zrušit actions for an ACTIVE event in the list

- **WHEN** user with EVENTS:MANAGE permission views the events list
- **THEN** each ACTIVE event row shows "Upravit" and "Zrušit" actions

#### Scenario: Coordinator sees management actions on the rows of their own events

- **GIVEN** a member without EVENTS:MANAGE permission who is a coordinator of one DRAFT event and one ACTIVE event
- **WHEN** the member views the events list
- **THEN** the row of their DRAFT event shows "Upravit", "Publikovat" and "Zrušit" actions
- **AND** the row of their ACTIVE event shows "Upravit" and "Zrušit" actions

#### Scenario: Coordinator sees no management actions on events they do not coordinate

- **WHEN** a member without EVENTS:MANAGE permission views the events list
- **AND** an event row belongs to an event the member does not coordinate
- **THEN** that row shows no management actions

#### Scenario: Manager sees synchronisation status indicator for an ORIS-imported DRAFT or ACTIVE event

- **WHEN** user with EVENTS:MANAGE permission views the events list
- **AND** an event row is in DRAFT or ACTIVE status and was imported from ORIS
- **THEN** the row additionally shows a synchronisation status indicator
- **AND** opening it offers a way to synchronise the event now

#### Scenario: Non-ORIS event does not show a synchronisation status indicator in the list

- **WHEN** user with EVENTS:MANAGE permission views the events list
- **AND** an event row was not imported from ORIS
- **THEN** the row does NOT show a synchronisation status indicator

#### Scenario: FINISHED or CANCELLED event has no management actions in the list

- **WHEN** user with EVENTS:MANAGE permission views the events list
- **AND** an event row is in FINISHED or CANCELLED status
- **THEN** the row shows no management actions (no edit, cancel, or synchronisation status indicator)

#### Scenario: Regular member sees only the register action in the list

- **WHEN** user without EVENTS:MANAGE permission who coordinates no event views the events list
- **THEN** event rows show only the register or unregister action (when applicable)
- **AND** no management actions are shown

#### Scenario: Register action in the list is preserved

- **WHEN** user views the events list
- **AND** an event has open registrations
- **THEN** the row shows the register or unregister action as described by the existing events table scenarios

### Requirement: Events Table Display

The system SHALL display the events list as a table with key columns and a filter bar. The status column is only shown to users with EVENTS:MANAGE permission. The name of a cancelled event SHALL be rendered struck through for every user who can see the row; the rest of the row, including its actions, is displayed normally. The filter bar exposes fulltext search, a time window selector (Budoucí / Proběhlé / Vše), a year selector, the "Vedoucí" filter, the "Doporučeno pro" filter, the event type filter and — for users with a member profile — a "Moje přihlášky" toggle; each of these filters is described in its own requirement. These are all the filters the events list offers. The default sort order depends on the active time window: upcoming events are sorted by event date ascending (nearest first), past and all events are sorted by event date descending (most recent first).

#### Scenario: Regular member views events table

- **WHEN** a club member views the events list page
- **THEN** the table shows columns: date, name, event type, location, organizer, website link, registration deadline, coordinator name, and registration action

#### Scenario: Manager views events table with status column

- **WHEN** user with EVENTS:MANAGE permission views the events list page
- **THEN** the table additionally shows the event status column

#### Scenario: Cancelled event name is struck through in the table

- **WHEN** a user who is allowed to see a cancelled event views the events list
- **THEN** the event name in that row is rendered struck through
- **AND** the struck name also carries the cancelled state as visually hidden text, so a screen reader announces it
- **AND** the rest of the row is displayed normally

#### Scenario: Website link shown as clickable icon

- **WHEN** an event in the table has an external website URL
- **THEN** the website column shows a clickable icon that opens the URL in a new tab

#### Scenario: Website link column empty when no URL set

- **WHEN** an event in the table has no external website URL
- **THEN** the website column is empty for that row

#### Scenario: Location column empty when not set

- **WHEN** an event in the table has no location
- **THEN** the location column is empty for that row

#### Scenario: Registration deadline shown as formatted date

- **WHEN** an event in the table has a registration deadline set
- **THEN** the deadline column displays the date in readable format

#### Scenario: Registration deadline column empty when not set

- **WHEN** an event in the table has no registration deadline
- **THEN** the deadline column is empty for that row

#### Scenario: Single coordinator shown as clickable link

- **WHEN** an event in the table has exactly one coordinator assigned
- **THEN** the coordinator column shows that coordinator's full name as a link to their member detail page

#### Scenario: Multiple coordinators shown as first name plus badge

- **WHEN** an event in the table has more than one coordinator assigned
- **THEN** the coordinator column shows the first coordinator's full name as a link to their member detail page, followed by a "+N" badge indicating the count of additional coordinators

#### Scenario: Coordinator column empty when no coordinators assigned

- **WHEN** an event in the table has no coordinators assigned
- **THEN** the coordinator column is empty for that row

#### Scenario: Register button shown for open unregistered event

- **WHEN** an event has open registrations
- **AND** the current user is not yet registered
- **THEN** the action column shows a register button

#### Scenario: Unregister button shown for registered event

- **WHEN** an event has open registrations
- **AND** the current user is already registered
- **THEN** the action column shows an unregister button

#### Scenario: Action column empty for closed registrations and no management actions

- **WHEN** an event does not have open registrations
- **AND** the current user has no management actions available for that row
- **THEN** the action column is empty for that row

#### Scenario: Filter bar is visible on the events list

- **WHEN** a user opens the events list page
- **THEN** a filter bar is visible above the table with a fulltext search field, a time window selector, a year selector, the "Vedoucí" filter, the "Doporučeno pro" filter, the event type filter and — if the user has a member profile — a "Moje přihlášky" toggle

#### Scenario: User without a member profile does not see the "Moje přihlášky" toggle

- **WHEN** a user who has no member profile opens the events list page
- **THEN** the filter bar does NOT show the "Moje přihlášky" toggle

#### Scenario: Time window selector defaults to "Budoucí"

- **WHEN** a user opens the events list page without any explicit filter
- **THEN** the time window selector shows "Budoucí" as the active option

#### Scenario: Filter state is preserved in the page URL

- **WHEN** a user sets filters on the events list
- **AND** the user reloads the page or shares the URL
- **THEN** the same filters are active after reload or when the shared URL is opened

#### Scenario: Default sort is ascending by date in the upcoming view

- **WHEN** a user views the events list with time window "Budoucí"
- **AND** no manual sort has been applied
- **THEN** events are ordered by event date ascending (nearest date first)

#### Scenario: Default sort is descending by date in past and all views

- **WHEN** a user views the events list with time window "Proběhlé" or "Vše"
- **AND** no manual sort has been applied
- **THEN** events are ordered by event date descending (most recent date first)

#### Scenario: User can override the default sort by clicking a column header

- **WHEN** a user clicks a column header on the events list
- **THEN** the list is sorted by that column and the widget-default sort no longer applies

### Requirement: Event Detail Page

The application SHALL display the event detail page with location and registration deadline (when set) and categories (when defined), and allow managers to edit them inline. The registrations section and the link to the registrations list SHALL only be shown for events that are not in DRAFT status. For a cancelled event the detail page SHALL render the event name struck through, show a prominent "Zrušeno" badge, and display the cancellation reason directly under the name when a reason was provided.

#### Scenario: Event detail shows location when set

- **WHEN** user views the detail page for an event with a location
- **THEN** the event information section shows the location

#### Scenario: Event detail hides location when not set

- **WHEN** user views the detail page for an event without a location
- **THEN** no location row is shown in the event information section

#### Scenario: Event detail shows registration deadline

- **WHEN** user views the detail page for an event with a registration deadline set
- **THEN** the event information section shows the registration deadline as a formatted date

#### Scenario: Event detail hides registration deadline when not set

- **WHEN** user views the detail page for an event without a registration deadline
- **THEN** no registration deadline row is shown in the event information section

#### Scenario: Inline edit includes registration deadline field

- **WHEN** a manager edits an event inline on the detail page
- **THEN** the registration deadline field is editable as a date picker

#### Scenario: Event create/edit form includes registration deadline

- **WHEN** a manager creates or edits an event via the form
- **THEN** the form includes a registration deadline date picker field

#### Scenario: Event detail shows categories

- **WHEN** user views the detail page for an event with categories defined
- **THEN** the categories are displayed as individual pills/tags

#### Scenario: Event detail hides categories when not set

- **WHEN** user views the detail page for an event without categories
- **THEN** no categories row is shown

#### Scenario: Inline edit includes categories field

- **WHEN** a manager edits an event inline on the detail page
- **THEN** the categories field is editable

#### Scenario: Event detail hides registrations section for DRAFT event

- **WHEN** user views the detail page for an event in DRAFT status
- **THEN** the "Přihlášky" tab is NOT shown
- **AND** no link to the registrations list is displayed

#### Scenario: Event detail shows registrations section for ACTIVE event

- **WHEN** user views the detail page for an event in ACTIVE status
- **THEN** the "Přihlášky" tab is shown with the registrations table

#### Scenario: Cancelled event detail shows struck-through name, badge and reason

- **WHEN** a user views the detail page of a cancelled event that has a cancellation reason
- **THEN** the event name is rendered struck through
- **AND** a prominent "Zrušeno" badge is shown next to the name
- **AND** the cancellation reason is displayed directly under the name

#### Scenario: Cancelled event detail without a reason

- **WHEN** a user views the detail page of a cancelled event that has no cancellation reason
- **THEN** the event name is rendered struck through
- **AND** the "Zrušeno" badge is shown next to the name
- **AND** no reason text is displayed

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

The event form SHALL label its fields "Název akce", "Datum konání", "Pořadatel (kód)", "Místo", "Web", "Typ akce", "Základní startovné" and "Vedoucí akce". The ranking is chosen from the levels ORIS lists, the base entry fee is entered as an amount with its currency, a new fee typed without a currency is in CZK. The deadlines are three fields "1. termín", "2. termín" and "3. termín", filled in order.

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

### Requirement: Update Event

The system SHALL allow users with EVENTS:MANAGE permission OR any member in the event's coordinators collection to update events in DRAFT or ACTIVE status. Editable fields include categories and the coordinators collection. Only users with EVENTS:MANAGE permission SHALL be able to change the coordinators collection; a coordinator without EVENTS:MANAGE sees the coordinators read-only in the edit form.

#### Scenario: Manager updates a DRAFT event

- **WHEN** user with EVENTS:MANAGE permission edits and saves a DRAFT event
- **THEN** the event is updated with the new values

#### Scenario: Manager updates an ACTIVE event

- **WHEN** user with EVENTS:MANAGE permission edits and saves an ACTIVE event
- **THEN** the event is updated with the new values

#### Scenario: Coordinator edits the event without EVENTS:MANAGE

- **WHEN** a member who is listed as a coordinator of a DRAFT or ACTIVE event edits and saves that event
- **THEN** the event is updated with the new values
- **AND** no EVENTS:MANAGE permission is required

#### Scenario: Finished event cannot be edited

- **WHEN** user attempts to edit a FINISHED event
- **THEN** the system shows an error that finished events cannot be modified

#### Scenario: Cancelled event cannot be edited

- **WHEN** user attempts to edit a CANCELLED event
- **THEN** the system shows an error that cancelled events cannot be modified

#### Scenario: Update action not shown without permission or coordinator role

- **WHEN** user without EVENTS:MANAGE permission views an event
- **AND** the user is not listed as a coordinator of that event
- **THEN** no edit action is available

#### Scenario: Duplicate coordinator in update is deduplicated

- **WHEN** user adds the same member twice to the coordinators field during update and submits
- **THEN** the event is updated with that member listed once

#### Scenario: Coordinator cannot change the coordinators

- **GIVEN** a member who is listed as a coordinator of a DRAFT or ACTIVE event and has no EVENTS:MANAGE permission
- **WHEN** the coordinator opens the edit form of that event
- **THEN** the coordinators are shown read-only
- **AND** the coordinator can still change and save the other event fields

#### Scenario: Manager changes the coordinators

- **WHEN** a user with EVENTS:MANAGE permission adds or removes a coordinator in the edit form of a DRAFT or ACTIVE event and saves
- **THEN** the event is updated with the new coordinators

### Requirement: Event Status Lifecycle

The system SHALL manage event status transitions: DRAFT → ACTIVE → FINISHED or CANCELLED. The transition from ACTIVE to FINISHED is performed exclusively by the automatic completion process; there is no manual "finish" action available to managers. Publishing and cancelling an event SHALL be available to users with EVENTS:MANAGE permission and to the coordinators of that event.

When cancelling an event, the manager or coordinator MAY provide an optional cancellation reason (free text, up to 500 characters). The reason SHALL be stored with the event and SHALL be displayed to viewers of the cancelled event detail directly under the event name. In summary views (e.g. the event list) a cancelled event is marked by its struck-through name.

#### Scenario: Manager publishes a DRAFT event

- **WHEN** user with EVENTS:MANAGE permission publishes an event in DRAFT status
- **THEN** the event becomes ACTIVE
- **AND** members can now register for it

#### Scenario: Coordinator publishes their own DRAFT event

- **WHEN** a member without EVENTS:MANAGE permission who is a coordinator of a DRAFT event clicks "Publikovat" on that event
- **THEN** the event becomes ACTIVE
- **AND** members can now register for it

#### Scenario: Manager cancels a DRAFT event without a reason

- **WHEN** user with EVENTS:MANAGE permission cancels a DRAFT event and leaves the cancellation reason empty
- **THEN** the event becomes CANCELLED with no reason recorded

#### Scenario: Manager cancels a DRAFT event with a reason

- **WHEN** user with EVENTS:MANAGE permission cancels a DRAFT event and provides a cancellation reason
- **THEN** the event becomes CANCELLED with the reason recorded
- **AND** the cancellation reason is shown on the event detail page under the event name

#### Scenario: Manager cancels an ACTIVE event with a reason

- **WHEN** user with EVENTS:MANAGE permission cancels an ACTIVE event and provides a cancellation reason
- **THEN** the event becomes CANCELLED with the reason recorded
- **AND** existing registrations are preserved for records
- **AND** the cancellation reason is shown on the event detail page under the event name

#### Scenario: Coordinator cancels their own event

- **WHEN** a member without EVENTS:MANAGE permission who is a coordinator of a DRAFT or ACTIVE event cancels that event and provides a cancellation reason
- **THEN** the event becomes CANCELLED with the reason recorded
- **AND** existing registrations are preserved for records

#### Scenario: Coordinator cannot publish or cancel an event they do not coordinate

- **WHEN** a member without EVENTS:MANAGE permission views a DRAFT or ACTIVE event they do not coordinate
- **THEN** no "Publikovat" or "Zrušit" action is offered

#### Scenario: Cancelled event is marked in the event list

- **GIVEN** an event has been cancelled
- **WHEN** a user who is allowed to see that event views the event list
- **THEN** the event name on that row is rendered struck through

#### Scenario: Invalid status transition shows error

- **WHEN** user attempts an invalid status transition (e.g., FINISHED → ACTIVE)
- **THEN** the system shows an error that the transition is not allowed

### Requirement: Automatic Event Completion

The system SHALL automatically transition ACTIVE events to FINISHED status after the event date has passed. DRAFT events are not automatically finished.

#### Scenario: Past active event is automatically finished

- **WHEN** the event date has passed for an ACTIVE event
- **THEN** the system automatically changes the event status to FINISHED
- **AND** existing registrations are preserved

#### Scenario: DRAFT event past event date is not auto-finished

- **WHEN** the event date has passed for a DRAFT event
- **THEN** the event remains in DRAFT status

### Requirement: Get Event Detail

The system SHALL display complete event detail including categories. DRAFT events are only visible to users with EVENTS:MANAGE permission and to the coordinators of that event. CANCELLED events remain accessible to every authenticated user — hiding cancelled events applies to the events list only, not to the detail page.

#### Scenario: User views event detail

- **WHEN** authenticated user navigates to an event detail page
- **THEN** all available event information is displayed (name, date, location when set, organizer, website, coordinators list, registration deadline, categories)

#### Scenario: Event detail shows all coordinators

- **WHEN** authenticated user navigates to an event detail page
- **AND** the event has multiple coordinators
- **THEN** all coordinators are listed by full name, each as a link to their member detail page

#### Scenario: Regular user cannot access DRAFT event detail

- **WHEN** user without EVENTS:MANAGE permission navigates to the detail page of a DRAFT event they do not coordinate
- **THEN** the page shows not found

#### Scenario: Coordinator views their own DRAFT event detail

- **WHEN** a member without EVENTS:MANAGE permission navigates to the detail page of a DRAFT event they coordinate
- **THEN** the full event detail is displayed

#### Scenario: Any authenticated user can open a cancelled event detail

- **WHEN** an authenticated user without EVENTS:MANAGE permission opens the detail page of a cancelled event, even without being registered for it
- **THEN** the detail page is displayed with the cancelled treatment (struck-through name, "Zrušeno" badge, and the reason when provided)

#### Scenario: Manager views DRAFT event detail

- **WHEN** user with EVENTS:MANAGE permission navigates to a DRAFT event's detail page
- **THEN** the full event detail is displayed

#### Scenario: DRAFT event actions available to manager

- **WHEN** user with EVENTS:MANAGE permission views a DRAFT event
- **THEN** available actions are: edit, publish, cancel, sync from ORIS (if ORIS-imported)

#### Scenario: ACTIVE event actions available to manager

- **WHEN** user with EVENTS:MANAGE permission views an ACTIVE event
- **THEN** available actions are: edit, cancel, sync from ORIS (if ORIS-imported)

#### Scenario: DRAFT event actions available to coordinator

- **WHEN** a member without EVENTS:MANAGE permission views a DRAFT event they coordinate
- **THEN** available actions are: edit, publish, cancel

#### Scenario: ACTIVE event actions available to coordinator

- **WHEN** a member without EVENTS:MANAGE permission views an ACTIVE event they coordinate
- **THEN** available actions are: edit, cancel

#### Scenario: FINISHED or CANCELLED event has no management actions

- **WHEN** user views a FINISHED or CANCELLED event
- **THEN** no edit, publish, cancel, or sync actions are available

#### Scenario: Event detail shows registration deadline

- **WHEN** user views event detail for an event with a registration deadline
- **THEN** the registration deadline is displayed

#### Scenario: Event detail without registration deadline

- **WHEN** user views event detail for an event without a registration deadline
- **THEN** no registration deadline row is shown

### Requirement: Apply Category Preset in Event Form

The system SHALL allow anyone who can create or edit an event — event managers, and coordinators for the events they coordinate — to populate the categories field in the event create/edit form by selecting an existing Category Preset. Selecting a preset replaces the current categories field value with the preset's categories; the user can further edit the categories manually. Applying a preset copies its categories into the event: no ongoing link is kept, so later changes to the preset do not affect the event.

#### Scenario: Manager applies a category preset in the event form

- **WHEN** a manager opens the event create or edit form
- **AND** at least one Category Preset exists
- **AND** the manager clicks the "Select from templates" button next to the categories field
- **AND** selects a preset from the list
- **THEN** the categories field is populated with the categories from the selected preset
- **AND** the manager can still edit the categories manually before saving

#### Scenario: Coordinator applies a category preset when editing their event

- **WHEN** a member without EVENTS:MANAGE permission who coordinates an event opens the edit form of that event
- **AND** at least one Category Preset exists
- **AND** the member clicks the "Select from templates" button next to the categories field and selects a preset
- **THEN** the categories field is replaced with the categories from the selected preset
- **AND** the member can still edit the categories manually before saving

#### Scenario: Category preset picker is not shown when no presets exist

- **WHEN** a manager or coordinator opens the event create or edit form
- **AND** no Category Presets exist in the system
- **THEN** the "Select from templates" button is NOT shown next to the categories field

#### Scenario: Changing a preset does not affect events it was applied to

- **WHEN** a category preset is modified or deleted after being applied to events
- **THEN** the events that previously used the preset retain their original categories unchanged

### Requirement: Action Buttons Visually Indicate Their Effect

The system SHALL render action buttons in the events list with a visual treatment (color / variant) that indicates the nature of the action, so users can scan the table quickly:

- Actions that create or publish content (e.g. registering for an event, publishing a draft event) SHALL use a primary / success treatment.
- Actions that destructively cancel or remove (e.g. cancelling an event) SHALL use a destructive treatment.
- Actions that reverse a previous user action (e.g. unregistering from an event) SHALL use a warning treatment.
- Actions that change content without destruction (e.g. editing, syncing from ORIS) SHALL use a neutral treatment.

The exact colors are determined by the application theme; the requirement is that the four categories are visually distinguishable.

#### Scenario: Register button stands out as the primary action

- **WHEN** a member views the events list and an active event with open registration is shown
- **THEN** the "Přihlásit se" button on that row uses the primary / success visual treatment

#### Scenario: Cancel event button is visually destructive

- **WHEN** a manager views the events list
- **THEN** the "Zrušit akci" button on each manageable row uses the destructive visual treatment

#### Scenario: Unregister button is visually warning

- **WHEN** a member views the events list and an event they are registered for is shown
- **THEN** the "Odhlásit se z akce" button on that row uses the warning visual treatment

#### Scenario: Edit and sync buttons are visually neutral

- **WHEN** a manager views the events list
- **THEN** the "Upravit" and "Synchronizovat" buttons use the neutral visual treatment

#### Scenario: Publish draft event button is visually primary

- **WHEN** a manager views a DRAFT event row
- **THEN** the "Publikovat" button uses the primary / success visual treatment

### Requirement: Bulk Synchronize ORIS-Imported Upcoming Events

The system SHALL provide a single action that synchronizes every ORIS-imported event whose status is DRAFT or ACTIVE and whose event date is today or in the future. The action SHALL be available only to users with the EVENTS:MANAGE authority and SHALL be exposed as a global toolbar action above the events list (not as a per-row action).

The action SHALL process matching events sequentially. A failure on one event SHALL NOT abort the operation; the system SHALL continue processing the remaining events and report a summary at the end with the number of successful syncs, the number of failures, and per-event details for failures (event id, name, error description).

Events that are waiting for a manager's decision about a difference against ORIS, and events that have stopped after repeated failures, SHALL NOT be synchronized by this action. They SHALL be reported separately in the summary, with their name and what they are waiting for, so that the manager can resolve them individually. The action SHALL synchronize every other matching event regardless of when it was last synchronized.

The action SHALL be idempotent — running it twice in a row with no upstream changes SHALL produce the same result as running it once.

#### Scenario: Manager triggers bulk sync with all events in good state

- **GIVEN** the events list contains five ORIS-imported events with status DRAFT or ACTIVE and event dates in the future
- **WHEN** an authenticated manager triggers the "Synchronizovat všechny budoucí z ORIS" toolbar action
- **THEN** the system synchronizes all five events from ORIS
- **AND** the result dialog shows "5 úspěšně synchronizováno, 0 chyb"

#### Scenario: Manager triggers bulk sync, one event fails

- **GIVEN** the events list contains five ORIS-imported upcoming events and ORIS returns an error for one of them
- **WHEN** the manager triggers the bulk sync
- **THEN** the system synchronizes the four successful events and skips the failed one
- **AND** the result dialog shows "4 úspěšně synchronizováno, 1 chyba"
- **AND** the dialog lists the failed event's name and the error reason

#### Scenario: Bulk sync reports events waiting for a decision instead of syncing them

- **GIVEN** the events list contains four ORIS-imported upcoming events, one of which is waiting for a manager's decision about a difference against ORIS
- **WHEN** the manager triggers the bulk sync
- **THEN** the three other events are synchronized
- **AND** the event waiting for a decision is left untouched
- **AND** the summary names it separately as waiting for a decision, rather than counting it as a failure

#### Scenario: Bulk sync reports events stopped by repeated failures

- **GIVEN** the events list contains ORIS-imported upcoming events, one of which stopped after repeated failures
- **WHEN** the manager triggers the bulk sync
- **THEN** the stopped event is not attempted
- **AND** the summary names it separately as needing manual attention

#### Scenario: Bulk sync excludes finished, cancelled, and past events

- **GIVEN** the events list contains both ORIS-imported upcoming events and ORIS-imported FINISHED / CANCELLED / past-date events
- **WHEN** the manager triggers the bulk sync
- **THEN** only events that are DRAFT or ACTIVE with event date today or later are processed
- **AND** the FINISHED / CANCELLED / past events are not touched

#### Scenario: Bulk sync excludes events not imported from ORIS

- **GIVEN** the events list contains a mix of ORIS-imported and manually created events
- **WHEN** the manager triggers the bulk sync
- **THEN** only ORIS-imported events are processed
- **AND** manually created events are not touched

#### Scenario: Member without EVENTS:MANAGE does not see the bulk sync action

- **WHEN** a member without EVENTS:MANAGE views the events list
- **THEN** the "Synchronizovat všechny budoucí z ORIS" toolbar action is not displayed

### Requirement: Event Type Assignment

The system SHALL allow every club event to optionally have an event type assigned from the event types catalog. Events without a type continue to display normally. When a type is set, the event detail page and the events list SHALL display the event type as a colored badge with the type name.

Users with EVENTS:MANAGE authority SHALL be able to set, change, or clear the event type in the event create form and the event update form.

#### Scenario: Manager creates an event with a type

- **GIVEN** the event types catalog contains "Trénink" and "Pohárový závod"
- **WHEN** a manager fills in the event create form, selects type "Pohárový závod", and submits
- **THEN** the event is created with that type
- **AND** the event detail and event list display "Pohárový závod" as a colored badge

#### Scenario: Manager creates an event without a type

- **WHEN** a manager fills in the event create form, leaves the type dropdown empty, and submits
- **THEN** the event is created without a type
- **AND** the event detail and event list show no type badge for the event

#### Scenario: Manager changes the type of an existing event

- **GIVEN** an event has type "Trénink"
- **WHEN** the manager opens the event update form, selects type "Pohárový závod", and submits
- **THEN** the event's type changes to "Pohárový závod"

#### Scenario: Manager clears the type of an existing event

- **GIVEN** an event has a type assigned
- **WHEN** the manager opens the update form, clears the type dropdown, and submits
- **THEN** the event has no type

### Requirement: Filter Events by Type

The events list filter bar SHALL include a multi-select filter by event type. When one or more types are selected, the list SHALL show only events whose type matches one of the selected values. Events without an assigned type SHALL be excluded from filtered results unless the user explicitly includes "no type" in the selection.

#### Scenario: User filters events by a single type

- **GIVEN** the events list contains 3 events of type "Pohárový závod" and 7 events of other types or no type
- **WHEN** the user selects "Pohárový závod" in the type filter
- **THEN** the list shows only the 3 matching events

#### Scenario: User filters events by multiple types

- **GIVEN** the events list contains events of various types
- **WHEN** the user selects "Pohárový závod" and "Trénink" in the type filter
- **THEN** the list shows events that have either of those two types

#### Scenario: User clears the type filter

- **GIVEN** the user has applied a type filter
- **WHEN** the user clears the type filter selection
- **THEN** the list shows events of all types again

### Requirement: ORIS Import Auto-Maps Event Type by Name

The ORIS import SHALL look up an event type from the catalog using a case-insensitive name match against the type identifier provided by the ORIS payload. If a matching type is found, it is assigned to the imported event. If no match is found, the imported event is created without a type — the manager assigns it manually later. The import SHALL NOT create new entries in the event types catalog automatically.

#### Scenario: ORIS event maps to an existing catalog type

- **GIVEN** the catalog contains a type "Pohárový závod" and the imported ORIS event has type identifier "Pohárový závod"
- **WHEN** the manager imports the event
- **THEN** the imported event has type "Pohárový závod" assigned

#### Scenario: ORIS event has no matching catalog type

- **GIVEN** the catalog does not contain a type matching the ORIS payload type identifier
- **WHEN** the manager imports the event
- **THEN** the imported event is created with no type
- **AND** no new type is added to the catalog

#### Scenario: ORIS type identifier matches case-insensitively

- **GIVEN** the catalog contains a type "Trénink" and the imported ORIS event has type identifier "trénink" or "TRÉNINK"
- **WHEN** the manager imports the event
- **THEN** the imported event has type "Trénink" assigned

### Requirement: Events Can Be Filtered By Year

The events list filter bar SHALL include a year selector that restricts the list to a single calendar year. It offers the past ten years, the current year, the next two years and an explicit "no year" option. The selector is **not set by default** (it shows "no year") and the list is then not restricted by year.

#### Scenario: Year selector is not set by default

- **WHEN** a user opens the events list page without any explicit filter
- **THEN** the year selector shows "no year"
- **AND** the list is not restricted by year and uses only the default time-window selector value

#### Scenario: User clears the year filter

- **GIVEN** the year filter is set to "2024" and the time-window selector is "Vše" (disabled options "Budoucí" and "Proběhlé")
- **WHEN** the user changes the year selector to "no year"
- **THEN** the year-based date constraint is removed
- **AND** all three time-window options become enabled
- **AND** the time-window selector remains set to "Vše"

#### Scenario: Year filter persists in the URL

- **WHEN** the user has selected a year and a time window and reloads the page
- **THEN** the same year and time window remain in effect
- **AND** the list shows only events matching both filters

### Requirement: Year And Time Window Filters Combine

The year selector and the time-window selector (Budoucí / Proběhlé / Vše) SHALL combine with AND semantics and SHALL NOT modify each other, except that for a year other than the current one only "Vše" is available; a previously selected "Budoucí" or "Proběhlé" is then changed to "Vše" and stays so when the year changes back.

#### Scenario: User filters by current year and "Budoucí"

- **GIVEN** the current year is 2026
- **WHEN** a user selects "2026" in the year selector and "Budoucí" in the time-window selector
- **THEN** the list shows only events whose date is in 2026 AND is today or later
- **AND** all three time-window options remain enabled

#### Scenario: User filters by current year and "Proběhlé"

- **GIVEN** the current year is 2026
- **WHEN** a user selects "2026" in the year selector and "Proběhlé" in the time-window selector
- **THEN** the list shows only events whose date is in 2026 AND is before today
- **AND** all three time-window options remain enabled

#### Scenario: User selects a past year

- **GIVEN** the current year is 2026 and the time-window selector is set to "Budoucí"
- **WHEN** the user selects "2024" in the year selector
- **THEN** the list shows only events whose date is in 2024
- **AND** the time-window selector is coerced to "Vše"
- **AND** the "Budoucí" and "Proběhlé" options are disabled

#### Scenario: User selects a future year

- **GIVEN** the current year is 2026 and the time-window selector is set to "Proběhlé"
- **WHEN** the user selects "2027" in the year selector
- **THEN** the list shows only events whose date is in 2027
- **AND** the time-window selector is coerced to "Vše"
- **AND** the "Budoucí" and "Proběhlé" options are disabled

#### Scenario: User changes time-window selector while a year is selected

- **GIVEN** the current year is 2026, the year selector is set to "2026", and the time-window selector is "Vše"
- **WHEN** the user changes the time-window selector to "Budoucí"
- **THEN** the year selector remains set to "2026"
- **AND** the list shows only events whose date is in 2026 AND is today or later

#### Scenario: User switches from past year back to current year

- **GIVEN** the current year is 2026, the year selector is set to "2024", and the time-window selector is "Vše"
- **WHEN** the user changes the year selector to "2026"
- **THEN** the "Budoucí" and "Proběhlé" options become enabled
- **AND** the time-window selector remains set to "Vše" until the user changes it

### Requirement: Event Coordinator Label Reads as "Vedoucí"

In every part of the user interface that exposes the event coordinators (table column header, filter label, detail section heading, form field label), the label SHALL read "Vedoucí" (or "Vedoucí akce" where context demands the longer form), not "Koordinátor". This is a localization preference; the underlying data field name in the API and the domain remains unchanged.

#### Scenario: Events table header

- **WHEN** a user views the events list
- **THEN** the column that shows the event coordinators is headed "Vedoucí" (not "Koordinátor")

#### Scenario: Filter bar label

- **WHEN** a user opens the events list filter bar
- **THEN** the filter that targets coordinators is labelled "Vedoucí" (not "Koordinátor")

#### Scenario: Event detail section

- **WHEN** a user views an event detail
- **THEN** the section displaying the coordinator list reads "Vedoucí" (not "Koordinátor")

#### Scenario: Event create / update form field

- **WHEN** an event manager opens the create or update form for an event
- **THEN** the field for assigning coordinators is labelled "Vedoucí" (not "Koordinátor")

### Requirement: Event Ranking (Series)

An event SHALL carry a ranking attribute that identifies which competition series or ranking level the event belongs to (e.g. Regional Ranking, Ranking B, Czech Cup, Czech Championship). The ranking is a single value independent of the event type. The ranking SHALL be displayed by its short label and full Czech name on the event detail. An event MAY have no ranking (for example, manually created training events), in which case ranking is simply absent.

#### Scenario: Event detail shows the ranking

- **WHEN** a user views the detail of an event that has a ranking
- **THEN** the event detail shows the ranking with its short label and full name

#### Scenario: Event detail shows no ranking when absent

- **WHEN** a user views the detail of an event that has no ranking
- **THEN** the event detail shows no ranking value

### Requirement: Event Base Entry Fee

An event SHALL carry a base entry fee expressed as a monetary amount with its currency (typically Czech crowns). The base entry fee represents the entry fee of the event's main adult category and is used as the reference price for member contribution calculations. An event MAY have no base entry fee (for example, manually created events or events for which no fee is available), in which case the base entry fee is simply absent.

#### Scenario: Event detail shows the base entry fee

- **WHEN** a user views the detail of an event that has a base entry fee
- **THEN** the event detail shows the base entry fee amount together with its currency

#### Scenario: Event detail shows no fee when absent

- **WHEN** a user views the detail of an event that has no base entry fee
- **THEN** the event detail shows no base entry fee value

### Requirement: ORIS Import Includes Ranking And Base Entry Fee

The system SHALL import an event's ranking and base entry fee from ORIS, both when importing an event for the first time and when synchronizing an already imported event. The ranking is taken from the event's ranking level in ORIS. The base entry fee amount is derived as the highest entry fee among all of the event's categories in ORIS, which corresponds to the main adult category fee and disregards discounted or zero-fee category variants; its currency is taken from the event's currency in ORIS. When ORIS provides no ranking or no usable category fee, the corresponding attribute is left absent on the imported event.

#### Scenario: Import event with a ranking from ORIS

- **WHEN** an event manager imports an event from ORIS that has a ranking level
- **THEN** the imported event has the ranking set from the ORIS ranking level, including its short label and full name

#### Scenario: Import event with category fees from ORIS

- **WHEN** an event manager imports an event from ORIS whose categories have different entry fees
- **THEN** the imported event has the base entry fee amount set to the highest category fee
- **AND** the base entry fee currency set to the event's currency from ORIS

#### Scenario: Import event without a ranking from ORIS

- **WHEN** an event manager imports an event from ORIS that has no ranking level
- **THEN** the imported event has no ranking set

#### Scenario: Import event without usable category fees from ORIS

- **WHEN** an event manager imports an event from ORIS that has no category with a usable entry fee
- **THEN** the imported event has no base entry fee set

#### Scenario: Synchronizing refreshes ranking and fee from ORIS

- **WHEN** an event manager synchronizes an already imported event from ORIS
- **THEN** the event's ranking and base entry fee are updated to the current values from ORIS

### Requirement: Manual Editing Of Ranking And Base Entry Fee

An event manager SHALL be able to set or change an event's base entry fee manually when editing, and its ranking by choosing from the levels ORIS lists, for events imported from ORIS and for those that were not. A change of a value owned by ORIS pauses synchronisation of the event as described in "A Manager's Edit To An ORIS Field Is Never Silently Overwritten".

#### Scenario: Manager sets ranking and fee on a manually created event

- **GIVEN** ORIS is connected
- **WHEN** an event manager edits a manually created event and sets its ranking and base entry fee
- **THEN** the event detail shows the entered ranking and base entry fee

#### Scenario: Manager corrects an imported event's fee

- **WHEN** an event manager edits an imported event and changes its base entry fee
- **THEN** the event detail shows the corrected base entry fee

### Requirement: Event List Rows Expose Shared-Offer Flags

The event list representation (used by the events table rows and the dashboard closing-deadlines widget rows) SHALL include, for each event, its transport mode and whether the shared accommodation offer is turned on, so that a registration form opened from a list row can show each shared-service choice exactly when the event offers it (per the event-registrations specification).

#### Scenario: Event list rows carry the shared-offer flags

- **GIVEN** an event in the "Společná" transport mode with the shared accommodation offer off
- **WHEN** the events list is fetched
- **THEN** that event's list row shows the transport mode "Společná"
- **AND** the same row shows the shared accommodation offer as off

#### Scenario: Registration dialog opened from a list row shows choices per the offers

- **GIVEN** a list row (events table or dashboard closing-deadlines widget) of an event with the shared accommodation offer on and the transport mode "Bez dopravy"
- **WHEN** a member opens the registration dialog from that row
- **THEN** the dialog shows the shared accommodation tick box
- **AND** no shared transport tick box is shown

### Requirement: Coordinator Implicit Edit Authority

Any member listed in an event's coordinators collection SHALL have the same implicit authority over that event as a user with EVENTS:MANAGE permission, limited to updating the event, publishing it, cancelling it and viewing its registrations — including seeing the event while it is a DRAFT. Changing the coordinators, ORIS import and synchronisation stay with EVENTS:MANAGE. This authority is event-scoped: it does not extend to other events.

#### Scenario: Coordinator sees edit action on their event

- **WHEN** a member who is a coordinator of an event views that event's detail page
- **THEN** the edit action is available even without EVENTS:MANAGE permission

#### Scenario: Coordinator sees publish and cancel actions on their event

- **WHEN** a member who is a coordinator of a DRAFT event views that event's detail page
- **THEN** the publish and cancel actions are available even without EVENTS:MANAGE permission

#### Scenario: Coordinator does not get synchronisation actions

- **WHEN** a member without EVENTS:MANAGE permission who is a coordinator of an ORIS-imported event views that event
- **THEN** no synchronisation action is offered to them

#### Scenario: Coordinator of one event cannot edit another

- **WHEN** a member is a coordinator of event A but not event B
- **THEN** the edit, publish and cancel actions are NOT available on event B (unless the member also has EVENTS:MANAGE)

#### Scenario: ORIS import does not assign coordinators on initial import

- **WHEN** a new event is imported from ORIS for the first time
- **THEN** the coordinators collection is empty after import
- **AND** no coordinator is derived from ORIS organizer data

#### Scenario: ORIS sync does not overwrite coordinators

- **WHEN** an already-imported event is updated by syncing from ORIS
- **THEN** the coordinators collection is left unchanged

### Requirement: ORIS-Imported Events Are Kept In Step Automatically

The system SHALL keep an event imported from ORIS in step with ORIS from then on, without a manager having to ask for it. Changes published in ORIS SHALL reach the event on their own. The system SHALL stop keeping an event in step once it is finished or cancelled, and SHALL keep the record of its past synchronisations available.

#### Scenario: An event imported from ORIS starts being kept in step

- **WHEN** an event manager imports an event from ORIS
- **THEN** the event is from then on kept in step with its ORIS counterpart automatically
- **AND** the manager can still synchronise it on demand as before

#### Scenario: A change published in ORIS reaches the event

- **GIVEN** an ORIS-imported event that nobody has edited in Klabis
- **WHEN** the organiser changes the event in ORIS — for example moving the registration deadline
- **THEN** the event in Klabis is updated to match ORIS without anyone asking for it

#### Scenario: A finished event stops being kept in step

- **WHEN** an ORIS-imported event becomes finished or is cancelled
- **THEN** it is no longer synchronised with ORIS
- **AND** its last successful synchronisation remains visible

### Requirement: Imported ORIS Events Are Synchronized From The Moment They Are Imported

The system SHALL keep an event imported from ORIS synchronized with ORIS from the moment the import completes, without waiting for a scheduled synchronization run. The import itself SHALL appear in the event's synchronization history, recording the manager who performed it.

#### Scenario: Manager imports an event and sees it as synchronized

- **WHEN** event manager imports an event from ORIS
- **THEN** the event is created in DRAFT status with the values from ORIS
- **AND** the event immediately shows as being in step with ORIS, without a scheduled run having to happen first

#### Scenario: The import appears in the event's synchronization history

- **WHEN** event manager imports an event from ORIS
- **AND** the manager then opens that event's synchronization state
- **THEN** the history shows the synchronization that ran as part of the import, recording the manager who imported it

### Requirement: Re-Importing An ORIS Event Synchronizes It Instead Of Failing

The system SHALL NOT report an error when an event manager imports an ORIS event that is already present in Klabis. The system SHALL synchronize the existing event with ORIS instead and give the manager that event. A change the club made in Klabis to a field ORIS owns SHALL NOT be discarded by a repeated import; where the two sides now differ, the manager SHALL be asked to decide, exactly as for any other synchronization.

Where the event is already waiting for a manager's decision about a difference against ORIS, or has stopped after repeated failures, the system SHALL refuse the import and point the manager at the outstanding decision.

#### Scenario: Manager imports an ORIS event that is already in Klabis

- **WHEN** event manager imports an ORIS event that is already present in Klabis
- **THEN** no second event is created
- **AND** the existing event is synchronized with ORIS
- **AND** the manager is taken to the existing event

#### Scenario: A club's own change survives a repeated import

- **WHEN** someone in the club has changed a field on an imported event that ORIS also owns
- **AND** an event manager then imports that same ORIS event again
- **THEN** the club's change is not overwritten
- **AND** the event is shown as waiting for a manager's decision about the difference against ORIS

#### Scenario: Manager re-imports an event that is waiting for a decision

- **WHEN** event manager imports an ORIS event whose Klabis event is already waiting for a decision about a difference against ORIS
- **THEN** the import is refused
- **AND** the manager is pointed at the outstanding decision for that event

#### Scenario: Batch import counts an already-present event as imported

- **WHEN** event manager imports several ORIS events at once and one of them is already present in Klabis
- **THEN** that event is synchronized and reported as imported alongside the newly created ones
- **AND** the manager is not shown a failure for it

### Requirement: Re-Importing A Finished Or Cancelled ORIS Event Resumes Its Synchronization

An event that has finished or been cancelled stops being synchronized with ORIS. When an event manager deliberately imports that same ORIS event again, the system SHALL resume synchronizing it and SHALL take the current values from ORIS, rather than continuing from what the two sides last agreed on before synchronization stopped. Scheduled synchronization runs SHALL NOT resume such an event on their own.

#### Scenario: Manager re-imports a cancelled event

- **WHEN** event manager imports an ORIS event whose Klabis event was cancelled and is no longer synchronized
- **THEN** the event is synchronized with ORIS again and takes the current ORIS values
- **AND** it is included in scheduled synchronization runs from then on
- **AND** its earlier synchronization history remains visible

#### Scenario: A finished event is not resumed by a scheduled run

- **WHEN** an imported event has finished and scheduled synchronization runs
- **THEN** the finished event stays out of those runs

### Requirement: A Manager's Edit To An ORIS Field Is Never Silently Overwritten

ORIS does not accept changes to an event from Klabis, so an edit made in Klabis to a field that ORIS owns — the name, date, location, organiser, website, registration deadlines, ranking or base entry fee — SHALL NOT be sent to ORIS. The next synchronisation SHALL NOT discard such an edit. Instead the event SHALL stop being synchronised and SHALL ask the manager to decide, showing what differs from ORIS.

#### Scenario: A manager's edit survives the next synchronisation

- **GIVEN** an ORIS-imported event
- **WHEN** an event manager edits the event's name
- **AND** the event is synchronised with ORIS afterwards
- **THEN** the manager's name is kept
- **AND** the event is marked as needing a decision about the difference against ORIS

#### Scenario: The manager sees what differs from ORIS

- **WHEN** an event manager opens the synchronisation state of an event that needs a decision
- **THEN** they see the values held in Klabis and the values held in ORIS
- **AND** for each differing field they see whether it was changed in Klabis, in ORIS, or in both

#### Scenario: Synchronisation of that event pauses until the manager decides

- **GIVEN** an ORIS-imported event that needs a decision
- **WHEN** further synchronisation runs take place
- **THEN** the event is left untouched
- **AND** it continues to be reported as needing a decision

#### Scenario: The manager discards their edit and takes the ORIS values

- **GIVEN** an event that needs a decision, whose difference the manager has confirmed seeing
- **WHEN** the manager chooses to take the ORIS values
- **THEN** the event is updated to match ORIS
- **AND** the event is kept in step automatically again

#### Scenario: The manager keeps a deliberate difference from ORIS

- **GIVEN** an event that needs a decision, whose difference the manager has confirmed seeing
- **WHEN** the manager chooses to keep the difference — because the Klabis value is deliberately not the ORIS one
- **THEN** the event keeps its Klabis values and ORIS keeps its own
- **AND** the event is kept in step automatically again
- **AND** a later change in ORIS asks the manager to decide again instead of overwriting the value they kept

#### Scenario: Sending Klabis values to ORIS is never offered

- **WHEN** an event manager resolves a difference on an ORIS-imported event
- **THEN** sending the Klabis values to ORIS is not offered, because ORIS does not accept event changes from Klabis
- **AND** taking the ORIS values and keeping the difference remain available

#### Scenario: Editing fields ORIS does not own never causes a decision

- **GIVEN** an ORIS-imported event
- **WHEN** an event manager changes a category fee override, adds a category of their own, or sets the event type
- **AND** the event is synchronised with ORIS afterwards
- **THEN** those changes are kept
- **AND** no decision is asked of anyone, because ORIS does not own those fields

#### Scenario: The manager fixes the event in ORIS instead

- **GIVEN** an ORIS-imported event that needs a decision, which the manager organises themselves
- **WHEN** the manager corrects the event directly in ORIS so that both sides hold the same values
- **THEN** the event stops needing a decision on its own
- **AND** it is kept in step automatically again

### Requirement: An Event Stopped By Repeated Synchronisation Failures Can Be Restarted

When synchronising an event with ORIS keeps failing, the system SHALL stop attempting the event and SHALL let it wait for a manager, rather than failing silently every night. The system SHALL allow a manager to restart it once the cause is gone.

#### Scenario: A repeatedly failing event stops and says so

- **WHEN** synchronising an ORIS-imported event fails repeatedly
- **THEN** the event stops being synchronised
- **AND** its synchronisation state reports that it needs manual attention, with the reason of the most recent failure

#### Scenario: The manager restarts a stopped event

- **GIVEN** an ORIS-imported event stopped after repeated failures
- **WHEN** an event manager restarts its synchronisation
- **THEN** the event is synchronised again from the next run onwards

### Requirement: Synchronisation State Is Reachable From The Event

An ORIS-imported event SHALL expose its synchronisation state to users allowed to manage synchronisation: whether it is in step, failing, waiting for a decision or stopped, when it was last successfully synchronised, and what differs when a decision is needed. This state SHALL be reachable both from the events list and from the event detail page.

#### Scenario: The manager opens an event's synchronisation state from the detail page

- **WHEN** a user allowed to manage synchronisation views an ORIS-imported event's detail page
- **THEN** they can open its synchronisation state from there

#### Scenario: The manager opens an event's synchronisation state from the events list

- **WHEN** a user allowed to manage synchronisation views the events list
- **THEN** they can open an ORIS-imported event's synchronisation state directly from its row

#### Scenario: An event not imported from ORIS has no synchronisation state

- **WHEN** a user views an event that was created manually in Klabis
- **THEN** no synchronisation state is offered for it, neither in the list nor on the detail page

### Requirement: Shared Transport And Shared Accommodation Options On An Event

A manager or event coordinator SHALL be able to choose, per event, a transport mode — "Bez dopravy", "Společná" (club bus), "Sdílená" (private cars) or "Kombinovaná" (club bus and private cars) — and turn on or off an offer of shared accommodation. The transport mode and the accommodation offer are independent. The default is "Bez dopravy" and no accommodation offer. They can be changed while the event is in DRAFT or ACTIVE status, and cannot be changed once the event is FINISHED or CANCELLED.

Switching to "Bez dopravy" or turning the accommodation offer off is always allowed, even when members have already asked to use it. Those member choices are kept but stop being shown anywhere; choosing a mode with transport again or turning the offer back on makes them visible again.

#### Scenario: Manager turns on shared transport when creating an event

- **WHEN** a user with EVENTS:MANAGE permission creates an event and chooses the transport mode "Společná"
- **THEN** the event is created with the transport mode "Společná"
- **AND** the shared accommodation offer stays off unless also ticked

#### Scenario: Manager chooses a mode with private cars

- **WHEN** a manager creates an event and chooses the transport mode "Sdílená" or "Kombinovaná"
- **THEN** the event is created with that mode
- **AND** members can offer cars on the event's "Doprava" tab

#### Scenario: Event is created with both offers off by default

- **WHEN** a user with EVENTS:MANAGE permission creates an event without touching the transport mode or shared accommodation fields
- **THEN** the event is created with the transport mode "Bez dopravy" and the shared accommodation offer off

#### Scenario: Manager turns on shared accommodation on an existing event

- **GIVEN** an ACTIVE event with the shared accommodation offer off
- **WHEN** a user with EVENTS:MANAGE permission edits the event and ticks "Nabídnout společné ubytování"
- **THEN** the event is updated with the shared accommodation offer turned on

#### Scenario: Coordinator changes the offers without EVENTS:MANAGE

- **GIVEN** a DRAFT or ACTIVE event that lists the current user as a coordinator
- **WHEN** the coordinator edits the event and changes the transport mode or the shared accommodation offer
- **THEN** the event is updated with the new setting
- **AND** no EVENTS:MANAGE permission is required

#### Scenario: Inline edit on the event detail page includes the two offers

- **WHEN** a manager or coordinator edits an event inline on the detail page
- **THEN** the form shows a transport mode choice and a "Nabídnout společné ubytování" tick box reflecting the current settings

#### Scenario: Switching to "Bez dopravy" after members asked for transport

- **GIVEN** an ACTIVE event in the "Společná" mode with several members who asked for transport
- **WHEN** a manager or coordinator changes the transport mode to "Bez dopravy"
- **THEN** the event is updated
- **AND** no error is shown
- **AND** the transport choices made by those members are retained but no longer shown

#### Scenario: Switching back to "Společná" restores earlier transport choices

- **GIVEN** an event whose transport mode was changed to "Bez dopravy" after members had asked for transport
- **WHEN** a manager or coordinator changes the mode back to "Společná"
- **THEN** the earlier transport choices are shown again, together with the seat status of each of them

#### Scenario: Turning off an offer that members have already chosen

- **GIVEN** an ACTIVE event with the shared accommodation offer on and several members who asked to use shared accommodation
- **WHEN** a manager or coordinator turns the shared accommodation offer off
- **THEN** the event is updated with the offer off
- **AND** no error is shown
- **AND** the accommodation choices made by those members are retained but no longer shown

#### Scenario: Turning an offer back on restores earlier choices

- **GIVEN** an event where the shared accommodation offer was turned off after members had chosen it
- **WHEN** a manager or coordinator turns the shared accommodation offer back on
- **THEN** the earlier accommodation choices are shown again in the "Společné služby" block and on the tab "Ubytování"

#### Scenario: Offers cannot be changed on a finished or cancelled event

- **WHEN** a user attempts to change the transport mode or the shared accommodation offer on a FINISHED or CANCELLED event
- **THEN** the system shows an error that the event can no longer be modified

### Requirement: Bus Capacity And Substitutes On An Event

For an event whose transport mode includes the club bus (currently "Společná"), a manager or event coordinator SHALL be able to set an optional capacity (number of seats, a whole number of at least 1) and an optional number of substitutes (a whole number of at least 0, only together with a capacity). An empty value means no limit. Both can be changed while the event is DRAFT or ACTIVE and are kept, only hidden, when the mode changes to one without the bus.

#### Scenario: Manager sets bus capacity and substitutes

- **WHEN** a manager creates an event, chooses the "Společná" mode, enters capacity 15 and 3 substitutes
- **THEN** the event is created with 15 seats and 3 substitutes

#### Scenario: Capacity and substitutes are left empty

- **WHEN** a manager chooses the "Společná" mode and leaves capacity and substitutes empty
- **THEN** the event has no limit on the number of members who can use the shared transport

#### Scenario: Capacity fields are hidden without a bus

- **WHEN** a manager or coordinator edits an event whose transport mode is "Bez dopravy"
- **THEN** the form shows no capacity and no substitutes field

#### Scenario: Coordinator raises the capacity of an active event

- **GIVEN** an ACTIVE event in the "Společná" mode with capacity 2 and 1 substitute where members A, B, C asked for transport in this order
- **WHEN** the event coordinator changes the capacity to 3
- **THEN** A, B and C have a seat

#### Scenario: Capacity lower than the number of members who already have a seat

- **GIVEN** an ACTIVE event with capacity 15 and 3 substitutes where 15 members have a seat
- **WHEN** a manager lowers the capacity to 10
- **THEN** the event is updated without an error
- **AND** the 10 members who asked first keep their seat, the next 3 are "náhradník" and the last 2 see "již není kapacita pro dopravu"

#### Scenario: Capacity is kept when the mode changes

- **GIVEN** an event in the "Společná" mode with capacity 15 and 3 substitutes
- **WHEN** a manager changes the mode to "Bez dopravy" and later back to "Společná"
- **THEN** the event again has capacity 15 and 3 substitutes
- **AND** the members who asked for transport have the same seat status as before

#### Scenario: Invalid capacity is rejected

- **WHEN** a manager enters capacity 0, a negative number or a fractional number
- **THEN** the event is not saved and the form shows a validation error

#### Scenario: Invalid number of substitutes is rejected

- **WHEN** a manager enters a negative number or a fractional number of substitutes
- **THEN** the event is not saved and the form shows a validation error

#### Scenario: Substitutes without a capacity are rejected

- **WHEN** a manager enters 3 substitutes and leaves the capacity empty
- **THEN** the form shows an error that substitutes can only be set together with a capacity

#### Scenario: Capacity cannot be changed on a finished or cancelled event

- **WHEN** a user attempts to change the capacity or the number of substitutes of a FINISHED or CANCELLED event
- **THEN** the system shows an error that the event can no longer be modified

### Requirement: SI Policy Of An Event

A manager or event coordinator SHALL be able to set, per event, how the event uses SI cards: "Nepoužívá se", "Volitelný" or "Povinný", and whether participants may rent an SI card from the organiser. When creating an event in Klabis, the manager MUST choose the SI usage in the event form; the rental option is unticked by default. An event imported from ORIS requires an SI card and allows rental. The policy is not synchronised with ORIS. The policy can be changed while the event is DRAFT or ACTIVE, even when members are already registered; SI card numbers already recorded on registrations are kept.

#### Scenario: Manager chooses the SI usage when creating an event

- **WHEN** a user with EVENTS:MANAGE permission opens the form to create an event
- **THEN** the form shows the SI usage choice "Nepoužívá se" / "Volitelný" / "Povinný" with nothing preselected
- **AND** the "Půjčení čipu povoleno" tick box is unticked

#### Scenario: Event cannot be created without choosing the SI usage

- **WHEN** a manager submits the create event form without choosing the SI usage
- **THEN** the form shows an error that the SI usage must be chosen
- **AND** the event is not created

#### Scenario: Event imported from ORIS requires an SI card and allows rental

- **WHEN** an event is imported from ORIS
- **THEN** the event requires an SI card on registration
- **AND** SI card rental is allowed

#### Scenario: Synchronisation with ORIS does not change the SI policy

- **GIVEN** an ORIS-imported event whose SI policy the manager changed to "Volitelný"
- **WHEN** the event is synchronised with ORIS afterwards
- **THEN** the event keeps the SI policy "Volitelný"
- **AND** no decision about a difference against ORIS is asked of anyone

#### Scenario: Manager sets an event that does not use SI

- **WHEN** a manager creates or edits an event and chooses "Nepoužívá se" for SI cards
- **THEN** the event is saved with SI cards not used
- **AND** the "Půjčení čipu povoleno" tick box is not offered

#### Scenario: Manager allows SI card rental

- **WHEN** a manager edits an event that uses SI cards and ticks "Půjčení čipu povoleno"
- **THEN** the event is saved with SI card rental allowed

#### Scenario: Coordinator changes the SI policy

- **GIVEN** a DRAFT or ACTIVE event that lists the current user as a coordinator
- **WHEN** the coordinator edits the event and changes the SI usage or the rental option
- **THEN** the event is updated with the new SI policy
- **AND** no EVENTS:MANAGE permission is required

#### Scenario: Inline edit on the event detail page includes the SI policy

- **WHEN** a manager or coordinator edits an event inline on the detail page
- **THEN** the form shows the SI usage choice and the "Půjčení čipu povoleno" tick box reflecting the current settings

#### Scenario: Changing the policy keeps recorded SI card numbers

- **GIVEN** an ACTIVE event requiring SI cards with members already registered with their SI card numbers
- **WHEN** a manager changes the SI usage to "Nepoužívá se"
- **THEN** the event is updated without an error
- **AND** the SI card numbers already recorded on the registrations are retained

#### Scenario: SI policy cannot be changed on a finished or cancelled event

- **WHEN** a user attempts to change the SI policy of a FINISHED or CANCELLED event
- **THEN** the system shows an error that the event can no longer be modified

#### Scenario: Event detail shows the SI policy

- **WHEN** a manager or coordinator clicks "Upravit" on the event detail page
- **THEN** the edit form shows the SI usage and whether SI card rental is allowed
- **AND** outside the edit form the event detail page shows neither of them

### Requirement: Events List Offers Editing Own Registration

The events list SHALL offer an "Upravit přihlášku" action on the row of an event the current user is registered for, whenever editing that registration is allowed. The action opens the registration edit dialog. It is not shown on rows of events the user is not registered for, nor where editing is not allowed.

#### Scenario: Registered member edits their registration from the events list

- **GIVEN** a member is registered for an active event with an open registration window
- **WHEN** the member views the events list
- **THEN** the row of that event shows an "Upravit přihlášku" action next to the unregister action
- **AND** choosing it opens the edit dialog of the member's registration

#### Scenario: Row without registration has no edit action

- **GIVEN** a member is not registered for an event
- **WHEN** the member views the events list
- **THEN** the row of that event shows the register action and no "Upravit přihlášku" action

#### Scenario: Edit action is hidden when editing is not allowed

- **GIVEN** a member is registered for an event whose registration deadline has passed
- **WHEN** the member views the events list
- **THEN** the row of that event shows no "Upravit přihlášku" action

### Requirement: Information For Members On An Event

An event SHALL carry an optional free text "Informace pro členy" in which the event leader tells club members practical details, such as when and where they meet. The text is plain multi-line text; its line breaks are preserved when it is shown. Whoever may edit the event (a user with EVENTS:MANAGE or a coordinator of that event) SHALL be able to set, change and clear it.

#### Scenario: Manager adds information for members when creating an event

- **WHEN** a user with EVENTS:MANAGE fills in "Informace pro členy" in the event creation form and submits
- **THEN** the event is created with that text

#### Scenario: Coordinator writes information for members

- **GIVEN** a member without EVENTS:MANAGE who is a coordinator of a DRAFT or ACTIVE event
- **WHEN** the coordinator edits the event, writes "Sraz v 7:30 u klubovny" into "Informace pro členy" and saves
- **THEN** the event detail page shows "Sraz v 7:30 u klubovny" under "Informace pro členy"

#### Scenario: Members read the information on the event detail

- **GIVEN** an ACTIVE event whose "Informace pro členy" spans several lines
- **WHEN** a club member opens the event detail page
- **THEN** they see the "Informace pro členy" text with its line breaks kept

#### Scenario: No information section when the text is empty

- **WHEN** a user views the detail page of an event without any "Informace pro členy"
- **THEN** no "Informace pro členy" section is shown

#### Scenario: Clearing the information removes it from the detail

- **GIVEN** an event with "Informace pro členy" set
- **WHEN** a user allowed to edit the event clears the text and saves
- **THEN** the event detail page no longer shows the "Informace pro členy" section

#### Scenario: Users who cannot edit the event cannot change the information

- **WHEN** a member without EVENTS:MANAGE who is not a coordinator of the event views it
- **THEN** they can read "Informace pro členy" but are offered no way to change it

#### Scenario: Information of a finished event cannot be changed

- **WHEN** a user attempts to change "Informace pro členy" of a FINISHED or CANCELLED event
- **THEN** the system shows an error that the event cannot be modified, as for any other event field

#### Scenario: Too long information is refused

- **WHEN** a user allowed to edit the event enters "Informace pro členy" longer than 2000 characters and saves
- **THEN** the form shows an error that the text is too long
- **AND** the previously saved text stays in force

### Requirement: ORIS Synchronisation Leaves Information For Members Alone

"Informace pro členy" SHALL belong to Klabis only. Importing or synchronising an event from ORIS SHALL NOT set, change or clear it, and a change to it SHALL NOT be treated as a difference against ORIS.

#### Scenario: Synchronisation keeps the information

- **GIVEN** an ORIS-imported event with "Informace pro členy" written by its coordinator
- **WHEN** the event is synchronised with ORIS
- **THEN** the "Informace pro členy" text is unchanged

#### Scenario: Editing the information does not stop synchronisation

- **GIVEN** an ORIS-imported event that is kept in step with ORIS
- **WHEN** its coordinator changes "Informace pro členy" and saves
- **THEN** the event keeps being synchronised
- **AND** it is not marked as needing a decision about a difference against ORIS

### Requirement: Event Tags

The event detail page SHALL list the tags attached to the event in a "Štítky" row, sorted by name. The row is not shown when the event has no tags. Tags stay visible on finished and cancelled events.

#### Scenario: Event detail lists the tags

- **GIVEN** an active event is tagged with "Žáci" and "Dorost"
- **WHEN** any member opens the event detail page
- **THEN** the event information section shows the row "Štítky" with "Dorost" and "Žáci"

#### Scenario: Event without tags shows no tag row

- **WHEN** a member opens the detail page of an event without tags
- **THEN** no "Štítky" row is shown

#### Scenario: Finished event keeps showing its tags

- **GIVEN** an event tagged with "Dorost" has finished
- **WHEN** a member opens its detail page
- **THEN** the "Štítky" row shows "Dorost"

### Requirement: Edit Event Tags

The event detail page of an active event SHALL offer the action "Upravit štítky" to users who may attach at least one tag to events (see "Who Attaches Tags" in `tags`). The dialog shows the tags the user may attach as checkboxes, with the tags already attached checked. Tags can be changed only while the event is active.

#### Scenario: Trainer tags an event for their group

- **GIVEN** a member is a trainer of the training group "Dorost" and holds no other permission
- **WHEN** the trainer opens the detail page of an active event, clicks "Upravit štítky", checks "Dorost" and saves
- **THEN** the "Štítky" row of the event lists "Dorost"

#### Scenario: Trainer removes the tag of their group

- **GIVEN** an active event is tagged with "Dorost"
- **WHEN** a trainer of "Dorost" opens "Upravit štítky", unchecks "Dorost" and saves
- **THEN** the event no longer lists "Dorost"

#### Scenario: Dialog shows the attached tags checked

- **GIVEN** an active event is tagged with "Dorost"
- **WHEN** a trainer of "Dorost" and "Žáci" opens "Upravit štítky"
- **THEN** "Dorost" is checked and "Žáci" is unchecked

#### Scenario: Tags cannot be changed on an event that is not active

- **WHEN** a trainer opens the detail page of a draft, finished or cancelled event
- **THEN** the "Upravit štítky" action is not offered

### Requirement: ORIS Leaves Event Tags Alone

Importing an event from ORIS and synchronising an imported event SHALL neither attach nor remove tags. No event is tagged automatically.

#### Scenario: Synchronisation keeps the tags of an imported event

- **GIVEN** an event imported from ORIS is tagged with "Dorost"
- **WHEN** the event is synchronised from ORIS
- **THEN** the event is still tagged with "Dorost"

#### Scenario: Imported event starts without tags

- **WHEN** a manager imports an event from ORIS
- **THEN** the new event has no tags

### Requirement: Filter Events By Recommended Audience

The events list filter bar SHALL include a filter labelled "Doporučeno pro" offering every tag that can be attached to events (the same tags the event detail shows as "Štítky"), with at most one tag selected at a time. When a tag is selected, the list SHALL show only events with that tag. The filter combines with the other filters.

#### Scenario: Member filters events by recommended audience

- **GIVEN** the events list contains 2 events tagged with "Dorost" and 5 events without that tag
- **WHEN** a member selects "Dorost" in the "Doporučeno pro" filter
- **THEN** the list shows only the 2 events tagged with "Dorost"

#### Scenario: Selecting another tag replaces the selection

- **GIVEN** the member has selected "Dorost" in the "Doporučeno pro" filter
- **WHEN** the member selects "Žáci"
- **THEN** the list shows only events tagged with "Žáci"

#### Scenario: Member clears the recommended audience filter

- **GIVEN** the member has selected a tag in the "Doporučeno pro" filter
- **WHEN** the member clears the filter
- **THEN** the list shows events regardless of their tags again

### Requirement: Bus Capacity In The "Kombinovaná" Mode

The "Kombinovaná" transport mode SHALL include the club bus, so the optional bus capacity and number of substitutes are available in it under the same rules as in the "Společná" mode. The "Sdílená" mode has no bus and hides the capacity fields; a capacity set earlier is kept and applies again when a mode with the bus is chosen.

#### Scenario: Manager sets bus capacity in the "Kombinovaná" mode

- **WHEN** a manager creates an event, chooses the "Kombinovaná" mode and enters capacity 15 and 3 substitutes
- **THEN** the event is created with 15 bus seats and 3 substitutes

#### Scenario: No capacity fields in the "Sdílená" mode

- **WHEN** a manager edits an event whose transport mode is "Sdílená"
- **THEN** the form shows no capacity and no substitutes field

#### Scenario: Capacity is kept when switching through the "Sdílená" mode

- **GIVEN** an event in the "Kombinovaná" mode with capacity 15 and 3 substitutes
- **WHEN** a manager changes the mode to "Sdílená" and later to "Kombinovaná"
- **THEN** the event again has capacity 15 and 3 substitutes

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

### Requirement: Event Detail Page Layout

The event detail page SHALL show, under the header, an overview without tabs: "Informace o akci", "Uzávěrky přihlášek" and "Společné služby"; below it the tabs described in "Event Page Tabs". The header keeps the event name and status and the actions on the event as a whole: "Upravit", "Zrušit akci", "Upravit štítky", "Publikovat", "Přihlásit se" and "Prezenčka". Actions belonging to one tab are placed on that tab.

#### Scenario: Member opens the detail of an active event

- **GIVEN** an ACTIVE event with registrations, the transport mode "Společná" and the shared accommodation offer on
- **WHEN** a member opens the event detail page
- **THEN** the page shows the information about the event and the registration deadlines on top
- **AND** below them the tabs "Přihlášky", "Doprava" and "Ubytování"

#### Scenario: Header keeps the actions on the whole event

- **GIVEN** an ACTIVE event coordinated by the current user, with the transport and accommodation offers on
- **WHEN** the coordinator opens the event detail page
- **THEN** the header offers the event actions such as "Upravit", "Zrušit akci", "Upravit štítky" and "Prezenčka"
- **AND** the header does not offer "Správa přihlášek", "Seznam přihlášených", "Seznam na dopravu", "Seznam pro ubytování", "Načíst přihlášky z ORIS" or "Upravit přihlášku"

#### Scenario: Unregistered member registers from the header

- **GIVEN** a member who is not registered for an ACTIVE event with open registrations
- **WHEN** the member opens the event detail page
- **THEN** the header offers "Přihlásit se"

### Requirement: Event Page Tabs

Under the overview the event page SHALL show a tab bar of the available tabs: "Přihlášky" (for everyone who can see the registrations, not for DRAFT events), "Doprava" (with transport) and "Ubytování" (with shared accommodation). "Přihlášky" is the default; the selected tab survives a reload. With a single tab no bar is shown. The bar is hidden during inline editing.

#### Scenario: Member opens the transport tab

- **GIVEN** an ACTIVE event in the "Sdílená" transport mode
- **WHEN** a member opens the event and selects the tab "Doprava"
- **THEN** the page shows the transport overview of the event
- **AND** the browser address reflects the selected tab

#### Scenario: Registrations tab is selected by default

- **GIVEN** an ACTIVE event in the "Společná" mode
- **WHEN** a member opens the event
- **THEN** the tab "Přihlášky" is selected and shows the registrations table

#### Scenario: Selected tab survives reload

- **GIVEN** a member has the tab "Doprava" of an event selected
- **WHEN** the member reloads the page
- **THEN** the tab "Doprava" is still selected

#### Scenario: No transport tab without transport

- **GIVEN** an ACTIVE event with the transport mode "Bez dopravy" and the shared accommodation offer on
- **WHEN** a member opens the event
- **THEN** the tab bar shows "Přihlášky" and "Ubytování"
- **AND** no tab "Doprava" is shown

#### Scenario: No tab bar with a single tab

- **GIVEN** an ACTIVE event with the transport mode "Bez dopravy" and the shared accommodation offer off
- **WHEN** a member opens the event
- **THEN** no tab bar is shown
- **AND** the registrations are shown directly under the overview

#### Scenario: No tabs on a draft event

- **GIVEN** a DRAFT event in the "Sdílená" mode
- **WHEN** the event's coordinator opens the event
- **THEN** the page shows the event detail without registrations and without tabs

### Requirement: Event Settings Are Shown Only In The Edit Form

The "Informace o akci" section of the event detail page SHALL NOT show the event settings: transport mode, bus capacity, number of bus substitutes, shared accommodation offer, accommodation capacity, number of accommodation substitutes, SI usage and SI card rental. These settings SHALL be shown and changed only in the event edit form.

#### Scenario: Member does not see the event settings on the detail page

- **GIVEN** an event in the "Společná" mode with bus capacity 15, 3 substitutes, the shared accommodation offer on and SI cards required with rental allowed
- **WHEN** a member opens the event detail page
- **THEN** "Informace o akci" shows neither the transport mode, the bus capacity nor the substitutes
- **AND** it shows neither the shared accommodation offer nor the accommodation capacity
- **AND** it shows neither the SI usage nor the SI card rental

#### Scenario: Manager sees the settings in the edit form

- **GIVEN** the same event
- **WHEN** a manager or the event coordinator clicks "Upravit" on the event detail page
- **THEN** the edit form shows the transport mode, bus capacity, substitutes, shared accommodation offer, accommodation capacity, SI usage and SI card rental with their current values

#### Scenario: Informational rows stay

- **WHEN** a member opens the detail page of an event with a date, place, organiser, website and categories
- **THEN** "Informace o akci" shows the date, place, organiser, website and categories

### Requirement: Shared Services Block On The Event Detail Page

On the detail page of an ACTIVE event, the event coordinator and users with the EVENTS:REGISTER_MEMBER authority SHALL see the block "Společné služby" with one status sentence per turned-on offer (any transport mode except "Bez dopravy", shared accommodation). Other members do not see the block. It is not shown for DRAFT, FINISHED or CANCELLED events, and no sentence is shown for an offer that is turned off.

#### Scenario: User with EVENTS:REGISTER_MEMBER sees the block

- **GIVEN** an ACTIVE event in the "Společná" mode with the shared accommodation offer on
- **WHEN** a user with the EVENTS:REGISTER_MEMBER authority opens the event detail page
- **THEN** the block "Společné služby" shows a transport sentence and an accommodation sentence

#### Scenario: Only turned-on offers appear

- **GIVEN** an ACTIVE event in the "Společná" mode with the shared accommodation offer off
- **WHEN** the event coordinator opens the event detail page
- **THEN** the block shows the transport sentence
- **AND** no accommodation sentence is shown

#### Scenario: Regular member does not see the block

- **GIVEN** an ACTIVE event with an offer turned on
- **WHEN** an authenticated member who is not the coordinator and has no EVENTS:REGISTER_MEMBER authority opens the event detail page
- **THEN** no "Společné služby" block is shown

#### Scenario: Block is not shown for a non-active event

- **GIVEN** a DRAFT event with an offer turned on
- **WHEN** the event coordinator opens the event detail page
- **THEN** no "Společné služby" block is shown

### Requirement: Shared Service Status Sentence

Each sentence SHALL tell how many interested members (registered, not excused, asked for the offer) have a place and how many physical places are missing (interested minus all places, never below zero). Members without a place while places are free are reported as "zatím neusazeno", never as missing. The forms are shown in the scenarios below; <služba> is "Doprava" or "Ubytování".

#### Scenario: Places are missing on the bus

- **GIVEN** an ACTIVE event in the "Společná" mode with bus capacity 2 where 3 members asked for transport
- **WHEN** the event coordinator opens the event detail page
- **THEN** the block shows "⚠ Doprava: zajištěno 2 z 3 zájemců, chybí 1 místo"

#### Scenario: Everybody has a bus seat

- **GIVEN** an ACTIVE event in the "Společná" mode with bus capacity 15 where 12 members asked for transport
- **WHEN** the event coordinator opens the event detail page
- **THEN** the block shows "✔ Doprava: zajištěni všichni (12 z 12 zájemců, volných míst 3)"

#### Scenario: Unlimited bus

- **GIVEN** an ACTIVE event in the "Společná" mode without capacity where 8 members asked for transport
- **WHEN** the event coordinator opens the event detail page
- **THEN** the block shows "✔ Doprava: zajištěno všech 8 zájemců (bez omezení)"

#### Scenario: Sentence is shown even when nobody is interested

- **GIVEN** an ACTIVE event in the "Společná" mode without capacity where no member asked for transport
- **WHEN** the event coordinator opens the event detail page
- **THEN** the block shows the transport sentence with 0 interested members

#### Scenario: Excused members are not counted

- **GIVEN** an ACTIVE event with both offers on where one member who asked for transport and accommodation is excused
- **WHEN** the event coordinator opens the event detail page
- **THEN** the excused member is counted neither in the transport sentence nor in the accommodation sentence

#### Scenario: Members not yet seated are not reported as missing places

- **GIVEN** an ACTIVE event in the "Sdílená" mode with two cars offering 3 and 2 seats, 4 passengers seated in them and 1 more member who wants transport but sits in no car
- **WHEN** the event coordinator opens the event detail page
- **THEN** the block shows "ℹ Doprava: zajištěno 4 z 5 zájemců, zatím neusazeno 1 (volných míst 1)"

#### Scenario: Accommodation with missing beds

- **GIVEN** an ACTIVE event with the shared accommodation offer on, accommodation capacity 4 and 5 members who asked for accommodation
- **WHEN** the event coordinator opens the event detail page
- **THEN** the block shows "⚠ Ubytování: zajištěno 4 z 5 zájemců, chybí 1 místo"

#### Scenario: Accommodation without a limit

- **GIVEN** an ACTIVE event with the shared accommodation offer on, no accommodation capacity and 5 members who asked for accommodation
- **WHEN** the event coordinator opens the event detail page
- **THEN** the block shows "✔ Ubytování: zajištěno všech 5 zájemců (bez omezení)"

### Requirement: Transport Places Count Bus And Car Seats

For the transport sentence, places SHALL be the bus capacity plus the seats offered in cars, and members with a place the members with a bus seat plus the passengers seated in cars. An unlimited bus gives every interested member a place. The numbers agree with the totals on the tab "Doprava".

#### Scenario: Car seats in the "Sdílená" mode

- **GIVEN** an ACTIVE event in the "Sdílená" mode with two cars offering 3 and 2 seats, 4 passengers seated in them and 2 more members who want transport but sit in no car
- **WHEN** the event coordinator opens the event detail page
- **THEN** the block shows "⚠ Doprava: zajištěno 4 z 6 zájemců, chybí 1 místo"
- **AND** the tab "Doprava" shows the same missing place

#### Scenario: Bus and car seats in the "Kombinovaná" mode

- **GIVEN** an ACTIVE event in the "Kombinovaná" mode with bus capacity 10, all bus seats taken, 2 bus substitutes waiting and one car offering 3 seats with 3 passengers
- **WHEN** the event coordinator opens the event detail page
- **THEN** the block shows "⚠ Doprava: zajištěno 13 z 15 zájemců, chybí 2 místa"

#### Scenario: "Kombinovaná" mode with an unlimited bus

- **GIVEN** an ACTIVE event in the "Kombinovaná" mode without a bus capacity where 8 members want transport and 3 of them sit in cars
- **WHEN** the event coordinator opens the event detail page
- **THEN** the block shows "✔ Doprava: zajištěno všech 8 zájemců (bez omezení)"

#### Scenario: "Sdílená" mode before any car is offered

- **GIVEN** an ACTIVE event in the "Sdílená" mode without cars where 3 members want transport
- **WHEN** the event coordinator opens the event detail page
- **THEN** the block shows "⚠ Doprava: zajištěno 0 z 3 zájemců, chybí 3 místa"

### Requirement: Event Fees Are Entered And Shown With Their Currency

The base entry fee of an event and the entry fee of an event category SHALL be edited in one field that shows the amount together with its currency, in any currency, and wherever such a fee is shown it SHALL be shown with its currency. Typing only a number keeps the currency of the field: CZK for an empty field, the existing currency otherwise. CZK is shown as "Kč".

#### Scenario: New fee defaults to CZK

- **WHEN** a manager types 250 into the empty base entry fee field and saves
- **THEN** the event shows the base entry fee 250 Kč

#### Scenario: Manager enters a fee in another currency

- **WHEN** a manager types "20 EUR" into the base entry fee field and saves
- **THEN** the event shows the base entry fee 20 EUR

#### Scenario: Changing the number keeps the currency

- **GIVEN** an event with the base entry fee 20 EUR
- **WHEN** a manager changes the number to 25 in the field and saves
- **THEN** the event shows the base entry fee 25 EUR

#### Scenario: Category fee shows its currency

- **GIVEN** a category with its own fee of 150 CZK
- **WHEN** a manager opens the event for editing
- **THEN** the category's fee field shows 150 Kč

#### Scenario: Negative fee is refused

- **WHEN** a manager types a negative amount into the fee field
- **THEN** the field shows a validation error
- **AND** the form is not saved

#### Scenario: Invalid amount shows an error

- **WHEN** a manager types an amount with an unknown currency code into the fee field
- **THEN** the field shows a validation error
- **AND** the form is not saved

### Requirement: Event List Visibility

The system SHALL show a paginated event list. DRAFT events are only visible to users with EVENTS:MANAGE permission and to the coordinators of that event. CANCELLED events are only visible to users with EVENTS:MANAGE permission and to members registered for that event — every other user does not see them in the list at all.

#### Scenario: Regular user does not see DRAFT events

- **WHEN** user without EVENTS:MANAGE permission views the event list
- **THEN** no DRAFT events are shown except those the user coordinates

#### Scenario: Coordinator sees their own DRAFT event in the list

- **WHEN** a member without EVENTS:MANAGE permission who is a coordinator of a DRAFT event views the event list
- **THEN** that DRAFT event is shown, subject to the other active filters
- **AND** DRAFT events the member does not coordinate are not shown

#### Scenario: Regular user does not see CANCELLED events

- **WHEN** user without EVENTS:MANAGE permission views the event list
- **AND** the user is not registered for a cancelled event
- **THEN** that cancelled event is not shown

#### Scenario: Registered member sees a cancelled event they are registered for

- **WHEN** a member without EVENTS:MANAGE permission views the event list
- **AND** an event the member is registered for has been cancelled
- **THEN** that cancelled event is shown in the list, subject to the other active filters

#### Scenario: Manager sees all events including DRAFT

- **WHEN** user with EVENTS:MANAGE permission views the event list
- **THEN** events in all statuses including DRAFT are shown

### Requirement: Event List Time Window

By default the event list SHALL show only upcoming events (events whose date is today or later). The user can switch the time window to past events or to all events.

#### Scenario: Default view shows only upcoming events

- **WHEN** a user opens the events list without any explicit time filter
- **THEN** only events whose event date is today or later are shown

#### Scenario: Today's events count as upcoming

- **WHEN** the events list is shown with the default upcoming view
- **AND** an event's event date is today
- **THEN** that event appears in the list

#### Scenario: User can switch to past events

- **WHEN** a user switches the time window to "Proběhlé"
- **THEN** only events whose event date is before today are shown

#### Scenario: User can show all events regardless of date

- **WHEN** a user switches the time window to "Vše"
- **THEN** events from any date are shown, limited only by other active filters

### Requirement: Event List Filters

The event list SHALL be filterable by the filters of the events list filter bar (see "Events Table Display"): fulltext (event name and location), time window, year, coordinator, recommended audience, event type and registered-by-me. Multiple filters combine with AND semantics.

#### Scenario: User can filter events by coordinator

- **WHEN** user picks a member in the "Vedoucí" filter of the events list filter bar
- **THEN** only events where that member appears anywhere in the coordinators collection are shown
- **AND** the filter respects the current time window and other active filters

#### Scenario: Clearing the coordinator filter shows events of all coordinators

- **WHEN** user clears the "Vedoucí" filter
- **THEN** the list is no longer restricted by coordinator

#### Scenario: User can search events by name

- **WHEN** a user types part of an event name into the search field
- **THEN** only events whose name contains the typed text are shown

#### Scenario: User can search events by location

- **WHEN** a user types part of a location name into the search field
- **THEN** only events whose location contains the typed text are shown

#### Scenario: Search is case-insensitive

- **WHEN** a user types "JIHLAVA" into the search field
- **AND** there is an event with location "Jihlava"
- **THEN** that event appears in the results

#### Scenario: Search ignores diacritics

- **WHEN** a user types "cernav" (without diacritics) into the search field
- **AND** there is an event with location "Černava"
- **THEN** that event appears in the results

#### Scenario: Multi-word search matches events containing all words

- **WHEN** a user types "podzim kolo" into the search field
- **AND** there is an event whose name or location contains both "podzim" and "kolo" in any order
- **THEN** that event appears in the results

#### Scenario: Multi-word search excludes events missing any word

- **WHEN** a user types "podzim kolo" into the search field
- **AND** there is an event whose name or location contains "podzim" but not "kolo"
- **THEN** that event does NOT appear in the results

#### Scenario: Member can filter to only events they are registered to

- **WHEN** a member with a member profile enables the "Moje přihlášky" filter
- **THEN** only events where that member has a registration are shown
- **AND** the filter respects the current time window and other active filters

#### Scenario: "Moje přihlášky" filter includes cancelled events with existing registration

- **WHEN** a member enables "Moje přihlášky" with time window "Vše"
- **AND** the member is registered to an event that has since been cancelled
- **THEN** that cancelled event appears in the results

#### Scenario: "Moje přihlášky" filter includes finished events with past registration

- **WHEN** a member enables "Moje přihlášky" with time window "Proběhlé"
- **AND** the member was registered to an event that has finished
- **THEN** that finished event appears in the results

#### Scenario: "Moje přihlášky" with no matching registrations returns empty list

- **WHEN** a member enables "Moje přihlášky"
- **AND** the member has no registrations matching the current filters
- **THEN** the list is empty

#### Scenario: User without a member profile sees no results when filtering by own registrations

- **WHEN** a user who has no member profile requests the events list filtered to their own registrations
- **THEN** the list is empty and no error is shown

#### Scenario: Filters combine with AND semantics

- **WHEN** a user combines multiple filters (e.g., fulltext "jihlava" + time window "Proběhlé" + "Moje přihlášky")
- **THEN** only events matching every active filter are shown

#### Scenario: Empty result shows a message

- **WHEN** the combination of active filters matches no events
- **THEN** the list displays a message indicating no events match the current filters

### Requirement: Changes Of One Event At The Same Moment Are Never Lost Silently

When two changes of one event are processed at the same moment, the system SHALL keep the one saved first, refuse the other one and tell its user that somebody else changed the data meanwhile. This applies to changes of the event itself, its registrations, excuses, presence, cars and seating. A change SHALL NOT be confirmed to the user and then disappear.

#### Scenario: Two members register at the same moment

- **GIVEN** an active event with open registrations
- **WHEN** the registrations of members A and B are processed at the same moment and A's is saved first
- **THEN** the registration list shows A
- **AND** B sees an error that somebody else changed the data meanwhile

#### Scenario: Member repeats the refused registration

- **GIVEN** a member's registration was refused because the event was changed at the same moment
- **WHEN** the member submits the registration again
- **THEN** the member is registered
- **AND** the registration saved earlier stays in the list

#### Scenario: Event saved at the same moment as a registration

- **WHEN** a manager saves an event at the same moment as a member's registration for it is saved first
- **THEN** the member stays registered
- **AND** the manager sees an error that somebody else changed the data meanwhile
- **AND** the values typed by the manager stay in the form

#### Scenario: Last free seat in a car taken by two passengers at once

- **GIVEN** a car with one free seat and members M and N who want transport
- **WHEN** M and N are seated in the car at the same moment
- **THEN** only one of them is shown in the car
- **AND** whoever seated the other one sees an error

#### Scenario: Other members register while an edit form is open

- **GIVEN** a user opened the edit form of an event or of a registration
- **AND** other members then registered for the event
- **WHEN** the user saves the form and no other change is processed at that moment
- **THEN** the change is saved
- **AND** the other members stay registered

#### Scenario: Several rows saved on the registration management page

- **GIVEN** a trainer changed the registrations of several members on "Správa přihlášek"
- **WHEN** the trainer clicks "Uložit" and nobody else changes the event at that moment
- **THEN** all the changes are saved

### Requirement: Outdated Event Edit Is Refused

When the values offered in the event edit form were changed after the form was opened, the system SHALL refuse to save it, keep the earlier change and tell the user that somebody else changed the data meanwhile. This applies to a change by another user and to values taken over from ORIS. Registrations, cars and other changes outside the edit form SHALL NOT cause the refusal.

#### Scenario: Two managers edit the same event

- **GIVEN** managers A and B opened the edit form of the same event
- **AND** A changed the location and saved
- **WHEN** B changes the name and saves
- **THEN** B sees an error that somebody else changed the data meanwhile
- **AND** the event has the location saved by A and the original name
- **AND** the values typed by B stay in the form

#### Scenario: Event changed by ORIS while the form is open

- **GIVEN** a manager opened the edit form of an event linked to ORIS
- **AND** the synchronisation then took over a new date from ORIS
- **WHEN** the manager saves the form
- **THEN** the manager sees an error that somebody else changed the data meanwhile
- **AND** the event keeps the date from ORIS

#### Scenario: Form opened again after the refusal

- **GIVEN** saving an event edit was refused because the event had changed
- **WHEN** the manager reloads the page, repeats the change and saves
- **THEN** the form showed the current values
- **AND** the event is updated
