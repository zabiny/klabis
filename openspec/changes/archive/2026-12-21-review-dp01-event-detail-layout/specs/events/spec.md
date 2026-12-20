## ADDED Requirements

### Requirement: Event Detail Page Layout

The event detail page SHALL show, under the header, an overview without tabs: "Informace o akci", "Uzávěrky přihlášek" and "Společné služby"; below it the tabs described in "Event Page Tabs". The header keeps the event name and status and the actions on the event as a whole: "Upravit", "Zrušit akci", "Upravit štítky", "Publikovat", "Přihlásit se" and "Prezenčka". Actions belonging to one tab are placed on that tab.

#### Scenario: Member opens the detail of an active event

- **GIVEN** an ACTIVE event with registrations, the transport mode "Společná" and the shared accommodation offer on
- **WHEN** a member opens the event detail page
- **THEN** the page shows the information about the event and the registration deadlines on top
- **AND** below them the tabs "Přihlášky", "Doprava" and "Ubytování"

#### Scenario: Header keeps the actions on the whole event

- **GIVEN** an ACTIVE event coordinated by the current user, with the transport and accommodation offers on
- **WHEN** the coordinator opens the event detail page
- **THEN** the header offers the event actions such as "Upravit", "Zrušit akci", "Upravit štítky" and "Prezenčka"
- **AND** the header does not offer "Správa přihlášek", "Seznam přihlášených", "Seznam na dopravu", "Seznam pro ubytování", "Načíst přihlášky z ORIS" or "Upravit přihlášku"

#### Scenario: Unregistered member registers from the header

- **GIVEN** a member who is not registered for an ACTIVE event with open registrations
- **WHEN** the member opens the event detail page
- **THEN** the header offers "Přihlásit se"

### Requirement: Event Page Tabs

Under the overview the event page SHALL show a tab bar of the available tabs: "Přihlášky" (for everyone who can see the registrations, not for DRAFT events), "Doprava" (with transport) and "Ubytování" (with shared accommodation). "Přihlášky" is the default; the selected tab survives a reload. With a single tab no bar is shown. The bar is hidden during inline editing.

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

### Requirement: Event Settings Are Shown Only In The Edit Form

The "Informace o akci" section of the event detail page SHALL NOT show the event settings: transport mode, bus capacity, number of bus substitutes, shared accommodation offer, accommodation capacity, number of accommodation substitutes, SI usage and SI card rental. These settings SHALL be shown and changed only in the event edit form.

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

On the detail page of an ACTIVE event, the event coordinator and users with the EVENTS:REGISTER_MEMBER authority SHALL see the block "Společné služby" with one status sentence per turned-on offer (any transport mode except "Bez dopravy", shared accommodation). Other members do not see the block. It is not shown for DRAFT, FINISHED or CANCELLED events, and no sentence is shown for an offer that is turned off.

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

### Requirement: Shared Service Status Sentence

Each sentence SHALL tell how many interested members (registered, not excused, asked for the offer) have a place and how many physical places are missing (interested minus all places, never below zero). Members without a place while places are free are reported as "zatím neusazeno", never as missing. The forms are shown in the scenarios below; <služba> is "Doprava" or "Ubytování".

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

### Requirement: Transport Places Count Bus And Car Seats

For the transport sentence, places SHALL be the bus capacity plus the seats offered in cars, and members with a place the members with a bus seat plus the passengers seated in cars. An unlimited bus gives every interested member a place. The numbers agree with the totals on the tab "Doprava".

#### Scenario: Car seats in the "Sdílená" mode

- **GIVEN** an ACTIVE event in the "Sdílená" mode with two cars offering 3 and 2 seats, 4 passengers seated in them and 2 more members who want transport but sit in no car
- **WHEN** the event coordinator opens the event detail page
- **THEN** the block shows "⚠ Doprava: zajištěno 4 z 6 zájemců, chybí 1 místo"
- **AND** the tab "Doprava" shows the same missing place

#### Scenario: Bus and car seats in the "Kombinovaná" mode

- **GIVEN** an ACTIVE event in the "Kombinovaná" mode with bus capacity 10, all bus seats taken, 2 bus substitutes waiting and one car offering 3 seats with 3 passengers
- **WHEN** the event coordinator opens the event detail page
- **THEN** the block shows "⚠ Doprava: zajištěno 13 z 15 zájemců, chybí 2 místa"

#### Scenario: "Kombinovaná" mode with an unlimited bus

- **GIVEN** an ACTIVE event in the "Kombinovaná" mode without a bus capacity where 8 members want transport and 3 of them sit in cars
- **WHEN** the event coordinator opens the event detail page
- **THEN** the block shows "✔ Doprava: zajištěno všech 8 zájemců (bez omezení)"

#### Scenario: "Sdílená" mode before any car is offered

- **GIVEN** an ACTIVE event in the "Sdílená" mode without cars where 3 members want transport
- **WHEN** the event coordinator opens the event detail page
- **THEN** the block shows "⚠ Doprava: zajištěno 0 z 3 zájemců, chybí 3 místa"

## MODIFIED Requirements

### Requirement: Event Detail Page

The application SHALL display the event detail page with location and registration deadline (when set) and categories (when defined), and allow managers to edit them inline. The registrations section and the link to the registrations list SHALL only be shown for events that are not in DRAFT status. For a cancelled event the detail page SHALL render the event name struck through, show a prominent "Zrušeno" badge, and display the cancellation reason directly under the name when a reason was provided.

#### Scenario: Event detail shows location when set

- **WHEN** user views the detail page for an event with a location
- **THEN** the event information section shows the location

#### Scenario: Event detail hides location when not set

- **WHEN** user views the detail page for an event without a location
- **THEN** no location row is shown in the event information section

#### Scenario: Event detail shows registration deadline

- **WHEN** user views the detail page for an event with a registration deadline set
- **THEN** the event information section shows the registration deadline as a formatted date

#### Scenario: Event detail hides registration deadline when not set

- **WHEN** user views the detail page for an event without a registration deadline
- **THEN** no registration deadline row is shown in the event information section

#### Scenario: Inline edit includes registration deadline field

- **WHEN** a manager edits an event inline on the detail page
- **THEN** the registration deadline field is editable as a date picker

#### Scenario: Event create/edit form includes registration deadline

- **WHEN** a manager creates or edits an event via the form
- **THEN** the form includes a registration deadline date picker field

#### Scenario: Event detail shows categories

- **WHEN** user views the detail page for an event with categories defined
- **THEN** the categories are displayed as individual pills/tags

#### Scenario: Event detail hides categories when not set

- **WHEN** user views the detail page for an event without categories
- **THEN** no categories row is shown

#### Scenario: Inline edit includes categories field

- **WHEN** a manager edits an event inline on the detail page
- **THEN** the categories field is editable

#### Scenario: Event detail hides registrations section for DRAFT event

- **WHEN** user views the detail page for an event in DRAFT status
- **THEN** the "Přihlášky" tab is NOT shown
- **AND** no link to the registrations list is displayed

#### Scenario: Event detail shows registrations section for ACTIVE event

- **WHEN** user views the detail page for an event in ACTIVE status
- **THEN** the "Přihlášky" tab is shown with the registrations table

#### Scenario: Cancelled event detail shows struck-through name, badge and reason

- **WHEN** a user views the detail page of a cancelled event that has a cancellation reason
- **THEN** the event name is rendered struck through
- **AND** a prominent "Zrušeno" badge is shown next to the name
- **AND** the cancellation reason is displayed directly under the name

#### Scenario: Cancelled event detail without a reason

- **WHEN** a user views the detail page of a cancelled event that has no cancellation reason
- **THEN** the event name is rendered struck through
- **AND** the "Zrušeno" badge is shown next to the name
- **AND** no reason text is displayed

### Requirement: Shared Transport And Shared Accommodation Options On An Event

A manager or event coordinator SHALL be able to choose, per event, a transport mode — "Bez dopravy", "Společná" (club bus), "Sdílená" (private cars) or "Kombinovaná" (club bus and private cars) — and turn on or off an offer of shared accommodation. The transport mode and the accommodation offer are independent. The default is "Bez dopravy" and no accommodation offer. They can be changed while the event is in DRAFT or ACTIVE status, and cannot be changed once the event is FINISHED or CANCELLED.

Switching to "Bez dopravy" or turning the accommodation offer off is always allowed, even when members have already asked to use it. Those member choices are kept but stop being shown anywhere; choosing a mode with transport again or turning the offer back on makes them visible again.

#### Scenario: Manager turns on shared transport when creating an event

- **WHEN** a user with EVENTS:MANAGE permission creates an event and chooses the transport mode "Společná"
- **THEN** the event is created with the transport mode "Společná"
- **AND** the shared accommodation offer stays off unless also ticked

#### Scenario: Manager chooses a mode with private cars

- **WHEN** a manager creates an event and chooses the transport mode "Sdílená" or "Kombinovaná"
- **THEN** the event is created with that mode
- **AND** members can offer cars on the event's "Doprava" tab

#### Scenario: Event is created with both offers off by default

- **WHEN** a user with EVENTS:MANAGE permission creates an event without touching the transport mode or shared accommodation fields
- **THEN** the event is created with the transport mode "Bez dopravy" and the shared accommodation offer off

#### Scenario: Manager turns on shared accommodation on an existing event

- **GIVEN** an ACTIVE event with the shared accommodation offer off
- **WHEN** a user with EVENTS:MANAGE permission edits the event and ticks "Nabídnout společné ubytování"
- **THEN** the event is updated with the shared accommodation offer turned on

#### Scenario: Coordinator changes the offers without EVENTS:MANAGE

- **GIVEN** a DRAFT or ACTIVE event that lists the current user as a coordinator
- **WHEN** the coordinator edits the event and changes the transport mode or the shared accommodation offer
- **THEN** the event is updated with the new setting
- **AND** no EVENTS:MANAGE permission is required

#### Scenario: Inline edit on the event detail page includes the two offers

- **WHEN** a manager or coordinator edits an event inline on the detail page
- **THEN** the form shows a transport mode choice and a "Nabídnout společné ubytování" tick box reflecting the current settings

#### Scenario: Switching to "Bez dopravy" after members asked for transport

- **GIVEN** an ACTIVE event in the "Společná" mode with several members who asked for transport
- **WHEN** a manager or coordinator changes the transport mode to "Bez dopravy"
- **THEN** the event is updated
- **AND** no error is shown
- **AND** the transport choices made by those members are retained but no longer shown

#### Scenario: Switching back to "Společná" restores earlier transport choices

- **GIVEN** an event whose transport mode was changed to "Bez dopravy" after members had asked for transport
- **WHEN** a manager or coordinator changes the mode back to "Společná"
- **THEN** the earlier transport choices are shown again, together with the seat status of each of them

#### Scenario: Turning off an offer that members have already chosen

- **GIVEN** an ACTIVE event with the shared accommodation offer on and several members who asked to use shared accommodation
- **WHEN** a manager or coordinator turns the shared accommodation offer off
- **THEN** the event is updated with the offer off
- **AND** no error is shown
- **AND** the accommodation choices made by those members are retained but no longer shown

#### Scenario: Turning an offer back on restores earlier choices

- **GIVEN** an event where the shared accommodation offer was turned off after members had chosen it
- **WHEN** a manager or coordinator turns the shared accommodation offer back on
- **THEN** the earlier accommodation choices are shown again in the "Společné služby" block and on the tab "Ubytování"

#### Scenario: Offers cannot be changed on a finished or cancelled event

- **WHEN** a user attempts to change the transport mode or the shared accommodation offer on a FINISHED or CANCELLED event
- **THEN** the system shows an error that the event can no longer be modified

### Requirement: SI Policy Of An Event

A manager or event coordinator SHALL be able to set, per event, how the event uses SI cards: "Nepoužívá se", "Volitelný" or "Povinný", and whether participants may rent an SI card from the organiser. When creating an event in Klabis, the manager MUST choose the SI usage in the event form; the rental option is unticked by default. An event imported from ORIS requires an SI card and allows rental. The policy is not synchronised with ORIS. The policy can be changed while the event is DRAFT or ACTIVE, even when members are already registered; SI card numbers already recorded on registrations are kept.

#### Scenario: Manager chooses the SI usage when creating an event

- **WHEN** a user with EVENTS:MANAGE permission opens the form to create an event
- **THEN** the form shows the SI usage choice "Nepoužívá se" / "Volitelný" / "Povinný" with nothing preselected
- **AND** the "Půjčení čipu povoleno" tick box is unticked

#### Scenario: Event cannot be created without choosing the SI usage

- **WHEN** a manager submits the create event form without choosing the SI usage
- **THEN** the form shows an error that the SI usage must be chosen
- **AND** the event is not created

#### Scenario: Event imported from ORIS requires an SI card and allows rental

- **WHEN** an event is imported from ORIS
- **THEN** the event requires an SI card on registration
- **AND** SI card rental is allowed

#### Scenario: Synchronisation with ORIS does not change the SI policy

- **GIVEN** an ORIS-imported event whose SI policy the manager changed to "Volitelný"
- **WHEN** the event is synchronised with ORIS afterwards
- **THEN** the event keeps the SI policy "Volitelný"
- **AND** no decision about a difference against ORIS is asked of anyone

#### Scenario: Manager sets an event that does not use SI

- **WHEN** a manager creates or edits an event and chooses "Nepoužívá se" for SI cards
- **THEN** the event is saved with SI cards not used
- **AND** the "Půjčení čipu povoleno" tick box is not offered

#### Scenario: Manager allows SI card rental

- **WHEN** a manager edits an event that uses SI cards and ticks "Půjčení čipu povoleno"
- **THEN** the event is saved with SI card rental allowed

#### Scenario: Coordinator changes the SI policy

- **GIVEN** a DRAFT or ACTIVE event that lists the current user as a coordinator
- **WHEN** the coordinator edits the event and changes the SI usage or the rental option
- **THEN** the event is updated with the new SI policy
- **AND** no EVENTS:MANAGE permission is required

#### Scenario: Inline edit on the event detail page includes the SI policy

- **WHEN** a manager or coordinator edits an event inline on the detail page
- **THEN** the form shows the SI usage choice and the "Půjčení čipu povoleno" tick box reflecting the current settings

#### Scenario: Changing the policy keeps recorded SI card numbers

- **GIVEN** an ACTIVE event requiring SI cards with members already registered with their SI card numbers
- **WHEN** a manager changes the SI usage to "Nepoužívá se"
- **THEN** the event is updated without an error
- **AND** the SI card numbers already recorded on the registrations are retained

#### Scenario: SI policy cannot be changed on a finished or cancelled event

- **WHEN** a user attempts to change the SI policy of a FINISHED or CANCELLED event
- **THEN** the system shows an error that the event can no longer be modified

#### Scenario: Event detail shows the SI policy

- **WHEN** a manager or coordinator clicks "Upravit" on the event detail page
- **THEN** the edit form shows the SI usage and whether SI card rental is allowed
- **AND** outside the edit form the event detail page shows neither of them

## REMOVED Requirements

### Requirement: Shared Transport And Accommodation Count Summary On The Event Detail Page

**Reason**: The count lines ("Doprava: 12 z 15 míst, 2 náhradníci") did not tell at a glance whether every interested member has a place and how many places are missing.

**Migration**: Replaced by "Shared Services Block On The Event Detail Page", "Shared Service Status Sentence" and "Transport Places Count Bus And Car Seats". Visibility (coordinator, EVENTS:REGISTER_MEMBER, ACTIVE events only, turned-on offers only) and the counting of places are unchanged; the number of waiting substitutes is no longer part of the sentence (it is shown on the tabs).
