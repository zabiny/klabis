@spec:calendar-items @spec:tags
Feature: Calendar item tags
  Calendar items show the tags of their event or their own tags. Eva is a club member,
  Tomáš is a club member who trains groups but holds no other permission.

  # Not automated here: the remaining scenarios of the calendar item tagging requirements (tags of event and
  # deadline items, manual items, permissions, training group changes) are covered by backend and page tests.

  Rule: Calendar items show the tags of their event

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

  Rule: Users edit the tags of a manual calendar item only when they may attach a tag

    Scenario: Trainer tags a manual calendar item for their group
      Given Tomáš trains training group "Dorost"
      And calendar item "Soustredeni" exists
      When Tomáš tags calendar item "Soustredeni" with "Dorost"
      Then Tomáš sees only the tag "Dorost" on the detail of calendar item "Soustredeni"
