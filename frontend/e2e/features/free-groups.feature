# Not automated here:
# - Notification recipients and the cancellation notice of an invitation: asserted by the backend `GroupInvitationsHandlerTest` and `GroupChangesHandlerTest` (recipients per event subtype); the texts by the notification template tests.
# - "Owner invites several members at once" picker exclusions (current members, owners and pending invitees are not offered), including "Invite dialog excludes members invited by someone else": asserted by the backend `FreeGroupTest`, `FreeGroupViewServiceTest` and `FreeGroupAuthorizationIntegrationTest`.
# - "Several invitees are checked together": an invalid invitee rejects the whole batch and no invitation is created, asserted by `FreeGroupTest` (domain) and `FreeGroupControllerTest` (error answer).
# - Inviter and owners shown on the pending invitation: asserted by the frontend `GroupsPage.rejectInvitation.test`.
# - Owners are notified when an invitation is accepted: asserted by the backend `GroupChangesHandlerTest`.
# - Names of members, owners and pending invitees in the group detail: asserted by `FreeGroupControllerTest` (names of all three item kinds) and `GroupDetailPage.test` (rows render the names).
# - Removal of a member with a reason and its notices: asserted by `FreeGroupControllerTest`, `FreeGroupTest`, `GroupChangesHandlerTest` and `GroupDetailPage.test.tsx`.
# - Taking a former owner out of the group is an ordinary removal of a member: asserted by `FreeGroupControllerTest` and `FreeGroupTest`.
# - Notices about promotion to owner and return to the members: asserted by `GroupChangesHandlerTest`.
# - "Opustit skupinu" offered after stepping back as owner: asserted by the frontend `GroupDetailPage.leaveGroup.test.tsx`.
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

  Rule: Invited members can reject an invitation and give a reason

    Scenario: Inviter learns why the invitation was rejected
      Given Jan owns the free group "Štafety"
      And Jan has invited Eva to the free group "Štafety"
      When Eva rejects the invitation to the free group "Štafety" with the reason "Nemám čas"
      Then Jan is notified that Eva rejected the invitation to the free group "Štafety" with the reason "Nemám čas"

  Rule: Members can leave a free group and tell the owners why

    Scenario: Owner learns why a member left the group
      Given Jan owns the free group "Trail"
      And Eva is a member of the free group "Trail"
      When Eva leaves the free group "Trail" with the reason "Stěhuji se"
      Then Jan is notified that Eva left the free group "Trail" with the reason "Stěhuji se"

  Rule: A free group owner is returned to the members, never removed from the group

    Scenario: Owner returns a co-owner to the members
      Given Jan owns the free group "Sprinty"
      And Eva is a co-owner of the free group "Sprinty"
      When Jan returns Eva to the members of the free group "Sprinty"
      Then Eva is listed among the members of the free group "Sprinty", not among the owners
