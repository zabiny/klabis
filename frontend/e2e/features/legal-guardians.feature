@spec:legal-guardians
Feature: Registering a non-member legal guardian as a member
  A non-member legal guardian becomes a club member when a member administrator registers them from their profile.
  The guardian is taken over: they keep their account and their minors, get a registration number.
  Jan is a member administrator and finance manager, Ivana is not a member, she is the legal guardian of the minor members Adam Dlouhý and Klára Dlouhá.
  Spec scenarios not automated here: pre-filled registration form, change of pre-filled data, cancelling,
  the action missing on the guardian's own profile,
  login with the former login number (backend test OidcAltUsernameLoginTest),
  "Suspended guardian is removed from a group with another guardian" (backend `MemberSuspensionGuardianInvariantIntegrationTest.suspensionRemovesGuardianFromGroupWithAnotherGuardian`, `GuardianSuspendedListenerTest.shouldRemoveSuspendedMemberFromGuardians`).

  Rule: A user with member management permission registers a non-member guardian as a member from the guardian's profile

    Scenario: Admin lands on the new member's detail after submitting
      Given non-member guardian "Rodic" of minor "Dite" exists
      When Jan registers guardian "Rodic" as a member from the guardian's profile
      Then the detail of member "Rodic" shows a new registration number
      And the detail of member "Dite" lists "Rodic" as legal guardian

  Rule: A notification about a minor reaches their legal guardian

    Scenario: Charge below zero on a minor's account notifies the guardian
      Given Ivana has read all notifications
      And the balance of member "Adam Dlouhý" is 50 CZK
      When Jan records a charge of 80 CZK on the account of "Adam Dlouhý"
      Then Ivana has 1 unread notification
      And Ivana's newest notification is "Záporný zůstatek: Adam Dlouhý" saying "Zůstatek na účtu Adam Dlouhý je -30"

    Scenario: The notification opens the child's account
      Given Ivana has read all notifications
      And the balance of member "Adam Dlouhý" dropped from 50 CZK below zero by a charge of 80 CZK
      When Ivana opens the notification "Záporný zůstatek: Adam Dlouhý"
      Then Ivana sees the account of "Adam Dlouhý" with the balance -30 CZK
