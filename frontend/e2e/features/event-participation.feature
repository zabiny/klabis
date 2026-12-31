@spec:event-registrations
# Not automated here:
# - "Member sees an excused registration" (every user sees the registration flagged, without the reason):
#   `EventRegistrationsTable.test` "flags only excused registrations in the list, with the reason when present" and the
#   backend `EventRegistrationControllerTest.ordinaryMemberSeesFlagWithoutReasonInList`.
Feature: Event participation
  After the registration deadline a registered member who cannot come is excused instead of unregistering,
  and on the event day the coordinator takes the roll-call. Eva and Tomáš are club members,
  Tomáš coordinates the event in the roll-call example.

  Background:
    Given an active fee selection campaign offers type "Basic"
    And Jan has assigned Eva to type "Basic"

  Rule: After the registration deadline a registered member can be excused with a reason

    Scenario: Member excuses themself after the deadline
      Given Eva is registered for the open event "Mountain race"
      And the registration deadline of event "Mountain race" has passed
      When Eva excuses herself from event "Mountain race" with the reason "Nemoc"
      Then the registration of Eva for event "Mountain race" is marked "omluven"

  Rule: The coordinator takes the roll-call from the first day of the event on

    Scenario: Coordinator takes the roll-call
      Given Tomáš coordinates the open event "City relay"
      And Eva is registered for event "City relay"
      And event "City relay" takes place today and its registrations are closed
      When Tomáš checks Eva in the roll-call of event "City relay"
      Then the roll-call of event "City relay" shows Eva checked
