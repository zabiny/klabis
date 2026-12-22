## MODIFIED Requirements

### Requirement: Member Detail Page Layout

The member detail page SHALL use a two-column layout driven by the available PATCH template fields, without client-side role detection.

#### Scenario: Detail page with full template (admin or self)

- **WHEN** member detail response includes a PATCH template
- **THEN** the page renders in a two-column layout: left column (personal data, contact, legal guardians of a minor, address), right column (supplementary info, documents and licenses)
- **AND** an "Upravit profil" button is shown

#### Scenario: Detail page without template (other member)

- **WHEN** member detail response has no PATCH template
- **THEN** only contact section and address section are displayed
- **AND** no action buttons are shown, except "Účet" and "Členské příspěvky" for a finance manager

#### Scenario: Minor views own detail without edit action

- **WHEN** a minor views their own detail page
- **THEN** the page shows all of the minor's data in the two-column layout
- **AND** no "Upravit profil" button is shown

#### Scenario: Admin detail shows action buttons with icons

- **WHEN** member detail response includes a full PATCH template (admin view)
- **THEN** the page header shows action buttons: "Upravit profil" (pencil icon), "Oprávnění" (shield icon, visible only if permissions link present), "Ukončit členství" (user-x icon, red)

#### Scenario: Own profile shows membership and edit buttons

- **WHEN** member detail response includes a self-edit PATCH template (own profile view)
- **THEN** the page header shows: "Členské příspěvky" button and "Upravit profil" button
- **AND** "Oprávnění" and "Ukončit členství" buttons are NOT shown

#### Scenario: Holder of profile editing sees edit button only

- **WHEN** a user holding "Úprava údajů člena" over another member, without MEMBERS:MANAGE and without FINANCE:MANAGE, views that member's detail page
- **THEN** the page header shows the "Upravit profil" button
- **AND** "Členské příspěvky", "Oprávnění" and "Ukončit členství" buttons are NOT shown

#### Scenario: Legal guardians section on a minor's detail

- **WHEN** an admin, the minor themself, or a user holding "Úprava údajů člena" over the minor views a minor's detail page
- **THEN** a "Zákonní zástupci" section lists each guardian of the minor's legal guardian group with name, e-mail and telephone
- **AND** only an admin sees the "Upravit zástupce" action in that section

#### Scenario: Legal guardians section of a minor without guardians

- **WHEN** an admin views the detail of a minor who has no legal guardian group
- **THEN** the "Zákonní zástupci" section states that the minor has no legal guardian
- **AND** the "Upravit zástupce" action is available

#### Scenario: Other members do not see a minor's guardians

- **WHEN** a member without MEMBERS:MANAGE permission and without "Úprava údajů člena" over the minor views another member's detail page
- **THEN** no "Zákonní zástupci" section is shown

#### Scenario: Group navigation buttons shown when member belongs to a group

- **WHEN** the member detail response carries a `trainingGroup` HAL link
- **THEN** the page header additionally shows a "Tréninková skupina" button (dumbbell icon, secondary style)
- **AND** clicking it navigates the user to the linked training group detail page
- **WHEN** the member detail response carries a `legalGuardianGroup` HAL link (admins only)
- **THEN** the page header additionally shows a "Zákonní zástupci" button (heart icon, secondary style)
- **AND** clicking it navigates the user to the linked legal guardian group detail page
- **WHEN** the member detail response carries neither link
- **THEN** neither group navigation button is shown
- **AND** this rule applies uniformly to every view of the member detail page (admin view, self-profile view, any other variant)

#### Scenario: Finance manager sees the membership fees button

- **WHEN** a user holding FINANCE:MANAGE views the detail of an active member who is not their own profile
- **THEN** the page header shows the "Členské příspěvky" button
