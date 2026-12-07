@spec:tags
Feature: Tags
  Tags are named labels for events and calendar items. Every training group has its own tag.
  The tag list in the administration is read-only. Jan administers the club, Tomáš is a club member
  who trains a group but holds no other permission.

  # Not automated here yet: the event and calendar parts of the "Tags", "Training Group Tags" and
  # "Who Attaches Tags" requirements come with the event and calendar tagging scenarios.

  Rule: Every training group has its own tag, created and renamed together with the group

    Scenario: New training group gets its tag
      Given member "Trener" is registered
      When Jan creates training group "Dorost" with trainer "Trener"
      Then the tag list lists "Dorost" from the source "Tréninková skupina" attachable to "Akce" and "Kalendář"

    Scenario: Renamed training group renames its tag
      Given training group "Zaci" exists
      When Jan renames training group "Zaci" to "Mladsi zaci"
      Then the tag list lists "Mladsi zaci" from the source "Tréninková skupina" attachable to "Akce" and "Kalendář"
      And the tag list does not list "Zaci"

  Rule: Tag administrators see a read-only tag list in the administration

    Scenario: Administrator views the tag list
      Given training group "Dorost" exists
      And training group "Zaci" exists
      When Jan opens the tag list
      Then the tag list lists "Dorost" from the source "Tréninková skupina" attachable to "Akce" and "Kalendář"
      And the tag list lists "Zaci" from the source "Tréninková skupina" attachable to "Akce" and "Kalendář"

    Scenario: Tag list offers no editing
      When Jan opens the tag list
      Then the tag list offers no action to create, rename or delete a tag

    Scenario: Trainer does not see the tag list
      Given Tomáš trains training group "Dorost"
      When Tomáš opens the application
      Then the main menu offers:
        | Kalendář |
      And the main menu does not offer:
        | Štítky |
