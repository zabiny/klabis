@spec:event-registrations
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

  Rule: After the registration deadline only the coordinator of the event registers members

    Scenario: Coordinator registers a member after the registration deadline
      Given Eva coordinates event "Late sprint" with registration deadline yesterday and event date tomorrow
      And Jan has assigned Tomáš to type "Basic"
      When Eva registers Tomáš for event "Late sprint" in category "M21" through the registration management
      Then the registration management warns that the registration deadline has passed
      And Tomáš is registered for event "Late sprint" in category "M21"
