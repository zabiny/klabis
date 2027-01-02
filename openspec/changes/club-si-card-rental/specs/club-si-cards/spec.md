# Spec Delta

## Purpose

Lets the club lend its own SI cards to members racing at events: the club keeps its cards in named groups, an event gets its own list of cards to lend, members who ask to rent get a club card before the organiser is asked, and the event coordinator sees who holds which card and is told when cards run out.

## ADDED Requirements

### Requirement: Club SI Card Groups

On the tab "Čipy" of "Nastavení akcí", a user with EVENTS:MANAGE SHALL be able to create, edit and delete groups of club SI cards. A group has a name, an optional note and a list of cards, each with an SI card number and an optional note. A card number is valid under the same rules as on registrations and appears only once in the whole inventory, across all groups.

#### Scenario: Manager creates a group of cards

- **WHEN** a manager opens the tab "Čipy", chooses "Přidat skupinu", enters the name "Modrá krabička", the note "ve skříni v klubovně" and the cards 1001 and 1002 with the note "SIAC" at 1002, and saves
- **THEN** the group "Modrá krabička" is listed with its note and 2 cards
- **AND** its card table shows 1001 and 1002 with the note "SIAC"

#### Scenario: Manager adds a card to a group

- **GIVEN** the group "Modrá krabička" with cards 1001 and 1002
- **WHEN** the manager adds the card 1003 to the group
- **THEN** the group shows 3 cards

#### Scenario: Manager changes the note of a card

- **WHEN** the manager edits the card 1002 and changes its note to "rozbitý pásek"
- **THEN** the card 1002 shows the note "rozbitý pásek"

#### Scenario: Manager removes a card from the inventory

- **WHEN** the manager removes the card 1003 from the group "Modrá krabička"
- **THEN** the card 1003 is no longer in the inventory

#### Scenario: Manager deletes a group

- **WHEN** the manager deletes the group "Žlutá krabička" and confirms
- **THEN** the group and its cards are no longer in the inventory

#### Scenario: A card number is unique across all groups

- **GIVEN** the card 1001 is in the group "Modrá krabička"
- **WHEN** the manager adds the card 1001 to the group "Žlutá krabička"
- **THEN** the form shows an error that the card 1001 is already in the group "Modrá krabička"
- **AND** the group "Žlutá krabička" is not changed

#### Scenario: Invalid card number

- **WHEN** the manager adds a card with the number "12AB"
- **THEN** the form shows an error that the SI card number must contain 4 to 8 digits

#### Scenario: Group needs a name

- **WHEN** the manager saves a group without a name
- **THEN** the form shows an error that the name is required

### Requirement: Club SI Cards Are Managed By Event Managers

The tab "Čipy" of "Nastavení akcí" SHALL be available only to users with EVENTS:MANAGE. The names and cards of the groups SHALL be offered to everyone who can edit an event (event managers and the coordinators of the event) when assigning cards to that event.

#### Scenario: Member without EVENTS:MANAGE has no inventory

- **WHEN** a user without EVENTS:MANAGE opens "Nastavení akcí" or its address of the tab "Čipy"
- **THEN** the tab "Čipy" is not shown and its address is denied

#### Scenario: Coordinator chooses a group without managing the inventory

- **GIVEN** a coordinator of an event who does not have EVENTS:MANAGE
- **WHEN** the coordinator edits the event and opens the choice of card groups
- **THEN** all groups of the inventory are offered with their cards

### Requirement: Low Club SI Cards Threshold

On the tab "Čipy" of "Nastavení akcí", a user with EVENTS:MANAGE SHALL be able to set one club-wide number of free club cards (a whole number of at least 0, 0 by default) at or below which the coordinators of an event are told that club cards are running out. The threshold applies to every event.

#### Scenario: Manager sets the threshold

- **WHEN** a manager enters 2 as the threshold on the tab "Čipy" and saves
- **THEN** the tab shows the threshold 2

#### Scenario: Negative threshold is refused

- **WHEN** a manager enters -1 as the threshold and saves
- **THEN** the form shows an error that the threshold must be 0 or more

### Requirement: SI Cards Of An Event

Everyone who can edit an event SHALL be able to give a DRAFT or ACTIVE event its own list of SI cards to lend, in the SI section of the event form. Adding a group copies its cards with their notes and the group's name. Cards already on the event are skipped. A card can also be added by hand with a number and a note, or removed. A card number appears only once on the event.

#### Scenario: Coordinator adds a group to the event

- **GIVEN** the group "Modrá krabička" with cards 1001 and 1002 (note "SIAC")
- **WHEN** the coordinator edits the event, chooses "Přidat skupinu čipů", picks "Modrá krabička" and saves
- **THEN** the event lists the cards 1001 and 1002 (note "SIAC"), both from "Modrá krabička"

#### Scenario: Adding a group skips cards already on the event

- **GIVEN** the event already has the card 1001
- **WHEN** the coordinator adds the group "Modrá krabička" with cards 1001 and 1002
- **THEN** the event lists 1001 once and 1002

#### Scenario: Coordinator adds a private card

- **WHEN** the coordinator adds the card 7777 with the note "můj čip" to the event and saves
- **THEN** the event lists the card 7777 with the note "můj čip" as added by hand

#### Scenario: Coordinator shortens the list for this event

- **GIVEN** the event has the cards 1001, 1002 and 1003 from "Modrá krabička" and none of them is lent
- **WHEN** the coordinator removes the card 1003 from the event and saves
- **THEN** the event lists only 1001 and 1002
- **AND** the card 1003 stays in the inventory

#### Scenario: Duplicate card on the event

- **WHEN** the coordinator adds by hand the card 1001 that the event already has
- **THEN** the form shows an error that the card 1001 is already on the event

#### Scenario: A lent card cannot be removed

- **GIVEN** the card 1001 of the event is lent to Jan Novák
- **WHEN** the coordinator tries to remove the card 1001 from the event
- **THEN** the form shows an error that the card 1001 is lent to Jan Novák
- **AND** the event keeps the card 1001

#### Scenario: Changes of the inventory do not affect the event

- **GIVEN** the event got the cards of "Modrá krabička"
- **WHEN** a manager removes the card 1002 from "Modrá krabička" in the inventory and renames the group to "Modrá"
- **THEN** the event still lists the card 1002 from "Modrá krabička"

#### Scenario: Cards of a finished event cannot be changed

- **WHEN** a user opens a FINISHED or CANCELLED event
- **THEN** the SI cards of the event cannot be changed

### Requirement: Club SI Card Is Lent On Registration

Before the registration deadline, a member who registers, or edits a registration, asking to rent an SI card SHALL get a free card of the event, the lowest free number. That number becomes the SI card number of the registration. When no card is free, the registration stays without an SI card number and the card is rented from the organiser. A lent card stays with its registration.

#### Scenario: Member gets a club card

- **GIVEN** an ACTIVE event with the free cards 1001 and 1002 and an open registration window
- **WHEN** a member ticks "Chci si půjčit čip" and registers
- **THEN** the member's registration shows the SI card "1001 (klubový čip)"
- **AND** the event has 1 free card

#### Scenario: No club card is free

- **GIVEN** all cards of the event are lent and the organiser rents SI cards
- **WHEN** a member ticks "Chci si půjčit čip" and registers
- **THEN** the member's registration shows no SI card number and "Čip půjčí pořadatel"

#### Scenario: Lent card stays when other details change

- **GIVEN** a member holds the card 1001
- **WHEN** the member edits the registration and changes only the category
- **THEN** the registration still shows the SI card "1001 (klubový čip)"

#### Scenario: Member asks to rent when editing

- **GIVEN** a member registered with the own SI card 5555 and a free card 1002 on the event
- **WHEN** the member edits the registration, ticks "Chci si půjčit čip" and saves
- **THEN** the registration shows the SI card "1002 (klubový čip)"

### Requirement: No Club SI Cards After The Registration Deadline

After the registration deadline, no club card SHALL be lent, neither on a new registration nor on an edit, even when cards are free. A rental request then means a card rented from the organiser. It is refused when the organiser does not rent SI cards.

#### Scenario: Late registration gets an organiser card

- **GIVEN** the registration deadline of an ACTIVE event has passed, the event has free club cards and the organiser rents SI cards
- **WHEN** the coordinator registers a member asking to rent an SI card
- **THEN** the registration shows no SI card number and "Čip půjčí pořadatel"

#### Scenario: Late rental without organiser rental is refused

- **GIVEN** the registration deadline has passed and the organiser does not rent SI cards
- **WHEN** the coordinator registers a member asking to rent an SI card
- **THEN** the form shows an error that club cards are not lent after the registration deadline and the organiser does not rent SI cards

### Requirement: Club SI Card Is Freed

A lent card SHALL become free when its member unregisters, or stops asking to rent. A member who stops asking to rent has no SI card number afterwards and enters an own one where the event requires it. Before the registration deadline a freed card SHALL go at once to the member who asked to rent earliest among those waiting for a card from the organiser. After the deadline it stays free.

#### Scenario: Freed card goes to the earliest waiting member

- **GIVEN** an ACTIVE event before the registration deadline where member A holds the card 1001 and members B and C wait for a card from the organiser, B having asked first
- **WHEN** A unregisters
- **THEN** B's registration shows the SI card "1001 (klubový čip)"
- **AND** C still waits with "Čip půjčí pořadatel"

#### Scenario: Member stops asking to rent

- **GIVEN** a member holds the card 1001 on an event that requires SI cards
- **WHEN** the member edits the registration, unticks "Chci si půjčit čip", enters the own SI card 5555 and saves
- **THEN** the registration shows the SI card 5555
- **AND** the card 1001 is free or goes to the earliest waiting member

#### Scenario: Asking again puts the member at the end

- **GIVEN** members A and B wait for a card from the organiser, A having asked first
- **WHEN** A unticks "Chci si půjčit čip", ticks it again and saves, and then a card is freed before the deadline
- **THEN** the card goes to B

#### Scenario: Freed card after the deadline stays free

- **GIVEN** the registration deadline has passed, member A holds the card 1001 and member B waits for a card from the organiser
- **WHEN** the coordinator unregisters A
- **THEN** the card 1001 is free
- **AND** B still shows "Čip půjčí pořadatel"

### Requirement: Excused Member Keeps The Lent Card

An excused member SHALL keep the SI card number of the lent card on the registration; the card is counted as free in the totals of the event but is not lent to anybody else. When the excuse is withdrawn, the member holds the card again.

#### Scenario: Excused member's card counts as free

- **GIVEN** an event with 3 cards where member A holds the card 1001 and one more card is lent
- **WHEN** A is excused
- **THEN** A's registration still shows the SI card "1001 (klubový čip)"
- **AND** the event shows 2 free cards

#### Scenario: Withdrawn excuse

- **GIVEN** member A was excused while holding the card 1001
- **WHEN** A's excuse is withdrawn
- **THEN** A holds the card 1001 again

### Requirement: Tab "Čipy" On The Event

For an event with at least one SI card that is not DRAFT, the event page SHALL show the tab "Čipy" to the event's coordinator and the registrations manager. It lists every card of the event in number order, with its note, the group it came from and the member holding it or "volný". Below the cards it lists the members waiting for a card from the organiser, in the order they asked. It shows the number of lent, free and all cards. The tab is read-only.

#### Scenario: Coordinator sees who holds which card

- **GIVEN** an ACTIVE event with the cards 1001, 1002 (from "Modrá krabička") and 7777 (added by hand), where Jan Novák holds 1001 and Eva Malá waits for a card from the organiser
- **WHEN** the coordinator opens the tab "Čipy"
- **THEN** the tab shows "Půjčeno 1 z 3, volné 2"
- **AND** lists 1001 with "Jan Novák", 1002 with "volný" and 7777 as added by hand with "volný"
- **AND** lists Eva Malá among the members waiting for a card from the organiser

#### Scenario: Other members do not see the tab

- **WHEN** a member who is neither the coordinator nor the registrations manager opens the event
- **THEN** no tab "Čipy" is shown

#### Scenario: Event without cards has no tab

- **GIVEN** an event with no SI cards
- **WHEN** the coordinator opens the event
- **THEN** no tab "Čipy" is shown

### Requirement: Coordinators Are Told When Club SI Cards Run Out

For an ACTIVE event, the coordinators SHALL get the notification "Docházejí klubové čipy" when the number of free cards drops from above the threshold to the threshold or below but not to zero. They SHALL get "Klubové čipy vyčerpány" when it drops to zero. Each is sent once per drop. With threshold 0 only "Klubové čipy vyčerpány" is sent.

#### Scenario: Cards are running out

- **GIVEN** the threshold is 2 and an ACTIVE event has 3 free cards
- **WHEN** a member gets a club card and the event has 2 free cards
- **THEN** the coordinators get "Docházejí klubové čipy" naming the event
- **WHEN** another member gets a club card and 1 card is free
- **THEN** no further notification is sent

#### Scenario: Cards are exhausted

- **GIVEN** the threshold is 2 and an ACTIVE event has 1 free card
- **WHEN** a member gets the last club card
- **THEN** the coordinators get "Klubové čipy vyčerpány" naming the event

#### Scenario: Drop straight to zero sends one notification

- **GIVEN** the threshold is 2 and an ACTIVE event has 3 free cards
- **WHEN** the coordinator removes 3 free cards from the event
- **THEN** the coordinators get only "Klubové čipy vyčerpány"

#### Scenario: Threshold zero

- **GIVEN** the threshold is 0 and an ACTIVE event has 2 free cards
- **WHEN** two members get a club card one after another
- **THEN** the coordinators get only "Klubové čipy vyčerpány"

#### Scenario: Notification again after cards were freed

- **GIVEN** the coordinators were told that cards are exhausted
- **WHEN** a member unregisters and then another member gets the freed card
- **THEN** the coordinators get "Klubové čipy vyčerpány" again

#### Scenario: Club SI card notifications follow the coordinator category

- **GIVEN** a coordinator switched off e-mail for the category "Vedoucí akce"
- **WHEN** the coordinator gets "Docházejí klubové čipy"
- **THEN** no e-mail is sent and the notification is shown in the application
