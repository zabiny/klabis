@spec:calendar-items @spec:tags
Feature: Calendar item tags
  Calendar items show the tags of their event or their own tags. Jan administers the club, Eva is a club member,
  Tomáš is a club member who trains groups but holds no other permission.

  # Not automated here: "Untagged item shows no tag line" is checked in the calendar only (the "Štítky" row of an
  # untagged detail is covered by the page tests) and the calendar filter checkboxes come with their own scenarios.

  Rule: Calendar items show the tags of their event

    Scenario: Event item lists the tags of its event
      Given training group "Zaci" exists
      And training group "Dorost" exists
      And event "Sprint" is open for registration
      And event "Sprint" is tagged with "Zaci" and "Dorost"
      When Eva views the calendar month of event "Sprint"
      Then the item of event "Sprint" shows the tags "Dorost" and "Zaci"

    Scenario: Deadline item shows the same tags
      Given training group "Dorost" exists
      And event "Sprint" is open for registration
      And event "Sprint" is tagged with "Dorost"
      When Eva views the calendar month of the registration deadline of event "Sprint"
      Then the registration deadline of event "Sprint" shows the tag "Dorost"

    Scenario: Calendar item follows the tags of its event
      Given training group "Dorost" exists
      And Tomáš trains training group "Zaci"
      And event "Sprint" is open for registration
      And event "Sprint" is tagged with "Dorost"
      When Tomáš tags event "Sprint" with "Zaci"
      Then the calendar shows event "Sprint" and its registration deadline with the tags "Dorost" and "Zaci"

    Scenario: Long tag list wraps instead of being cut
      Given these training groups exist:
        | Mladsi zaci   |
        | Starsi zaci   |
        | Dorost muzi   |
        | Dorost zeny   |
        | Veterani      |
      And event "Sprint" is open for registration
      And event "Sprint" is tagged with the tags:
        | Dorost muzi |
        | Dorost zeny |
        | Mladsi zaci |
        | Starsi zaci |
        | Veterani    |
      When Eva views the calendar month of event "Sprint"
      Then the item of event "Sprint" shows all these tags wrapped onto several lines:
        | Dorost muzi |
        | Dorost zeny |
        | Mladsi zaci |
        | Starsi zaci |
        | Veterani    |

    Scenario: Untagged item shows no tag line
      Given event "Sprint" is open for registration
      And calendar item "Soustredeni" exists
      When Eva views the calendar month of event "Sprint"
      Then the event "Sprint" and the calendar item "Soustredeni" show only their names

  Rule: A manual calendar item lists its own tags

    Scenario: Manual item lists its tags
      Given training group "Dorost" exists
      And calendar item "Soustredeni" exists
      And calendar item "Soustredeni" is tagged with "Dorost"
      When Eva opens the detail of calendar item "Soustredeni"
      Then the detail of calendar item "Soustredeni" lists the tag "Dorost"
      And the calendar shows the item "Soustredeni" with the tag "Dorost"

    Scenario: Event-linked calendar item cannot be tagged
      Given training group "Dorost" exists
      And Tomáš trains training group "Zaci"
      And event "Sprint" is open for registration
      And event "Sprint" is tagged with "Dorost"
      When Tomáš opens the detail of the calendar item of event "Sprint"
      Then Tomáš is not offered to edit the tags of the calendar item "Sprint"
      And the detail of the calendar item of event "Sprint" lists the tag "Dorost"

  Rule: Users edit the tags of a manual calendar item only when they may attach a tag

    Scenario: Trainer tags a manual calendar item for their group
      Given Tomáš trains training group "Dorost"
      And calendar item "Soustredeni" exists
      When Tomáš tags calendar item "Soustredeni" with "Dorost"
      Then Tomáš sees only the tag "Dorost" on the detail of calendar item "Soustredeni"

    Scenario: Calendar manager without TAGS:ASSIGN cannot tag
      Given Tomáš holds the permissions "EVENTS:MANAGE, CALENDAR:MANAGE, GROUPS:TRAINING" but trains no training group
      And calendar item "Soustredeni" exists
      When Tomáš opens the detail of calendar item "Soustredeni"
      Then Tomáš is offered to change and delete the calendar item "Soustredeni"
      And Tomáš is not offered to edit the tags of the calendar item "Soustredeni"

  Rule: Changes of a training group show on the tagged calendar items

    Scenario: Renamed training group renames its tag on calendar items
      Given training group "Zaci" exists
      And calendar item "Soustredeni" exists
      And calendar item "Soustredeni" is tagged with "Zaci"
      When Jan renames training group "Zaci" to "Mladsi zaci"
      Then Jan sees only the tag "Mladsi zaci" on the detail of calendar item "Soustredeni"
