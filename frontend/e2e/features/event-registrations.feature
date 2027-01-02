@spec:event-registrations
# Not automated:
# - "Category column is not shown when the event has no categories" and "SI card number column is not shown when the event
#   does not use SI cards": `RegistrationManagementPage.test` "shows the %s column only when a row template has %s" and
#   "registers a member on an event without categories and SI cards, sending neither"; backend `RegistrationTemplatesTest`
#   "is hidden when the event has no categories" and "number and rental are hidden when the event does not use SI cards"
#   (both including the management row), `EventTest` "should register without category when event has no categories" and
#   "NOT_USED: registers without number and drops a supplied number and rental".
# - "Groups Filter On The Registration Management Page": which items are offered (trainer, guardian, free group leader,
#   combined roles, no personal groups) is covered by RegistrationManagementQueryTest, hiding and applying the filter by
#   RegistrationManagementPage.test.tsx.
# - "Registered-Only Filter On The Registration Management Page": covered by RegistrationManagementPage.test.tsx.
# - "Outdated Registration Edit Is Refused": which other changes do and do not refuse the save (other registrations, seating
#   in a car, a car offered elsewhere, an excuse) is covered by the backend tests of the registration fingerprint and of
#   the registration edit; only "Form opened again after the refusal" runs here, including the refusal itself.
Feature: Event registrations
  Members register for open events and cancel their registration again. Event registration managers
  can cancel the registration of any member. Eva is a club member, Jan a registration manager, Tomáš a club member who is registered by a coordinator,
  Ivana the non-member legal guardian of the minor members Adam Dlouhý and Klára Dlouhá.

  Background:
    Given an active fee selection campaign offers type "Basic"
    And Jan has assigned Eva to type "Basic"

  Rule: A member can register for an active event with open registrations

    Scenario: Member registers for an event with categories
      Given event "Open sprint" is open for registration
      When Eva registers for event "Open sprint" in category "M21"
      Then Eva is registered for event "Open sprint" in category "M21"

  Rule: A registration edit made on outdated values is refused and nothing is overwritten

    Scenario: Form opened again after the refusal
      Given event "Two windows" using SI cards is open for registration in categories "M21, W21"
      And Eva is registered for event "Two windows" in category "M21" with SI card number "7000001"
      And Eva has the edit form of her registration for event "Two windows" open
      And Jan has meanwhile changed the category of Eva's registration for event "Two windows" to "W21"
      And saving SI card number "8000001" in the open form is refused because somebody else changed the data
      When Eva opens the edit form again and saves SI card number "8000001"
      Then the form opened again offered category "W21" and SI card number "7000001"
      And Eva's registration for event "Two windows" has category "W21" and SI card number "8000001"

  Rule: A member can cancel their registration

    Scenario: Member unregisters before event date
      Given Eva is registered for the open event "Night run"
      When Eva unregisters from event "Night run"
      Then Eva's registration for event "Night run" is cancelled

  Rule: A registration manager can cancel the registration of another member

    Scenario: User with EVENTS:REGISTER_MEMBER unregisters another member
      Given Eva is registered for the open event "Relay"
      When Jan unregisters Eva from event "Relay" because of "Nemoc"
      Then Eva's registration for event "Relay" is cancelled

  Rule: A legal guardian manages the registrations of their minor children

    Scenario: Guardian edits their child's registration from the registrations list
      Given event "Family sprint" is open for registration in categories "M10, W10"
      And minor "Adam Dlouhý" is registered for event "Family sprint" in category "M10"
      When Ivana changes the category of minor "Adam Dlouhý" in event "Family sprint" to "W10"
      Then Ivana sees minor "Adam Dlouhý" registered for event "Family sprint" in category "W10"

    Scenario: Guardian unregisters their child
      Given event "Family relay" is open for registration in categories "M10, W10"
      And minor "Klára Dlouhá" is registered for event "Family relay" in category "W10"
      When Ivana unregisters minor "Klára Dlouhá" from event "Family relay"
      Then the registration of minor "Klára Dlouhá" for event "Family relay" is cancelled

  Rule: A legal guardian registers their minor children through the registration management

    Scenario: Guardian registers their child through the registration management
      Given event "Family trail" is open for registration in categories "M10, W10"
      And Jan has assigned member "Adam Dlouhý" to type "Basic"
      When Ivana registers minor "Adam Dlouhý" for event "Family trail" in category "M10" through the registration management
      Then Ivana sees minor "Adam Dlouhý" registered for event "Family trail" in category "M10"

  Rule: The registration management offers a group filter with the groups through which the user manages members

    Scenario: Free group leader narrows the list to the members of a delegating free group
      Given event "Family cup" is open for registration
      And Eva owns the free group "Parents" delegating registrations
      And Eva has invited Tomáš to the free group "Parents"
      And Tomáš has accepted the invitation to the free group "Parents"
      When Eva narrows the registration management of event "Family cup" to the group "Parents"
      Then the registration management of Eva lists Tomáš but not minor "Sofie Svobodová"

  Rule: After the registration deadline only the coordinator of the event registers members

    Scenario: Coordinator registers a member after the registration deadline
      Given Eva coordinates event "Late sprint" with registration deadline yesterday and event date tomorrow
      And Jan has assigned Tomáš to type "Basic"
      When Eva registers Tomáš for event "Late sprint" in category "M21" through the registration management
      Then Tomáš is registered for event "Late sprint" in category "M21"

  Rule: Members who asked for shared transport get seats in the order of asking, then wait as substitutes

    Scenario: Members get seats in the order they asked for transport
      Given event "Bus trip" is open for registration with shared transport of 1 seat and 1 substitute
      And Eva has asked for shared transport to event "Bus trip"
      And Tomáš has asked for shared transport to event "Bus trip"
      And Jan has asked for shared transport to event "Bus trip"
      Then Eva sees these members in the transport of event "Bus trip":
        | member | transport                     |
        | Eva    | v autobuse                    |
        | Tomáš  | náhradník                     |
        | Jan    | již není kapacita pro dopravu |

    Scenario: Substitute moves up when a member with a seat gives up transport
      Given event "Bus swap" is open for registration with shared transport of 1 seat and 1 substitute
      And Eva has asked for shared transport to event "Bus swap"
      And Tomáš has asked for shared transport to event "Bus swap"
      And Jan has asked for shared transport to event "Bus swap"
      When Eva gives up shared transport in her registration for event "Bus swap"
      Then Tomáš sees these members in the transport of event "Bus swap":
        | member | transport                     |
        | Tomáš  | v autobuse                    |
        | Jan    | náhradník                     |
