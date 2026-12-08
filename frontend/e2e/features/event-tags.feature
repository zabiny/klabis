@spec:events @spec:tags
Feature: Event tags
  Tags label events. Every training group has its own tag, which its trainers attach to events.
  Tomáš is a club member who trains groups but holds no other permission.

  # Not automated here: the remaining scenarios of the event tagging requirements (tag display, offered tags,
  # permissions, filtering by tag, training group changes) are covered by backend and page tests.

  Rule: A trainer attaches the tag of their group to an active event

    Scenario: Trainer tags an event for their group
      Given Tomáš trains training group "Dorost"
      And event "Sprint" is open for registration
      When Tomáš tags event "Sprint" with "Dorost"
      Then Tomáš sees only the tag "Dorost" on the detail of event "Sprint"
