# Spec Delta

## ADDED Requirements

### Requirement: Club SI Cards Offer SI Card Rental

An event SHALL offer SI card rental on registrations when SI cards are used and either the organiser rents cards ("Půjčení čipu povoleno") or the event has at least one club SI card (see `club-si-cards`). Cards in the club inventory alone do not offer rental on an event without club cards.

#### Scenario: Club cards offer rental although the organiser does not rent

- **GIVEN** an event that requires SI cards, with "Půjčení čipu povoleno" unticked and the club cards 1001 and 1002
- **WHEN** a member opens the registration form
- **THEN** the "Chci si půjčit čip" tick box is offered

#### Scenario: Inventory alone does not offer rental

- **GIVEN** the club has SI cards in its inventory and an event that requires SI cards has no club cards and "Půjčení čipu povoleno" unticked
- **WHEN** a member opens the registration form
- **THEN** no "Chci si půjčit čip" tick box is shown

#### Scenario: SI section of the form holds the club cards

- **WHEN** a manager or coordinator creates or edits an event that uses SI cards
- **THEN** the SI section of the form shows the part "Klubové čipy" with the event's SI cards and the actions to add a group, add a card and remove a card

### Requirement: Club SI Cards Status Sentence

The club SI cards sentence in "Společné služby" SHALL tell how many cards of the event are lent, how many there are, how many are free, and how many non-excused members wait for a card from the organiser.

#### Scenario: Cards are lent and some are free

- **GIVEN** an ACTIVE event with 8 club cards where 5 are lent and nobody waits
- **WHEN** the event coordinator opens the event detail page
- **THEN** the block shows "Klubové čipy: půjčeno 5 z 8, volné 3"

#### Scenario: Members wait for a card from the organiser

- **GIVEN** an ACTIVE event with 8 club cards, all lent, and 2 more members asking to rent
- **WHEN** the event coordinator opens the event detail page
- **THEN** the block shows "⚠ Klubové čipy: půjčeno 8 z 8, volné 0, 2 čekají na čip od pořadatele"

## MODIFIED Requirements

### Requirement: Event Page Tabs

Under the overview the event page SHALL show a tab bar of the available tabs: "Přihlášky" (for everyone who can see the registrations, not for DRAFT events), "Doprava" (with transport), "Ubytování" (with shared accommodation) and "Čipy" (see `club-si-cards`). "Přihlášky" is the default; the selected tab survives a reload. With a single tab no bar is shown. The bar is hidden during inline editing.

#### Scenario: Member opens the transport tab

- **GIVEN** an ACTIVE event in the "Sdílená" transport mode
- **WHEN** a member opens the event and selects the tab "Doprava"
- **THEN** the page shows the transport overview of the event
- **AND** the browser address reflects the selected tab

#### Scenario: Registrations tab is selected by default

- **GIVEN** an ACTIVE event in the "Společná" mode
- **WHEN** a member opens the event
- **THEN** the tab "Přihlášky" is selected and shows the registrations table

#### Scenario: Selected tab survives reload

- **GIVEN** a member has the tab "Doprava" of an event selected
- **WHEN** the member reloads the page
- **THEN** the tab "Doprava" is still selected

#### Scenario: No transport tab without transport

- **GIVEN** an ACTIVE event with the transport mode "Bez dopravy" and the shared accommodation offer on
- **WHEN** a member opens the event
- **THEN** the tab bar shows "Přihlášky" and "Ubytování"
- **AND** no tab "Doprava" is shown

#### Scenario: No tab bar with a single tab

- **GIVEN** an ACTIVE event with the transport mode "Bez dopravy" and the shared accommodation offer off
- **WHEN** a member opens the event
- **THEN** no tab bar is shown
- **AND** the registrations are shown directly under the overview

#### Scenario: No tabs on a draft event

- **GIVEN** a DRAFT event in the "Sdílená" mode
- **WHEN** the event's coordinator opens the event
- **THEN** the page shows the event detail without registrations and without tabs

#### Scenario: Coordinator sees the SI cards tab

- **GIVEN** an ACTIVE event with club SI cards
- **WHEN** the event's coordinator opens the event
- **THEN** the tab bar shows "Čipy"

### Requirement: Event Settings Are Shown Only In The Edit Form

The "Informace o akci" section of the event detail page SHALL NOT show the event settings: transport mode, bus capacity, number of bus substitutes, shared accommodation offer, accommodation capacity, number of accommodation substitutes, SI usage, SI card rental and the club SI cards of the event. These settings SHALL be shown and changed only in the event edit form.

#### Scenario: Member does not see the event settings on the detail page

- **GIVEN** an event in the "Společná" mode with bus capacity 15, 3 substitutes, the shared accommodation offer on and SI cards required with rental allowed
- **WHEN** a member opens the event detail page
- **THEN** "Informace o akci" shows neither the transport mode, the bus capacity nor the substitutes
- **AND** it shows neither the shared accommodation offer nor the accommodation capacity
- **AND** it shows neither the SI usage nor the SI card rental

#### Scenario: Manager sees the settings in the edit form

- **GIVEN** the same event
- **WHEN** a manager or the event coordinator clicks "Upravit" on the event detail page
- **THEN** the edit form shows the transport mode, bus capacity, substitutes, shared accommodation offer, accommodation capacity, SI usage and SI card rental with their current values

#### Scenario: Informational rows stay

- **WHEN** a member opens the detail page of an event with a date, place, organiser, website and categories
- **THEN** "Informace o akci" shows the date, place, organiser, website and categories

### Requirement: Shared Services Block On The Event Detail Page

On the detail page of an ACTIVE event, the event coordinator and users with the EVENTS:REGISTER_MEMBER authority SHALL see the block "Společné služby" with one status sentence per turned-on offer (any transport mode except "Bez dopravy", shared accommodation, club SI cards when the event uses SI cards and has at least one). Other members do not see the block. It is not shown for DRAFT, FINISHED or CANCELLED events, and no sentence is shown for an offer that is turned off.

#### Scenario: User with EVENTS:REGISTER_MEMBER sees the block

- **GIVEN** an ACTIVE event in the "Společná" mode with the shared accommodation offer on
- **WHEN** a user with the EVENTS:REGISTER_MEMBER authority opens the event detail page
- **THEN** the block "Společné služby" shows a transport sentence and an accommodation sentence

#### Scenario: Only turned-on offers appear

- **GIVEN** an ACTIVE event in the "Společná" mode with the shared accommodation offer off
- **WHEN** the event coordinator opens the event detail page
- **THEN** the block shows the transport sentence
- **AND** no accommodation sentence is shown

#### Scenario: Regular member does not see the block

- **GIVEN** an ACTIVE event with an offer turned on
- **WHEN** an authenticated member who is not the coordinator and has no EVENTS:REGISTER_MEMBER authority opens the event detail page
- **THEN** no "Společné služby" block is shown

#### Scenario: Block is not shown for a non-active event

- **GIVEN** a DRAFT event with an offer turned on
- **WHEN** the event coordinator opens the event detail page
- **THEN** no "Společné služby" block is shown

#### Scenario: Block shows the club SI cards

- **GIVEN** an ACTIVE event with the transport mode "Bez dopravy", the shared accommodation offer off and club SI cards
- **WHEN** the event coordinator opens the event detail page
- **THEN** the block "Společné služby" shows the club SI cards sentence

### Requirement: Shared Service Status Sentence

Each transport and accommodation sentence SHALL tell how many interested members (registered, not excused, asked for the offer) have a place and how many physical places are missing (interested minus all places, never below zero). Members without a place while places are free are reported as "zatím neusazeno", never as missing. The forms are shown in the scenarios below; <služba> is "Doprava" or "Ubytování".

#### Scenario: Places are missing on the bus

- **GIVEN** an ACTIVE event in the "Společná" mode with bus capacity 2 where 3 members asked for transport
- **WHEN** the event coordinator opens the event detail page
- **THEN** the block shows "⚠ Doprava: zajištěno 2 z 3 zájemců, chybí 1 místo"

#### Scenario: Everybody has a bus seat

- **GIVEN** an ACTIVE event in the "Společná" mode with bus capacity 15 where 12 members asked for transport
- **WHEN** the event coordinator opens the event detail page
- **THEN** the block shows "✔ Doprava: zajištěni všichni (12 z 12 zájemců, volných míst 3)"

#### Scenario: Unlimited bus

- **GIVEN** an ACTIVE event in the "Společná" mode without capacity where 8 members asked for transport
- **WHEN** the event coordinator opens the event detail page
- **THEN** the block shows "✔ Doprava: zajištěno všech 8 zájemců (bez omezení)"

#### Scenario: Sentence is shown even when nobody is interested

- **GIVEN** an ACTIVE event in the "Společná" mode without capacity where no member asked for transport
- **WHEN** the event coordinator opens the event detail page
- **THEN** the block shows the transport sentence with 0 interested members

#### Scenario: Excused members are not counted

- **GIVEN** an ACTIVE event with both offers on where one member who asked for transport and accommodation is excused
- **WHEN** the event coordinator opens the event detail page
- **THEN** the excused member is counted neither in the transport sentence nor in the accommodation sentence

#### Scenario: Members not yet seated are not reported as missing places

- **GIVEN** an ACTIVE event in the "Sdílená" mode with two cars offering 3 and 2 seats, 4 passengers seated in them and 1 more member who wants transport but sits in no car
- **WHEN** the event coordinator opens the event detail page
- **THEN** the block shows "ℹ Doprava: zajištěno 4 z 5 zájemců, zatím neusazeno 1 (volných míst 1)"

#### Scenario: Accommodation with missing beds

- **GIVEN** an ACTIVE event with the shared accommodation offer on, accommodation capacity 4 and 5 members who asked for accommodation
- **WHEN** the event coordinator opens the event detail page
- **THEN** the block shows "⚠ Ubytování: zajištěno 4 z 5 zájemců, chybí 1 místo"

#### Scenario: Accommodation without a limit

- **GIVEN** an ACTIVE event with the shared accommodation offer on, no accommodation capacity and 5 members who asked for accommodation
- **WHEN** the event coordinator opens the event detail page
- **THEN** the block shows "✔ Ubytování: zajištěno všech 5 zájemců (bez omezení)"
