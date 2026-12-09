## MODIFIED Requirements

### Requirement: Legal Guardians Manage Their Minors' Event Registrations

A legal guardian group SHALL always delegate "Správa přihlášek člena" to its guardians over its minors. This cannot be changed. A legal guardian, member or not, therefore registers, views, edits and unregisters the event registrations of each of their minor children under the same timing rules that apply to the child, and gives no reason when unregistering them. The guardian loses this permission over a child when the child leaves the group after turning 18, or when the guardian stops being the child's legal guardian.

#### Scenario: Guardian registers their child

- **GIVEN** a legal guardian of a minor and an active event with an open registration window
- **WHEN** the guardian opens "Správa přihlášek" on the event, selects the child, picks a category and clicks "Uložit"
- **THEN** the child is registered for the event

#### Scenario: Guardian edits their child's registration from the registrations list

- **GIVEN** a minor is registered for an active event with an open registration window
- **WHEN** the minor's legal guardian opens the event's registrations list
- **THEN** the child's row offers the edit action
- **AND** the guardian can change the child's category and save it

#### Scenario: Guardian views their child's registration

- **WHEN** the minor's legal guardian opens the child's registration from the event's registrations list
- **THEN** the registration details are shown including the child's SI card number

#### Scenario: Guardian unregisters their child

- **GIVEN** a minor is registered for an event before its date and registration deadline
- **WHEN** the minor's legal guardian chooses "Odhlásit" in the child's registration edit dialog and confirms
- **THEN** the child's registration is cancelled

#### Scenario: Guardian cannot manage the registration of another member

- **WHEN** a legal guardian without the registrations-manager permission opens the registrations list of an event
- **THEN** no edit action is offered on the rows of members who are not their minors

#### Scenario: Guardian loses the permission when the child turns 18

- **GIVEN** a legal guardian of a minor who is registered for an event
- **WHEN** the minor turns 18 and the daily run has removed them from the legal guardian group
- **THEN** the former guardian is no longer offered the edit action on the member's registration
