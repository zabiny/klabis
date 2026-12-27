# Spec Delta

## ADDED Requirements

### Requirement: Back Link Leads To The Page The User Came From

A page with a back link SHALL lead the user to the page from which they opened it, in the state in which they left it, including filters, selected tab and displayed month. The link SHALL be named after that page: a list or overview by its title, a detail page by the name of the displayed record.

#### Scenario: Member returns from an event to the calendar

- **GIVEN** a member displays March 2027 in the calendar
- **WHEN** the member opens the event "Jarní závod" from the calendar
- **THEN** the event page shows the back link "← Kalendář"
- **AND** clicking it shows the calendar with March 2027

#### Scenario: Administrator returns to a filtered member list

- **GIVEN** an administrator filtered the member list by the text "novák"
- **WHEN** the administrator opens a member from the list and clicks the back link "← Členové"
- **THEN** the member list is shown filtered by "novák"

#### Scenario: Back link is named after a record

- **WHEN** an administrator opens a member from the detail of the legal guardian group "Novák a Svobodová"
- **THEN** the member page shows the back link "← Novák a Svobodová"
- **AND** clicking it shows the detail of that group

#### Scenario: Switching a tab does not change the back link

- **GIVEN** a user opened an event from the calendar
- **WHEN** the user switches to another tab of the event page
- **THEN** the back link is still "← Kalendář"

#### Scenario: Page that could not be displayed is not offered

- **GIVEN** a user followed a link from the calendar to a page that ended with an error message
- **WHEN** the user continues from there to an event
- **THEN** the event page shows the back link "← Kalendář"

### Requirement: Returning Does Not Change Where The Back Link Leads

A page the user returned to, by the back link or by the browser's back button, SHALL keep the back link it had before the user left it. Returning SHALL NOT count as coming from the page the user has just left.

#### Scenario: User returns step by step

- **GIVEN** a user opened the event "Jarní závod" from the calendar and from the event opened the member Jan Novák
- **WHEN** the user clicks the back link "← Jarní závod" on the member page
- **THEN** the event page shows the back link "← Kalendář", not "← Jan Novák"

#### Scenario: User returns by the browser's back button

- **GIVEN** a user opened the event "Jarní závod" from the calendar and from the event opened the member Jan Novák
- **WHEN** the user uses the back button of the browser
- **THEN** the event page shows the back link "← Kalendář"

### Requirement: Main Menu Starts A New Path

Opening a page from the main menu, or the user's own profile by clicking their name in the page header, SHALL forget where the user came from. The opened page SHALL NOT offer a way back to the page the user left; if it has a back link, the link leads to its parent page.

#### Scenario: Event list opened from the main menu

- **GIVEN** a member displays the calendar
- **WHEN** the member clicks "Akce" in the main menu
- **THEN** the event list shows no back link to the calendar

#### Scenario: Path before the main menu is forgotten

- **GIVEN** a member opened the event "Jarní závod" from the calendar
- **WHEN** the member clicks "Akce" in the main menu and opens an event from the list
- **THEN** the event page shows the back link "← Akce"
- **AND** after clicking it the event list shows no back link

#### Scenario: Own profile opened from the page header

- **GIVEN** a member displays the calendar
- **WHEN** the member clicks their name in the page header
- **THEN** their member detail shows the back link "← Členové", not "← Kalendář"

### Requirement: Back Link Without A Known Origin Leads To The Parent Page

When it is not known where the user came from, for example after opening a link from an e-mail, opening a page in a new tab or reloading it, the back link SHALL lead to the parent page and be named after it. The parent is the list the record belongs to; for lists of an event it is the event, for a membership fee group its membership fee type, for a member's fee history that member.

#### Scenario: Event opened from an e-mail

- **WHEN** a member opens an event through a link in an e-mail
- **THEN** the event page shows the back link "← Akce"
- **AND** clicking it shows the event list

#### Scenario: Membership fee group opened directly

- **WHEN** a membership administrator opens a membership fee group in a new tab
- **THEN** the back link leads to the membership fee type the group was published from

#### Scenario: Transport list opened directly

- **WHEN** an event manager opens the transport list of an event in a new tab
- **THEN** the back link leads to the detail of that event
