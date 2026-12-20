@spec:event-registrations @spec:notifications
Feature: Shared accommodation capacity
  An event can limit its shared accommodation to a number of beds and substitutes. Members who ask for accommodation
  get a bed in the order of their requests, then wait as substitutes; the coordinators learn when the beds run out.
  Jan coordinates the event, Eva and Tomáš ask for accommodation.

  Background:
    Given an active fee selection campaign offers type "Basic"

  Rule: Members get beds in the order they asked for accommodation

    Scenario: Members get beds in the order they asked for accommodation
      Given event "Mountain cup" coordinated by Jan is open for registration with accommodation of 1 bed and 1 substitute
      And Tomáš has asked for accommodation at event "Mountain cup"
      And Jan has assigned Eva to type "Basic"
      When Eva registers for event "Mountain cup" in category "M21" asking for accommodation
      Then Jan sees these accommodation statuses in the registrations of event "Mountain cup":
        | member | accommodation |
        | Tomáš  | má místo      |
        | Eva    | náhradník     |

    Scenario: A substitute gets the bed when the member with the bed unregisters
      Given event "Valley cup" coordinated by Jan is open for registration with accommodation of 1 bed and 1 substitute
      And Eva has asked for accommodation at event "Valley cup"
      And Tomáš has asked for accommodation at event "Valley cup"
      When Eva unregisters from event "Valley cup"
      Then Jan sees these accommodation statuses in the registrations of event "Valley cup":
        | member | accommodation |
        | Tomáš  | má místo      |

  Rule: Coordinators are notified when a capacity is reached

    Scenario: Coordinator is notified when the last bed is taken
      Given event "Lake cup" coordinated by Jan is open for registration with accommodation of 1 bed and 1 substitute
      And Jan has assigned Eva to type "Basic"
      When Eva registers for event "Lake cup" in category "M21" asking for accommodation
      Then Jan's newest notification is "Byl dosažen limit ubytování" saying "Lake cup"
