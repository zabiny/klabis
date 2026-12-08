# Member Permissions Dialog Specification

## Purpose

Covers the permissions management modal dialog accessible from the member detail page. Allows authorized users to view and modify member permissions through toggle switches.

## Requirements

### Requirement: Open Permissions Dialog from Member Detail

The system SHALL allow users with MEMBERS:PERMISSIONS authority to manage member permissions via a modal dialog accessible from the member detail page.

#### Scenario: Permissions button shown when permissions link is available

- **WHEN** user with MEMBERS:PERMISSIONS authority views a member detail page
- **AND** the member response includes a permissions link
- **THEN** the "Správa oprávnění" button is displayed in the page header

#### Scenario: Permissions button not shown without the permissions link

- **WHEN** user views a member detail page
- **AND** the member response does not include a permissions link
- **THEN** the "Správa oprávnění" button is not displayed

### Requirement: Display Current Permissions in Dialog

The system SHALL load and display the user's current permissions when the dialog opens. The dialog SHALL include all available authorities, including `GROUPS:TRAINING`, `EVENTS:REGISTER_MEMBER` and `TAGS:ASSIGN`.

#### Scenario: Dialog shows current permissions as toggles

- **WHEN** user opens the permissions dialog
- **THEN** the dialog displays all available authorities as toggle switches
- **AND** authorities currently assigned to the user are shown as enabled
- **AND** authorities not assigned are shown as disabled
- **AND** each authority is displayed with a Czech label and description

#### Scenario: Dialog shows GROUPS:TRAINING permission toggle

- **WHEN** user opens the permissions dialog
- **THEN** the dialog displays a toggle for `GROUPS:TRAINING` with the label "Správa tréninkových skupin"
- **AND** the toggle reflects whether the member currently has `GROUPS:TRAINING` assigned

#### Scenario: Dialog shows EVENTS:REGISTRATIONS permission toggle

- **WHEN** user opens the permissions dialog
- **THEN** the dialog displays a toggle for `EVENTS:REGISTER_MEMBER` with a Czech label and description explaining it covers managing other members' event registrations
- **AND** the toggle reflects whether the member currently has `EVENTS:REGISTER_MEMBER` assigned

#### Scenario: Dialog shows TAGS:ASSIGN permission toggle

- **WHEN** user opens the permissions dialog
- **THEN** the dialog displays a toggle for `TAGS:ASSIGN` with the label "Přiřazování štítků" and a description explaining that it allows attaching every tag to events and calendar items
- **AND** the toggle reflects whether the member currently has `TAGS:ASSIGN` assigned over all tags
- **AND** a trainer's TAGS:ASSIGN over the tag of their own group is not shown as enabled

#### Scenario: Dialog shows loading state while fetching permissions

- **WHEN** dialog opens and permissions are being fetched
- **THEN** a loading indicator is shown
- **AND** the "Uložit oprávnění" button is disabled until data is loaded

### Requirement: Save Updated Permissions

The system SHALL allow user to modify toggles and save the updated permission set.

#### Scenario: Permissions saved successfully

- **WHEN** user changes toggle states in the dialog and clicks "Uložit oprávnění"
- **THEN** the updated permission set is saved
- **AND** the dialog closes
- **AND** a success notification "Oprávnění uložena" is shown

#### Scenario: Save fails because last admin would be locked out

- **WHEN** user attempts to remove MEMBERS:PERMISSIONS from the last admin
- **AND** clicks "Uložit oprávnění"
- **THEN** the dialog remains open
- **AND** an error message is shown inside the dialog explaining the operation is not allowed

#### Scenario: Save fails with unexpected error

- **WHEN** saving permissions fails with an unexpected error
- **THEN** the dialog remains open
- **AND** an error message is shown inside the dialog

#### Scenario: Cancel dialog without saving

- **WHEN** user clicks "Zrušit" in the dialog
- **THEN** the dialog closes without saving any changes

### Requirement: Permission Changes Take Effect Immediately

The system SHALL apply permissions saved in the permissions dialog to the affected user from their next action on, without requiring them to log in again. The dialog SHALL offer only permissions that can be granted over everything; permissions that arise only from relationships SHALL NOT be shown in the dialog.

#### Scenario: Granted permission is available without re-login

- **GIVEN** a member is logged in and does not hold "Správa tréninkových skupin"
- **WHEN** an administrator enables "Správa tréninkových skupin" for the member and saves
- **AND** the member reloads the page
- **THEN** the training groups page is available to the member

#### Scenario: Revoked permission is gone without re-login

- **GIVEN** a member is logged in and holds "Správa tréninkových skupin"
- **WHEN** an administrator disables that permission for the member and saves
- **AND** the member reloads the page
- **THEN** the training groups page is no longer available to the member

#### Scenario: Relationship-only permissions are not offered

- **WHEN** an administrator opens the permissions dialog of a member
- **THEN** the dialog does not contain any permission that can only arise from a relationship
