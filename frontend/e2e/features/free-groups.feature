# Not automated here:
# - Notification recipients and the cancellation notice of an invitation: asserted by the backend `GroupInvitationsHandlerTest` and `GroupChangesHandlerTest` (recipients per event subtype); the texts by the notification template tests.
# - "Owner invites several members at once" picker exclusions (current members, owners and pending invitees are not offered): asserted by the frontend `GroupDetailPage.test` (dialog of "Pozvat člena").
# - "Several invitees are checked together": an invalid invitee rejects the whole batch and no invitation is created, asserted by `FreeGroupTest` (domain) and `FreeGroupControllerTest` (error answer).
# - Names of members, owners and pending invitees in the group detail: asserted by `FreeGroupControllerTest` (names of all three item kinds) and `GroupDetailPage.test` (rows render the names).
@spec:user-groups
Feature: Free groups
  Club members form free groups; owners invite other members, who learn about the invitation and answer it.
  Jan owns the groups of the scenarios, Eva and Tomáš are club members who are invited and own no group.

  Rule: Group owners can invite one or several members at once

    Scenario: Owner invites several members at once
      Given Jan owns the free group "Orientační běh"
      When Jan invites Eva and Tomáš to the free group "Orientační běh"
      Then Eva is notified about the invitation to the free group "Orientační běh"
      And Eva sees the invitation to the free group "Orientační běh" on the group list
      And Tomáš sees the invitation to the free group "Orientační běh" on the group list
