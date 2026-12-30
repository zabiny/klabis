@spec:event-registrations
# Not automated:
# - "Groups Filter On The Registration Management Page": which items are offered (trainer, guardian, free group leader,
#   combined roles, no personal groups) is covered by RegistrationManagementQueryTest, hiding and applying the filter by
#   RegistrationManagementPage.test.tsx.
# - "Registered-Only Filter On The Registration Management Page": covered by RegistrationManagementPage.test.tsx.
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

  Rule: The registration management table shows the SI card number and the category only where the event has them

    Scenario: Category column is not shown when the event has no categories
      Given event "Forest walk" is open for registration without categories
      And member "Walker" is registered
      When Jan registers member "Walker" for event "Forest walk" through the registration management
      Then the registration management of Jan has no "Kategorie" column
      And member "Walker" is on the list of registered members of event "Forest walk" as seen by Jan

    Scenario: SI card number column is not shown when the event does not use SI cards
      Given event "City walk" is open for registration without SI cards
      And member "Holder" is registered
      And the profile of member "Holder" has the SI card number "8001234"
      When Jan registers member "Holder" for event "City walk" in category "M21" through the registration management
      Then the registration management of Jan has no "SI čip" column
      And the registration of member "Holder" for event "City walk" has no SI card number as seen by Jan
