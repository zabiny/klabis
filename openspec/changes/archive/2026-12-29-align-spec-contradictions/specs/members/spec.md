## MODIFIED Requirements

### Requirement: Member Detail

The system SHALL display complete member details. Inactive members are not accessible to users without MEMBERS:MANAGE authority, except to users holding "Úprava údajů člena" over that member. The active/inactive status indicator on the detail page is only shown to users with MEMBERS:MANAGE authority.

#### Scenario: Authorized user views active member detail

- **WHEN** user with MEMBERS:READ permission navigates to a member's detail page
- **AND** the member is active
- **THEN** all member information is displayed including personal data, address, contact, and supplementary info

#### Scenario: Admin views suspended member detail

- **WHEN** user with MEMBERS:MANAGE authority navigates to an inactive member's detail page
- **THEN** the member detail is displayed including suspension reason, date, and note

#### Scenario: Holder of profile editing views suspended member detail

- **GIVEN** a user holds "Úprava údajů člena" over a member whose membership is suspended
- **WHEN** the user navigates to that member's detail page
- **THEN** the member detail is displayed
- **AND** the "Upravit profil" action is available

#### Scenario: Regular user cannot access inactive member detail

- **WHEN** user without MEMBERS:MANAGE authority and without "Úprava údajů člena" over the member navigates to an inactive member's detail page
- **THEN** the page shows a not-found error

#### Scenario: Edit button shown to authorized user

- **WHEN** user with MEMBERS:MANAGE permission, or a user holding "Úprava údajů člena" over the member, views a member detail page
- **THEN** an "Upravit profil" button is displayed

#### Scenario: Edit button not shown without permission

- **WHEN** user without MEMBERS:MANAGE permission and without "Úprava údajů člena" over the member views a member detail page
- **THEN** no edit button is shown for modifying the member's data

#### Scenario: Permissions button shown to authorized user

- **WHEN** user with MEMBERS:PERMISSIONS authority views a member detail page
- **THEN** an "Správa oprávnění" button is displayed

#### Scenario: Suspend button shown for active member

- **WHEN** user with MEMBERS:MANAGE permission views an active member's detail page
- **THEN** an "Ukončit členství" button is displayed

#### Scenario: Suspend button not shown for suspended member

- **WHEN** user views a suspended member's detail page
- **THEN** no "Ukončit členství" button is shown

#### Scenario: Admin sees active/inactive status indicator

- **WHEN** user with MEMBERS:MANAGE authority views a member's detail page
- **THEN** an "Aktivní" or "Neaktivní" status indicator is shown next to the member's name

#### Scenario: Regular user does not see active/inactive status indicator

- **WHEN** user without MEMBERS:MANAGE authority views a member's detail page
- **THEN** no active/inactive status indicator is shown next to the member's name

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
- **THEN** the page header shows action buttons: "Upravit profil" (pencil icon), "Správa oprávnění" (shield icon, visible only if permissions link present), "Ukončit členství" (user-x icon, red)

#### Scenario: Own profile shows membership and edit buttons

- **WHEN** member detail response includes a self-edit PATCH template (own profile view)
- **THEN** the page header shows: "Členské příspěvky" button and "Upravit profil" button
- **AND** "Správa oprávnění" and "Ukončit členství" buttons are NOT shown

#### Scenario: Holder of profile editing sees edit button only

- **WHEN** a user holding "Úprava údajů člena" over another member, without MEMBERS:MANAGE and without FINANCE:MANAGE, views that member's detail page
- **THEN** the page header shows the "Upravit profil" button
- **AND** "Členské příspěvky", "Správa oprávnění" and "Ukončit členství" buttons are NOT shown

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
