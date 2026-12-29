## ADDED Requirements

### Requirement: The Fee Selection Deadline Is Called "Uzávěrka výběru"

Every part of the user interface that names the date until which members choose their fee type SHALL call it "Uzávěrka výběru": the field when starting a campaign, the campaign detail, the action changing it ("Změnit uzávěrku") and the error messages about it. The words "deadline", "hlasování" and "termín pro výběr" SHALL NOT be used for it.

#### Scenario: Starting a campaign shows the deadline field

- **WHEN** a membership administrator starts a fee selection campaign
- **THEN** the form asks for "Uzávěrka výběru"

#### Scenario: Changing the deadline of an active campaign

- **WHEN** a membership administrator views an active campaign
- **THEN** the action to change its deadline reads "Změnit uzávěrku"

#### Scenario: Deadline in the past is refused with the same name

- **WHEN** a membership administrator sets the deadline to a past date
- **THEN** the error message next to the field says that "Uzávěrka výběru" must be a future date
