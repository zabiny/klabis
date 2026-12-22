# Spec Delta

## ADDED Requirements

### Requirement: Form Errors Are Shown at the Field and at the Form Buttons

When the system rejects a submitted form because of a problem with a specific field, the message SHALL be shown next to that field, and the form SHALL stay open with the entered values. The message SHALL stay next to the field until the user changes the rejected value or submits the form again. All problems, including those not tied to a single field, SHALL also be shown in one message right below the form buttons, where a problem of a field is introduced by the field label.

#### Scenario: Field problem reported by the system appears at the field

- **WHEN** a user submits a form and the system rejects the value of one field
- **THEN** the Czech message appears next to that field
- **AND** the message below the form buttons names the field by its label and explains the problem
- **AND** the values the user entered remain in the form

#### Scenario: Field problem stays while the user works with other fields

- **GIVEN** the system rejected the value of one field and its message is shown next to it
- **WHEN** the user enters and leaves another field
- **THEN** the message is still shown next to the rejected field

#### Scenario: Problem of the whole form appears at the form buttons

- **WHEN** a user submits a form and the system rejects it for a reason not tied to one field
- **THEN** a Czech message explaining the reason appears right below the form buttons
- **AND** the values the user entered remain in the form

## REMOVED Requirements

### Requirement: Form Errors Are Shown Next to the Related Field

**Reason**: Replaced by "Form Errors Are Shown at the Field and at the Form Buttons"; the message of the whole form is no longer above the form, where users of long forms did not see it.

**Migration**: None.
