# Not automated here:
# - "Member within the range has no label" and "Manually moved member shows the label": groups created by scenarios use an age range no real age reaches, so every trainee is outside it; the label rule is asserted by `TrainingGroupDetailPage.outsideAge.test`.
# - "Training groups administrator moves any trainee", "Dialog offers only other training groups", "Trainer of the target group cannot be moved there as a trainee": the offer per viewer, the dialog options and the 422 are asserted by `TrainingGroupDetailPage.trainers.test` and the backend `TrainingGroupControllerTest`.
@spec:user-groups
Feature: Training groups
  Trainers see and manage the members of the training groups they train.
  Jan administers training groups, Eva and Tomáš are club members who train one group each.

  Rule: Each trainee row of a training group offers a move to another training group to the trainers of that group

    Scenario: Trainer moves a trainee to a lower group
      Given Eva trains training group "Dorost"
      And training group "Žáci" exists
      And member "Novák" is a trainee of training group "Dorost"
      When Eva moves member "Novák" from training group "Dorost" to training group "Žáci"
      Then training group "Žáci" now has member "Novák" among its trainees
      And training group "Dorost" no longer has member "Novák" among its trainees

    Scenario: Trainers learn about a member moved into their group
      Given Tomáš trains training group "Žáci"
      And Eva trains training group "Dorost"
      And member "Novák" is a trainee of training group "Dorost"
      When Eva moves member "Novák" from training group "Dorost" to training group "Žáci"
      Then Tomáš is notified that member "Novák" moved from training group "Dorost" to training group "Žáci"

    Scenario: Trainer of another group cannot move the trainee
      Given Tomáš trains training group "Žáci"
      And training group "Dorost" exists
      And member "Novák" is a trainee of training group "Dorost"
      When Tomáš opens the detail of training group "Dorost"
      Then Tomáš is denied access to the training group detail

  Rule: A trainee whose age falls outside the group's age range is marked

    Scenario: Trainer sees a member who is outside the age range of the group
      Given Eva trains training group "Žáci"
      And member "Starý" is a trainee of training group "Žáci"
      When Eva opens the detail of training group "Žáci" from the main menu
      Then member "Starý" is marked as outside the age range of training group "Žáci"

  Rule: A trainer without the training groups permission sees only the groups they train

    Scenario: Trainer sees only the groups they train
      Given Eva trains training group "Žáci"
      And training group "Dorost" exists
      When Eva opens the training groups page
      Then the training groups page lists training group "Žáci"
      And the training groups page lists only the groups Eva trains
      And Eva is not offered to create a training group
