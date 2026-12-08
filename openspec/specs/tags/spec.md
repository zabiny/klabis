# Tags Specification

## Purpose

Covers tags: named labels that mark events and calendar items as meant for a part of the club, such as a training group. Defines which tags exist, how every training group gets its own tag, who may attach tags to events and calendar items, and the read-only tag list in the administration. Tags are informative only: they never restrict registration or visibility.

## Requirements

### Requirement: Tags

A tag SHALL be a named label that can be attached to objects of the types it lists. The object types are "Akce" (events) and "Kalendář" (calendar items). A tag SHALL NOT restrict anything: every member may still register for a tagged event, and tagged objects are visible to the same people as untagged ones. An object without tags is meant for the whole club.

#### Scenario: Tag does not restrict registration

- **GIVEN** an active event is tagged only with "Žáci"
- **AND** member M is not in the training group "Žáci"
- **WHEN** M opens the event detail page before the registration deadline
- **THEN** M can register for the event as for any other event

#### Scenario: Tag cannot be attached to an object type it does not list

- **GIVEN** a tag lists only the object type "Akce"
- **WHEN** a user opens "Upravit štítky" on a manual calendar item
- **THEN** that tag is not offered

### Requirement: Training Group Tags

Every training group SHALL have its own tag with the group's name, attachable to events and calendar items. The tag SHALL be created together with the group, renamed with it and removed with it; removing the tag removes it from every object.

#### Scenario: New training group gets its tag

- **WHEN** a user with GROUPS:TRAINING permission creates the training group "Dorost"
- **THEN** a tag "Dorost" can be attached to events and calendar items

#### Scenario: Renamed training group renames its tag

- **GIVEN** an event and a manual calendar item are tagged with "Žáci"
- **WHEN** a user with GROUPS:TRAINING permission renames the training group to "Mladší žáci"
- **THEN** the event detail page and the calendar item list "Mladší žáci"

#### Scenario: Deleted training group disappears from tagged objects

- **GIVEN** an event is tagged with "Žáci" and "Dorost"
- **WHEN** a user with GROUPS:TRAINING permission deletes the training group "Žáci"
- **THEN** the event detail page lists only "Dorost"
- **AND** "Žáci" is no longer offered in "Upravit štítky"

### Requirement: Who Attaches Tags

Attaching and removing a tag SHALL require the permission TAGS:ASSIGN over that tag. A trainer of a training group holds it over the tag of that group. A user granted TAGS:ASSIGN in the permissions dialog holds it over every tag. Nobody else attaches tags, including event coordinators and users with EVENTS:MANAGE, CALENDAR:MANAGE or GROUPS:TRAINING permission. The "Upravit štítky" dialog offers only the tags the user may attach, and saving it never changes the other tags of the object.

#### Scenario: Trainer is offered only the tags of the groups they train

- **GIVEN** a member trains "Dorost" and "Žáci" and holds no other permission
- **WHEN** the member opens "Upravit štítky" on an active event
- **THEN** the dialog offers only "Dorost" and "Žáci"

#### Scenario: Saving keeps the tags the user may not attach

- **GIVEN** an active event is tagged with "Žáci" and "Dorost"
- **AND** a member trains only "Dorost"
- **WHEN** the member opens "Upravit štítky", unchecks "Dorost" and saves
- **THEN** the event is tagged only with "Žáci"

#### Scenario: User with TAGS:ASSIGN attaches any tag

- **WHEN** a user granted TAGS:ASSIGN in the permissions dialog opens "Upravit štítky" on an active event
- **THEN** the dialog offers every tag that can be attached to events

#### Scenario: Other permissions do not allow attaching tags

- **GIVEN** a user holds EVENTS:MANAGE, CALENDAR:MANAGE and GROUPS:TRAINING permissions, trains no training group and does not hold TAGS:ASSIGN
- **WHEN** the user opens the detail page of an active event or of a manual calendar item
- **THEN** the "Upravit štítky" action is not offered

### Requirement: Tag List in Administration

The system SHALL offer a read-only page "Štítky" listing every tag with its name, its source and the object types it can be attached to, sorted by name. Only users holding TAGS:ASSIGN over all tags SHALL see the page.

#### Scenario: Administrator views the tag list

- **GIVEN** the training groups "Dorost" and "Žáci" exist
- **WHEN** a user with TAGS:ASSIGN over all tags opens "Štítky" in the Administrace section
- **THEN** the page lists "Dorost" and "Žáci", each with the source "Tréninková skupina" and the object types "Akce" and "Kalendář"

#### Scenario: Tag list offers no editing

- **WHEN** a user with TAGS:ASSIGN over all tags opens the "Štítky" page
- **THEN** no action to create, rename or delete a tag is offered

#### Scenario: Trainer does not see the tag list

- **GIVEN** a member trains "Dorost" and holds no other permission
- **WHEN** the member views the main menu
- **THEN** no "Štítky" entry is shown
