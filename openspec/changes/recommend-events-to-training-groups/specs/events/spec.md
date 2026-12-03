## ADDED Requirements

### Requirement: Events Recommended To Training Groups

An event SHALL be able to carry tags of one or more training groups, meaning that the event is recommended to the members of those groups. A tag SHALL NOT restrict anything: every member may still register, and a tagged event is visible to the same people as an untagged one. An event without tags is meant for the whole club. Only training groups can be used as tags.

#### Scenario: Event detail lists the group tags

- **GIVEN** an active event is tagged with the training groups "Žáci" and "Dorost"
- **WHEN** any member opens the event detail page
- **THEN** the event information section lists "Žáci" and "Dorost" as the groups the event is recommended to

#### Scenario: Event without tags shows no group row

- **WHEN** a member opens the detail page of an event without group tags
- **THEN** no row with recommended groups is shown

#### Scenario: Tag does not restrict registration

- **GIVEN** an active event is tagged only with the training group "Žáci"
- **AND** member M is not in "Žáci"
- **WHEN** M opens the event detail page before the registration deadline
- **THEN** M can register for the event as for any other event

#### Scenario: Renamed training group shows its current name

- **GIVEN** an event is tagged with the training group "Žáci"
- **WHEN** a user with GROUPS:TRAINING permission renames the group to "Mladší žáci"
- **THEN** the event detail page lists "Mladší žáci"

#### Scenario: Deleted training group disappears from events

- **GIVEN** an event is tagged with the training groups "Žáci" and "Dorost"
- **WHEN** a user with GROUPS:TRAINING permission deletes the training group "Žáci"
- **THEN** the event detail page lists only "Dorost"

### Requirement: Trainers Recommend Events To Their Groups

A trainer of a training group SHALL be able to add and remove the tag of their own group on an active event from the event detail page through the action "Doporučit skupině". A user with GROUPS:TRAINING permission SHALL be able to do the same for every training group. Nobody else sets tags, including event coordinators and users with EVENTS:MANAGE permission. Tags can be changed only while the event is active.

#### Scenario: Trainer recommends an event to their group

- **GIVEN** a member is a trainer of the training group "Dorost" and holds no other permission
- **WHEN** the trainer opens the detail page of an active event, clicks "Doporučit skupině", checks "Dorost" and saves
- **THEN** the event detail page lists "Dorost" among the recommended groups

#### Scenario: Trainer removes the tag of their group

- **GIVEN** an active event is tagged with "Dorost"
- **WHEN** a trainer of "Dorost" opens "Doporučit skupině", unchecks "Dorost" and saves
- **THEN** the event no longer lists "Dorost"

#### Scenario: Trainer sees only the groups they train

- **GIVEN** a member trains "Dorost" and "Žáci" and does not hold GROUPS:TRAINING permission
- **WHEN** the member opens "Doporučit skupině" on an active event
- **THEN** the dialog offers only "Dorost" and "Žáci"
- **AND** tags of other groups already on the event stay unchanged when the member saves

#### Scenario: Training groups administrator tags any group

- **WHEN** a user with GROUPS:TRAINING permission opens "Doporučit skupině" on an active event
- **THEN** the dialog offers every training group

#### Scenario: Event manager without a training group cannot tag

- **GIVEN** a user holds EVENTS:MANAGE permission, is a coordinator of the event, is no trainer and does not hold GROUPS:TRAINING permission
- **WHEN** the user opens the detail page of an active event
- **THEN** the "Doporučit skupině" action is not offered

#### Scenario: Tags cannot be changed on an event that is not active

- **WHEN** a trainer opens the detail page of a draft, finished or cancelled event
- **THEN** the "Doporučit skupině" action is not offered
- **AND** existing tags of a finished or cancelled event stay visible

### Requirement: ORIS Leaves Group Tags Alone

Importing an event from ORIS and synchronising an imported event SHALL neither set nor change its group tags. No event is tagged automatically.

#### Scenario: Synchronisation keeps the tags of an imported event

- **GIVEN** an event imported from ORIS is tagged with "Dorost"
- **WHEN** the event is synchronised from ORIS
- **THEN** the event is still tagged with "Dorost"

#### Scenario: Imported event starts without tags

- **WHEN** a manager imports an event from ORIS
- **THEN** the new event has no group tags

### Requirement: Filter Events by Group Tag

The events list filter bar SHALL include a filter by group tag offering every training group, with at most one group selected at a time. When a group is selected, the list SHALL show only events tagged with that group. The filter combines with the other filters.

#### Scenario: Member filters events recommended to a group

- **GIVEN** the events list contains 2 events tagged with "Dorost" and 5 events without that tag
- **WHEN** a member selects "Dorost" in the group filter
- **THEN** the list shows only the 2 events tagged with "Dorost"

#### Scenario: Selecting another group replaces the selection

- **GIVEN** the member has selected "Dorost" in the group filter
- **WHEN** the member selects "Žáci"
- **THEN** the list shows only events tagged with "Žáci"

#### Scenario: Member clears the group filter

- **GIVEN** the member has selected a group in the group filter
- **WHEN** the member clears the group filter
- **THEN** the list shows events regardless of their tags again
