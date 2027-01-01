# Not automated here:
# - "Training group "add trainee" dialog excludes trainees of other training groups": the candidates are asserted by the
#   backend `TrainingGroupViewServiceTest.traineeCandidates` and `TrainingGroupControllerTest.returnsTraineeCandidates`, the
#   dialog offering them by `TrainingGroupDetailPage.trainers.test` ""Přidat člena" dialog uses the template's options link".
# - "Trainer sees a member who is outside the age range of the group": `TrainingGroupViewServiceTest.traineeOutsideAgeRangeIsMarked`,
#   `TrainingGroupControllerTest.shouldMarkTraineeOutsideAgeRange` and `TrainingGroupDetailPage.outsideAge.test`
#   "$title the "Mimo věk" badge when outsideAgeRange is $outsideAgeRange".
# - "Trainer sees only the groups they train": `TrainingGroupViewServiceTest` "a trainer lists only the groups they train",
#   `TrainingGroupControllerTest` "a trainer gets the trained groups without the create template" and `TrainingGroupsPage.test`
#   "names the trainers of each group from their member links" (lists the group).
# - "Member within the range has no label" and "Manually moved member shows the label": groups created by scenarios use an age range no real age reaches, so every trainee is outside it; the label rule is asserted by `TrainingGroupDetailPage.outsideAge.test`.
# - "Trainer of another group cannot move the trainee": the ownership check answering 403 is asserted by the backend `TrainingGroupControllerTest#shouldReturn403WhenOwnershipIsOverAnotherGroup`.
# - "Trainer sees no create action": the trainer's missing "create a training group" action (create action iff the template exists) is asserted by `TrainingGroupsPage.test`.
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
      Then Tomáš is notified about member "Novák" joining the group they train
