@spec:events @spec:tags
Feature: Event tags
  Tags label events. Every training group has its own tag, which its trainers attach to events.
  Jan administers the club, Eva is a club member, Tomáš is a club member who trains groups but holds
  no other permission.

  # Not automated here: "Finished event keeps showing its tags" and "Tags cannot be changed on an event
  # that is not active" (a finished event cannot be arranged through the API; the draft case is covered by the
  # event detail page tests) and "Dialog shows the attached tags checked" (covered by the event detail page tests).

  Rule: The event detail lists the tags attached to the event

    Scenario: Event detail lists the tags
      Given training group "Zaci" exists
      And training group "Dorost" exists
      And event "Sprint" is open for registration
      And event "Sprint" is tagged with "Zaci" and "Dorost"
      When Eva opens the detail of event "Sprint"
      Then event "Sprint" lists the tags "Dorost" and "Zaci"

    Scenario: Event without tags shows no tag row
      Given event "Sprint" is open for registration
      When Eva opens the detail of event "Sprint"
      Then event "Sprint" lists no tags

  Rule: A trainer attaches the tag of their group to an active event

    Scenario: Trainer tags an event for their group
      Given Tomáš trains training group "Dorost"
      And event "Sprint" is open for registration
      When Tomáš tags event "Sprint" with "Dorost"
      Then Tomáš sees only the tag "Dorost" on the detail of event "Sprint"

    Scenario: Trainer removes the tag of their group
      Given Tomáš trains training group "Dorost"
      And event "Sprint" is open for registration
      And event "Sprint" is tagged with "Dorost"
      When Tomáš removes the tag "Dorost" from event "Sprint"
      Then event "Sprint" lists no tags

  Rule: Users are offered only the tags they may attach

    Scenario: Trainer is offered only the tags of the groups they train
      Given Tomáš trains training group "Dorost"
      And Tomáš trains training group "Zaci"
      And training group "Muzi" exists
      And event "Sprint" is open for registration
      When Tomáš opens the tag editing of event "Sprint"
      Then the tag editing offers only the tags "Dorost" and "Zaci"

    Scenario: User with TAGS:ASSIGN attaches any tag
      Given training group "Dorost" exists
      And training group "Zaci" exists
      And event "Sprint" is open for registration
      When Jan opens the tag editing of event "Sprint"
      Then the tag editing offers the tags "Dorost" and "Zaci"

    Scenario: Other permissions do not allow attaching tags
      Given Tomáš holds the permissions "EVENTS:MANAGE, CALENDAR:MANAGE, GROUPS:TRAINING" but trains no training group
      And event "Sprint" is open for registration
      When Tomáš opens the detail of event "Sprint"
      Then Tomáš is not offered to edit the tags of event "Sprint"

    Scenario: Saving keeps the tags the user may not attach
      Given training group "Zaci" exists
      And Tomáš trains training group "Dorost"
      And event "Sprint" is open for registration
      And event "Sprint" is tagged with "Zaci" and "Dorost"
      When Tomáš removes the tag "Dorost" from event "Sprint"
      Then Tomáš sees only the tag "Zaci" on the detail of event "Sprint"

  Rule: A tag does not restrict who may register

    Scenario: Tag does not restrict registration
      Given an active fee selection campaign offers type "Basic"
      And Jan has assigned Eva to type "Basic"
      And training group "Zaci" exists
      And event "Sprint" is open for registration
      And event "Sprint" is tagged with "Zaci"
      When Eva registers for event "Sprint" in category "M21"
      Then Eva is registered for event "Sprint" in category "M21"

  Rule: Changes of a training group show on the tagged events

    Scenario: Renamed training group renames its tag
      Given training group "Zaci" exists
      And event "Sprint" is open for registration
      And event "Sprint" is tagged with "Zaci"
      When Jan renames training group "Zaci" to "Mladsi zaci"
      Then Jan sees only the tag "Mladsi zaci" on the detail of event "Sprint"

    Scenario: Deleted training group disappears from tagged objects
      Given training group "Zaci" exists
      And training group "Dorost" exists
      And event "Sprint" is open for registration
      And event "Sprint" is tagged with "Zaci" and "Dorost"
      When Jan deletes training group "Zaci"
      Then Jan sees only the tag "Dorost" on the detail of event "Sprint"
      And Jan is no longer offered the tag "Zaci" for event "Sprint"

  Rule: The event list can be filtered by tag

    Scenario: Member filters events by tag
      Given training group "Dorost" exists
      And event "Sprint" is open for registration
      And event "Middle" is open for registration
      And event "Long" is open for registration
      And event "Sprint" is tagged with "Dorost"
      And event "Middle" is tagged with "Dorost"
      When Eva filters the event list by tag "Dorost"
      Then the event list shows only the events "Sprint" and "Middle"

    Scenario: Selecting another tag replaces the selection
      Given training group "Dorost" exists
      And training group "Zaci" exists
      And event "Sprint" is open for registration
      And event "Middle" is open for registration
      And event "Sprint" is tagged with "Dorost"
      And event "Middle" is tagged with "Zaci"
      And Eva has filtered the event list by tag "Dorost"
      When Eva filters the event list by tag "Zaci"
      Then the event list shows only the events "Middle"

    Scenario: Member clears the tag filter
      Given training group "Dorost" exists
      And event "Sprint" is open for registration
      And event "Middle" is open for registration
      And event "Sprint" is tagged with "Dorost"
      And Eva has filtered the event list by tag "Dorost"
      When Eva clears the tag filter
      Then the event list shows only the events "Sprint" and "Middle"
